package io.github.kesh2k.keshcar;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MapController {
  private final Home home;

  FrameLayout mapBox;
  FrameLayout areaBox;
  AreaFrame areaFrame;

  private LinearLayout streetBar;
  private LinearLayout speedBox;
  private ImageView recenterBtn;
  private ImageView gearBtn;
  private TextView dlProgress;

  private boolean offlineAreaMode = false;
  private double selNorth = 40.2, selSouth = 39.7, selEast = 30.3, selWest = 29.7;

  public MapController(Home home) {
    this.home = home;
  }

  public View buildMapView() {
    FrameLayout box = new FrameLayout(home);
    mapBox = box;

    MapView mv = new MapView(home);
    mv.setMultiTouchControls(true);
    mv.setBuiltInZoomControls(false);
    mv.getController().setZoom(16.0);
    GeoPoint startPt = home.lastLoc != null
        ? new GeoPoint(home.lastLoc.getLatitude(), home.lastLoc.getLongitude())
        : new GeoPoint(39.9089, 30.0067);
    mv.getController().setCenter(startPt);
    mv.setTileSource(home.tiles());
    home.map = mv;
    home.applyNight();

    Home.Me meOverlay = home.new Me();
    if (home.lastLoc != null) {
      meOverlay.setPos(new GeoPoint(home.lastLoc.getLatitude(), home.lastLoc.getLongitude()),
          home.heading, home.headingOk, Math.max(0f, home.lastMps));
    }
    mv.getOverlays().add(meOverlay);
    home.me = meOverlay;

    mv.setOnTouchListener((v, e) -> {
      if (areaBox != null) return false;
      if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
        home.following = false;
      }
      return false;
    });

    box.addView(mv, new FrameLayout.LayoutParams(-1, -1));

    buildTopControls(box);
    buildBottomStreetBar(box);
    home.refreshHomeMarkerOnMap();

    return box;
  }

  private void buildTopControls(FrameLayout box) {
    LinearLayout spBox = home.glassBg(home.dp(18));
    spBox.setOrientation(LinearLayout.VERTICAL);
    spBox.setGravity(Gravity.CENTER);
    spBox.setPadding(home.dp(16), home.dp(8), home.dp(16), home.dp(8));
    speedBox = spBox;

    TextView spNum = home.text(32, Home.TXT, "sans-serif-medium");
    spNum.setGravity(Gravity.CENTER);
    spNum.setText("0");
    home.speedNum = spNum;
    spBox.addView(spNum);

    TextView spUnit = home.text(11, Home.MUTED, "sans-serif-medium");
    spUnit.setGravity(Gravity.CENTER);
    spUnit.setText(home.speedUnitLabel());
    home.speedUnit = spUnit;
    spBox.addView(spUnit);

    FrameLayout.LayoutParams spLp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
    spLp.setMargins(home.dp(14), home.dp(14), 0, 0);
    box.addView(spBox, spLp);

    LinearLayout rightBtns = new LinearLayout(home);
    rightBtns.setOrientation(LinearLayout.HORIZONTAL);
    rightBtns.setGravity(Gravity.CENTER_VERTICAL);

    ImageView recenter = new ImageView(home);
    recenter.setImageDrawable(home.new Target());
    recenter.setPadding(home.dp(10), home.dp(10), home.dp(10), home.dp(10));
    GradientDrawable rBg = new GradientDrawable();
    rBg.setColor(0xE6E2E8F0);
    rBg.setCornerRadius(home.dp(14));
    recenter.setBackground(rBg);
    home.press(recenter);
    recenter.setOnClickListener(v -> {
      home.following = true;
      if (home.lastLoc != null && home.map != null) {
        home.map.getController().setZoom(16.5);
        home.map.getController().animateTo(new GeoPoint(home.lastLoc.getLatitude(), home.lastLoc.getLongitude()));
      }
      Toast.makeText(home, "Konum takibi aktif", Toast.LENGTH_SHORT).show();
    });
    recenterBtn = recenter;
    rightBtns.addView(recenter, new LinearLayout.LayoutParams(home.dp(44), home.dp(44)));

    ImageView gear = new ImageView(home);
    gear.setImageDrawable(home.new Gear());
    gear.setPadding(home.dp(10), home.dp(10), home.dp(10), home.dp(10));
    GradientDrawable gBg = new GradientDrawable();
    gBg.setColor(0xE6E2E8F0);
    gBg.setCornerRadius(home.dp(14));
    gear.setBackground(gBg);
    home.press(gear);
    gear.setOnClickListener(v -> home.openSettings());
    gearBtn = gear;
    LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams(home.dp(44), home.dp(44));
    glp.leftMargin = home.dp(8);
    rightBtns.addView(gear, glp);

    FrameLayout.LayoutParams rLp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
    rLp.setMargins(0, home.dp(14), home.dp(14), 0);
    box.addView(rightBtns, rLp);
  }

  private void buildBottomStreetBar(FrameLayout box) {
    LinearLayout bar = home.glassBg(home.dp(18));
    bar.setOrientation(LinearLayout.HORIZONTAL);
    bar.setGravity(Gravity.CENTER_VERTICAL);
    bar.setPadding(home.dp(16), home.dp(10), home.dp(12), home.dp(10));
    streetBar = bar;

    LinearLayout infoCol = new LinearLayout(home);
    infoCol.setOrientation(LinearLayout.VERTICAL);

    TextView lbl = home.text(11, Home.MUTED, "sans-serif-medium");
    lbl.setLetterSpacing(0.08f);
    lbl.setText(home.gpsLabel());
    home.streetLabel = lbl;
    infoCol.addView(lbl);

    TextView st = home.text(16, Home.TXT, "sans-serif-medium");
    st.setSingleLine(true);
    st.setEllipsize(TextUtils.TruncateAt.END);
    st.setText("GPS aranıyor...");
    home.street = st;
    infoCol.addView(st);

    bar.addView(infoCol, new LinearLayout.LayoutParams(0, -2, 1f));

    TextView navBtn = home.chip("🧭 Rota");
    navBtn.setOnClickListener(v -> openDestinationDialog());
    LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-2, -2);
    nlp.leftMargin = home.dp(8);
    bar.addView(navBtn, nlp);

    FrameLayout.LayoutParams bLp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
    bLp.setMargins(home.dp(14), 0, home.dp(14), home.dp(14));
    box.addView(bar, bLp);
  }

  public void openDestinationDialog() {
    LinearLayout col = new LinearLayout(home);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(home.dp(22), home.dp(12), home.dp(22), home.dp(10));

    final EditText input = new EditText(home);
    input.setHint("Nereye gitmek istiyorsun?");
    input.setHintTextColor(0x88CBD5E1);
    input.setTextColor(Color.WHITE);
    input.setSingleLine(true);
    home.activeWhereToInput = input;
    col.addView(input, new LinearLayout.LayoutParams(-1, -2));

    LinearLayout quickRow = new LinearLayout(home);
    quickRow.setOrientation(LinearLayout.HORIZONTAL);
    quickRow.setPadding(0, home.dp(12), 0, 0);

    TextView voiceBtn = home.chip("🎤 Sesli");
    voiceBtn.setOnClickListener(v -> {
      home.activeWhereToInput = input;
      home.startVoiceSearchIntoInput();
    });
    quickRow.addView(voiceBtn);

    GeoPoint savedHome = home.getSavedHomePoint();
    TextView homeGoBtn = home.chip(savedHome != null ? ("🏠 " + home.getSavedHomeLabel()) : "🏠 Ev");
    homeGoBtn.setOnClickListener(v -> {
      GeoPoint hp = home.getSavedHomePoint();
      if (hp != null) {
        home.startNavigationToPoint(hp, home.getSavedHomeLabel());
      } else {
        home.saveCurrentLocationAsHome();
      }
    });
    LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-2, -2);
    hlp.leftMargin = home.dp(8);
    quickRow.addView(homeGoBtn, hlp);

    TextView setHomeBtn = home.chip("📍 Evi Kaydet");
    setHomeBtn.setOnClickListener(v -> home.saveCurrentLocationAsHome());
    LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-2, -2);
    slp.leftMargin = home.dp(8);
    quickRow.addView(setHomeBtn, slp);

    col.addView(quickRow);

    new AlertDialog.Builder(home, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle("Hedef Seç / Ara")
        .setView(col)
        .setPositiveButton("Rota Oluştur", (d, w) -> {
          String q = input.getText().toString().trim();
          if (!q.isEmpty()) home.searchAndNavigateQuery(q);
        })
        .setNeutralButton("Rotayı Temizle", (d, w) -> home.clearNavRoute())
        .setNegativeButton("İptal", null)
        .setOnDismissListener(x -> home.immersive())
        .show();
  }

  private void addSectionTitle(LinearLayout col, String titleText) {
    TextView h = home.text(12, Home.MUTED, "sans-serif-medium");
    h.setLetterSpacing(0.12f);
    h.setText(titleText);
    h.setPadding(0, home.dp(col.getChildCount() == 0 ? 8 : 22), 0, home.dp(8));
    col.addView(h);
  }

  public void fillMapSettings(LinearLayout col) {
    addSectionTitle(col, "HARİTA SUNUCUSU");
    SharedPreferences sp = home.getSharedPreferences("home", Context.MODE_PRIVATE);
    String curTileId = sp.getString("tile_server", "osm");

    HorizontalScrollView tileScroll = new HorizontalScrollView(home);
    tileScroll.setHorizontalScrollBarEnabled(false);
    LinearLayout tileRow = new LinearLayout(home);
    tileRow.setOrientation(LinearLayout.HORIZONTAL);
    for (int i = 0; i < Home.BUILTIN_MAP_SERVERS.size(); i++) {
      final Home.ServerDef s = Home.BUILTIN_MAP_SERVERS.get(i);
      TextView ch = home.choice(s.name, s.id.equals(curTileId));
      ch.setOnClickListener(v -> {
        sp.edit().putString("tile_server", s.id).apply();
        home.reloadTiles();
        home.fillSettings();
      });
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
      if (i > 0) lp.leftMargin = home.dp(8);
      tileRow.addView(ch, lp);
    }
    tileScroll.addView(tileRow);
    col.addView(tileScroll);

    addSectionTitle(col, "ROTA SUNUCUSU");
    String curRouteId = sp.getString("route_provider", "auto");
    HorizontalScrollView routeScroll = new HorizontalScrollView(home);
    routeScroll.setHorizontalScrollBarEnabled(false);
    LinearLayout routeRow = new LinearLayout(home);
    routeRow.setOrientation(LinearLayout.HORIZONTAL);
    for (int i = 0; i < Home.BUILTIN_ROUTE_SERVERS.size(); i++) {
      final Home.ServerDef s = Home.BUILTIN_ROUTE_SERVERS.get(i);
      TextView ch = home.choice(s.name, s.id.equals(curRouteId));
      ch.setOnClickListener(v -> {
        sp.edit().putString("route_provider", s.id).apply();
        Toast.makeText(home, "Rota sunucusu: " + s.name, Toast.LENGTH_SHORT).show();
        home.fillSettings();
      });
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
      if (i > 0) lp.leftMargin = home.dp(8);
      routeRow.addView(ch, lp);
    }
    routeScroll.addView(routeRow);
    col.addView(routeScroll);

    addSectionTitle(col, "ÇEVRİMDIŞI HARİTA");
    LinearLayout offRow = new LinearLayout(home);
    offRow.setOrientation(LinearLayout.HORIZONTAL);

    TextView areaPick = home.chip("Alan Seç ve İndir");
    areaPick.setOnClickListener(v -> {
      if (home.settingsDlg != null) home.settingsDlg.dismiss();
      openAreaPicker();
    });
    offRow.addView(areaPick);

    TextView streetsImp = home.chip("Sokak Dosyası");
    streetsImp.setOnClickListener(v -> {
      if (home.settingsDlg != null) home.settingsDlg.dismiss();
      home.pickStreets();
    });
    LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-2, -2);
    slp.leftMargin = home.dp(8);
    offRow.addView(streetsImp, slp);

    TextView testBtn = home.chip("Sunucu Test");
    testBtn.setOnClickListener(v -> testActiveRouteServer());
    LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-2, -2);
    tlp.leftMargin = home.dp(8);
    offRow.addView(testBtn, tlp);

    col.addView(offRow);

    dlProgress = home.text(12, Home.MUTED, "sans-serif");
    dlProgress.setPadding(0, home.dp(8), 0, 0);
    dlProgress.setText("Çevrimdışı klasör: " + OfflineMaps.dir(home).getAbsolutePath());
    col.addView(dlProgress);
  }

  Home.ServerDef findRouteServerById(String id) {
    for (Home.ServerDef s : Home.BUILTIN_ROUTE_SERVERS) {
      if (s.id.equals(id)) return s;
    }
    return Home.BUILTIN_ROUTE_SERVERS.get(0);
  }

  List<Home.ServerDef> allVisibleRouteServers() {
    return new ArrayList<>(Home.BUILTIN_ROUTE_SERVERS);
  }

  private void testActiveRouteServer() {
    String id = home.getSharedPreferences("home", Context.MODE_PRIVATE).getString("route_provider", "auto");
    final Home.ServerDef s = findRouteServerById(id);
    Toast.makeText(home, "Test ediliyor: " + s.name, Toast.LENGTH_SHORT).show();
    new Thread(() -> {
      boolean ok = false;
      GeoPoint a = new GeoPoint(39.9089, 30.0067);
      GeoPoint b = new GeoPoint(39.9250, 30.0350);
      List<GeoPoint> tmpPoly = new ArrayList<>();
      List<Home.NavStep> tmpSteps = new ArrayList<>();
      if ("osrm".equals(s.type)) ok = home.tryOsrmRoute(s.url, a, b, tmpPoly, tmpSteps);
      else if ("valhalla".equals(s.type)) ok = home.tryValhallaUrl(s.url, a, b, tmpPoly, tmpSteps);
      else if ("brouter".equals(s.type)) ok = home.tryBrouterUrl(s.url, a, b, tmpPoly, tmpSteps);
      else ok = home.tryOsrmRoute("https://router.project-osrm.org/route/v1/driving/", a, b, tmpPoly, tmpSteps);
      final boolean reachable = ok;
      home.ui.post(() -> Toast.makeText(home,
          reachable ? ("Bağlantı başarılı: " + s.name) : ("Yanıt alınamadı: " + s.name),
          Toast.LENGTH_LONG).show());
    }).start();
  }

  void openAreaPicker() {
    if (mapBox == null || areaBox != null) return;
    offlineAreaMode = true;
    setMapChromeVisible(false);

    if (home.map != null && home.map.getBoundingBox() != null) {
      org.osmdroid.util.BoundingBox bb = home.map.getBoundingBox();
      selNorth = Math.min(85.0, bb.getLatNorth() - 0.03);
      selSouth = Math.max(-85.0, bb.getLatSouth() + 0.03);
      selEast = Math.min(180.0, bb.getLonEast() - 0.04);
      selWest = Math.max(-180.0, bb.getLonWest() + 0.04);
    }

    FrameLayout overlay = new FrameLayout(home);
    areaFrame = new AreaFrame(home);
    overlay.addView(areaFrame, new FrameLayout.LayoutParams(-1, -1));

    LinearLayout bar = home.glassBg(home.dp(16));
    bar.setOrientation(LinearLayout.HORIZONTAL);
    bar.setGravity(Gravity.CENTER_VERTICAL);
    bar.setPadding(home.dp(12), home.dp(8), home.dp(12), home.dp(8));

    TextView info = home.text(12, Home.TXT, "sans-serif-medium");
    info.setText("İndirme alanı seç");
    bar.addView(info, new LinearLayout.LayoutParams(0, -2, 1f));

    TextView dlBtn = home.chip("İndir");
    dlBtn.setOnClickListener(v -> downloadSelectedArea());
    bar.addView(dlBtn);

    TextView cancelBtn = home.chip("Kapat");
    cancelBtn.setOnClickListener(v -> closeAreaPicker());
    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, -2);
    clp.leftMargin = home.dp(8);
    bar.addView(cancelBtn, clp);

    FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
    blp.setMargins(home.dp(14), 0, home.dp(14), home.dp(14));
    overlay.addView(bar, blp);

    mapBox.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
    areaBox = overlay;
  }

  void closeAreaPicker() {
    offlineAreaMode = false;
    if (areaBox != null && mapBox != null) {
      mapBox.removeView(areaBox);
      areaBox = null;
      areaFrame = null;
    }
    setMapChromeVisible(true);
    home.immersive();
  }

  private void setMapChromeVisible(boolean vis) {
    int v = vis ? View.VISIBLE : View.GONE;
    View[] mapControls = new View[]{speedBox, recenterBtn, gearBtn, streetBar};
    for (View item : mapControls) {
      if (item != null) item.setVisibility(v);
    }
    if (home.dotsBar != null) {
      home.dotsBar.setVisibility(v);
    }
  }

  private void downloadSelectedArea() {
    final double n = selNorth, s = selSouth, e = selEast, w = selWest;
    Toast.makeText(home, "Çevrimdışı döşemeler indiriliyor...", Toast.LENGTH_SHORT).show();
    new Thread(() -> {
      int saved = 0;
      int zoom = 14;
      int xMin = lonToTileX(w, zoom);
      int xMax = lonToTileX(e, zoom);
      int yMin = latToTileY(n, zoom);
      int yMax = latToTileY(s, zoom);
      int total = Math.max(1, (Math.abs(xMax - xMin) + 1) * (Math.abs(yMax - yMin) + 1));
      int count = 0;
      File outDir = new File(OfflineMaps.dir(home), "tiles/osm/" + zoom);
      outDir.mkdirs();
      for (int x = Math.min(xMin, xMax); x <= Math.max(xMin, xMax) && count < 80; x++) {
        File xDir = new File(outDir, String.valueOf(x));
        xDir.mkdirs();
        for (int y = Math.min(yMin, yMax); y <= Math.max(yMin, yMax) && count < 80; y++) {
          count++;
          try {
            String u = "https://tile.openstreetmap.org/" + zoom + "/" + x + "/" + y + ".png";
            HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
            c.setConnectTimeout(5000);
            c.setReadTimeout(5000);
            c.setRequestProperty("User-Agent", Home.USER_AGENT);
            if (c.getResponseCode() == 200) {
              byte[] bytes;
              try (InputStream in = c.getInputStream(); java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream()) {
                byte[] buf = new byte[4096];
                int r;
                while ((r = in.read(buf)) != -1) bos.write(buf, 0, r);
                bytes = bos.toByteArray();
              }
              if (bytes.length > 0) {
                File tileFile = new File(xDir, y + ".png");
                try (FileOutputStream fos = new FileOutputStream(tileFile)) {
                  fos.write(bytes);
                }
                saved++;
              }
            }
            c.disconnect();
          } catch (Exception ignored) {}
        }
      }
      final int done = saved;
      home.ui.post(() -> {
        Toast.makeText(home, done + " / " + total + " harita karesi kaydedildi", Toast.LENGTH_LONG).show();
        closeAreaPicker();
      });
    }).start();
  }

  private static int lonToTileX(double lon, int z) {
    return (int) Math.floor((lon + 180.0) / 360.0 * (1 << z));
  }

  private static int latToTileY(double lat, int z) {
    double latRad = Math.toRadians(lat);
    return (int) Math.floor((1.0 - Math.log(Math.tan(latRad) + 1.0 / Math.cos(latRad)) / Math.PI) / 2.0 * (1 << z));
  }

  class AreaFrame extends View {
    final Paint dimPaint = new Paint();
    final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint handlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    AreaFrame(Context c) {
      super(c);
      dimPaint.setColor(0x66000000);
      borderPaint.setColor(Home.ACCENT);
      borderPaint.setStyle(Paint.Style.STROKE);
      borderPaint.setStrokeWidth(home.dp(2.5f));
      handlePaint.setColor(Home.ACCENT);
    }

    @Override
    protected void onDraw(Canvas c) {
      int w = getWidth(), h = getHeight();
      int padX = Math.round(w * 0.14f);
      int padY = Math.round(h * 0.18f);
      int left = padX, top = padY, right = w - padX, bottom = h - padY;

      c.drawRect(0, 0, w, top, dimPaint);
      c.drawRect(0, bottom, w, h, dimPaint);
      c.drawRect(0, top, left, bottom, dimPaint);
      c.drawRect(right, top, w, bottom, dimPaint);
      c.drawRect(left, top, right, bottom, borderPaint);

      int hr = home.dp(8);
      c.drawCircle(left, top, hr, handlePaint);
      c.drawCircle(right, top, hr, handlePaint);
      c.drawCircle(left, bottom, hr, handlePaint);
      c.drawCircle(right, bottom, hr, handlePaint);

      if (home.map != null && home.map.getProjection() != null) {
        GeoPoint nw = (GeoPoint) home.map.getProjection().fromPixels(left, top);
        GeoPoint se = (GeoPoint) home.map.getProjection().fromPixels(right, bottom);
        if (nw != null && se != null) {
          selNorth = nw.getLatitude();
          selWest = nw.getLongitude();
          selSouth = se.getLatitude();
          selEast = se.getLongitude();
        }
      }
    }
  }
}
