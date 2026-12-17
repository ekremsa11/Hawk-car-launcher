package io.github.kesh2k.keshcar;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.location.Address;
import android.location.Geocoder;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognizerIntent;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MapSearchHelper {

    public static final int REQ_VOICE_SEARCH = 9104;

    private static final String PREFS_NAME = "sahin_map_prefs";
    private static final String KEY_HOME_NAME = "home_location_name";
    private static final String KEY_HOME_LAT = "home_location_lat";
    private static final String KEY_HOME_LNG = "home_location_lng";

    public static class PlaceSuggestion {
        public final String title;
        public final String subtitle;
        public final double lat;
        public final double lng;
        public final boolean isHome;

        public PlaceSuggestion(String title, String subtitle, double lat, double lng, boolean isHome) {
            this.title = title;
            this.subtitle = subtitle;
            this.lat = lat;
            this.lng = lng;
            this.isHome = isHome;
        }

        @Override
        public String toString() {
            String prefix = isHome ? "🏠 " : "📍 ";
            return prefix + title + (subtitle != null && !subtitle.isEmpty() ? " (" + subtitle + ")" : "");
        }
    }

    public interface OnPlaceSelectedListener {
        void onPlaceSelected(PlaceSuggestion place);
    }

    private final Context context;
    private final SharedPreferences prefs;
    private final AudioManager audioManager;
    private final ExecutorService ioExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private AudioFocusRequest duckFocusRequest;
    private boolean hasDuckFocus = false;

    private final AudioManager.OnAudioFocusChangeListener legacyFocusListener = focusChange -> {
        if (focusChange == AudioManager.AUDIOFOCUS_LOSS || focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            hasDuckFocus = false;
        }
    };

    // Sık kullanılan / hızlı öneri noktaları ("Eskişehir" dahil)
    private final List<PlaceSuggestion> builtinPlaces = Arrays.asList(
            new PlaceSuggestion("Eskişehir Merkez", "Odunpazarı / Tepebaşı, Eskişehir", 39.7767, 30.5206, false),
            new PlaceSuggestion("Eskişehir Otogar", "Eskişehir Şehirlerarası Otobüs Terminali", 39.7844, 30.4876, false),
            new PlaceSuggestion("Eskişehir Tren Garı (YHT)", "Hoşnudiye, Eskişehir", 39.7667, 30.5200, false),
            new PlaceSuggestion("Sazova Bilim Kültür ve Sanat Parkı", "Tepebaşı, Eskişehir", 39.7606, 30.4648, false),
            new PlaceSuggestion("Esparak / Doktorlar Caddesi", "Eskişehir Merkez", 39.7745, 30.5178, false),
            new PlaceSuggestion("Bozüyük Merkez", "Bozüyük, Bilecik", 39.9082, 30.0365, false),
            new PlaceSuggestion("Bursa Merkez", "Osmangazi / Nilüfer, Bursa", 40.1885, 29.0610, false),
            new PlaceSuggestion("Ankara Merkez", "Kızılay / Çankaya, Ankara", 39.9208, 32.8541, false),
            new PlaceSuggestion("İstanbul Merkez", "Avrupa / Anadolu, İstanbul", 41.0082, 28.9784, false)
    );

    public MapSearchHelper(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = this.context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.audioManager = (AudioManager) this.context.getSystemService(Context.AUDIO_SERVICE);
    }

    // ---------------------------------------------------------
    // 1. EV KONUMU & HARİTA EV SİMGESİ
    // ---------------------------------------------------------
    public boolean hasHomeLocation() {
        return prefs.contains(KEY_HOME_LAT) && prefs.contains(KEY_HOME_LNG);
    }

    public void saveHomeLocation(String name, double lat, double lng) {
        prefs.edit()
                .putString(KEY_HOME_NAME, (name == null || name.trim().isEmpty()) ? "Evim" : name.trim())
                .putString(KEY_HOME_LAT, Double.toString(lat))
                .putString(KEY_HOME_LNG, Double.toString(lng))
                .apply();
    }

    public PlaceSuggestion getHomeLocation() {
        if (!hasHomeLocation()) return null;
        try {
            String name = prefs.getString(KEY_HOME_NAME, "Evim");
            double lat = Double.parseDouble(prefs.getString(KEY_HOME_LAT, "39.7767"));
            double lng = Double.parseDouble(prefs.getString(KEY_HOME_LNG, "30.5206"));
            return new PlaceSuggestion(name, "Kayıtlı Ev Konumu", lat, lng, true);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Harita/arama ekranında ev simgesi görünümünü günceller ve tıklanınca eve rota/seçim tetikler.
     * Ev konumu kayıtlı değilse kullanıcıya seçme/kaydetme penceresi açar.
     */
    public void bindHomeMarkerView(Activity activity, TextView homeIconView, OnPlaceSelectedListener listener) {
        if (homeIconView == null) return;
        homeIconView.setText("🏠");
        homeIconView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        homeIconView.setAlpha(hasHomeLocation() ? 1.0f : 0.65f);

        homeIconView.setOnClickListener(v -> {
            PlaceSuggestion home = getHomeLocation();
            if (home != null) {
                if (listener != null) listener.onPlaceSelected(home);
            } else {
                showSetHomeDialog(activity, listener);
            }
        });

        homeIconView.setOnLongClickListener(v -> {
            showSetHomeDialog(activity, listener);
            return true;
        });
    }

    public void showSetHomeDialog(Activity activity, OnPlaceSelectedListener listener) {
        if (activity == null || activity.isFinishing()) return;

        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle("🏠 Ev Konumunu Ayarla");

        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(activity, 14);
        container.setPadding(pad, pad, pad, pad);

        final EditText inputName = new EditText(activity);
        inputName.setHint("Etiket (ör. Evim)");
        PlaceSuggestion existing = getHomeLocation();
        inputName.setText(existing != null ? existing.title : "Evim");
        container.addView(inputName);

        final EditText inputQuery = new EditText(activity);
        inputQuery.setHint("Adres veya şehir yaz (ör. Eskişehir)");
        container.addView(inputQuery);

        builder.setView(container);
        builder.setPositiveButton("Kaydet", (dialog, which) -> {
            String label = inputName.getText().toString().trim();
            String q = inputQuery.getText().toString().trim();
            searchPlaces(q.isEmpty() ? "Eskişehir" : q, results -> {
                PlaceSuggestion chosen = results.isEmpty()
                        ? new PlaceSuggestion(label.isEmpty() ? "Evim" : label, q, 39.7767, 30.5206, true)
                        : new PlaceSuggestion(label.isEmpty() ? "Evim" : label, results.get(0).title, results.get(0).lat, results.get(0).lng, true);
                saveHomeLocation(chosen.title, chosen.lat, chosen.lng);
                Toast.makeText(activity, "Ev konumu kaydedildi: " + chosen.title, Toast.LENGTH_SHORT).show();
                if (listener != null) listener.onPlaceSelected(chosen);
            });
        });
        builder.setNegativeButton("İptal", null);
        builder.show();
    }

    // ---------------------------------------------------------
    // 2. YER ARAMA & SEÇİLEBİLİR ÖNERİ LİSTESİ ("Eskişehir" vb.)
    // ---------------------------------------------------------
    public interface OnSuggestionsReadyListener {
        void onSuggestionsReady(List<PlaceSuggestion> suggestions);
    }

    public void searchPlaces(String query, OnSuggestionsReadyListener callback) {
        final String cleanQuery = query == null ? "" : query.trim();
        final String lower = cleanQuery.toLowerCase(Locale.forLanguageTag("tr"));

        ioExecutor.execute(() -> {
            List<PlaceSuggestion> matches = new ArrayList<>();

            PlaceSuggestion home = getHomeLocation();
            if (home != null && (lower.isEmpty() || "ev".contains(lower) || "evim".contains(lower) || home.title.toLowerCase(Locale.forLanguageTag("tr")).contains(lower))) {
                matches.add(home);
            }

            for (PlaceSuggestion item : builtinPlaces) {
                if (lower.isEmpty()
                        || item.title.toLowerCase(Locale.forLanguageTag("tr")).contains(lower)
                        || item.subtitle.toLowerCase(Locale.forLanguageTag("tr")).contains(lower)) {
                    matches.add(item);
                }
            }

            // İnternet/Geocoder varsa ek öneriler getir
            if (cleanQuery.length() >= 2 && Geocoder.isPresent()) {
                try {
                    Geocoder geocoder = new Geocoder(context, Locale.forLanguageTag("tr"));
                    List<Address> addresses = geocoder.getFromLocationName(cleanQuery, 6);
                    if (addresses != null) {
                        for (Address addr : addresses) {
                            String title = addr.getFeatureName();
                            if (title == null || title.trim().isEmpty()) {
                                title = addr.getLocality() != null ? addr.getLocality() : cleanQuery;
                            }
                            String sub = addr.getAdminArea() != null
                                    ? (addr.getSubAdminArea() != null ? addr.getSubAdminArea() + ", " + addr.getAdminArea() : addr.getAdminArea())
                                    : (addr.getCountryName() != null ? addr.getCountryName() : "");

                            boolean duplicate = false;
                            for (PlaceSuggestion existing : matches) {
                                if (Math.abs(existing.lat - addr.getLatitude()) < 0.003
                                        && Math.abs(existing.lng - addr.getLongitude()) < 0.003) {
                                    duplicate = true;
                                    break;
                                }
                            }
                            if (!duplicate) {
                                matches.add(new PlaceSuggestion(title, sub, addr.getLatitude(), addr.getLongitude(), false));
                            }
                        }
                    }
                } catch (IOException ignored) {
                    // Çevrimdışı veya geocoder zaman aşımında yerleşik öneriler çalışmaya devam eder
                }
            }

            mainHandler.post(() -> {
                if (callback != null) callback.onSuggestionsReady(matches);
            });
        });
    }

    /**
     * Yazarak arama ve seçilebilir öneri listesi penceresini açar.
     * initialQuery verilirse (örneğin "Eskişehir") doğrudan önerileri listeler.
     */
    public void showSearchSuggestionsDialog(Activity activity, String initialQuery, OnPlaceSelectedListener listener) {
        if (activity == null || activity.isFinishing()) return;

        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle("Konum Ara");

        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(activity, 12);
        root.setPadding(pad, pad, pad, pad);

        final EditText searchInput = new EditText(activity);
        searchInput.setHint("Yer veya şehir yaz (ör. Eskişehir)");
        searchInput.setSingleLine(true);
        if (initialQuery != null && !initialQuery.isEmpty()) {
            searchInput.setText(initialQuery);
            searchInput.setSelection(initialQuery.length());
        }
        root.addView(searchInput);

        final TextView homeQuickBar = new TextView(activity);
        homeQuickBar.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        homeQuickBar.setTextColor(Color.parseColor("#E2E8F0"));
        homeQuickBar.setPadding(0, dp(activity, 8), 0, dp(activity, 6));
        PlaceSuggestion home = getHomeLocation();
        homeQuickBar.setText(home != null
                ? "🏠 Ev Konumu: " + home.title + " (Seçmek için dokun)"
                : "🏠 Ev konumu henüz ayarlanmadı (Ayarlamak için dokun)");
        homeQuickBar.setOnClickListener(v -> {
            PlaceSuggestion currentHome = getHomeLocation();
            if (currentHome != null) {
                if (listener != null) listener.onPlaceSelected(currentHome);
            } else {
                showSetHomeDialog(activity, listener);
            }
        });
        root.addView(homeQuickBar);

        final ListView listView = new ListView(activity);
        final List<PlaceSuggestion> currentList = new ArrayList<>();
        final ArrayAdapter<PlaceSuggestion> adapter = new ArrayAdapter<PlaceSuggestion>(
                activity, android.R.layout.simple_list_item_1, currentList) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View view = super.getView(position, convertView, parent);
                TextView tv = view.findViewById(android.R.id.text1);
                if (tv != null) {
                    tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
                }
                return view;
            }
        };
        listView.setAdapter(adapter);
        ViewGroup.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 240));
        root.addView(listView, lp);

        builder.setView(root);
        builder.setNegativeButton("Kapat", null);
        final AlertDialog dialog = builder.create();

        Runnable refreshSuggestions = () -> searchPlaces(searchInput.getText().toString(), suggestions -> {
            currentList.clear();
            currentList.addAll(suggestions);
            adapter.notifyDataSetChanged();
        });

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                refreshSuggestions.run();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        listView.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < currentList.size()) {
                PlaceSuggestion selected = currentList.get(position);
                dialog.dismiss();
                if (listener != null) listener.onPlaceSelected(selected);
            }
        });

        dialog.show();
        refreshSuggestions.run();
    }

    // ---------------------------------------------------------
    // 3. SESLİ ARAMA & GÜVENLİ YEDEK (FALLBACK)
    // ---------------------------------------------------------
    public void startVoiceSearchWithFallback(Activity activity, OnPlaceSelectedListener listener) {
        if (activity == null || activity.isFinishing()) return;

        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR");
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Nereye gidelim? (ör. Eskişehir)");

        try {
            if (intent.resolveActivity(activity.getPackageManager()) != null) {
                activity.startActivityForResult(intent, REQ_VOICE_SEARCH);
            } else {
                fallbackToTypedSearch(activity, "Sesli arama bulunamadı, klavye ile ara", listener);
            }
        } catch (ActivityNotFoundException | SecurityException e) {
            fallbackToTypedSearch(activity, "Sesli arama açılamadı, yazarak arayabilirsin", listener);
        }
    }

    public void handleVoiceResult(Activity activity, int requestCode, int resultCode, Intent data, OnPlaceSelectedListener listener) {
        if (requestCode != REQ_VOICE_SEARCH) return;

        if (resultCode == Activity.RESULT_OK && data != null) {
            ArrayList<String> matches = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (matches != null && !matches.isEmpty()) {
                String spoken = matches.get(0);
                showSearchSuggestionsDialog(activity, spoken, listener);
                return;
            }
        }
        fallbackToTypedSearch(activity, "Ses algılanamadı, öneri listesinden seçebilirsin", listener);
    }

    private void fallbackToTypedSearch(Activity activity, String message, OnPlaceSelectedListener listener) {
        Toast.makeText(activity, message, Toast.LENGTH_SHORT).show();
        showSearchSuggestionsDialog(activity, "Eskişehir", listener);
    }

    // ---------------------------------------------------------
    // 4. MÜZİK / MEDYA SES KISMA (AUDIO FOCUS / DUCKING)
    // ---------------------------------------------------------
    public void requestNavAudioDucking() {
        if (audioManager == null) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (duckFocusRequest == null) {
                AudioAttributes attrs = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build();

                duckFocusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                        .setAudioAttributes(attrs)
                        .setAcceptsDelayedFocusGain(true)
                        .setOnAudioFocusChangeListener(legacyFocusListener)
                        .build();
            }
            int res = audioManager.requestAudioFocus(duckFocusRequest);
            hasDuckFocus = (res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED);
        } else {
            @SuppressWarnings("deprecation")
            int res = audioManager.requestAudioFocus(
                    legacyFocusListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            );
            hasDuckFocus = (res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED);
        }
    }

    public void releaseNavAudioDucking() {
        if (audioManager == null || !hasDuckFocus) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && duckFocusRequest != null) {
            audioManager.abandonAudioFocusRequest(duckFocusRequest);
        } else {
            @SuppressWarnings("deprecation")
            int ignored = audioManager.abandonAudioFocus(legacyFocusListener);
        }
        hasDuckFocus = false;
    }

    public void releaseAll() {
        releaseNavAudioDucking();
        ioExecutor.shutdownNow();
    }

    // Küçük buton stili yardımcısı (isteğe bağlı)
    public static Button createCompactActionButton(Context ctx, String label) {
        Button btn = new Button(ctx);
        btn.setText(label);
        btn.setAllCaps(false);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        btn.setTextColor(Color.WHITE);
        int hPad = dp(ctx, 10);
        int vPad = dp(ctx, 5);
        btn.setPadding(hPad, vPad, hPad, vPad);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(150, 24, 32, 46));
        bg.setCornerRadius(dp(ctx, 10));
        bg.setStroke(dp(ctx, 1), Color.argb(90, 255, 255, 255));
        btn.setBackground(bg);
        return btn;
    }

    private static int dp(Context ctx, int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, ctx.getResources().getDisplayMetrics()));
    }
}
