package io.github.kesh2k.keshcar;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Point;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.speech.RecognizerIntent;
import android.text.InputType;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.TimeZone;
import java.util.concurrent.TimeUnit;

public class Home extends Activity {

    private static final String TAG = "Home";
    private static final String OPENWEATHER_API_KEY = "YOUR_API_KEY";
    private static final String NOMINATIM_BASE = "https://nominatim.openstreetmap.org";

    // UI
    private FrameLayout root;
    private FrameLayout mapBox;
    private org.osmdroid.views.MapView mapView;
    private org.osmdroid.views.overlay.Marker carMarker;
    private org.osmdroid.views.overlay.Polyline routeLine;
    private TextView speedBox;
    private TextView gearBtn;
    private TextView recenterBtn;
    private TextView streetBar;
    private TextView dotsBar;
    private TextView areaNameTv;
    private TextView navNextTv;
    private TextView navDistTv;
    private TextView navVoiceToggleTv;
    private TextView navCancelTv;
    private FrameLayout navBannerBox;
    private View dimOverlay;
    private ImageView carImg;
    private View shadow;
    private RoadMotionView roadView;
    private FrameLayout areaBox;
    private AreaFrame areaFrame;
    private EditText areaSearch;
    private FrameLayout testBox;
    private View testRoot;
    private boolean isTestMode = false;
    private float testSpeed = 0f;
    private int testGear = 1;
    private boolean testHeadlight = false;
    private boolean isNightMode = false;
    private boolean testWeatherIcy = false;

    // Location
    private LocationManager locationManager;
    private LocationListener locationListener;
    private Location lastLocation;
    private double targetLat = 0, targetLon = 0;
    private boolean navigating = false;
    private List<org.osmdroid.util.GeoPoint> routePoints = new ArrayList<>();
    private int routeIndex = 0;
    private Handler navHandler = new Handler(Looper.getMainLooper());
    private Runnable navRunnable;
    private boolean navVoiceEnabled = true;
    private String lastSpokenInstruction = "";
    private long lastSpeakTime = 0;

    // Weather
    private Handler weatherHandler = new Handler(Looper.getMainLooper());
    private Runnable weatherRunnable;
    private String currentWeatherDesc = "";
    private String currentTemp = "";

    // TTS
    private android.speech.tts.TextToSpeech tts;
    private boolean ttsReady = false;

    // Car animation
    private long carAnimStart = 0;
    private int carAnimDir = 0;
    private float carBaseX = 0;
    private float carBaseY = 0;

