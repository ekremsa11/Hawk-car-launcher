package io.github.kesh2k.keshcar;

import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.overlay.Marker;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;

public class MapController {
  private final Home home;
  private final Handler ui = new Handler(Looper.getMainLooper());
  private Runnable pendingSearch;

  static class Suggestion {
    final String title;
    final String subtitle;
    final double lat;
    final double lon;

    Suggestion(String title, String subtitle, double lat, double lon) {
      this.title = title;
      this.subtitle = subtitle;
      this.lat = lat;
      this.lon = lon;
    }
  }

  public MapController(Home home) {
    this.home = home;
  }

  public View buildMapView() {
    View v = home.buildMap();
    refreshHomeMarkerOnMap();
    return v;
  }

  public void closeAreaPicker() {
    home.closeAreaPicker();
  }

  public Home.ServerDef findRouteServerById(String id) {
    return home.findRouteServerById(id);
  }

  public List<Home.ServerDef> allVisibleRouteServers() {
    return home.allVisibleRouteServers();
  }

  public void refreshHomeMarkerOnMap() {
    if (home.map == null) return;
    GeoPoint hp = home.getSavedHomePoint();
    if (hp == null) {
      if (home.homeMapMarker != null) {
        home.map.getOverlays().remove(home.homeMapMarker);
        home.homeMapMarker = null;
        home.map.invalidate();
      }
      return;
    }

    if (home.homeMapMarker == null) {
      home.homeMapMarker = new Marker(home.map);
      home.homeMapMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER);
      int sz = home.dp(42);
      Bitmap bmp = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888);
      Canvas cv = new Canvas(bmp);
      Home.HomeHouse badge = new Home.HomeHouse(true);
      badge.setBounds(0, 0, sz, sz);
      badge.draw(cv);
      home.homeMapMarker.setIcon(new BitmapDrawable(home.getResources(), bmp));
    }

    home.map.getOverlays().remove(home.homeMapMarker);
    home.homeMapMarker.setPosition(hp);
    home.homeMapMarker.setTitle(home.getSavedHomeLabel());
    home.map.getOverlays().add(home.homeMapMarker);
    home.map.invalidate();
  }

  public void attachSuggestions(final EditText input,
                                final TextView hintTv,
                                final LinearLayout listBox,
                                final AlertDialog[] dlgRef) {
    if (input == null || listBox == null) return;

    final List<Suggestion> defaults = new ArrayList<>();
    defaults.add(new Suggestion("Eskişehir Anadolu Hastanesi", "Akarbaşı, Odunpazarı, Eskişehir", 39.7672086, 30.5138683));
    defaults.add(new Suggestion("Eskişehir", "Eskişehir Merkez", 39.7767, 30.5206));
    defaults.add(new Suggestion("Eskişehir Otogar", "Otogar, Eskişehir", 39.7915, 30.4895));
    defaults.add(new Suggestion("Eskişehir Osmangazi Üniversitesi", "Meşelik, Eskişehir", 39.7524, 30.4856));
    defaults.add(new Suggestion("Bozüyük Merkez", "Bozüyük, Bilecik", 39.9086, 30.0089));

    renderSuggestions(listBox, defaults, dlgRef);

    input.addTextChangedListener(new TextWatcher() {
      @Override
      public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

      @Override
      public void onTextChanged(CharSequence s, int start, int before, int count) {}

      @Override
      public void afterTextChanged(Editable s) {
        final String q = s.toString().trim();
        if (pendingSearch != null) ui.removeCallbacks(pendingSearch);

        if (q.isEmpty()) {
          if (hintTv != null) hintTv.setText("Öneriler (dokunarak rota başlat):");
          renderSuggestions(listBox, defaults, dlgRef);
          return;
        }

        Locale tr = new Locale("tr", "TR");
        String lower = q.toLowerCase(tr);
        List<Suggestion> localMatches = new ArrayList<>();
        for (Suggestion item : defaults) {
          if (item.title.toLowerCase(tr).contains(lower)
              || item.subtitle.toLowerCase(tr).contains(lower)) {
            localMatches.add(item);
          }
        }
        if (!localMatches.isEmpty()) {
          if (hintTv != null) hintTv.setText("Hızlı öneriler (dokunarak seç):");
          renderSuggestions(listBox, localMatches, dlgRef);
        }

        if (q.length() >= 2) {
          if (localMatches.isEmpty() && hintTv != null) {
            hintTv.setText("\"" + q + "\" için öneriler aranıyor...");
          }
          pendingSearch = () -> fetchRemoteSuggestions(q, hintTv, listBox, dlgRef, localMatches);
          ui.postDelayed(pendingSearch, 300L);
        }
      }
    });
  }

  private void renderSuggestions(LinearLayout box,
                                   List<Suggestion> items,
                                   final AlertDialog[] dlgRef) {
    box.removeAllViews();
    for (final Suggestion item : items) {
      LinearLayout row = new LinearLayout(home);
      row.setOrientation(LinearLayout.VERTICAL);
      row.setPadding(home.dp(14), home.dp(10), home.dp(14), home.dp(10));

      GradientDrawable bg = new GradientDrawable();
      bg.setColor(0xCC1E293B);
      bg.setStroke(1, 0x4438BDF8);
      bg.setCornerRadius(home.dp(12));
      row.setBackground(bg);
      home.press(row);

      TextView t1 = home.text(16, Home.TXT, "sans-serif-medium");
      t1.setText("📍 " + item.title);
      row.addView(t1);

      if (item.subtitle != null && !item.subtitle.isEmpty()) {
        TextView t2 = home.text(12, Home.MUTED, "sans-serif");
        t2.setText(item.subtitle);
        t2.setSingleLine(true);
        row.addView(t2);
      }

      row.setOnClickListener(v -> {
        if (dlgRef != null && dlgRef[0] != null) dlgRef[0].dismiss();
        home.startNavigationToPoint(new GeoPoint(item.lat, item.lon), item.title);
      });

      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
      lp.bottomMargin = home.dp(6);
      box.addView(row, lp);
    }
  }

  private void fetchRemoteSuggestions(final String q,
                                      final TextView hintTv,
                                      final LinearLayout box,
                                      final AlertDialog[] dlgRef,
                                      final List<Suggestion> fallbackList) {
    new Thread(() -> {
      final List<Suggestion> out = new ArrayList<>();
      HttpURLConnection c = null;
      try {
        double lat = home.lastLoc != null ? home.lastLoc.getLatitude() : 39.9086;
        double lon = home.lastLoc != null ? home.lastLoc.getLongitude() : 30.0089;
        String u = "https://nominatim.openstreetmap.org/search?format=jsonv2&limit=6&accept-language=tr&lat="
            + lat + "&lon=" + lon + "&q=" + URLEncoder.encode(q, "UTF-8");
        c = (HttpURLConnection) new URL(u).openConnection();
        c.setRequestProperty("User-Agent", Home.USER_AGENT);
        c.setConnectTimeout(6000);
        c.setReadTimeout(6000);
        if (c.getResponseCode() == 200) {
          String body;
          try (InputStream in = c.getInputStream();
               Scanner sc = new Scanner(in, "UTF-8").useDelimiter("\\A")) {
            body = sc.hasNext() ? sc.next() : "[]";
          }
          JSONArray arr = new JSONArray(body);
          for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            String dn = o.optString("display_name", q);
            String[] parts = dn.split(",");
            String title = parts[0].trim();
            String sub = dn.length() > title.length() + 1
                ? dn.substring(title.length() + 1).trim()
                : "";
            out.add(new Suggestion(title, sub, o.getDouble("lat"), o.getDouble("lon")));
          }
        }
      } catch (Exception ignored) {
      } finally {
        if (c != null) c.disconnect();
      }

      ui.post(() -> {
        if (!out.isEmpty()) {
          if (hintTv != null) hintTv.setText("Bir öneri seçin:");
          renderSuggestions(box, out, dlgRef);
        } else if (!fallbackList.isEmpty()) {
          if (hintTv != null) hintTv.setText("Eşleşen öneriler:");
          renderSuggestions(box, fallbackList, dlgRef);
        } else {
          if (hintTv != null) hintTv.setText("Öneri bulunamadı; 'Ara' ile deneyin.");
          box.removeAllViews();
        }
      });
    }).start();
  }
}