    // Screen dim
    private float targetDimAlpha = 0f;
    private float currentDimAlpha = 0f;
    private long lastDimUpdate = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        
        // Initialize UI components programmatically since we don't have XML layout
        initUI();
    }

    private void initUI() {
        root = new FrameLayout(this);
        setContentView(root);

        // Map setup
        org.osmdroid.config.Configuration.getInstance().load(this, org.osmdroid.config.Configuration.getDefaults());
        mapView = new org.osmdroid.views.MapView(this);
        mapView.setTileSource(org.osmdroid.tileprovider.tilesource.TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.getController().setZoom(15.0);
        mapBox = new FrameLayout(this);
        mapBox.addView(mapView, new FrameLayout.LayoutParams(-1, -1));
        root.addView(mapBox, new FrameLayout.LayoutParams(-1, -1));

        // Road view (behind map, shown in test mode)
        roadView = new RoadMotionView(this);
        roadView.setVisibility(View.GONE);
        root.addView(roadView, new FrameLayout.LayoutParams(-1, -1));

        // Car image
        carImg = new ImageView(this);
        carImg.setImageResource(android.R.drawable.ic_menu_compass); // placeholder
        carImg.setVisibility(View.GONE);
        FrameLayout.LayoutParams carParams = new FrameLayout.LayoutParams(dp(80), dp(80), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        carParams.bottomMargin = dp(20);
        root.addView(carImg, carParams);

        // Shadow
        shadow = new View(this);
        shadow.setBackgroundColor(0x80000000);
        shadow.setVisibility(View.GONE);
        FrameLayout.LayoutParams shadowParams = new FrameLayout.LayoutParams(dp(80), dp(12), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        shadowParams.bottomMargin = dp(20);
        root.addView(shadow, shadowParams);

        // Speed box
        speedBox = new TextView(this);
        speedBox.setText("0 km/h");
        speedBox.setTextColor(0xFFFFFFFF);
        speedBox.setTextSize(18);
        speedBox.setTypeface(null, Typeface.BOLD);
        speedBox.setBackgroundColor(0x80000000);
        speedBox.setPadding(dp(12), dp(6), dp(12), dp(6));
        FrameLayout.LayoutParams sbParams = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
        sbParams.setMargins(dp(16), dp(16), 0, 0);
        root.addView(speedBox, sbParams);

        // Gear button
        gearBtn = new TextView(this);
        gearBtn.setText("D1");
        gearBtn.setTextColor(0xFFFFFFFF);
        gearBtn.setTextSize(18);
        gearBtn.setTypeface(null, Typeface.BOLD);
        gearBtn.setBackgroundColor(0x80000000);
        gearBtn.setPadding(dp(12), dp(6), dp(12), dp(6));
        FrameLayout.LayoutParams gbParams = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        gbParams.setMargins(0, dp(16), dp(16), 0);
        root.addView(gearBtn, gbParams);

        // Recenter button
        recenterBtn = new TextView(this);
        recenterBtn.setText("🎯");
        recenterBtn.setTextSize(24);
        recenterBtn.setBackgroundColor(0x80000000);
        recenterBtn.setPadding(dp(12), dp(6), dp(12), dp(6));
        FrameLayout.LayoutParams rbParams = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START);
        rbParams.setMargins(dp(16), 0, 0, dp(16));
        root.addView(recenterBtn, rbParams);

        // Street bar
        streetBar = new TextView(this);
        streetBar.setText("");
        streetBar.setTextColor(0xFFFFFFFF);
        streetBar.setTextSize(14);
        streetBar.setBackgroundColor(0x80000000);
        streetBar.setPadding(dp(12), dp(6), dp(12), dp(6));
        streetBar.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams stParams = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        stParams.setMargins(dp(16), 0, dp(16), dp(100));
        root.addView(streetBar, stParams);

        // Dots bar
        dotsBar = new TextView(this);
        dotsBar.setText("● ● ●");
        dotsBar.setTextColor(0xFFFFFFFF);
        dotsBar.setTextSize(20);
        dotsBar.setBackgroundColor(0x80000000);
        dotsBar.setPadding(dp(12), dp(6), dp(12), dp(6));
        dotsBar.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams dbParams = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        dbParams.setMargins(dp(16), 0, dp(16), dp(16));
        root.addView(dotsBar, dbParams);

        // Area name
        areaNameTv = new TextView(this);
        areaNameTv.setText("");
        areaNameTv.setTextColor(0xFFFFFFFF);
        areaNameTv.setTextSize(16);
        areaNameTv.setTypeface(null, Typeface.BOLD);
        areaNameTv.setBackgroundColor(0x80000000);
        areaNameTv.setPadding(dp(12), dp(8), dp(12), dp(8));
        FrameLayout.LayoutParams anParams = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        anParams.setMargins(0, dp(16), 0, 0);
        root.addView(areaNameTv, anParams);

        // Nav banner
        navBannerBox = new FrameLayout(this);
        navBannerBox.setVisibility(View.GONE);
        FrameLayout.LayoutParams nbParams = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        nbParams.setMargins(dp(16), dp(60), dp(16), 0);
        root.addView(navBannerBox, nbParams);

        // Dim overlay
        dimOverlay = new View(this);
        dimOverlay.setBackgroundColor(0x00000000);
        dimOverlay.setVisibility(View.GONE);
        root.addView(dimOverlay, new FrameLayout.LayoutParams(-1, -1));

        // Test box
        testBox = new FrameLayout(this);
        testBox.setVisibility(View.GONE);
        root.addView(testBox, new FrameLayout.LayoutParams(-1, -1));

        // Area box
        areaBox = new FrameLayout(this);
        areaBox.setVisibility(View.GONE);
        areaFrame = new AreaFrame(this);
        areaBox.addView(areaFrame, new FrameLayout.LayoutParams(-1, -1));
        root.addView(areaBox, new FrameLayout.LayoutParams(-1, -1));

        // Initialize listeners
        initListeners();
        initLocation();
        initTTS();
        startWeatherUpdates();
        immersive();
    }

    private void initListeners() {
        recenterBtn.setOnClickListener(v -> recenterMap());
        gearBtn.setOnClickListener(v -> cycleGear());
        speedBox.setOnClickListener(v -> showTestMenu());
        dotsBar.setOnClickListener(v -> toggleNightMode());
    }

    private void initLocation() {
        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
        locationListener = new LocationListener() {
            @Override
            public void onLocationChanged(@NonNull Location location) {
                lastLocation = location;
                updateCarPosition(location);
                if (navigating) updateNavigation(location);
                updateStreetName(location);
            }

            @Override
            public void onStatusChanged(String provider, int status, Bundle extras) {}
            @Override
            public void onProviderEnabled(@NonNull String provider) {}
            @Override
            public void onProviderDisabled(@NonNull String provider) {}
        };

        if (checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 1, locationListener);
            locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 1000, 1, locationListener);
        }
    }

    private void initTTS() {
        tts = new android.speech.tts.TextToSpeech(this, status -> {
            if (status == android.speech.tts.TextToSpeech.SUCCESS) {
                tts.setLanguage(Locale.getDefault());
                ttsReady = true;
            }
        });
    }

    private void startWeatherUpdates() {
        weatherRunnable = new Runnable() {
            @Override
            public void run() {
                if (lastLocation != null) {
                    fetchWeather(lastLocation.getLatitude(), lastLocation.getLongitude());
                }
                weatherHandler.postDelayed(this, 600000); // 10 minutes
            }
        };
        weatherHandler.post(weatherRunnable);
    }

    private void fetchWeather(double lat, double lon) {
        new Thread(() -> {
            try {
                String urlStr = "https://api.openweathermap.org/data/2.5/weather?lat=" + lat + "&lon=" + lon + "&appid=" + OPENWEATHER_API_KEY + "&units=metric&lang=tr";
                URL url = new URL(urlStr);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(5000);
                conn.setReadTimeout(5000);
                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                reader.close();
                JSONObject json = new JSONObject(sb.toString());
                JSONArray weather = json.getJSONArray("weather");
                JSONObject w = weather.getJSONObject(0);
                currentWeatherDesc = w.getString("description");
                currentTemp = json.getJSONObject("main").getString("temp") + "°";
                runOnUiThread(() -> updateWeatherUI());
            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    private void updateWeatherUI() {
        if (roadView != null) {
            int fx = RoadMotionView.FX_NONE;
            boolean icy = false;
            String s = currentWeatherDesc.toLowerCase();
            if (s.contains("kar") || s.contains("snow") || s.contains("sleet")) { fx = RoadMotionView.FX_SNOW; icy = true; }
            else if (s.contains("rain") || s.contains("drizzle") || s.contains("shower") || s.contains("thunder")) { fx = RoadMotionView.FX_RAIN; }
            else if (s.contains("sis") || s.contains("fog") || s.contains("mist")) { fx = RoadMotionView.FX_FOG; icy = true; }
            roadView.setWeatherMode(fx);
            roadView.setFrostyRoad(icy);
        }
    }

    private void updateCarPosition(Location loc) {
        if (mapView != null && carMarker != null) {
            org.osmdroid.util.GeoPoint gp = new org.osmdroid.util.GeoPoint(loc.getLatitude(), loc.getLongitude());
            carMarker.setPosition(gp);
            mapView.getController().animateTo(gp);
        }
    }

    private void recenterMap() {
        if (lastLocation != null && mapView != null) {
            mapView.getController().animateTo(new org.osmdroid.util.GeoPoint(lastLocation.getLatitude(), lastLocation.getLongitude()));
        }
    }

    private void cycleGear() {
        testGear = (testGear % 5) + 1;
        gearBtn.setText("D" + testGear);
        float speed = testGear * 15f;
        testSpeed = speed;
        speedBox.setText(String.format(Locale.getDefault(), "%.0f km/h", speed));
        if (roadView != null) roadView.setSpeedMps(speed / 3.6f);
    }

    private void showTestMenu() {
        if (isTestMode) return;
        isTestMode = true;
        testSpeed = 0;
        testGear = 1;
        testHeadlight = false;
        testWeatherIcy = false;

        // Hide main UI
        mapBox.setVisibility(View.GONE);
        speedBox.setVisibility(View.GONE);
        gearBtn.setVisibility(View.GONE);
        recenterBtn.setVisibility(View.GONE);
        streetBar.setVisibility(View.GONE);
        dotsBar.setVisibility(View.GONE);
        areaNameTv.setVisibility(View.GONE);
        navBannerBox.setVisibility(View.GONE);

        // Show test UI
        roadView.setVisibility(View.VISIBLE);
        carImg.setVisibility(View.VISIBLE);
        shadow.setVisibility(View.VISIBLE);
        testBox.setVisibility(View.VISIBLE);

        buildTestUI();
        immersive();
    }

    private void exitTestModeCompletely() {
        isTestMode = false;
        testSpeed = 0;
        if (roadView != null) roadView.setSpeedMps(0);
        
        roadView.setVisibility(View.GONE);
        carImg.setVisibility(View.GONE);
        shadow.setVisibility(View.GONE);
        testBox.setVisibility(View.GONE);
        testBox.removeAllViews();

        mapBox.setVisibility(View.VISIBLE);
        speedBox.setVisibility(View.VISIBLE);
        gearBtn.setVisibility(View.VISIBLE);
        recenterBtn.setVisibility(View.VISIBLE);
        streetBar.setVisibility(View.VISIBLE);
        dotsBar.setVisibility(View.VISIBLE);
        areaNameTv.setVisibility(View.VISIBLE);
        immersive();
    }

    private void buildTestUI() {
        testBox.removeAllViews();
        ScrollView scroller = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(20), dp(20), dp(20));
        box.setGravity(Gravity.CENTER_HORIZONTAL);

        // Speed control
        LinearLayout rowSpeed = new LinearLayout(this);
        rowSpeed.setGravity(Gravity.CENTER_VERTICAL);
        TextView speedLabel = new TextView(this);
        speedLabel.setText("Hız: 0 km/h");
        speedLabel.setTextSize(18);
        speedLabel.setTextColor(0xFF0F172A);
        speedLabel.setTypeface(null, Typeface.BOLD);
        rowSpeed.addView(speedLabel, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView speedMinus = makeChipBtn("−", 0xFF1E3A8A, v -> {
            testSpeed = Math.max(0, testSpeed - 5);
            speedLabel.setText("Hız: " + (int)testSpeed + " km/h");
            if (roadView != null) roadView.setSpeedMps(testSpeed / 3.6f);
        });
        speedMinus.setGravity(Gravity.CENTER);
        speedMinus.setTextSize(24);
        rowSpeed.addView(speedMinus, new LinearLayout.LayoutParams(dp(60), dp(60)));

        TextView speedPlus = makeChipBtn("+", 0xFF065F46, v -> {
            testSpeed = Math.min(220, testSpeed + 5);
            speedLabel.setText("Hız: " + (int)testSpeed + " km/h");
            if (roadView != null) roadView.setSpeedMps(testSpeed / 3.6f);
        });
        speedPlus.setGravity(Gravity.CENTER);
        speedPlus.setTextSize(24);
        LinearLayout.LayoutParams spl = new LinearLayout.LayoutParams(dp(60), dp(60));
        spl.leftMargin = dp(12);
        rowSpeed.addView(speedPlus, spl);

        box.addView(rowSpeed, new LinearLayout.LayoutParams(-1, -2));

        // Gear control
        LinearLayout rowGear = new LinearLayout(this);
        rowGear.setGravity(Gravity.CENTER_VERTICAL);
        TextView gearLabel = new TextView(this);
        gearLabel.setText("Vites: D1");
        gearLabel.setTextSize(18);
        gearLabel.setTextColor(0xFF0F172A);
        gearLabel.setTypeface(null, Typeface.BOLD);
        rowGear.addView(gearLabel, new LinearLayout.LayoutParams(0, -2, 1f));

        TextView gearMinus = makeChipBtn("−", 0xFF1E3A8A, v -> {
            testGear = Math.max(1, testGear - 1);
            gearLabel.setText("Vites: D" + testGear);
        });
        gearMinus.setGravity(Gravity.CENTER);
        gearMinus.setTextSize(24);
        rowGear.addView(gearMinus, new LinearLayout.LayoutParams(dp(60), dp(60)));

        TextView gearPlus = makeChipBtn("+", 0xFF065F46, v -> {
            testGear = Math.min(5, testGear + 1);
            gearLabel.setText("Vites: D" + testGear);
        });
        gearPlus.setGravity(Gravity.CENTER);
        gearPlus.setTextSize(24);
        LinearLayout.LayoutParams gpl = new LinearLayout.LayoutParams(dp(60), dp(60));
        gpl.leftMargin = dp(12);
        rowGear.addView(gearPlus, gpl);

        box.addView(rowGear, new LinearLayout.LayoutParams(-1, -2));

        // Headlight toggle
        TextView headlightBtn = makeChipBtn("💡 Far Aç/Kapa", 0xFFB45309, v -> {
            testHeadlight = !testHeadlight;
            if (roadView != null) roadView.setHeadlightGlow(testHeadlight);
            headlightBtn.setBackgroundColor(testHeadlight ? 0xFF166534 : 0xFFB45309);
        });
        headlightBtn.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, dp(60));
        hlp.topMargin = dp(12);
        box.addView(headlightBtn, hlp);

        // Day/Night toggle - MAIN FEATURE REQUESTED
        TextView nightBtn = makeChipBtn("🌙 Gece/Gündüz", 0xFF1E3A8A, v -> {
            isNightMode = !isNightMode;
            if (roadView != null) roadView.setNightMode(isNightMode);
            nightBtn.setBackgroundColor(isNightMode ? 0xFF0F172A : 0xFF1E3A8A);
            nightBtn.setText(isNightMode ? "☀️ Gündüz" : "🌙 Gece");
            dotsBar.setText(isNightMode ? "☀️ Gündüz" : "🌙 Gece/Gündüz");
        });
        nightBtn.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams nbl = new LinearLayout.LayoutParams(-1, dp(60));
        nbl.topMargin = dp(12);
        box.addView(nightBtn, nbl);

        // Weather buttons
        LinearLayout rowW1 = new LinearLayout(this);
        rowW1.setGravity(Gravity.CENTER);
        rowW1.addView(makeChipBtn("❄️ Karlı (-1°)", 0xFF0284C7, v -> applyTestWeather("Karlı", "-1°", RoadMotionView.FX_SNOW, true)), new LinearLayout.LayoutParams(0, dp(68), 1f));
        TextView bRain = makeChipBtn("🌧️ Yağmurlu (2°)", 0xFF1E3A8A, v -> applyTestWeather("Yağmurlu", "2°", RoadMotionView.FX_RAIN, false));
        LinearLayout.LayoutParams brl = new LinearLayout.LayoutParams(0, dp(68), 1f);
        brl.leftMargin = dp(12);
        rowW1.addView(bRain, brl);
        TextView bFog = makeChipBtn("🌫️ Sisli (0°)", 0xFF475569, v -> applyTestWeather("Sisli", "0°", RoadMotionView.FX_FOG, true));
        LinearLayout.LayoutParams bfl = new LinearLayout.LayoutParams(0, dp(68), 1f);
        bfl.leftMargin = dp(12);
        rowW1.addView(bFog, bfl);
        LinearLayout.LayoutParams rw1l = new LinearLayout.LayoutParams(-1, -2);
        rw1l.topMargin = dp(12);
        box.addView(rowW1, rw1l);

        LinearLayout rowW2 = new LinearLayout(this);
        rowW2.setGravity(Gravity.CENTER);
        rowW2.addView(makeChipBtn("⛅ Parçalı (6°)", 0xFF334155, v -> applyTestWeather("Parçalı Bulutlu", "6°", RoadMotionView.FX_NONE, false)), new LinearLayout.LayoutParams(0, dp(68), 1f));
        TextView bSun = makeChipBtn("☀️ Açık (12°)", 0xFFB45309, v -> applyTestWeather("Açık", "12°", RoadMotionView.FX_NONE, false));
        LinearLayout.LayoutParams bsl = new LinearLayout.LayoutParams(0, dp(68), 1f);
        bsl.leftMargin = dp(12);
        rowW2.addView(bSun, bsl);
        TextView bExit = makeChipBtn("⏹ Testten Çık", 0xFF065F46, v -> {
            exitTestModeCompletely();
        });
        LinearLayout.LayoutParams bel = new LinearLayout.LayoutParams(0, dp(68), 1f);
        bel.leftMargin = dp(12);
        rowW2.addView(bExit, bel);
        LinearLayout.LayoutParams rw2l = new LinearLayout.LayoutParams(-1, -2);
        rw2l.topMargin = dp(12);
        box.addView(rowW2, rw2l);

        TextView bClose = makeChipBtn("✕ Kapat", 0xFF991B1B, v -> {
            // Just close the dialog-like behavior
        });
        LinearLayout.LayoutParams bcl = new LinearLayout.LayoutParams(-1, dp(60));
        bcl.topMargin = dp(18);
        box.addView(bClose, bcl);

        scroller.addView(box);
        testBox.addView(scroller, new FrameLayout.LayoutParams(-1, -1));
    }

    private void applyTestWeather(String desc, String temp, int fx, boolean icy) {
        currentWeatherDesc = desc;
        currentTemp = temp;
        if (roadView != null) {
            roadView.setWeatherMode(fx);
            roadView.setFrostyRoad(icy);
        }
    }

    private TextView makeChipBtn(String text, int color, View.OnClickListener listener) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(0xFFFFFFFF);
        tv.setTextSize(14);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setMinHeight(dp(56));
        tv.setPadding(dp(14), dp(10), dp(14), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(16));
        tv.setBackground(bg);
        tv.setOnClickListener(listener);
        press(tv);
        return tv;
    }

    private void press(View v) {
        v.setOnTouchListener((view, event) -> {
            if (event.getAction() == MotionEvent.ACTION_DOWN) view.setAlpha(0.7f);
            else if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) view.setAlpha(1f);
            return false;
        });
    }

    private void toggleNightMode() {
        isNightMode = !isNightMode;
        if (roadView != null) roadView.setNightMode(isNightMode);
        // Also update map theme if needed
        Toast.makeText(this, isNightMode ? "Gece modu" : "Gündüz modu", Toast.LENGTH_SHORT).show();
    }

    private void updateStreetName(Location loc) {
        // Simplified - would use reverse geocoding in real app
        streetBar.setText(String.format(Locale.getDefault(), "%.6f, %.6f", loc.getLatitude(), loc.getLongitude()));
    }

    private void updateNavigation(Location loc) {
        // Navigation logic would go here
    }

    private void immersive() {
        View decor = getWindow().getDecorView();
        decor.setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            | View.SYSTEM_UI_FLAG_FULLSCREEN
            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        );
    }

    private int dp(int val) {
        return (int) (val * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (weatherHandler != null && weatherRunnable != null) weatherHandler.removeCallbacks(weatherRunnable);
        if (navHandler != null && navRunnable != null) navHandler.removeCallbacks(navRunnable);
        if (locationManager != null && locationListener != null) locationManager.removeUpdates(locationListener);
        if (tts != null) { tts.shutdown(); }
    }

    // =========================================================================
    // AreaFrame - for area search
    // =========================================================================
    class AreaFrame extends View {
        private final Paint bgPaint = new Paint();
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint btnPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Rect searchRect = new Rect();
        private final Rect btnRect = new Rect();

        public AreaFrame(Context context) {
            super(context);
            textPaint.setColor(0xFF0F172A);
            textPaint.setTextSize(dp(18));
            textPaint.setTypeface(Typeface.DEFAULT_BOLD);
            btnPaint.setColor(0xFF111827);
            btnPaint.setTextSize(dp(16));
            btnPaint.setTypeface(Typeface.DEFAULT_BOLD);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            bgPaint.setColor(0xFFFFFFFF);
            canvas.drawRect(0, 0, w, h, bgPaint);

            // Draw search box
            float left = dp(14), top = dp(20), right = w - dp(14), bottom = top + dp(52);
            searchRect.set((int)left, (int)top, (int)right, (int)bottom);
            bgPaint.setColor(0xF7FFFFFF);
            canvas.drawRoundRect(new RectF(searchRect), dp(16), dp(16), bgPaint);

            // Draw search button
            float btnLeft = right - dp(120), btnTop = top;
            btnRect.set((int)btnLeft, (int)btnTop, (int)right, (int)bottom);
            canvas.drawRoundRect(new RectF(btnRect), dp(16), dp(16), btnPaint);
            canvas.drawText("ARA", btnLeft + dp(30), bottom - dp(14), btnPaint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (event.getAction() == MotionEvent.ACTION_UP) {
                if (searchRect.contains((int)event.getX(), (int)event.getY())) {
                    areaSearch.requestFocus();
                    android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                    imm.showSoftInput(areaSearch, 0);
                } else if (btnRect.contains((int)event.getX(), (int)event.getY())) {
                    searchArea();
                }
            }
            return true;
        }
    }

    private void searchArea() {
        String query = areaSearch.getText().toString().trim();
        if (TextUtils.isEmpty(query)) return;
        new Thread(() -> {
            try {
                String urlStr = NOMINATIM_BASE + "/search?q=" + URLEncoder.encode(query, "UTF-8") + "&format=json&limit=1";
                URL url = new URL(urlStr);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestProperty("User-Agent", "KeshCar/1.0");
                conn.setConnectTimeout(5000);
                BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                reader.close();
                JSONArray arr = new JSONArray(sb.toString());
                if (arr.length() > 0) {
                    JSONObject obj = arr.getJSONObject(0);
                    double lat = obj.getDouble("lat");
                    double lon = obj.getDouble("lon");
                    runOnUiThread(() -> {
                        targetLat = lat;
                        targetLon = lon;
                        if (mapView != null) {
                            mapView.getController().animateTo(new org.osmdroid.util.GeoPoint(lat, lon), 14.0, () -> {});
                        }
                        areaNameTv.setText(obj.optString("display_name", query));
                        exitAreaMode();
                    });
                }
            } catch (Exception e) {
                e.printStackTrace();
                runOnUiThread(() -> Toast.makeText(this, "Bulunamadı", Toast.LENGTH_SHORT).show());
            }
        }).start();
    }

    private void exitAreaMode() {
        areaBox.setVisibility(View.GONE);
        mapBox.setVisibility(View.VISIBLE);
        immersive();
    }

    // =========================================================================
    // 3. YOL ÇİZİMİ (RoadMotionView) - Gece/Gündüz Destekli + Ev Işıkları Yansıması
    // =========================================================================
    class RoadMotionView extends View {
        static final int FX_NONE = 0;
        static final int FX_RAIN = 1;
        static final int FX_SNOW = 2;
        static final int FX_FOG = 3;

        private final Paint skyPaint = new Paint();
        private final Paint grassPaint = new Paint();
        private final Paint roadPaint = new Paint();
        private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fogPaint = new Paint();
        private final Paint cityPaint = new Paint();
        private final Paint windowPaint = new Paint();
        private final Paint reflectPaint = new Paint();
        private final Paint headlightPaint = new Paint();
        private final Random random = new Random(108L);
        private final Path road = new Path();
        private final Path reflectPath = new Path();

        private float speedMps = 0f;
        private int weatherMode = FX_NONE;
        private boolean headlightGlow = false;
        private boolean frostyRoad = false;
        private boolean nightMode = false;
        private long animTime = 0;

        // Road dimensions (calculated in onDraw, stored for reflection method)
        private float roadTopW = 0;
        private float roadBottomW = 0;
        private float horizonY = 0;
        private float centerX = 0;
        private float roadTopY = 0;
        private float roadBottomY = 0;

        // House data for night reflections
        private static class House {
            float x, y, w, h;
            int windowCount;
            boolean[] litWindows;
            float[] windowX, windowY;
        }
        private House[] houses = new House[12];
        private boolean housesInitialized = false;

        public RoadMotionView(Context context) {
            super(context);
            setLayerType(LAYER_TYPE_HARDWARE, null);
            linePaint.setStyle(Paint.Style.FILL_AND_STROKE);
            windowPaint.setColor(0xFFFFD700);
            reflectPaint.setColor(0xFFFFD700);
            reflectPaint.setAlpha(0);
            headlightPaint.setColor(0xFFFFFFF0);
            headlightPaint.setStyle(Paint.Style.FILL);
            initHouses();
        }

        private void initHouses() {
            // Houses will be initialized in onDraw with actual dimensions
            housesInitialized = false;
        }

        void setSpeedMps(float mps) {
            speedMps = Math.max(0f, Math.min(61.1f, mps));
            invalidate();
        }

        void setHeadlightGlow(boolean active) {
            if (headlightGlow != active) {
                headlightGlow = active;
                invalidate();
            }
        }

        void setFrostyRoad(boolean icy) {
            if (frostyRoad != icy) {
                frostyRoad = icy;
                invalidate();
            }
        }

        void setWeatherMode(int mode) {
            weatherMode = mode;
            invalidate();
        }

        void setNightMode(boolean night) {
            if (nightMode != night) {
                nightMode = night;
                invalidate();
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth();
            float h = getHeight();
            horizonY = h * 0.38f; // Slightly lower horizon for better road view
            centerX = w / 2f;
            roadTopY = horizonY;
            roadBottomY = h;

            // Store road dimensions for reflection calculations
            roadTopW = w * 0.08f;
            roadBottomW = w * 0.35f;

            // Initialize houses on first draw
            if (!housesInitialized) {
                random.setSeed(108L);
                for (int i = 0; i < houses.length; i++) {
                    House house = new House();
                    house.w = w * 0.06f + random.nextInt((int)(w * 0.04f));
                    house.h = h * 0.12f + random.nextInt((int)(h * 0.08f));
                    // Left side houses
                    if (i < 6) {
                        house.x = centerX - w * 0.42f - random.nextInt((int)(w * 0.15f)) - (i * w * 0.07f);
                    } else {
                        // Right side houses
                        house.x = centerX + w * 0.38f + random.nextInt((int)(w * 0.15f)) + ((i-6) * w * 0.07f);
                    }
                    house.y = horizonY - house.h;
                    house.windowCount = 4 + random.nextInt(4);
                    house.litWindows = new boolean[house.windowCount];
                    house.windowX = new float[house.windowCount];
                    house.windowY = new float[house.windowCount];
                    for (int j = 0; j < house.windowCount; j++) {
                        house.litWindows[j] = random.nextBoolean();
                        house.windowX[j] = house.x + house.w * 0.15f + random.nextInt((int)Math.max(1, house.w * 0.7f));
                        house.windowY[j] = house.y + house.h * 0.15f + random.nextInt((int)Math.max(1, house.h * 0.7f));
                    }
                    houses[i] = house;
                }
                housesInitialized = true;
            }

            // Update animation time
            animTime += 16; // ~60fps

            // Colors based on day/night
            int skyTopColor, skyBottomColor, grassColor, roadColor, cityColor, fogColor, lineColor;
            if (nightMode) {
                skyTopColor = 0xFF050814;
                skyBottomColor = 0xFF0D1326;
                grassColor = 0xFF08100A;
                roadColor = 0xFF0A0A0A;
                cityColor = 0xFF0E1420;
                fogColor = 0xAA030610;
                lineColor = 0xFF3A3A4A;
            } else {
                skyTopColor = 0xFF5A7BA8;
                skyBottomColor = 0xFFA8C0E0;
                grassColor = 0xFF2D5A3D;
                roadColor = 0xFF2C343C;
                cityColor = 0xFF6B8CAE;
                fogColor = 0xAAC8D8E8;
                lineColor = 0xFFFFFFFF;
            }

            // Sky gradient
            skyPaint.setShader(new LinearGradient(0, 0, 0, horizonY,
                skyTopColor, skyBottomColor, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, horizonY, skyPaint);

            // Stars at night
            if (nightMode) {
                random.setSeed(42L);
                Paint starPaint = new Paint();
                starPaint.setColor(0xFFFFFFFF);
                for (int i = 0; i < 80; i++) {
                    float sx = random.nextFloat() * w;
                    float sy = random.nextFloat() * horizonY * 0.85f;
                    float size = 0.5f + random.nextFloat() * 1.5f;
                    starPaint.setAlpha((int)(128 + random.nextFloat() * 127));
                    canvas.drawCircle(sx, sy, size, starPaint);
                }
            }

            // Distant city/houses silhouette
            cityPaint.setColor(cityColor);
            for (House house : houses) {
                canvas.drawRect(house.x, house.y, house.x + house.w, house.y + house.h, cityPaint);
                
                // Roof
                Path roof = new Path();
                roof.moveTo(house.x - house.w * 0.05f, house.y);
                roof.lineTo(house.x + house.w / 2f, house.y - house.h * 0.15f);
                roof.lineTo(house.x + house.w + house.w * 0.05f, house.y);
                roof.close();
                canvas.drawPath(roof, cityPaint);

                // Windows at night
                if (nightMode) {
                    for (int j = 0; j < house.windowCount; j++) {
                        if (house.litWindows[j]) {
                            canvas.drawRect(
                                house.windowX[j], house.windowY[j],
                                house.windowX[j] + dp(3), house.windowY[j] + dp(5),
                                windowPaint
                            );
                        }
                    }
                }
            }

            // Grass/ground
            grassPaint.setColor(grassColor);
            canvas.drawRect(0, horizonY, w, h, grassPaint);

            // Road path - SINGLE LANE road (narrower)
            road.reset();
            float roadTopW = w * 0.08f;  // Narrow at horizon (single lane perspective)
            float roadBottomW = w * 0.35f; // Wider at bottom but still single lane feel
            float roadLeftTop = centerX - roadTopW / 2f;
            float roadRightTop = centerX + roadTopW / 2f;
            float roadLeftBottom = centerX - roadBottomW / 2f;
            float roadRightBottom = centerX + roadBottomW / 2f;

            road.moveTo(roadLeftTop, horizonY);
            road.lineTo(roadLeftBottom, h);
            road.lineTo(roadRightBottom, h);
            road.lineTo(roadRightTop, horizonY);
            road.close();

            // Road surface
            roadPaint.setColor(roadColor);
            canvas.drawPath(road, roadPaint);

            // Frosty road overlay
            if (frostyRoad) {
                roadPaint.setColor(nightMode ? 0x30FFFFFF : 0x30CCCCCC);
                canvas.drawPath(road, roadPaint);
            }

            // Road markings - SINGLE dashed center line for single lane
            linePaint.setColor(lineColor);
            linePaint.setStrokeWidth(dp(3));
            linePaint.setStyle(Paint.Style.STROKE);
            linePaint.setPathEffect(new DashPathEffect(new float[]{20f, 30f}, 0));

            Path centerLine = new Path();
            centerLine.moveTo(centerX, horizonY);
            centerLine.lineTo(centerX, h);
            canvas.drawPath(centerLine, linePaint);

            // Road edges
            linePaint.setPathEffect(null);
            linePaint.setStrokeWidth(dp(2));
            Path leftEdge = new Path();
            leftEdge.moveTo(roadLeftTop, horizonY);
            leftEdge.lineTo(roadLeftBottom, h);
            Path rightEdge = new Path();
            rightEdge.moveTo(roadRightTop, horizonY);
            rightEdge.lineTo(roadRightBottom, h);
            canvas.drawPath(leftEdge, linePaint);
            canvas.drawPath(rightEdge, linePaint);

            // HOUSE LIGHT REFLECTIONS ON ROAD AT NIGHT
            if (nightMode) {
                drawHouseLightReflections(canvas, w, h);
            }

            // HEADLIGHT GLOW ON ROAD
            if (headlightGlow) {
                drawHeadlightGlow(canvas, w, h, roadLeftBottom, roadRightBottom);
            }

            // Weather effects
            drawWeatherEffects(canvas, w, h, horizonY, centerX, roadLeftTop, roadRightTop, roadLeftBottom, roadRightBottom);
        }

        private void drawHouseLightReflections(Canvas canvas, float w, float h) {
            float roadHeight = roadBottomY - roadTopY;

            reflectPaint.setStyle(Paint.Style.FILL);
            reflectPaint.setAntiAlias(true);

            for (House house : houses) {
                // Only reflect lights from houses that are somewhat aligned with the road
                float houseCenterX = house.x + house.w / 2f;
                float distFromCenter = Math.abs(houseCenterX - centerX);
                
                // Only reflect if house is within road's horizontal span at bottom (with some margin)
                if (distFromCenter < roadBottomW * 0.6f) {
                    for (int j = 0; j < house.windowCount; j++) {
                        if (house.litWindows[j]) {
                            // Calculate reflection position on road using perspective
                            float windowX = house.windowX[j];
                            float windowY = house.windowY[j];
                            
                            // Perspective projection: window position -> road reflection position
                            // The reflection appears on the road below the horizon
                            float t = (windowY - roadTopY) / (house.y - roadTopY); // 0 at horizon, 1 at house base
                            t = Math.max(0, Math.min(1, t));
                            
                            // Road width at this depth
                            float roadLeftAtT = centerX - (roadTopW/2f + (roadBottomW/2f - roadTopW/2f) * t);
                            float roadRightAtT = centerX + (roadTopW/2f + (roadBottomW/2f - roadTopW/2f) * t);
                            float roadWidthAtT = roadRightAtT - roadLeftAtT;
                            
                            // Map window X to road X
                            float houseLeft = house.x;
                            float houseRight = house.x + house.w;
                            float windowRelX = (windowX - houseLeft) / (houseRight - houseLeft); // 0 to 1
                            float reflectX = roadLeftAtT + roadWidthAtT * windowRelX;
                            float reflectY = roadTopY + roadHeight * t;
                            
                            // Only draw if on road surface
                            if (reflectX > roadLeftAtT && reflectX < roadRightAtT && reflectY > roadTopY && reflectY < roadBottomY) {
                                // Reflection intensity based on distance (closer = brighter)
                                float distFactor = 1f - t * 0.7f; // Brighter near bottom
                                int alpha = (int)(60 * distFactor);
                                reflectPaint.setAlpha(alpha);
                                
                                // Draw reflection as vertical streak (wet road effect)
                                float streakHeight = dp(8) + dp(12) * (1f - t);
                                float streakWidth = dp(2);
                                
                                // Add subtle animation shimmer
                                float shimmer = (float)Math.sin((animTime + reflectX * 10) * 0.005f) * 0.3f + 0.7f;
                                reflectPaint.setAlpha((int)(alpha * shimmer));
                                
                                canvas.drawRect(
                                    reflectX - streakWidth/2, reflectY,
                                    reflectX + streakWidth/2, reflectY + streakHeight,
                                    reflectPaint
                                );
                                
                                // Secondary glow
                                reflectPaint.setAlpha((int)(alpha * 0.3f * shimmer));
                                canvas.drawRect(
                                    reflectX - streakWidth, reflectY,
                                    reflectX + streakWidth, reflectY + streakHeight * 1.5f,
                                    reflectPaint
                                );
                            }
                        }
                    }
                }
            }
        }

        private void drawHeadlightGlow(Canvas canvas, float w, float h, float roadLeftBottom, float roadRightBottom) {
            // Headlight beams on road
            float beamBottomW = w * 0.25f;
            float beamLeft = centerX - beamBottomW / 2f;
            float beamRight = centerX + beamBottomW / 2f;
            float beamTopW = w * 0.02f;
            float beamLeftTop = centerX - beamTopW / 2f;
            float beamRightTop = centerX + beamTopW / 2f;

            // Radial gradient for headlight glow
            RadialGradient gradient = new RadialGradient(
                centerX, h - dp(100), dp(150),
                new int[]{0x80FFFFFF, 0x40FFFFE0, 0x10FFFFE0, 0x00FFFFE0},
                new float[]{0f, 0.3f, 0.7f, 1f},
                Shader.TileMode.CLAMP
            );
            headlightPaint.setShader(gradient);
            
            Path beam = new Path();
            beam.moveTo(beamLeftTop, horizonY);
            beam.lineTo(beamLeft, h);
            beam.lineTo(beamRight, h);
            beam.lineTo(beamRightTop, horizonY);
            beam.close();
            canvas.drawPath(beam, headlightPaint);
            headlightPaint.setShader(null);
        }

        private void drawWeatherEffects(Canvas canvas, float w, float h, float horizonY, float centerX, 
                float roadLeftTop, float roadRightTop, float roadLeftBottom, float roadRightBottom) {
            switch (weatherMode) {
                case FX_RAIN:
                    drawRain(canvas, w, h, horizonY);
                    break;
                case FX_SNOW:
                    drawSnow(canvas, w, h, horizonY);
                    break;
                case FX_FOG:
                    drawFog(canvas, w, h, horizonY, centerX, roadLeftBottom, roadRightBottom);
                    break;
            }
        }

        private void drawRain(Canvas canvas, float w, float h, float horizonY) {
            random.setSeed(animTime / 50);
            Paint rainPaint = new Paint();
            rainPaint.setColor(nightMode ? 0x60A0D0FF : 0x8088AACC);
            rainPaint.setStrokeWidth(dp(1));
            rainPaint.setStrokeCap(Paint.Cap.ROUND);
            
            for (int i = 0; i < 120; i++) {
                float x = random.nextFloat() * w;
                float y = horizonY + random.nextFloat() * (h - horizonY);
                float len = dp(12) + random.nextInt(dp(8));
                float angle = 0.15f;
                canvas.drawLine(x, y, x - len * angle, y + len, rainPaint);
            }
        }

        private void drawSnow(Canvas canvas, float w, float h, float horizonY) {
            random.setSeed(animTime / 100);
            Paint snowPaint = new Paint();
            snowPaint.setColor(0xFFFFFFFF);
            
            for (int i = 0; i < 80; i++) {
                float x = (random.nextFloat() * w + animTime * 0.02f) % w;
                float y = (horizonY + (random.nextFloat() * (h - horizonY) + animTime * 0.05f) % (h - horizonY));
                float size = dp(1) + random.nextFloat() * dp(2);
                snowPaint.setAlpha((int)(128 + random.nextFloat() * 127));
                canvas.drawCircle(x, y, size, snowPaint);
            }
        }

        private void drawFog(Canvas canvas, float w, float h, float horizonY, float centerX, 
                float roadLeftBottom, float roadRightBottom) {
            // Fog layers
            for (int layer = 0; layer < 3; layer++) {
                float fogY = horizonY + (h - horizonY) * (0.2f + layer * 0.25f);
                float fogAlpha = 0.15f - layer * 0.04f;
                
                RadialGradient fogGradient = new RadialGradient(
                    centerX, fogY, w * 0.6f,
                    new int[]{
                        (int)(fogAlpha * 255) << 24 | 0xFFFFFF,
                        (int)(fogAlpha * 0.3f * 255) << 24 | 0xFFFFFF,
                        0x00FFFFFF
                    },
                    new float[]{0f, 0.6f, 1f},
                    Shader.TileMode.CLAMP
                );
                fogPaint.setShader(fogGradient);
                canvas.drawRect(0, fogY - dp(40), w, h, fogPaint);
            }
            fogPaint.setShader(null);
        }

        private int dp(int val) {
            return (int) (val * getResources().getDisplayMetrics().density);
        }
    }
}
