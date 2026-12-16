package io.github.kesh2k.keshcar;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Point;
import android.graphics.Rect;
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
import android.os.Build;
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
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.config.Configuration;
import org.osmdroid.events.MapListener;
import org.osmdroid.events.ScrollEvent;
import org.osmdroid.events.ZoomEvent;
import org.osmdroid.tileprovider.MapTileProviderBasic;
import org.osmdroid.tileprovider.cachemanager.CacheManager;
import org.osmdroid.tileprovider.modules.SqliteArchiveTileWriter;
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase;
import org.osmdroid.tileprovider.tilesource.XYTileSource;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.util.MapTileIndex;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Overlay;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;
import java.util.Set;

public class Home extends Activity {
  static final int TXT = 0xFFF8FAFC, MUTED = 0xB8CBD5E1, ACCENT = 0xFF38BDF8, GLASS = 0xD90B1120, LINE = 0x3394A3B8;
  static final String USER_AGENT = "KeshCar/1.0 (+https://github.com/Kesh-2k/kesh-car-launcher)";

  static final String[][][] DEFAULTS = {
      {{"com.waze", null}},
      {{"com.google.android.apps.maps", null}},
      {{"com.google.android.youtube", null}, {"com.google.android.apps.youtube.music", null}},
      {{"com.spotify.music", null}},
      {{"com.jancar.radio", null}, {"com.syu.radio", null}, {"com.microntek.radio", null}, {"com.android.fmradio", null}},
      {{"com.jancar.bluetooth", "com.jancar.bluetooth.activity.MainActivity"}, {"com.syu.bt", null}, {"com.microntek.bluetooth", null},
          {"com.google.android.dialer", null}, {"com.android.dialer", null}},
      {},
      {},
  };
  static final int SLOTS = 8;

  static final int PICK_CAR_ON = 43;
  static final int PICK_CAR_OFF = 44;
  static final int REQ_VOICE_SEARCH = 45;
  static final String CAR_ON_PHOTO = "car_on_photo";
  static final String CAR_OFF_PHOTO = "car_off_photo";

  final Handler ui = new Handler(Looper.getMainLooper());
  FrameLayout root, drawer;
  TextView streetLabel, clock, dockTemp, speedNum, street, mTitle, mArtist, mApp;
  ImageView mArt, mBg;
  Btn bPrev, bPlay, bNext;
  View mBar;
  TextView mPos, mDur;
  FrameLayout mBarBox;
  LinearLayout dockApps, quick;
  MapView map;
  Me me;
  RoadMotionView roadView;
  boolean dark, following = true;
  int driveNightTestOverride = -1;

  EditText activeWhereToInput;

  LocationManager lm;
  Location lastLoc, geoLoc;
  long lastWeatherAt, lastGeoAt;
  MediaSessionManager msm;
  MediaController ctl;
  ComponentName listener;
  Bitmap lastArt;

  org.osmdroid.views.overlay.Marker homeMapMarker;
  org.osmdroid.views.overlay.Polyline navRouteLine;
  LinearLayout navBannerBox;
  TextView navBannerTv, navVoiceToggleTv, navCancelTv, winterIconView, weatherAlertView;
  android.speech.tts.TextToSpeech navTts;
  boolean navTtsReady = false;
  String lastNavSpoken = "", lastSpokenNavQuery = "", navTargetLabel = "";
  long lastNavVoiceMs = 0L;
  GeoPoint navTargetPt;
  int navStepIdx = 0;
  final List<NavStep> navSteps = new ArrayList<>();

  static class ServerDef {
    final String id, name, desc, url, type;
    final boolean builtin;
    ServerDef(String id, String name, String desc, String url, String type, boolean builtin) {
      this.id = id;
      this.name = name;
      this.desc = desc;
      this.url = url;
      this.type = type;
      this.builtin = builtin;
    }
  }

  static final List<ServerDef> BUILTIN_MAP_SERVERS = Arrays.asList(
      new ServerDef("osm", "OpenStreetMap Standart", "Standart dünya yol haritası", "https://tile.openstreetmap.org/3/4/3.png", "osm", true),
      new ServerDef("esri", "Esri World Street Map", "Alternatif yol haritası · hızlı CDN", "https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/3/4/3", "esri", true),
      new ServerDef("esri_sat", "Esri World Imagery (Uydu)", "Uydu görüntüsü katmanı", "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/3/4/3", "esri_sat", true),
      new ServerDef("esri_topo", "Esri World Topo Map", "Topoğrafik ve arazi haritası", "https://server.arcgisonline.com/ArcGIS/rest/services/World_Topo_Map/MapServer/tile/3/4/3", "esri_topo", true),
      new ServerDef("carto_voyager", "CartoDB Voyager", "Net şehir ve yol haritası · CDN", "https://a.basemaps.cartocdn.com/rastertiles/voyager/3/4/2.png", "carto_voyager", true),
      new ServerDef("carto_light", "CartoDB Positron (Açık)", "Sade açık tema yol haritası", "https://a.basemaps.cartocdn.com/light_all/3/4/2.png", "carto_light", true),
      new ServerDef("carto_dark", "CartoDB Dark Matter (Gece)", "Karanlık sürüş haritası", "https://a.basemaps.cartocdn.com/dark_all/3/4/2.png", "carto_dark", true),
      new ServerDef("topo", "OpenTopoMap", "Yükselti ve arazi eğrileri", "https://a.tile.opentopomap.org/3/4/3.png", "topo", true),
      new ServerDef("hot", "OpenStreetMap HOT", "Ayrıntılı sokak ve bina görünümü", "https://a.tile.openstreetmap.fr/hot/3/4/3.png", "hot", true),
      new ServerDef("cyclosm", "CyclOSM", "Yüksek kontrast yol ve kavşak stili", "https://a.tile-cyclosm.openstreetmap.fr/cyclosm/3/4/3.png", "cyclosm", true),
      new ServerDef("wikimedia", "Wikimedia Maps", "Temiz etiketli uluslararası harita", "https://maps.wikimedia.org/osm-intl/3/4/3.png", "wikimedia", true),
      new ServerDef("memomaps", "ÖPNVKarte (Ulaşım)", "Ana arter ve toplu taşıma odaklı", "https://tileserver.memomaps.de/tilegen/3/4/3.png", "memomaps", true)
  );

  static final List<ServerDef> BUILTIN_ROUTE_SERVERS = Arrays.asList(
      new ServerDef("auto", "Otomatik (Tüm Sunucuları Dener)", "Çalışan ilk rota motoruna otomatik bağlanır", "", "auto", true),
      new ServerDef("osrm_main", "OSRM Ana Sunucu", "router.project-osrm.org · Hızlı otomobil rotası", "https://router.project-osrm.org/route/v1/driving/", "osrm", true),
      new ServerDef("fossgis_car", "FOSSGIS / OSM Almanya (Car)", "routing.openstreetmap.de/routed-car", "https://routing.openstreetmap.de/routed-car/route/v1/driving/", "osrm", true),
      new ServerDef("valhalla_osm", "Valhalla OSM (Türkçe Tarif)", "valhalla1.openstreetmap.de/route", "https://valhalla1.openstreetmap.de/route", "valhalla", true),
      new ServerDef("brouter_fast", "BRouter Car Fast", "brouter.de · Hızlı araç profili", "https://brouter.de/brouter?profile=car-fast", "brouter", true),
      new ServerDef("brouter_eco", "BRouter Car Eco", "brouter.de · Ekonomik araç profili", "https://brouter.de/brouter?profile=car-eco", "brouter", true),
      new ServerDef("brouter_short", "BRouter Shortest", "brouter.de · En kısa mesafe profili", "https://brouter.de/brouter?profile=shortest", "brouter", true),
      new ServerDef("brouter_m11n", "BRouter Yedek Ayna (m11n)", "brouter.m11n.de · Alternatif sunucu", "https://brouter.m11n.de/brouter?profile=car-fast", "brouter", true),
      new ServerDef("fossgis_bike", "FOSSGIS Alternatif Hat", "routing.openstreetmap.de/routed-bike (yedek test)", "https://routing.openstreetmap.de/routed-bike/route/v1/driving/", "osrm", true),
      new ServerDef("osrm_http", "OSRM HTTP Fallback (Sertifikasız)", "http://router.project-osrm.org · Eski Android saat/SSL sorunu için", "http://router.project-osrm.org/route/v1/driving/", "osrm", true),
      new ServerDef("brouter_http", "BRouter HTTP Fallback", "http://brouter.de · SSL hatası veren teypler için", "http://brouter.de/brouter?profile=car-fast", "brouter", true)
  );

  void registerReceiverCompat(BroadcastReceiver receiver, IntentFilter filter, boolean exported) {
    if (receiver == null || filter == null) return;
    try {
      if (Build.VERSION.SDK_INT >= 33) {
        registerReceiver(receiver, filter, exported ? Context.RECEIVER_EXPORTED : Context.RECEIVER_NOT_EXPORTED);
      } else {
        registerReceiver(receiver, filter);
      }
    } catch (Exception ignored) {}
  }

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    try {
      org.osmdroid.config.IConfigurationProvider c = Configuration.getInstance();
      c.setUserAgentValue(USER_AGENT);
      File osm = OfflineMaps.dir(this);
      osm.mkdirs();
      c.setOsmdroidBasePath(osm);
      c.setOsmdroidTileCache(new File(getCacheDir(), "osm/tiles"));
      c.setTileFileSystemCacheMaxBytes(300L * 1024 * 1024);
      c.setTileFileSystemCacheTrimBytes(250L * 1024 * 1024);
    } catch (Exception ignored) {}
    lm = (LocationManager) getSystemService(LOCATION_SERVICE);
    msm = (MediaSessionManager) getSystemService(MEDIA_SESSION_SERVICE);
    listener = new ComponentName(this, MediaListener.class);
    mph = getSharedPreferences("home", MODE_PRIVATE).getBoolean("mph", false);
    loadTrip();
    page = 0;
    setContentView(build());
    fillApps();
    new Thread(() -> {
      try {
        streets.load(this);
        ui.post(this::maybeStreet);
      } catch (Exception ignored) {}
    }).start();
  }

  @Override protected void onStart() {
    super.onStart();
    IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
    f.addAction(Intent.ACTION_TIME_CHANGED);
    f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
    registerReceiverCompat(tick, f, true);

    IntentFilter p = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
    p.addAction(Intent.ACTION_PACKAGE_REMOVED);
    p.addAction(Intent.ACTION_PACKAGE_CHANGED);
    p.addDataScheme("package");
    registerReceiverCompat(pkgs, p, true);

    updateClock();
    askLocation();
    startGps();
    startMedia();
    startStatus();
    maybeWeather();
    attachRoadAndWeatherToCurrentPage();
  }

  @Override protected void onResume() {
    super.onResume();
    immersive();
    if (map != null) {
      try { map.onResume(); } catch (Exception ignored) {}
    }
    updateClock();
    attachRoadAndWeatherToCurrentPage();
    enlargeWifiBluetoothIcons(findViewById(android.R.id.content));
    refreshMediaSessionIfNeeded();
  }

  @Override protected void onPause() {
    super.onPause();
    if (map != null) {
      try { map.onPause(); } catch (Exception ignored) {}
    }
    if (tripLoaded) saveTrip();
  }

  @Override protected void onStop() {
    super.onStop();
    try { unregisterReceiver(tick); } catch (Exception ignored) {}
    try { unregisterReceiver(pkgs); } catch (Exception ignored) {}
    try { unregisterReceiver(netBt); } catch (Exception ignored) {}
    if (lm != null) {
      try { lm.removeUpdates(gps); } catch (Exception ignored) {}
      try { lm.unregisterGnssStatusCallback(gnss); } catch (Exception ignored) {}
    }
    stopMedia();
    getSharedPreferences("home", MODE_PRIVATE).edit().putLong("stopped_at", System.currentTimeMillis()).apply();
    if (tripLoaded) saveTrip();
    if (browser != null) { try { browser.disconnect(); } catch (Exception ignored) {} browser = null; }
  }

  @Override protected void onDestroy() {
    super.onDestroy();
    if (navTts != null) {
      try { navTts.stop(); navTts.shutdown(); } catch (Exception ignored) {}
      navTts = null;
    }
  }

  boolean askedLocation;

  void askLocation() {
    if (askedLocation || checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) return;
    askedLocation = true;
    requestPermissions(new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
  }

  @Override public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
    super.onRequestPermissionsResult(req, perms, res);
    if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) {
      street.setText(R.string.searching_gps);
      streetLabel.setText(gpsLabel());
      startGps();
    }
  }

  @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (f) immersive(); }

  @Override public void onBackPressed() { if (drawer != null) closeDrawer(); else if (areaBox != null) closeAreaPicker(); else showPage(0); }

  @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); if (drawer != null) closeDrawer(); }

  void immersive() {
    getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
        | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
  }

  final BroadcastReceiver tick = new BroadcastReceiver() {
    @Override public void onReceive(Context c, Intent i) { updateClock(); maybeWeather(); }
  };
  final BroadcastReceiver pkgs = new BroadcastReceiver() {
    @Override public void onReceive(Context c, Intent i) { favsCache = null; fillApps(); updateCanChip(); }
  };

  View build() {
    root = new FrameLayout(this);
    root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFF060913, 0xFF0F172A, 0xFF18122B, 0xFF090D16}));
    root.addView(glow(0x3338BDF8, 620), glowLp(620, Gravity.TOP | Gravity.END, 220, -260));
    root.addView(glow(0x286366F1, 560), glowLp(560, Gravity.BOTTOM | Gravity.START, -220, 220));

    LinearLayout main = new LinearLayout(this);
    main.setPadding(dp(14), dp(14), dp(14), dp(14));
    root.addView(main, new FrameLayout.LayoutParams(-1, -1));

    main.addView(buildDock(), new LinearLayout.LayoutParams(dp(106), -1));
    LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0, -1, 1);
    mp.leftMargin = dp(14);
    main.addView(buildPager(), mp);

    LinearLayout right = new LinearLayout(this);
    right.setOrientation(LinearLayout.VERTICAL);
    LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(dp(470), -1);
    rp.leftMargin = dp(14);
    main.addView(right, rp);
    rightPanel = right;
    quick = glassBg(dp(26));
    quick.setOrientation(LinearLayout.HORIZONTAL);
    quick.setGravity(Gravity.CENTER);
    right.addView(quick, new LinearLayout.LayoutParams(-1, dp(170)));
    buildStatus();
    enlargeWifiBluetoothIcons(quick);
    LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-1, 0, 1);
    mlp.topMargin = dp(14);
    right.addView(buildMedia(), mlp);
    panelSize = getSharedPreferences("home", MODE_PRIVATE).getInt("panel_size", PANEL_AUTO);
    root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
      if (r - l != or - ol || b - t != ob - ot) ui.post(this::fitPanel);
    });
    return root;
  }

  static final int PANEL_AUTO = -1, PANEL_HIDDEN = 0;
  static final int[] PANEL_CHOICES = {PANEL_AUTO, 32, 20, PANEL_HIDDEN};
  int panelSize = PANEL_AUTO;
  LinearLayout rightPanel, mCol;
  View mTimes;

  void setPanelSize(int v) {
    panelSize = v;
    getSharedPreferences("home", MODE_PRIVATE).edit().putInt("panel_size", v).apply();
    fitPanel();
  }

  void fitPanel() {
    if (root == null || rightPanel == null) return;
    int w = root.getWidth(), h = root.getHeight();
    if (w == 0 || h == 0) return;
    LinearLayout.LayoutParams rp = (LinearLayout.LayoutParams) rightPanel.getLayoutParams();
    if (panelSize == PANEL_HIDDEN) {
      rightPanel.setVisibility(View.GONE);
      return;
    }
    rightPanel.setVisibility(View.VISIBLE);
    int pw = panelSize == PANEL_AUTO ? Math.min(dp(470), Math.round(w * 0.25f)) : Math.round(w * panelSize / 100f);
    pw = Math.max(pw, dp(220));
    int innerH = h - dp(28);
    boolean shortScreen = innerH < dp(560);
    int quickH = shortScreen ? dp(124) : dp(170);
    int mediaH = innerH - quickH - dp(14);
    boolean compact = mediaH < dp(330);
    mApp.setVisibility(compact ? View.GONE : View.VISIBLE);
    mTimes.setVisibility(compact ? View.GONE : View.VISIBLE);
    mCol.setPadding(dp(compact ? 16 : 26), dp(compact ? 12 : 22), dp(compact ? 16 : 26), dp(compact ? 10 : 18));
    int fixed = dp(compact ? 34 + 22 + 19 + 70 + 22 + 12 : 30 + 34 + 22 + 19 + 26 + 70 + 40 + 12);
    int art = Math.min(dp(196), Math.min(pw - dp(compact ? 32 : 52), mediaH - fixed));
    boolean narrow = pw - dp(compact ? 32 : 52) < dp(240);
    sizeBtn(bPrev, narrow ? 46 : 58, 0);
    sizeBtn(bPlay, narrow ? 58 : 70, narrow ? 10 : 22);
    sizeBtn(bNext, narrow ? 46 : 58, 0);
    LinearLayout.LayoutParams al = (LinearLayout.LayoutParams) mArt.getLayoutParams();
    mArt.setVisibility(art < dp(56) ? View.GONE : View.VISIBLE);
    boolean changed = rp.width != pw || quick.getLayoutParams().height != quickH || (art >= dp(56) && al.width != art);
    if (!changed) return;
    rp.width = pw;
    rightPanel.setLayoutParams(rp);
    quick.getLayoutParams().height = quickH;
    quick.requestLayout();
    if (art >= dp(56)) { al.width = al.height = art; mArt.setLayoutParams(al); }
  }

  void sizeBtn(View v, int size, int margin) {
    LinearLayout.LayoutParams l = (LinearLayout.LayoutParams) v.getLayoutParams();
    if (l.width == dp(size) && l.leftMargin == dp(margin)) return;
    l.width = l.height = dp(size);
    l.leftMargin = l.rightMargin = dp(margin);
    v.setLayoutParams(l);
  }

  View buildDock() {
    LinearLayout d = glassBg(dp(26));
    d.setGravity(Gravity.CENTER_HORIZONTAL);
    d.setPadding(0, dp(16), 0, dp(12));
    clock = text(26, TXT, "sans-serif-medium");
    clock.setGravity(Gravity.CENTER);
    clock.setOnLongClickListener(v -> { if (!open("com.jancar.settings", null)) start(new Intent(android.provider.Settings.ACTION_SETTINGS)); return true; });
    d.addView(clock);
    dockTemp = text(12, MUTED, "sans-serif-medium");
    dockTemp.setGravity(Gravity.CENTER);
    dockTemp.setLetterSpacing(0.06f);
    dockTemp.setPadding(0, 0, 0, dp(6));
    d.addView(dockTemp);

    ScrollView dockScroll = new ScrollView(this);
    dockScroll.setVerticalScrollBarEnabled(false);
    dockScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
    dockScroll.setFillViewport(true);

    dockApps = new LinearLayout(this);
    dockApps.setOrientation(LinearLayout.VERTICAL);
    dockApps.setGravity(Gravity.CENTER_HORIZONTAL);
    dockApps.setPadding(0, dp(4), 0, dp(4));
    dockScroll.addView(dockApps, new FrameLayout.LayoutParams(-1, -2));

    d.addView(dockScroll, new LinearLayout.LayoutParams(-1, 0, 1));

    LinearLayout bottomBtns = new LinearLayout(this);
    bottomBtns.setOrientation(LinearLayout.HORIZONTAL);
    bottomBtns.setGravity(Gravity.CENTER);

    ImageView homeBtn = new ImageView(this);
    homeBtn.setImageDrawable(new HomeHouse(true));
    homeBtn.setPadding(dp(8), dp(8), dp(8), dp(8));
    homeBtn.setOnClickListener(v -> {
      if (drawer != null) closeDrawer();
      else if (areaBox != null) closeAreaPicker();
      else showPage(0);
    });
    homeBtn.setOnLongClickListener(v -> {
      GeoPoint hp = getSavedHomePoint();
      if (hp != null) startNavigationToPoint(hp, getSavedHomeLabel());
      else Toast.makeText(this, "Ev konumu kayıtlı değil ('Nereye?' -> Evim Burasını İşaretle)", Toast.LENGTH_SHORT).show();
      return true;
    });
    press(homeBtn);
    bottomBtns.addView(homeBtn, new LinearLayout.LayoutParams(dp(46), dp(46)));

    ImageView all = new ImageView(this);
    all.setImageDrawable(new Dots());
    all.setPadding(dp(10), dp(10), dp(10), dp(10));
    all.setOnClickListener(v -> openDrawer(-1));
    press(all);
    LinearLayout.LayoutParams allLp = new LinearLayout.LayoutParams(dp(46), dp(46));
    allLp.leftMargin = dp(4);
    bottomBtns.addView(all, allLp);

    d.addView(bottomBtns, new LinearLayout.LayoutParams(-1, dp(54)));
    return d;
  }

  Pager pager;
  View carPage;
  View[] dots;
  int page;
  TextView tripKm, tripTime, tripMax, totalKm, tripSince;

  View buildPager() {
    pager = new Pager(this);
    clip(pager, dp(26));
    pager.addView(buildMap(), new FrameLayout.LayoutParams(-1, -1));
    carPage = buildCar();
    pager.addView(carPage, new FrameLayout.LayoutParams(-1, -1));
    LinearLayout dl = new LinearLayout(this);
    dl.setGravity(Gravity.CENTER);
    dl.setPadding(dp(10), dp(6), dp(10), dp(6));
    GradientDrawable db = new GradientDrawable();
    db.setColor(0x99090D16);
    db.setStroke(1, 0x3394A3B8);
    db.setCornerRadius(dp(12));
    dl.setBackground(db);
    dots = new View[2];
    for (int i = 0; i < 2; i++) {
      final int pg = i;
      View d = new View(this);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(8), dp(8));
      lp.leftMargin = lp.rightMargin = dp(4);
      dl.addView(d, lp);
      d.setOnClickListener(v -> showPage(pg));
      dots[i] = d;
    }
    dl.setOnClickListener(v -> showPage(1 - page));
    FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
    dlp.topMargin = dp(12);
    pager.addView(dl, dlp);
    dotsBar = dl;
    pager.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, orr, ob) -> placePages(false));
    page = 0;
    pager.post(() -> { page = 0; paintDots(); placePages(false); });
    paintDots();
    attachRoadAndWeatherToCurrentPage();
    return pager;
  }

  void paintDots() {
    for (int i = 0; i < dots.length; i++) {
      GradientDrawable g = new GradientDrawable();
      g.setShape(GradientDrawable.OVAL);
      g.setColor(i == page ? 0xFF38BDF8 : 0x66CBD5E1);
      dots[i].setBackground(g);
    }
  }

  void showPage(int p) {
    if (p == page) {
      attachRoadAndWeatherToCurrentPage();
      return;
    }
    page = p;
    paintDots();
    placePages(true);
    attachRoadAndWeatherToCurrentPage();
    if (p == 1) updateTrip();
  }

  void placePages(boolean anim) {
    int w = pager.getWidth();
    if (w == 0) return;
    View mapBoxView = pager.getChildAt(0);
    float mx = page == 0 ? 0 : -w, cx = page == 0 ? w : 0;
    if (anim) {
      mapBoxView.animate().translationX(mx).setDuration(280).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
      carPage.animate().translationX(cx).setDuration(280).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    } else {
      mapBoxView.setTranslationX(mx);
      carPage.setTranslationX(cx);
    }
    attachRoadAndWeatherToCurrentPage();
  }

  void attachRoadAndWeatherToCurrentPage() {
    if (roadView == null || carPage == null) return;
    ViewGroup oldParent = (ViewGroup) roadView.getParent();
    if (oldParent != null && oldParent != carPage) {
      oldParent.removeView(roadView);
    }
    if (carPage instanceof FrameLayout) {
      FrameLayout carFrame = (FrameLayout) carPage;
      if (roadView.getParent() != carFrame) {
        int idx = Math.min(2, carFrame.getChildCount());
        carFrame.addView(roadView, idx, new FrameLayout.LayoutParams(-1, -1));
      }
      roadView.setVisibility(page == 1 ? View.VISIBLE : View.INVISIBLE);
      if (carImg != null) {
        carImg.bringToFront();
        carImg.setAlpha(1f);
        carImg.setElevation(dp(8));
      }
      roadView.invalidate();
    }
  }

  class Pager extends FrameLayout {
    float x0, y0;
    long t0;
    boolean multi, wasFollowing;
    Pager(Context c) { super(c); }
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
      if (areaBox != null) return super.dispatchTouchEvent(e);
      switch (e.getActionMasked()) {
        case MotionEvent.ACTION_DOWN: x0 = e.getX(); y0 = e.getY(); t0 = e.getEventTime(); multi = false; wasFollowing = following; break;
        case MotionEvent.ACTION_POINTER_DOWN: multi = true; break;
        case MotionEvent.ACTION_UP: {
          float dx = e.getX() - x0, dy = e.getY() - y0;
          if (!multi && Math.abs(dx) > dp(110) && Math.abs(dx) > 2 * Math.abs(dy) && e.getEventTime() - t0 < 700) {
            int to = dx < 0 ? Math.min(1, page + 1) : Math.max(0, page - 1);
            if (to != page) {
              MotionEvent cancel = MotionEvent.obtain(e);
              cancel.setAction(MotionEvent.ACTION_CANCEL);
              super.dispatchTouchEvent(cancel);
              cancel.recycle();
              if (wasFollowing) {
                following = true;
                if (lastLoc != null) map.getController().setCenter(new GeoPoint(lastLoc));
              }
              showPage(to);
              return true;
            }
          }
          break;
        }
      }
      return super.dispatchTouchEvent(e);
    }
  }

  TextView carName, carDetails;
  ImageView carImg;
  static final int PICK_PHOTO = 41;
  static final String CAR_PHOTO = "car_photo";

  View buildCar() {
    FrameLayout c = new FrameLayout(this);
    GradientDrawable cockpitBg = new GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        new int[]{0xFF0A0F1C, 0xFF111827, 0xFF070B14});
    cockpitBg.setStroke(dp(1), 0x3394A3B8);
    c.setBackground(cockpitBg);
    c.setClickable(true);
    View spot = glow(0x3838BDF8, 620);
    c.addView(spot, new FrameLayout.LayoutParams(dp(620), dp(620), Gravity.CENTER));
    spot.setTranslationY(-dp(28));

    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(dp(26), dp(42), dp(26), dp(20));
    col.setElevation(dp(12));
    c.addView(col, new FrameLayout.LayoutParams(-1, -1));

    LinearLayout head = new LinearLayout(this);
    head.setGravity(Gravity.TOP);
    LinearLayout names = new LinearLayout(this);
    names.setOrientation(LinearLayout.VERTICAL);
    TextView brand = text(13, MUTED, "sans-serif-medium");
    brand.setLetterSpacing(0.3f);
    brand.setText(R.string.car_label);
    names.addView(brand);
    carName = text(34, TXT, "sans-serif-black");
    carName.setIncludeFontPadding(false);
    carName.setSingleLine(true);
    carName.setEllipsize(TextUtils.TruncateAt.END);
    names.addView(carName);
    carDetails = text(15, MUTED, "sans-serif");
    carDetails.setSingleLine(true);
    carDetails.setEllipsize(TextUtils.TruncateAt.END);
    names.addView(carDetails);
    head.addView(names, new LinearLayout.LayoutParams(0, -2, 1));

    LinearLayout topActions = new LinearLayout(this);
    topActions.setOrientation(LinearLayout.HORIZONTAL);
    topActions.setGravity(Gravity.CENTER_VERTICAL);

    TextView edit = chip(getString(R.string.car_edit));
    edit.setOnClickListener(v -> editCar());
    topActions.addView(edit);

    TextView testBtn = new TextView(this);
    testBtn.setText("🧪 Test Menüsü");
    testBtn.setTextColor(0xFFFFFFFF);
    testBtn.setTextSize(15);
    testBtn.setTypeface(testBtn.getTypeface(), android.graphics.Typeface.BOLD);
    testBtn.setGravity(Gravity.CENTER);
    testBtn.setPadding(dp(16), dp(10), dp(16), dp(10));
    GradientDrawable testBg = new GradientDrawable();
    testBg.setColor(0xCC0369A1);
    testBg.setStroke(1, 0x5538BDF8);
    testBg.setCornerRadius(dp(14));
    testBtn.setBackground(testBg);
    press(testBtn);
    testBtn.setOnClickListener(v -> openSimulationTestMenu());
    LinearLayout.LayoutParams tbl = new LinearLayout.LayoutParams(-2, -2);
    tbl.leftMargin = dp(8);
    topActions.addView(testBtn, tbl);

    TextView resetBtn = new TextView(this);
    resetBtn.setText("Sıfırla");
    resetBtn.setTextColor(0xFFFFFFFF);
    resetBtn.setTextSize(15);
    resetBtn.setTypeface(resetBtn.getTypeface(), android.graphics.Typeface.BOLD);
    resetBtn.setGravity(Gravity.CENTER);
    resetBtn.setPadding(dp(16), dp(10), dp(16), dp(10));
    GradientDrawable resetBg = new GradientDrawable();
    resetBg.setColor(0xCC7F1D1D);
    resetBg.setStroke(1, 0x55FCA5A5);
    resetBg.setCornerRadius(dp(14));
    resetBtn.setBackground(resetBg);
    press(resetBtn);
    resetBtn.setOnClickListener(v -> confirmResetTripData());
    LinearLayout.LayoutParams rbl = new LinearLayout.LayoutParams(-2, -2);
    rbl.leftMargin = dp(8);
    topActions.addView(resetBtn, rbl);

    head.addView(topActions);
    col.addView(head);

    FrameLayout stage = new FrameLayout(this);
    View floor = new View(this) {
      final Paint sh = new Paint(Paint.ANTI_ALIAS_FLAG);
      @Override protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight();
        sh.setShader(new android.graphics.RadialGradient(w / 2, h / 2, w / 2, 0xCC000000, 0x00000000, android.graphics.Shader.TileMode.CLAMP));
        cv.save();
        cv.scale(1f, h / w, w / 2, h / 2);
        cv.drawCircle(w / 2, h / 2, w / 2, sh);
        cv.restore();
      }
    };
    FrameLayout.LayoutParams fl = new FrameLayout.LayoutParams(-1, dp(52), Gravity.BOTTOM);
    fl.leftMargin = fl.rightMargin = dp(18);
    stage.addView(floor, fl);

    carImg = new ImageView(this);
    carImg.setAdjustViewBounds(true);
    carImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
    carImg.setAlpha(1f);
    carImg.setScaleX(1.15f);
    carImg.setScaleY(1.15f);
    carImg.setTranslationY(dp(24f));
    carImg.setElevation(dp(8));
    ColorMatrix crisp = new ColorMatrix(new float[]{
        1.06f, 0f, 0f, 0f, 4f,
        0f, 1.06f, 0f, 0f, 4f,
        0f, 0f, 1.06f, 0f, 4f,
        0f, 0f, 0f, 1f, 0f
    });
    carImg.setColorFilter(new ColorMatrixColorFilter(crisp));
    carImg.setOnLongClickListener(v -> { editCar(); return true; });
    FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
    cl.bottomMargin = dp(16);
    stage.addView(carImg, cl);
    col.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1));
    showCarInfo();
    loadCarImage();

    LinearLayout stats = new LinearLayout(this);
    stats.setPadding(0, dp(6), 0, 0);
    tripKm = stat(stats, getString(R.string.trip));
    tripTime = stat(stats, getString(R.string.driving));
    tripMax = stat(stats, getString(R.string.top_speed));
    totalKm = stat(stats, getString(R.string.total));
    col.addView(stats, new LinearLayout.LayoutParams(-1, dp(92)));

    LinearLayout foot = new LinearLayout(this);
    foot.setGravity(Gravity.CENTER_VERTICAL);
    foot.setPadding(0, dp(12), 0, 0);
    tripSince = text(12, MUTED, "sans-serif");
    foot.addView(tripSince, new LinearLayout.LayoutParams(0, -2, 1));
    canChip = chip(getString(R.string.vehicle_data));
    canChip.setOnClickListener(v -> open("com.can.activity", "com.can.ui.CanActivity"));
    foot.addView(canChip);
    updateCanChip();
    col.addView(foot);

    updateTrip();
    return c;
  }

  TextView canChip;

  void updateCanChip() {
    if (canChip != null) canChip.setVisibility(launchIntent("com.can.activity", "com.can.ui.CanActivity") != null ? View.VISIBLE : View.GONE);
  }

  TextView chip(String label) {
    TextView t = text(15, TXT, "sans-serif-medium");
    t.setText(label);
    t.setPadding(dp(18), dp(10), dp(18), dp(10));
    GradientDrawable cb = new GradientDrawable();
    cb.setColor(0xCC1E293B);
    cb.setStroke(1, 0x3894A3B8);
    cb.setCornerRadius(dp(14));
    t.setBackground(cb);
    press(t);
    return t;
  }

  void showCarInfo() {
    SharedPreferences sp = getSharedPreferences("home", MODE_PRIVATE);
    String n = sp.getString("car_name", ""), d = sp.getString("car_details", "");
    carName.setText(n.isEmpty() ? getString(R.string.car_default_name) : n);
    carDetails.setText(n.isEmpty() && d.isEmpty() ? getString(R.string.car_default_details) : d);
  }

  void loadCarImage() {
    if (carImg == null) return;
    boolean moving = (simMotionActive ? simSpeedMps : Math.max(0f, lastMps)) >= 0.65f;
    File stateFile = new File(getFilesDir(), moving ? CAR_ON_PHOTO : CAR_OFF_PHOTO);
    if (stateFile.isFile()) {
      new Thread(() -> {
        final Bitmap b = BitmapFactory.decodeFile(stateFile.getPath());
        ui.post(() -> {
          if (b != null) carImg.setImageBitmap(b);
          else carImg.setImageResource(moving ? R.drawable.car_on : R.drawable.car_off);
        });
      }).start();
      return;
    }
    final File f = new File(getFilesDir(), CAR_PHOTO);
    if (!f.isFile()) {
      carImg.setImageResource(moving ? R.drawable.car_on : R.drawable.car_off);
      return;
    }
    new Thread(() -> {
      final Bitmap b = BitmapFactory.decodeFile(f.getPath());
      ui.post(() -> {
        if (b != null) carImg.setImageBitmap(b);
        else carImg.setImageResource(moving ? R.drawable.car_on : R.drawable.car_off);
      });
    }).start();
  }

  void editCar() {
    final SharedPreferences sp = getSharedPreferences("home", MODE_PRIVATE);
    LinearLayout form = new LinearLayout(this);
    form.setOrientation(LinearLayout.VERTICAL);
    form.setPadding(dp(24), dp(8), dp(24), 0);
    final EditText name = new EditText(this), details = new EditText(this);
    name.setHint(R.string.car_name_hint);
    name.setText(sp.getString("car_name", ""));
    details.setHint(R.string.car_details_hint);
    details.setText(sp.getString("car_details", ""));
    for (EditText e : new EditText[]{name, details}) {
      e.setSingleLine(true);
      e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
      form.addView(e, new LinearLayout.LayoutParams(-1, -2));
    }

    LinearLayout stateRow = new LinearLayout(this);
    stateRow.setOrientation(LinearLayout.HORIZONTAL);
    LinearLayout.LayoutParams srl = new LinearLayout.LayoutParams(-1, -2);
    srl.topMargin = dp(12);

    TextView pickOnBtn = chip("🟢 car_on Seç");
    pickOnBtn.setOnClickListener(v -> {
      Intent get = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
      try { startActivityForResult(get, PICK_CAR_ON); }
      catch (Exception e) { Toast.makeText(this, R.string.car_no_gallery, Toast.LENGTH_LONG).show(); }
    });
    stateRow.addView(pickOnBtn, new LinearLayout.LayoutParams(0, -2, 1f));

    TextView pickOffBtn = chip("⚪ car_off Seç");
    pickOffBtn.setOnClickListener(v -> {
      Intent get = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
      try { startActivityForResult(get, PICK_CAR_OFF); }
      catch (Exception e) { Toast.makeText(this, R.string.car_no_gallery, Toast.LENGTH_LONG).show(); }
    });
    LinearLayout.LayoutParams offLp = new LinearLayout.LayoutParams(0, -2, 1f);
    offLp.leftMargin = dp(8);
    stateRow.addView(pickOffBtn, offLp);
    form.addView(stateRow, srl);

    TextView resetStatesBtn = chip("↩ Varsayılana Dön");
    LinearLayout.LayoutParams rsl = new LinearLayout.LayoutParams(-2, -2);
    rsl.topMargin = dp(10);
    form.addView(resetStatesBtn, rsl);
    resetStatesBtn.setOnClickListener(v -> {
      File fOn = new File(getFilesDir(), CAR_ON_PHOTO);
      File fOff = new File(getFilesDir(), CAR_OFF_PHOTO);
      if (fOn.isFile()) fOn.delete();
      if (fOff.isFile()) fOff.delete();
      loadCarImage();
      Toast.makeText(this, "Varsayılan car_on / car_off görsellerine dönüldü", Toast.LENGTH_SHORT).show();
    });

    final Runnable save = () -> {
      sp.edit().putString("car_name", name.getText().toString().trim()).putString("car_details", details.getText().toString().trim()).apply();
      showCarInfo();
    };
    final File photo = new File(getFilesDir(), CAR_PHOTO);
    AlertDialog.Builder b = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle(R.string.car_edit_title)
        .setView(form)
        .setPositiveButton(R.string.save, (d, w) -> save.run())
        .setNegativeButton(R.string.cancel, null)
        .setNeutralButton(R.string.car_choose_photo, (d, w) -> { save.run(); pickPhoto(); });
    if (photo.isFile()) {
      TextView rm = text(15, 0xFFFDA4AF, "sans-serif-medium");
      rm.setText(R.string.car_remove_photo);
      rm.setPadding(0, dp(14), 0, dp(6));
      form.addView(rm);
      final AlertDialog[] dlg = new AlertDialog[1];
      rm.setOnClickListener(v -> { save.run(); photo.delete(); loadCarImage(); if (dlg[0] != null) dlg[0].dismiss(); });
      dlg[0] = b.create();
      dlg[0].setOnDismissListener(d -> immersive());
      dlg[0].show();
      return;
    }
    AlertDialog d = b.create();
    d.setOnDismissListener(x -> immersive());
    d.show();
  }

  void pickPhoto() {
    Intent get = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
    try { startActivityForResult(get, PICK_PHOTO); return; } catch (Exception ignored) {}
    try { startActivityForResult(new Intent(Intent.ACTION_PICK, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI), PICK_PHOTO); return; }
    catch (Exception ignored) {}
    Toast.makeText(this, R.string.car_no_gallery, Toast.LENGTH_LONG).show();
  }

  static final int PICK_STREETS = 42;

  void pickStreets() {
    Intent get = new Intent(Intent.ACTION_GET_CONTENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);
    try { startActivityForResult(get, PICK_STREETS); }
    catch (Exception e) { Toast.makeText(this, R.string.car_no_gallery, Toast.LENGTH_LONG).show(); }
  }

  void importStreets(final android.net.Uri uri) {
    new Thread(() -> {
      File tmp = new File(getFilesDir(), Streets.FILE + ".tmp");
      boolean ok = false;
      try (InputStream in = getContentResolver().openInputStream(uri); FileOutputStream out = new FileOutputStream(tmp)) {
        byte[] buf = new byte[65536];
        int n, total = 0;
        while ((n = in.read(buf)) > 0) {
          if (total == 0 && (n < 4 || buf[0] != 'K' || buf[1] != 'C' || buf[2] != 'R' || buf[3] != '1')) break;
          out.write(buf, 0, n);
          total += n;
        }
        ok = total > 0;
      } catch (Exception ignored) {}
      Streets fresh = null;
      if (ok && tmp.renameTo(new File(getFilesDir(), Streets.FILE))) {
        fresh = new Streets();
        fresh.load(this);
      } else tmp.delete();
      final Streets loaded = fresh != null && fresh.ready ? fresh : null;
      ui.post(() -> {
        Toast.makeText(this, loaded != null ? R.string.streets_imported : R.string.streets_invalid, Toast.LENGTH_LONG).show();
        if (loaded != null) { streets = loaded; offlineShown = null; maybeStreet(); }
      });
    }).start();
  }

  void startVoiceSearchIntoInput() {
    Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
    intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
    intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR");
    intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Aranacak yeri söyleyin...");
    try {
      startActivityForResult(intent, REQ_VOICE_SEARCH);
    } catch (Exception e) {
      Toast.makeText(this, "Sesli arama bu cihazda kullanılamıyor", Toast.LENGTH_SHORT).show();
    }
  }

  @Override protected void onActivityResult(int req, int res, Intent data) {
    super.onActivityResult(req, res, data);
    if (req == REQ_VOICE_SEARCH) {
      if (res == RESULT_OK && data != null) {
        ArrayList<String> matches = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (matches != null && !matches.isEmpty()) {
          String spoken = matches.get(0).trim();
          if (!spoken.isEmpty()) {
            if (activeWhereToInput != null) {
              activeWhereToInput.setText(spoken);
              activeWhereToInput.setSelection(spoken.length());
              activeWhereToInput.requestFocus();
            }
            Toast.makeText(this, "Yazıldı: " + spoken, Toast.LENGTH_SHORT).show();
          }
        }
      }
      return;
    }
    if (res != RESULT_OK || data == null || data.getData() == null) return;
    if (req == PICK_STREETS) { importStreets(data.getData()); return; }
    if (req == PICK_CAR_ON || req == PICK_CAR_OFF) {
      final String targetName = (req == PICK_CAR_ON) ? CAR_ON_PHOTO : CAR_OFF_PHOTO;
      final String label = (req == PICK_CAR_ON) ? "car_on" : "car_off";
      final android.net.Uri uri = data.getData();
      new Thread(() -> {
        final boolean ok = saveNamedCarPhoto(uri, targetName);
        ui.post(() -> {
          if (ok) {
            loadCarImage();
            Toast.makeText(this, label + " resmi güncellendi", Toast.LENGTH_SHORT).show();
          } else {
            Toast.makeText(this, R.string.car_photo_error, Toast.LENGTH_LONG).show();
          }
        });
      }).start();
      return;
    }
    if (req != PICK_PHOTO) return;
    final android.net.Uri uri = data.getData();
    new Thread(() -> {
      final boolean ok = saveCarPhoto(uri);
      ui.post(() -> { if (ok) loadCarImage(); else Toast.makeText(this, R.string.car_photo_error, Toast.LENGTH_LONG).show(); });
    }).start();
  }

  boolean saveNamedCarPhoto(android.net.Uri uri, String targetName) {
    try {
      BitmapFactory.Options o = new BitmapFactory.Options();
      o.inJustDecodeBounds = true;
      try (InputStream in = getContentResolver().openInputStream(uri)) { BitmapFactory.decodeStream(in, new Rect(), o); }
      if (o.outWidth <= 0 || o.outHeight <= 0) return false;
      int sample = 1;
      while (Math.max(o.outWidth, o.outHeight) / (sample * 2) >= 1200) sample *= 2;
      BitmapFactory.Options o2 = new BitmapFactory.Options();
      o2.inSampleSize = sample;
      Bitmap b;
      try (InputStream in = getContentResolver().openInputStream(uri)) { b = BitmapFactory.decodeStream(in, new Rect(), o2); }
      if (b == null) return false;
      int rot = 0;
      try (InputStream in = getContentResolver().openInputStream(uri)) {
        int or = new android.media.ExifInterface(in).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1);
        rot = or == 6 ? 90 : or == 3 ? 180 : or == 8 ? 270 : 0;
      } catch (Exception ignored) {}
      float sc = Math.min(1f, 1200f / Math.max(b.getWidth(), b.getHeight()));
      if (rot != 0 || sc < 1f) {
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.postScale(sc, sc);
        m.postRotate(rot);
        b = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
      }
      File tmp = new File(getFilesDir(), targetName + ".tmp");
      try (FileOutputStream out = new FileOutputStream(tmp)) {
        if (b.hasAlpha()) b.compress(Bitmap.CompressFormat.PNG, 100, out);
        else b.compress(Bitmap.CompressFormat.JPEG, 90, out);
      }
      return tmp.renameTo(new File(getFilesDir(), targetName));
    } catch (Exception | OutOfMemoryError e) { return false; }
  }

  boolean saveCarPhoto(android.net.Uri uri) {
    return saveNamedCarPhoto(uri, CAR_PHOTO);
  }

  TextView stat(LinearLayout row, String label) {
    LinearLayout b = new LinearLayout(this);
    b.setOrientation(LinearLayout.VERTICAL);
    b.setGravity(Gravity.CENTER);
    GradientDrawable g = new GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        new int[]{0xE6141C2E, 0xF20A0F1C});
    g.setStroke(1, 0x3894A3B8);
    g.setCornerRadius(dp(18));
    b.setBackground(g);
    TextView v = text(24, TXT, "sans-serif-medium");
    v.setGravity(Gravity.CENTER);
    v.setSingleLine(true);
    b.addView(v);
    TextView l = text(11, MUTED, "sans-serif-medium");
    l.setLetterSpacing(0.12f);
    l.setText(label);
    l.setGravity(Gravity.CENTER);
    l.setPadding(0, dp(2), 0, 0);
    b.addView(l);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
    if (row.getChildCount() > 0) lp.leftMargin = dp(10);
    row.addView(b, lp);
    return v;
  }

  float tripM, totalM, tripMaxKmh;
  long tripMs, tripStart, tripLastAt;
  boolean tripLoaded;

  void loadTrip() {
    if (tripLoaded) return;
    tripLoaded = true;
    SharedPreferences sp = getSharedPreferences("home", MODE_PRIVATE);
    tripM = sp.getFloat("trip_m", 0);
    totalM = sp.getFloat("total_m", 0);
    tripMaxKmh = sp.getFloat("trip_max", 0);
    tripMs = sp.getLong("trip_ms", 0);
    tripStart = sp.getLong("trip_start", 0);
    tripLastAt = sp.getLong("trip_last", 0);
  }

  void saveTrip() {
    getSharedPreferences("home", MODE_PRIVATE).edit()
        .putFloat("trip_m", tripM)
        .putFloat("total_m", totalM)
        .putFloat("trip_max", tripMaxKmh)
        .putLong("trip_ms", tripMs)
        .putLong("trip_start", tripStart)
        .putLong("trip_last", tripLastAt)
        .apply();
  }

  void confirmResetTripData() {
    new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle("Kilometre Verilerini Sıfırla")
        .setMessage("Mevcut sürüş mesafesi, süre, maksimum hız ve toplam kilometre kayıtları sıfırlansın mı?")
        .setPositiveButton("Sıfırla", (d, w) -> resetAllTripData())
        .setNegativeButton("İptal", null)
        .show();
  }

  void resetAllTripData() {
    loadTrip();
    tripM = 0f;
    totalM = 0f;
    tripMaxKmh = 0f;
    tripMs = 0L;
    tripStart = 0L;
    tripLastAt = 0L;
    saveTrip();
    updateTrip();
    Toast.makeText(this, "Kilometre verileri sıfırlandı", Toast.LENGTH_SHORT).show();
  }

  void addTrip(float meters, float secs, int kmh) {
    loadTrip();
    long now = System.currentTimeMillis();
    if (tripStart == 0 || tripLastAt == 0 || now - tripLastAt > 20 * 60_000L) {
      tripM = 0;
      tripMs = 0;
      tripMaxKmh = 0;
      tripStart = now;
    }
    tripLastAt = now;
    if (meters > 0 && meters < 400) {
      tripM += meters;
      totalM += meters;
    }
    if (secs > 0 && secs < 15) tripMs += (long) (secs * 1000);
    if (kmh > tripMaxKmh && kmh < 220) tripMaxKmh = kmh;
    saveTrip();
    if (page == 1) updateTrip();
  }

  void updateTrip() {
    if (tripKm == null) return;
    loadTrip();
    boolean hasData = tripM > 0f || totalM > 0f || tripMs > 0L || tripMaxKmh > 0f;
    setIfChanged(tripKm, distance(tripM, false));
    long min = tripMs / 60_000;
    setIfChanged(tripTime, min >= 60 ? (min / 60) + "h" + String.format(Locale.US, "%02d", min % 60) : min + " min");
    setIfChanged(tripMax, Math.round(mph ? tripMaxKmh / KM_PER_MI : tripMaxKmh) + " " + speedUnitLabel());
    setIfChanged(totalKm, distance(totalM, true));
    setIfChanged(tripSince, !hasData || tripStart <= 0
        ? getString(R.string.trip_none)
        : getString(R.string.trip_since, DateFormat.getTimeFormat(this).format(new Date(tripStart))));
  }

  static final float KM_PER_MI = 1.609344f;
  boolean mph;
  float lastMps = -1;
  TextView speedUnit;

  String speedUnitLabel() { return mph ? "mph" : "km/h"; }

  String distance(float meters, boolean total) {
    float v = meters / 1000f / (mph ? KM_PER_MI : 1f);
    String u = mph ? " mi" : " km";
    Locale loc = Locale.getDefault();
    return v < (total ? 100 : 10) ? String.format(loc, "%.1f", v) + u : String.format(loc, "%,d", Math.round(v)) + u;
  }

  String horizonSpeedText() {
    float activeMps = simMotionActive ? simSpeedMps : Math.max(0f, lastMps);
    int v = Math.round(activeMps * (mph ? 2.2369363f : 3.6f));
    if (v < 2) v = 0;
    return v + " " + speedUnitLabel();
  }

  void showSpeed() {
    if (lastMps < 0 && !simMotionActive) return;
    float activeMps = simMotionActive ? simSpeedMps : lastMps;
    int v = Math.round(activeMps * (mph ? 2.2369363f : 3.6f));
    setIfChanged(speedNum, String.valueOf(v < 2 ? 0 : v));
    if (roadView != null) roadView.invalidate();
  }

  void setMph(boolean on) {
    if (on == mph) return;
    mph = on;
    getSharedPreferences("home", MODE_PRIVATE).edit().putBoolean("mph", on).apply();
    speedUnit.setText(speedUnitLabel());
    showSpeed();
    updateTrip();
  }

  void openWhereToDialog() {
    ScrollView scroller = new ScrollView(this);
    scroller.setFillViewport(true);
    LinearLayout box = new LinearLayout(this);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setPadding(dp(26), dp(22), dp(26), dp(22));
    scroller.addView(box, new FrameLayout.LayoutParams(-1, -2));

    final AlertDialog[] dlgRef = new AlertDialog[1];

    LinearLayout searchRow = new LinearLayout(this);
    searchRow.setOrientation(LinearLayout.HORIZONTAL);
    searchRow.setGravity(Gravity.CENTER_VERTICAL);

    final EditText input = new EditText(this);
    input.setSingleLine(true);
    input.setTextSize(20);
    input.setMinHeight(dp(64));
    input.setPadding(dp(16), dp(12), dp(16), dp(12));
    input.setHint("Şehir, ilçe veya yer ara...");
    activeWhereToInput = input;
    searchRow.addView(input, new LinearLayout.LayoutParams(0, -2, 1f));

    TextView voiceBtn = new TextView(this);
    voiceBtn.setText("🎙️ Sesli");
    voiceBtn.setTextColor(0xFFFFFFFF);
    voiceBtn.setTextSize(16);
    voiceBtn.setTypeface(voiceBtn.getTypeface(), Typeface.BOLD);
    voiceBtn.setGravity(Gravity.CENTER);
    voiceBtn.setMinHeight(dp(64));
    voiceBtn.setPadding(dp(16), dp(12), dp(16), dp(12));
    GradientDrawable vBg = new GradientDrawable();
    vBg.setColor(0xFF0F766E);
    vBg.setCornerRadius(dp(16));
    voiceBtn.setBackground(vBg);
    press(voiceBtn);
    voiceBtn.setOnClickListener(v -> {
      activeWhereToInput = input;
      startVoiceSearchIntoInput();
    });
    LinearLayout.LayoutParams vbl = new LinearLayout.LayoutParams(-2, dp(64));
    vbl.leftMargin = dp(10);
    searchRow.addView(voiceBtn, vbl);

    box.addView(searchRow, new LinearLayout.LayoutParams(-1, -2));

    TextView araBtn = new TextView(this);
    araBtn.setText("Ara");
    araBtn.setTextColor(0xFFFFFFFF);
    araBtn.setTextSize(17);
    araBtn.setTypeface(araBtn.getTypeface(), Typeface.BOLD);
    araBtn.setGravity(Gravity.CENTER);
    araBtn.setMinHeight(dp(60));
    araBtn.setPadding(dp(18), dp(14), dp(18), dp(14));
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(0xFF2563EB);
    bg.setCornerRadius(dp(16));
    araBtn.setBackground(bg);
    press(araBtn);
    araBtn.setOnClickListener(v -> {
      final String q = input.getText().toString().trim();
      if (q.isEmpty()) return;
      if (dlgRef[0] != null) dlgRef[0].dismiss();
      searchAndNavigateQuery(q);
    });
    LinearLayout.LayoutParams alb = new LinearLayout.LayoutParams(-1, dp(60));
    alb.topMargin = dp(12);
    box.addView(araBtn, alb);

    LinearLayout homeRow = new LinearLayout(this);
    homeRow.setOrientation(LinearLayout.HORIZONTAL);
    LinearLayout.LayoutParams hrl = new LinearLayout.LayoutParams(-1, -2);
    hrl.topMargin = dp(14);

    TextView markHomeBtn = new TextView(this);
    markHomeBtn.setText("🏠 Evim Burasını İşaretle");
    markHomeBtn.setTextColor(0xFFFFFFFF);
    markHomeBtn.setTextSize(16);
    markHomeBtn.setTypeface(markHomeBtn.getTypeface(), Typeface.BOLD);
    markHomeBtn.setGravity(Gravity.CENTER);
    markHomeBtn.setMinHeight(dp(62));
    markHomeBtn.setPadding(dp(14), dp(12), dp(14), dp(12));
    GradientDrawable mBg = new GradientDrawable();
    mBg.setColor(0xFF0369A1);
    mBg.setCornerRadius(dp(16));
    markHomeBtn.setBackground(mBg);
    press(markHomeBtn);
    markHomeBtn.setOnClickListener(v -> {
      saveCurrentLocationAsHome();
      if (dlgRef[0] != null) dlgRef[0].dismiss();
    });
    homeRow.addView(markHomeBtn, new LinearLayout.LayoutParams(0, dp(62), 1f));

    TextView goHomeBtn = new TextView(this);
    goHomeBtn.setText("🧭 Evime Git");
    goHomeBtn.setTextColor(0xFFFFFFFF);
    goHomeBtn.setTextSize(16);
    goHomeBtn.setTypeface(goHomeBtn.getTypeface(), Typeface.BOLD);
    goHomeBtn.setGravity(Gravity.CENTER);
    goHomeBtn.setMinHeight(dp(62));
    goHomeBtn.setPadding(dp(14), dp(12), dp(14), dp(12));
    GradientDrawable gBg = new GradientDrawable();
    gBg.setColor(0xFF047857);
    gBg.setCornerRadius(dp(16));
    goHomeBtn.setBackground(gBg);
    press(goHomeBtn);
    goHomeBtn.setOnClickListener(v -> {
      GeoPoint hp = getSavedHomePoint();
      if (hp == null) {
        Toast.makeText(this, "Önce 'Evim Burasını İşaretle' butonuna bas", Toast.LENGTH_SHORT).show();
        return;
      }
      if (dlgRef[0] != null) dlgRef[0].dismiss();
      startNavigationToPoint(hp, getSavedHomeLabel());
    });
    LinearLayout.LayoutParams gbl = new LinearLayout.LayoutParams(0, dp(62), 1f);
    gbl.leftMargin = dp(10);
    homeRow.addView(goHomeBtn, gbl);

    box.addView(homeRow, hrl);

    if (navTargetPt != null || !navSteps.isEmpty()) {
      TextView cancelRouteBtn = new TextView(this);
      cancelRouteBtn.setText("✕ Rotayı İptal Et");
      cancelRouteBtn.setTextColor(0xFFFFFFFF);
      cancelRouteBtn.setTextSize(16);
      cancelRouteBtn.setTypeface(cancelRouteBtn.getTypeface(), Typeface.BOLD);
      cancelRouteBtn.setGravity(Gravity.CENTER);
      cancelRouteBtn.setMinHeight(dp(60));
      cancelRouteBtn.setPadding(dp(14), dp(12), dp(14), dp(12));
      GradientDrawable cBg = new GradientDrawable();
      cBg.setColor(0xFF991B1B);
      cBg.setCornerRadius(dp(16));
      cancelRouteBtn.setBackground(cBg);
      press(cancelRouteBtn);
      cancelRouteBtn.setOnClickListener(v -> {
        clearNavRoute();
        if (dlgRef[0] != null) dlgRef[0].dismiss();
        Toast.makeText(this, "Rota iptal edildi", Toast.LENGTH_SHORT).show();
      });
      LinearLayout.LayoutParams crl = new LinearLayout.LayoutParams(-1, dp(60));
      crl.topMargin = dp(12);
      box.addView(cancelRouteBtn, crl);
    }

    AlertDialog dlg = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle("Nereye Gitmek İstiyorsun?")
        .setView(scroller)
        .setNegativeButton("Kapat", null)
        .create();
    dlgRef[0] = dlg;
    dlg.setOnDismissListener(x -> {
      if (activeWhereToInput == input) activeWhereToInput = null;
      immersive();
    });
    dlg.show();
  }

  FrameLayout mapBox;
  View speedBox, recenterBtn, gearBtn, streetBar, dotsBar;
  int mapOffsetY;

  View buildMap() {
    FrameLayout box = new FrameLayout(this);
    mapBox = box;
    clip(box, dp(26));

    map = new MapView(this);
    dark = isNight();
    map.setTileSource(tiles());
    applyNight();
    map.setMultiTouchControls(true);
    map.setTilesScaledToDpi(false);
    map.getZoomController().setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER);
    map.setMinZoomLevel(4.0);
    map.setMaxZoomLevel(19.0);
    map.getController().setZoom(4.0);
    map.getController().setCenter(new GeoPoint(20.0, 0.0));
    me = new Me();
    map.addOnFirstLayoutListener((v, l, t, r, b) -> { mapOffsetY = (b - t) / 5; if (areaBox == null) map.setMapCenterOffset(0, mapOffsetY); });
    map.getOverlays().add(me);
    map.setOnTouchListener((v, e) -> { if (e.getActionMasked() == MotionEvent.ACTION_MOVE) following = false; return false; });
    box.addView(map, new FrameLayout.LayoutParams(-1, -1));

    roadView = new RoadMotionView(this);
    roadView.setElevation(dp(3));
    roadView.setVisibility(View.INVISIBLE);

    TextView attr = text(10, 0xCCFFFFFF, "sans-serif");
    attr.setText(R.string.osm_attribution);
    attr.setPadding(dp(8), dp(3), dp(8), dp(3));
    GradientDrawable ab = new GradientDrawable();
    ab.setColor(0x80000000);
    ab.setCornerRadius(dp(8));
    attr.setBackground(ab);
    FrameLayout.LayoutParams al = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
    al.setMargins(dp(14), dp(14), 0, 0);
    box.addView(attr, al);

    dlChip = text(13, TXT, "sans-serif-medium");
    dlChip.setPadding(dp(12), dp(6), dp(12), dp(6));
    GradientDrawable dcb = new GradientDrawable();
    dcb.setColor(0xE6111827);
    dcb.setCornerRadius(dp(10));
    dlChip.setBackground(dcb);
    dlChip.setVisibility(View.GONE);
    dlChip.setOnClickListener(v -> confirmCancelDownload());
    FrameLayout.LayoutParams dcl = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
    dcl.setMargins(dp(14), dp(44), 0, 0);
    box.addView(dlChip, dcl);

    LinearLayout sp = new LinearLayout(this);
    sp.setOrientation(LinearLayout.VERTICAL);
    sp.setGravity(Gravity.CENTER);
    GradientDrawable sb = new GradientDrawable();
    sb.setShape(GradientDrawable.OVAL);
    sb.setColor(0xF20B1120);
    sb.setStroke(dp(4), ACCENT);
    sp.setBackground(sb);
    sp.setElevation(dp(8));
    speedNum = text(34, TXT, "sans-serif-medium");
    speedNum.setIncludeFontPadding(false);
    speedNum.setGravity(Gravity.CENTER);
    speedNum.setText("--");
    sp.addView(speedNum, new LinearLayout.LayoutParams(-2, -2));
    speedUnit = text(12, MUTED, "sans-serif");
    speedUnit.setText(speedUnitLabel());
    sp.addView(speedUnit, new LinearLayout.LayoutParams(-2, -2));
    FrameLayout.LayoutParams spl = new FrameLayout.LayoutParams(dp(100), dp(100), Gravity.TOP | Gravity.END);
    spl.setMargins(0, dp(16), dp(16), 0);
    box.addView(sp, spl);
    speedBox = sp;

    ImageView rc = new ImageView(this);
    rc.setImageDrawable(new Target());
    rc.setPadding(dp(14), dp(14), dp(14), dp(14));
    GradientDrawable rb = new GradientDrawable();
    rb.setShape(GradientDrawable.OVAL);
    rb.setColor(0xF2FFFFFF);
    rc.setBackground(rb);
    rc.setElevation(dp(6));
    rc.setOnClickListener(v -> {
      following = true;
      map.getController().setZoom(16.5);
      if (lastLoc != null) map.getController().animateTo(new GeoPoint(lastLoc));
      if (headingOk) rotateMap(-heading);
    });
    press(rc);
    FrameLayout.LayoutParams rcl = new FrameLayout.LayoutParams(dp(54), dp(54), Gravity.BOTTOM | Gravity.END);
    rcl.setMargins(0, 0, dp(18), dp(104));
    box.addView(rc, rcl);
    recenterBtn = rc;

    ImageView gear = new ImageView(this);
    gear.setImageDrawable(new Gear());
    gear.setPadding(dp(14), dp(14), dp(14), dp(14));
    GradientDrawable gb0 = new GradientDrawable();
    gb0.setShape(GradientDrawable.OVAL);
    gb0.setColor(0xF2FFFFFF);
    gear.setBackground(gb0);
    gear.setElevation(dp(6));
    gear.setContentDescription(getString(R.string.settings));
    gear.setOnClickListener(v -> openSettings());
    press(gear);
    FrameLayout.LayoutParams gl = new FrameLayout.LayoutParams(dp(54), dp(54), Gravity.BOTTOM | Gravity.END);
    gl.setMargins(0, 0, dp(18), dp(170));
    box.addView(gear, gl);
    gearBtn = gear;

    LinearLayout bar = new LinearLayout(this);
    bar.setGravity(Gravity.CENTER_VERTICAL);
    bar.setPadding(dp(22), 0, dp(10), 0);
    GradientDrawable bb = new GradientDrawable();
    bb.setColor(0xF7FFFFFF);
    bb.setCornerRadius(dp(22));
    bar.setBackground(bb);
    bar.setElevation(dp(8));
    LinearLayout st = new LinearLayout(this);
    st.setOrientation(LinearLayout.VERTICAL);
    TextView sl = text(11, 0xFF64748B, "sans-serif-medium");
    sl.setLetterSpacing(0.12f);
    sl.setText(R.string.you_are_on);
    streetLabel = sl;
    st.addView(sl);
    street = text(19, 0xFF0F172A, "sans-serif-medium");
    street.setSingleLine(true);
    street.setEllipsize(TextUtils.TruncateAt.END);
    street.setText(R.string.searching_gps);
    st.addView(street);
    st.setOnLongClickListener(v -> { pickStreets(); return true; });
    bar.addView(st, new LinearLayout.LayoutParams(0, -2, 1));
    TextView go = text(17, Color.WHITE, "sans-serif-medium");
    go.setText(R.string.where_to);
    go.setGravity(Gravity.CENTER);
    go.setPadding(dp(22), 0, dp(22), 0);
    GradientDrawable gb = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFF0284C7, 0xFF2563EB});
    gb.setCornerRadius(dp(16));
    go.setBackground(gb);
    go.setOnClickListener(v -> openWhereToDialog());
    press(go);
    bar.addView(go, new LinearLayout.LayoutParams(-2, dp(52)));
    FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(-1, dp(76), Gravity.BOTTOM);
    bl.setMargins(dp(14), 0, dp(14), dp(14));
    box.addView(bar, bl);
    streetBar = bar;
    refreshHomeMarkerOnMap();
    return box;
  }

  View buildMedia() {
    FrameLayout c = new FrameLayout(this);
    clip(c, dp(26));
    GradientDrawable mediaBg = new GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        new int[]{0xFF111827, 0xFF090D16});
    mediaBg.setStroke(dp(1), LINE);
    mediaBg.setCornerRadius(dp(26));
    c.setBackground(mediaBg);
    mBg = new ImageView(this);
    mBg.setScaleType(ImageView.ScaleType.CENTER_CROP);
    c.addView(mBg, new FrameLayout.LayoutParams(-1, -1));
    View shade = new View(this);
    shade.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0x66060913, 0xB3090D16, 0xEB060913}));
    c.addView(shade, new FrameLayout.LayoutParams(-1, -1));
    c.setOnClickListener(v -> openPlayer());

    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setGravity(Gravity.CENTER_HORIZONTAL);
    col.setPadding(dp(26), dp(22), dp(26), dp(18));
    c.addView(col, new FrameLayout.LayoutParams(-1, -1));
    mCol = col;

    mArt = new ImageView(this);
    mArt.setScaleType(ImageView.ScaleType.CENTER_CROP);
    GradientDrawable ab = new GradientDrawable();
    ab.setColor(0x2694A3B8);
    ab.setStroke(1, 0x3894A3B8);
    ab.setCornerRadius(dp(18));
    mArt.setBackground(ab);
    clip(mArt, dp(18));
    mArt.setElevation(dp(10));
    col.addView(mArt, new LinearLayout.LayoutParams(dp(196), dp(196)));

    mApp = text(11, MUTED, "sans-serif-medium");
    mApp.setLetterSpacing(0.14f);
    mApp.setPadding(0, dp(16), 0, dp(2));
    mApp.setGravity(Gravity.CENTER);
    col.addView(mApp, new LinearLayout.LayoutParams(-1, -2));
    mTitle = text(24, TXT, "sans-serif-black");
    mTitle.setSingleLine(true);
    mTitle.setEllipsize(TextUtils.TruncateAt.END);
    mTitle.setGravity(Gravity.CENTER);
    col.addView(mTitle, new LinearLayout.LayoutParams(-1, -2));
    mArtist = text(16, MUTED, "sans-serif");
    mArtist.setSingleLine(true);
    mArtist.setEllipsize(TextUtils.TruncateAt.END);
    mArtist.setGravity(Gravity.CENTER);
    col.addView(mArtist, new LinearLayout.LayoutParams(-1, -2));

    mBarBox = new FrameLayout(this);
    GradientDrawable track = new GradientDrawable();
    track.setColor(0x3394A3B8);
    track.setCornerRadius(dp(3));
    mBarBox.setBackground(track);
    mBar = new View(this);
    GradientDrawable fill = new GradientDrawable();
    fill.setColor(0xFF38BDF8);
    fill.setCornerRadius(dp(3));
    mBar.setBackground(fill);
    mBar.setPivotX(0);
    mBar.setScaleX(0);
    mBarBox.addView(mBar, new LinearLayout.LayoutParams(-1, -1));
    LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, dp(5));
    bp.topMargin = dp(14);
    col.addView(mBarBox, bp);
    LinearLayout times = new LinearLayout(this);
    mPos = text(12, MUTED, "sans-serif-medium");
    mDur = text(12, MUTED, "sans-serif-medium");
    mDur.setGravity(Gravity.END);
    times.addView(mPos, new LinearLayout.LayoutParams(0, -2, 1));
    times.addView(mDur, new LinearLayout.LayoutParams(0, -2, 1));
    LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
    tp.topMargin = dp(4);
    tp.bottomMargin = dp(6);
    col.addView(times, tp);
    mTimes = times;

    LinearLayout ctrls = new LinearLayout(this);
    ctrls.setGravity(Gravity.CENTER);
    bPrev = new Btn(this, Btn.PREV, false);
    bPlay = new Btn(this, Btn.PLAY, true);
    bNext = new Btn(this, Btn.NEXT, false);
    ctrls.addView(bPrev, new LinearLayout.LayoutParams(dp(58), dp(58)));
    LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(dp(70), dp(70));
    pp.leftMargin = dp(22);
    pp.rightMargin = dp(22);
    ctrls.addView(bPlay, pp);
    ctrls.addView(bNext, new LinearLayout.LayoutParams(dp(58), dp(58)));
    col.addView(ctrls);

    bPrev.setOnClickListener(v -> sendTrackStepCommand(false));
    bNext.setOnClickListener(v -> sendTrackStepCommand(true));
    bPlay.setOnClickListener(v -> {
      refreshMediaSessionIfNeeded();
      if (ctl == null) { if (btAudio()) systemKey(android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE); else resumeLast(); return; }
      PlaybackState s = ctl.getPlaybackState();
      if (s != null && s.getState() == PlaybackState.STATE_PLAYING) ctl.getTransportControls().pause();
      else ctl.getTransportControls().play();
    });
    showMedia();
    return c;
  }

  void sendTrackStepCommand(boolean nextTrack) {
    refreshMediaSessionIfNeeded();
    int keyCode = nextTrack ? android.view.KeyEvent.KEYCODE_MEDIA_NEXT : android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS;
    boolean handledByCtl = false;
    if (ctl != null) {
      try {
        PlaybackState st = ctl.getPlaybackState();
        long actions = st != null ? st.getActions() : 0L;
        long needed = nextTrack ? PlaybackState.ACTION_SKIP_TO_NEXT : PlaybackState.ACTION_SKIP_TO_PREVIOUS;
        if (actions == 0L || (actions & needed) != 0L) {
          if (nextTrack) ctl.getTransportControls().skipToNext();
          else ctl.getTransportControls().skipToPrevious();
          handledByCtl = true;
        }
      } catch (Exception ignored) {}
    }
    systemKey(keyCode);
    String lastPkg = getSharedPreferences("home", MODE_PRIVATE).getString("last_pkg", null);
    if (!handledByCtl && lastPkg != null && !lastPkg.isEmpty()) {
      mediaButton(lastPkg, keyCode);
    }
    ui.postDelayed(this::showMedia, 250);
  }

  void refreshMediaSessionIfNeeded() {
    if (msm == null) return;
    try {
      List<MediaController> active = msm.getActiveSessions(listener);
      if (active != null && !active.isEmpty()) {
        pickSession(active);
      } else if (ctl == null) {
        wakeLastPlayer();
      }
    } catch (SecurityException ignored) {
      noMediaAccess = true;
    } catch (Exception ignored) {}
  }

  String[][] favsCache;

  String[][] loadFavs() {
    if (favsCache != null) return favsCache;
    String raw = getSharedPreferences("home", MODE_PRIVATE).getString("favs2", null);
    String[][] out = new String[SLOTS][];
    if (raw == null) {
      for (int i = 0; i < SLOTS && i < DEFAULTS.length; i++)
        for (String[] c : DEFAULTS[i])
          if (launchIntent(c[0], c[1]) != null) { out[i] = new String[]{pmLabel(c[0]), c[0], c[1]}; break; }
      return favsCache = out;
    }
    String[] lines = raw.split("\n", -1);
    for (int i = 0; i < SLOTS && i < lines.length; i++) {
      String[] f = lines[i].split("\\|", -1);
      if (f.length == 3 && !f[1].isEmpty()) out[i] = new String[]{f[0], f[1], f[2].isEmpty() ? null : f[2]};
    }
    return favsCache = out;
  }

  void saveFav(int slot, String[] fav) {
    String[][] favs = loadFavs();
    favs[slot] = fav;
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < SLOTS; i++) {
      if (i > 0) sb.append('\n');
      String[] f = favs[i];
      if (f != null) sb.append(f[0].replace("|", " ")).append('|').append(f[1]).append('|').append(f[2] == null ? "" : f[2]);
    }
    getSharedPreferences("home", MODE_PRIVATE).edit().putString("favs2", sb.toString()).apply();
    favsCache = null;
    fillApps();
  }

  void fillApps() {
    if (dockApps == null) return;
    dockApps.removeAllViews();
    String[][] favs = loadFavs();
    for (int s = 0; s < SLOTS; s++) {
      final int slot = s;
      String[] f = favs[s];
      Intent i = f == null ? null : launchIntent(f[1], f[2]);
      Drawable ic = null;
      if (i != null) try { ic = getPackageManager().getActivityIcon(i); } catch (Exception e) { ic = null; }
      final String pkg = f == null ? null : f[1], act = f == null ? null : f[2];
      final boolean empty = ic == null;
      ImageView v = new ImageView(this);
      v.setImageDrawable(empty ? new Plus() : ic);
      v.setPadding(dp(10), dp(10), dp(10), dp(10));
      GradientDrawable slotBg = new GradientDrawable();
      slotBg.setShape(GradientDrawable.OVAL);
      slotBg.setColor(empty ? 0x1A94A3B8 : 0x261E293B);
      slotBg.setStroke(1, empty ? 0x2694A3B8 : 0x4094A3B8);
      v.setBackground(slotBg);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(74), dp(74));
      lp.topMargin = dp(8);
      lp.bottomMargin = (s == SLOTS - 1) ? dp(8) : 0;
      dockApps.addView(v, lp);
      if (empty) v.setAlpha(0.65f);
      v.setOnClickListener(x -> { if (empty) openDrawer(slot); else open(pkg, act); });
      v.setOnLongClickListener(x -> { openDrawer(slot); return true; });
      press(v);
    }
  }

  void openDrawer(int slot) {
    if (drawer != null) return;
    PackageManager pm = getPackageManager();
    List<ResolveInfo> all = pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0);
    final List<ResolveInfo> apps = new ArrayList<>();
    for (ResolveInfo r : all) if (!r.activityInfo.packageName.equals(getPackageName())) apps.add(r);
    final List<String> names = new ArrayList<>();
    for (ResolveInfo r : apps) names.add(String.valueOf(r.loadLabel(pm)));
    final List<Integer> idx = new ArrayList<>();
    for (int i = 0; i < apps.size(); i++) idx.add(i);
    Collections.sort(idx, (a, b) -> names.get(a).compareToIgnoreCase(names.get(b)));

    drawer = new FrameLayout(this);
    drawer.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFF060913, 0xFF0F172A, 0xFF1E1B4B}));
    drawer.setOnClickListener(v -> closeDrawer());
    LinearLayout box = new LinearLayout(this);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setPadding(dp(36), dp(24), dp(36), dp(16));
    drawer.addView(box, new FrameLayout.LayoutParams(-1, -1));
    LinearLayout head = new LinearLayout(this);
    head.setGravity(Gravity.CENTER_VERTICAL);
    TextView h = text(26, TXT, "sans-serif-light");
    h.setText(slot < 0 ? R.string.all_apps : R.string.choose_shortcut_app);
    head.addView(h, new LinearLayout.LayoutParams(0, -2, 1));
    if (slot >= 0 && loadFavs()[slot] != null) {
      TextView rm = text(17, 0xFFFDA4AF, "sans-serif-medium");
      rm.setText(R.string.remove_shortcut);
      rm.setPadding(dp(20), dp(10), dp(20), dp(10));
      rm.setOnClickListener(v -> { closeDrawer(); saveFav(slot, null); });
      head.addView(rm);
    }
    TextView close = text(17, TXT, "sans-serif-medium");
    close.setText(R.string.close);
    close.setPadding(dp(20), dp(10), dp(4), dp(10));
    close.setOnClickListener(v -> closeDrawer());
    head.addView(close);
    box.addView(head);

    GridView gv = new GridView(this);
    gv.setNumColumns(7);
    gv.setVerticalSpacing(dp(6));
    gv.setHorizontalSpacing(dp(6));
    gv.setSelector(new GradientDrawable());
    gv.setPadding(0, dp(16), 0, 0);
    gv.setClipToPadding(false);
    gv.setAdapter(new BaseAdapter() {
      @Override public int getCount() { return idx.size(); }
      @Override public Object getItem(int p) { return apps.get(idx.get(p)); }
      @Override public long getItemId(int p) { return p; }
      @Override public View getView(int p, View cv, ViewGroup parent) {
        LinearLayout t;
        if (cv == null) {
          t = new LinearLayout(Home.this);
          t.setOrientation(LinearLayout.VERTICAL);
          t.setGravity(Gravity.CENTER);
          t.setPadding(dp(4), dp(10), dp(4), dp(8));
          GradientDrawable pr = new GradientDrawable();
          pr.setColor(0x1FFFFFFF);
          pr.setCornerRadius(dp(20));
          StateListDrawable st = new StateListDrawable();
          st.addState(new int[]{android.R.attr.state_pressed}, pr);
          t.setBackground(st);
          t.addView(new ImageView(Home.this), new LinearLayout.LayoutParams(dp(64), dp(64)));
          TextView l = text(15, TXT, "sans-serif");
          l.setGravity(Gravity.CENTER);
          l.setSingleLine(true);
          l.setEllipsize(TextUtils.TruncateAt.END);
          l.setPadding(0, dp(8), 0, 0);
          t.addView(l, new LinearLayout.LayoutParams(-1, -2));
        } else t = (LinearLayout) cv;
        ResolveInfo r = apps.get(idx.get(p));
        ((ImageView) t.getChildAt(0)).setImageDrawable(r.loadIcon(getPackageManager()));
        ((TextView) t.getChildAt(1)).setText(names.get(idx.get(p)));
        return t;
      }
    });
    gv.setOnItemClickListener((a, v, p, id) -> {
      ResolveInfo r = apps.get(idx.get(p));
      closeDrawer();
      if (slot >= 0) { saveFav(slot, new String[]{names.get(idx.get(p)), r.activityInfo.packageName, r.activityInfo.name}); return; }
      start(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(r.activityInfo.packageName, r.activityInfo.name));
    });
    box.addView(gv, new LinearLayout.LayoutParams(-1, 0, 1));
    drawer.setAlpha(0f);
    root.addView(drawer, new FrameLayout.LayoutParams(-1, -1));
    drawer.animate().alpha(1f).setDuration(120).start();
  }

  void closeDrawer() {
    if (drawer == null) return;
    root.removeView(drawer);
    drawer = null;
  }

  AlertDialog settingsDlg;
  LinearLayout settingsBody;
  boolean mapServersExpanded = false;
  boolean routeServersExpanded = true;

  void openSettings() {
    ScrollView sv = new ScrollView(this);
    settingsBody = new LinearLayout(this);
    settingsBody.setOrientation(LinearLayout.VERTICAL);
    settingsBody.setPadding(dp(24), dp(4), dp(24), dp(8));
    sv.addView(settingsBody);
    settingsDlg = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle(R.string.settings)
        .setView(sv)
        .setPositiveButton(R.string.close, null)
        .create();
    settingsDlg.setOnDismissListener(d -> { settingsDlg = null; settingsBody = null; immersive(); });
    fillSettings();
    settingsDlg.show();
  }

  Set<String> hiddenServerIds(String prefKey) {
    return new HashSet<>(getSharedPreferences("home", MODE_PRIVATE).getStringSet(prefKey, Collections.emptySet()));
  }

  void hideServerId(String prefKey, String id) {
    SharedPreferences sp = getSharedPreferences("home", MODE_PRIVATE);
    Set<String> set = new HashSet<>(sp.getStringSet(prefKey, Collections.emptySet()));
    set.add(id);
    sp.edit().putStringSet(prefKey, set).apply();
  }

  void restoreHiddenServers(String prefKey) {
    getSharedPreferences("home", MODE_PRIVATE).edit().remove(prefKey).apply();
  }

  List<ServerDef> loadCustomServers(String prefKey, String defaultType) {
    List<ServerDef> out = new ArrayList<>();
    String raw = getSharedPreferences("home", MODE_PRIVATE).getString(prefKey, "");
    if (raw == null || raw.trim().isEmpty()) return out;
    try {
      JSONArray arr = new JSONArray(raw);
      for (int i = 0; i < arr.length(); i++) {
        JSONObject o = arr.getJSONObject(i);
        String id = o.optString("id", "custom_" + i);
        String name = o.optString("name", "Özel Sunucu");
        String url = o.optString("url", "");
        String type = o.optString("type", defaultType);
        if (!url.isEmpty()) out.add(new ServerDef(id, name, url, url, type, false));
      }
    } catch (Exception ignored) {}
    return out;
  }

  void saveCustomServers(String prefKey, List<ServerDef> list) {
    JSONArray arr = new JSONArray();
    for (ServerDef s : list) {
      try {
        JSONObject o = new JSONObject();
        o.put("id", s.id);
        o.put("name", s.name);
        o.put("url", s.url);
        o.put("type", s.type);
        arr.put(o);
      } catch (Exception ignored) {}
    }
    getSharedPreferences("home", MODE_PRIVATE).edit().putString(prefKey, arr.toString()).apply();
  }

  List<ServerDef> allVisibleMapServers() {
    Set<String> hidden = hiddenServerIds("hidden_map_servers");
    List<ServerDef> list = new ArrayList<>();
    for (ServerDef s : BUILTIN_MAP_SERVERS) {
      if (!hidden.contains(s.id)) list.add(s);
    }
    list.addAll(loadCustomServers("custom_map_servers_json", "url"));
    return list;
  }

  List<ServerDef> allVisibleRouteServers() {
    Set<String> hidden = hiddenServerIds("hidden_route_servers");
    List<ServerDef> list = new ArrayList<>();
    for (ServerDef s : BUILTIN_ROUTE_SERVERS) {
      if (!hidden.contains(s.id)) list.add(s);
    }
    list.addAll(loadCustomServers("custom_route_servers_json", "osrm"));
    return list;
  }

  void fillSettings() {
    LinearLayout col = settingsBody;
    if (col == null) return;
    col.removeAllViews();

    LinearLayout mapServerGroup = new LinearLayout(this);
    mapServerGroup.setOrientation(LinearLayout.VERTICAL);
    List<ServerDef> mapList = allVisibleMapServers();
    TextView mapServerToggle = chip((mapServersExpanded ? "▾  " : "▸  ") + "HARİTA SUNUCULARI (" + mapList.size() + ")");
    mapServerToggle.setOnClickListener(v -> { mapServersExpanded = !mapServersExpanded; fillSettings(); });
    col.addView(mapServerToggle);
    if (mapServersExpanded) {
      TextView serverIntro = text(13, MUTED, "sans-serif");
      serverIntro.setText("Harita katmanı sunucuları. İstediğini seçebilir, ekleyebilir veya silebilirsin.");
      mapServerGroup.addView(serverIntro);
      for (ServerDef s : mapList) {
        addMapServerRow(mapServerGroup, s);
      }

      LinearLayout mapActions = new LinearLayout(this);
      mapActions.setOrientation(LinearLayout.HORIZONTAL);
      LinearLayout.LayoutParams mal = new LinearLayout.LayoutParams(-1, -2);
      mal.topMargin = dp(8);
      TextView addMapBtn = chip("＋ Harita Sunucusu Ekle");
      addMapBtn.setOnClickListener(v -> editServer());
      mapActions.addView(addMapBtn);

      if (!hiddenServerIds("hidden_map_servers").isEmpty()) {
        TextView restoreMapBtn = chip("↺ Silinenleri Geri Getir");
        restoreMapBtn.setOnClickListener(v -> {
          restoreHiddenServers("hidden_map_servers");
          fillSettings();
          Toast.makeText(this, "Gizlenen harita sunucuları geri getirildi", Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams rml = new LinearLayout.LayoutParams(-2, -2);
        rml.leftMargin = dp(8);
        mapActions.addView(restoreMapBtn, rml);
      }
      mapServerGroup.addView(mapActions, mal);
      col.addView(mapServerGroup);
    }

    LinearLayout routeGroup = new LinearLayout(this);
    routeGroup.setOrientation(LinearLayout.VERTICAL);
    List<ServerDef> routeList = allVisibleRouteServers();
    TextView routeToggle = chip((routeServersExpanded ? "▾  " : "▸  ") + "NAVİGASYON / ROTA SUNUCULARI (" + routeList.size() + ")");
    LinearLayout.LayoutParams rtHead = new LinearLayout.LayoutParams(-1, -2);
    rtHead.topMargin = dp(8);
    col.addView(routeToggle, rtHead);
    routeToggle.setOnClickListener(v -> { routeServersExpanded = !routeServersExpanded; fillSettings(); });
    if (routeServersExpanded) {
      TextView routeInfo = text(13, MUTED, "sans-serif");
      routeInfo.setText("Yol tarifi motorları (OSRM, FOSSGIS, Valhalla, BRouter + HTTP yedekler). TEST ile hangisinin çalıştığını anında gör.");
      routeGroup.addView(routeInfo);
      for (ServerDef s : routeList) {
        addRouteServerRow(routeGroup, s);
      }

      LinearLayout routeActions = new LinearLayout(this);
      routeActions.setOrientation(LinearLayout.HORIZONTAL);
      LinearLayout.LayoutParams ral = new LinearLayout.LayoutParams(-1, -2);
      ral.topMargin = dp(8);
      TextView addRouteBtn = chip("＋ Rota Sunucusu Ekle");
      addRouteBtn.setOnClickListener(v -> editCustomRouteServer());
      routeActions.addView(addRouteBtn);

      if (!hiddenServerIds("hidden_route_servers").isEmpty()) {
        TextView restoreRouteBtn = chip("↺ Silinenleri Geri Getir");
        restoreRouteBtn.setOnClickListener(v -> {
          restoreHiddenServers("hidden_route_servers");
          fillSettings();
          Toast.makeText(this, "Silinen rota sunucuları geri getirildi", Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams rrl = new LinearLayout.LayoutParams(-2, -2);
        rrl.leftMargin = dp(8);
        routeActions.addView(restoreRouteBtn, rrl);
      }
      routeGroup.addView(routeActions, ral);
      col.addView(routeGroup);
    }

    settingsHead(col, R.string.settings_units);
    LinearLayout units = new LinearLayout(this);
    TextView km = choice(getString(R.string.units_metric), !mph), mi = choice(getString(R.string.units_imperial), mph);
    km.setOnClickListener(v -> { setMph(false); fillSettings(); });
    mi.setOnClickListener(v -> { setMph(true); fillSettings(); });
    units.addView(km);
    LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(-2, -2);
    ml.leftMargin = dp(10);
    units.addView(mi, ml);
    col.addView(units);

    settingsHead(col, R.string.settings_panel);
    LinearLayout panel = new LinearLayout(this);
    int[] labels = {R.string.panel_auto, R.string.panel_medium, R.string.panel_small, R.string.panel_hidden};
    for (int i = 0; i < PANEL_CHOICES.length; i++) {
      final int v = PANEL_CHOICES[i];
      TextView t = choice(getString(labels[i]), panelSize == v);
      t.setOnClickListener(x -> { setPanelSize(v); fillSettings(); });
      LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-2, -2);
      if (i > 0) pl.leftMargin = dp(10);
      panel.addView(t, pl);
    }
    col.addView(panel);

    settingsHead(col, R.string.settings_offline_maps);
    java.util.List<OfflineMaps.Area> areas = OfflineMaps.load(this);
    if (areas.isEmpty() && dlArea == null) {
      TextView none = text(14, MUTED, "sans-serif");
      none.setText(R.string.offline_none);
      col.addView(none);
    }
    for (final OfflineMaps.Area a : areas) {
      LinearLayout row = new LinearLayout(this);
      row.setGravity(Gravity.CENTER_VERTICAL);
      row.setPadding(0, dp(4), 0, dp(4));
      LinearLayout t = new LinearLayout(this);
      t.setOrientation(LinearLayout.VERTICAL);
      TextView n = text(16, TXT, "sans-serif-medium");
      n.setText(a.name);
      n.setSingleLine(true);
      n.setEllipsize(TextUtils.TruncateAt.END);
      t.addView(n);
      TextView d = text(13, MUTED, "sans-serif");
      d.setText(getString(R.string.offline_area_info, android.text.format.Formatter.formatShortFileSize(this, a.file(this).length()),
          detailName(a.maxZoom), a.source.equals(tiles().name()) ? "" : " · " + getString(R.string.offline_other_server)));
      t.addView(d);
      row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
      TextView show = text(15, TXT, "sans-serif-medium");
      show.setText(R.string.offline_show);
      show.setPadding(dp(14), dp(10), dp(14), dp(10));
      show.setOnClickListener(v -> {
        if (settingsDlg != null) settingsDlg.dismiss();
        following = false;
        map.zoomToBoundingBox(new BoundingBox(a.north, a.east, a.south, a.west), true, dp(30));
      });
      row.addView(show);
      TextView rm = text(15, 0xFFFDA4AF, "sans-serif-medium");
      rm.setText(R.string.offline_delete);
      rm.setPadding(dp(14), dp(10), 0, dp(10));
      rm.setOnClickListener(v -> new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
          .setMessage(getString(R.string.offline_delete_confirm, a.name))
          .setPositiveButton(R.string.offline_delete, (x, w) -> { OfflineMaps.remove(this, a); reloadTiles(); fillSettings(); })
          .setNegativeButton(R.string.cancel, null).show());
      row.addView(rm);
      col.addView(row);
    }
    if (dlArea != null) {
      TextView p = text(14, TXT, "sans-serif");
      p.setText(dlChip.getText());
      col.addView(p);
    } else {
      TextView add = chip(getString(R.string.offline_choose_area));
      add.setOnClickListener(v -> { if (settingsDlg != null) settingsDlg.dismiss(); startAreaPicker(); });
      LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(-2, -2);
      al.topMargin = dp(10);
      col.addView(add, al);
    }

    settingsHead(col, R.string.settings_streets);
    TextView sh = text(14, MUTED, "sans-serif");
    sh.setText(R.string.settings_streets_hint);
    col.addView(sh);
    TextView imp = chip(getString(R.string.settings_streets_import));
    imp.setOnClickListener(v -> { if (settingsDlg != null) settingsDlg.dismiss(); pickStreets(); });
    LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(-2, -2);
    il.topMargin = dp(10);
    col.addView(imp, il);
  }

  void editCustomRouteServer() {
    LinearLayout box = new LinearLayout(this);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setPadding(dp(24), dp(8), dp(24), 0);
    final EditText nameEd = new EditText(this);
    nameEd.setSingleLine(true);
    nameEd.setHint("Sunucu adı (ör: Özel OSRM Türkiye)");
    box.addView(nameEd);

    final EditText urlEd = new EditText(this);
    urlEd.setSingleLine(true);
    urlEd.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
    urlEd.setHint("https://router.project-osrm.org/route/v1/driving/");
    box.addView(urlEd);

    new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle("Yeni Rota Sunucusu Ekle")
        .setView(box)
        .setPositiveButton(R.string.save, (d, w) -> {
          String u = urlEd.getText().toString().trim();
          String n = nameEd.getText().toString().trim();
          if (!u.matches("(?i)https?://.+")) {
            Toast.makeText(this, "Geçerli bir http/https adresi girin", Toast.LENGTH_LONG).show();
            return;
          }
          String type = u.contains("valhalla") ? "valhalla" : (u.contains("brouter") ? "brouter" : "osrm");
          if ("osrm".equals(type) && !u.endsWith("/")) u = u + "/";
          String id = "custom_r_" + System.currentTimeMillis();
          List<ServerDef> list = loadCustomServers("custom_route_servers_json", "osrm");
          list.add(new ServerDef(id, n.isEmpty() ? "Özel Rota Sunucusu" : n, u, u, type, false));
          saveCustomServers("custom_route_servers_json", list);
          getSharedPreferences("home", MODE_PRIVATE).edit().putString("route_provider", id).apply();
          fillSettings();
          Toast.makeText(this, "Rota sunucusu eklendi ve seçildi", Toast.LENGTH_SHORT).show();
        })
        .setNegativeButton(R.string.cancel, null)
        .show();
  }

  void deleteRouteServer(ServerDef s) {
    SharedPreferences sp = getSharedPreferences("home", MODE_PRIVATE);
    if (s.builtin) {
      if ("auto".equals(s.id)) {
        Toast.makeText(this, "Otomatik modu silinemez", Toast.LENGTH_SHORT).show();
        return;
      }
      hideServerId("hidden_route_servers", s.id);
    } else {
      List<ServerDef> list = loadCustomServers("custom_route_servers_json", "osrm");
      for (int i = 0; i < list.size(); i++) {
        if (list.get(i).id.equals(s.id)) { list.remove(i); break; }
      }
      saveCustomServers("custom_route_servers_json", list);
    }
    if (s.id.equals(sp.getString("route_provider", "auto"))) {
      sp.edit().putString("route_provider", "auto").apply();
    }
    fillSettings();
    Toast.makeText(this, s.name + " silindi", Toast.LENGTH_SHORT).show();
  }

  void deleteMapServer(ServerDef s) {
    SharedPreferences sp = getSharedPreferences("home", MODE_PRIVATE);
    if (s.builtin) {
      if ("osm".equals(s.id)) {
        Toast.makeText(this, "Varsayılan OpenStreetMap silinemez", Toast.LENGTH_SHORT).show();
        return;
      }
      hideServerId("hidden_map_servers", s.id);
    } else {
      List<ServerDef> list = loadCustomServers("custom_map_servers_json", "url");
      for (int i = 0; i < list.size(); i++) {
        if (list.get(i).id.equals(s.id)) { list.remove(i); break; }
      }
      saveCustomServers("custom_map_servers_json", list);
    }
    if (s.id.equals(selectedMapServer())) {
      sp.edit().putString("tile_server", "osm").putString("tile_url", "").apply();
      reloadTiles();
    }
    fillSettings();
    Toast.makeText(this, s.name + " silindi", Toast.LENGTH_SHORT).show();
  }

  String selectedMapServer() {
    return getSharedPreferences("home", MODE_PRIVATE).getString("tile_server", "osm");
  }

  ServerDef findRouteServerById(String id) {
    for (ServerDef s : allVisibleRouteServers()) {
      if (s.id.equals(id)) return s;
    }
    for (ServerDef s : BUILTIN_ROUTE_SERVERS) {
      if (s.id.equals(id)) return s;
    }
    return BUILTIN_ROUTE_SERVERS.get(0);
  }

  void addRouteServerRow(LinearLayout parent, final ServerDef s) {
    String pref = getSharedPreferences("home", MODE_PRIVATE).getString("route_provider", "auto");
    boolean selected = pref.equals(s.id);
    LinearLayout row = new LinearLayout(this);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(dp(10), dp(8), dp(6), dp(8));
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(selected ? 0x3322C55E : 0x221E293B);
    bg.setCornerRadius(dp(12));
    bg.setStroke(dp(1), selected ? 0xAA22C55E : 0x335B7188);
    row.setBackground(bg);

    LinearLayout names = new LinearLayout(this);
    names.setOrientation(LinearLayout.VERTICAL);
    TextView title = text(15, selected ? 0xFF86EFAC : TXT, "sans-serif-medium");
    title.setText((selected ? "●  " : "○  ") + s.name);
    TextView sub = text(11, MUTED, "sans-serif");
    sub.setText(s.desc);
    sub.setSingleLine(true);
    sub.setEllipsize(TextUtils.TruncateAt.END);
    names.addView(title);
    names.addView(sub);
    row.addView(names, new LinearLayout.LayoutParams(0, -2, 1f));

    TextView test = chip("TEST");
    TextView status = text(12, MUTED, "sans-serif-medium");
    status.setText("● ?");
    LinearLayout right = new LinearLayout(this);
    right.setGravity(Gravity.CENTER_VERTICAL);
    right.setOrientation(LinearLayout.VERTICAL);
    right.addView(test);
    right.addView(status);
    row.addView(right);

    if (!"auto".equals(s.id)) {
      TextView del = text(14, 0xFFFDA4AF, "sans-serif-medium");
      del.setText("🗑 Sil");
      del.setPadding(dp(10), dp(8), dp(8), dp(8));
      del.setOnClickListener(v -> deleteRouteServer(s));
      LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-2, -2);
      dlp.leftMargin = dp(6);
      row.addView(del, dlp);
    }

    row.setOnClickListener(v -> {
      getSharedPreferences("home", MODE_PRIVATE).edit().putString("route_provider", s.id).apply();
      fillSettings();
      Toast.makeText(this, s.name + " seçildi", Toast.LENGTH_SHORT).show();
    });

    test.setOnClickListener(v -> {
      test.setEnabled(false);
      status.setTextColor(0xFFFFD166);
      status.setText("● Kontrol...");
      new Thread(() -> {
        boolean ok = testRouteProviderConnection(s);
        runOnUiThread(() -> {
          test.setEnabled(true);
          status.setText(ok ? "● ÇALIŞIYOR" : "● BAĞLANTI YOK");
          status.setTextColor(ok ? 0xFF22C55E : 0xFFEF4444);
        });
      }).start();
    });

    LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
    rp.topMargin = dp(7);
    parent.addView(row, rp);
  }

  boolean testRouteProviderConnection(ServerDef s) {
    GeoPoint a = new GeoPoint(39.9208, 32.8541);
    GeoPoint b = new GeoPoint(39.9255, 32.8662);
    if ("auto".equals(s.type)) {
      for (ServerDef cand : allVisibleRouteServers()) {
        if ("auto".equals(cand.type)) continue;
        if (testRouteProviderConnection(cand)) return true;
      }
      return false;
    }
    if ("osrm".equals(s.type)) {
      String base = s.url.endsWith("/") ? s.url : (s.url + "/");
      return probeOsrmUrl(base + "32.8541,39.9208;32.8662,39.9255?overview=false");
    }
    if ("valhalla".equals(s.type)) {
      return tryValhallaUrl(s.url, a, b, new ArrayList<>(), new ArrayList<>());
    }
    if ("brouter".equals(s.type)) {
      return tryBrouterUrl(s.url, a, b, new ArrayList<>(), new ArrayList<>());
    }
    return false;
  }

  boolean probeOsrmUrl(String urlStr) {
    HttpURLConnection c = null;
    try {
      c = (HttpURLConnection) new URL(urlStr).openConnection();
      c.setConnectTimeout(6000);
      c.setReadTimeout(6500);
      c.setRequestProperty("User-Agent", USER_AGENT);
      c.setRequestProperty("Connection", "close");
      if (c.getResponseCode() != 200) return false;
      String body;
      try (InputStream in = c.getInputStream(); Scanner sc = new Scanner(in, "UTF-8").useDelimiter("\\A")) {
        body = sc.hasNext() ? sc.next() : "";
      }
      JSONObject j = new JSONObject(body);
      JSONArray routes = j.optJSONArray("routes");
      return "Ok".equalsIgnoreCase(j.optString("code")) && routes != null && routes.length() > 0;
    } catch (Exception ignored) {
      return false;
    } finally {
      if (c != null) c.disconnect();
    }
  }

  void addMapServerRow(LinearLayout parent, final ServerDef s) {
    boolean selected = selectedMapServer().equals(s.id);
    LinearLayout row = new LinearLayout(this);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(dp(10), dp(8), dp(6), dp(8));
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(selected ? 0x3322C55E : 0x221E293B);
    bg.setCornerRadius(dp(12));
    bg.setStroke(dp(1), selected ? 0xAA22C55E : 0x335B7188);
    row.setBackground(bg);

    LinearLayout names = new LinearLayout(this);
    names.setOrientation(LinearLayout.VERTICAL);
    TextView title = text(15, selected ? 0xFF86EFAC : TXT, "sans-serif-medium");
    title.setText((selected ? "●  " : "○  ") + s.name);
    TextView sub = text(11, MUTED, "sans-serif");
    sub.setText(s.desc);
    sub.setSingleLine(true);
    sub.setEllipsize(TextUtils.TruncateAt.END);
    names.addView(title);
    names.addView(sub);
    row.addView(names, new LinearLayout.LayoutParams(0, -2, 1f));

    TextView test = chip("TEST");
    TextView status = text(12, MUTED, "sans-serif-medium");
    status.setText("● ?");
    LinearLayout right = new LinearLayout(this);
    right.setGravity(Gravity.CENTER_VERTICAL);
    right.setOrientation(LinearLayout.VERTICAL);
    right.addView(test);
    right.addView(status);
    row.addView(right);

    if (!"osm".equals(s.id)) {
      TextView del = text(14, 0xFFFDA4AF, "sans-serif-medium");
      del.setText("🗑 Sil");
      del.setPadding(dp(10), dp(8), dp(8), dp(8));
      del.setOnClickListener(v -> deleteMapServer(s));
      LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-2, -2);
      dlp.leftMargin = dp(6);
      row.addView(del, dlp);
    }

    row.setOnClickListener(v -> {
      getSharedPreferences("home", MODE_PRIVATE).edit()
          .putString("tile_server", s.id)
          .putString("tile_url", s.builtin ? "" : s.url)
          .apply();
      reloadTiles();
      fillSettings();
      Toast.makeText(this, s.name + " seçildi", Toast.LENGTH_SHORT).show();
    });

    final String testTileUrl = s.builtin
        ? s.url
        : s.url.replace("{z}", "3").replace("{x}", "4").replace("{y}", "3").replace("{s}", "a");
    test.setOnClickListener(v -> {
      test.setEnabled(false);
      status.setTextColor(0xFFFFD166);
      status.setText("● Kontrol...");
      new Thread(() -> {
        boolean ok = false;
        HttpURLConnection c = null;
        try {
          c = (HttpURLConnection) new URL(testTileUrl).openConnection();
          c.setConnectTimeout(6500);
          c.setReadTimeout(6500);
          c.setRequestProperty("User-Agent", USER_AGENT);
          c.setRequestProperty("Accept", "image/avif,image/webp,image/png,image/*,*/*;q=0.8");
          c.setRequestProperty("Connection", "close");
          c.connect();
          int code = c.getResponseCode();
          String type = c.getContentType();
          ok = code == 200 && type != null && type.toLowerCase(Locale.ROOT).contains("image");
          if (ok) { InputStream in = c.getInputStream(); byte[] b = new byte[128]; int n = in.read(b); in.close(); ok = n > 0; }
        } catch (Exception ignored) { ok = false; }
        finally { if (c != null) c.disconnect(); }
        final boolean result = ok;
        runOnUiThread(() -> {
          test.setEnabled(true);
          status.setText(result ? "● ÇALIŞIYOR" : "● BAĞLANTI YOK");
          status.setTextColor(result ? 0xFF22C55E : 0xFFEF4444);
        });
      }).start();
    });
    LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
    rp.topMargin = dp(7);
    parent.addView(row, rp);
  }

  void editServer() {
    LinearLayout box = new LinearLayout(this);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setPadding(dp(24), dp(8), dp(24), 0);
    final EditText nameEd = new EditText(this);
    nameEd.setSingleLine(true);
    nameEd.setHint("Harita adı (ör: Özel Harita)");
    box.addView(nameEd);

    final EditText e = new EditText(this);
    e.setSingleLine(true);
    e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
    e.setHint("https://tile.example.com/{z}/{x}/{y}.png");
    box.addView(e);

    AlertDialog d = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle("Yeni Harita Sunucusu Ekle")
        .setMessage(R.string.server_help)
        .setView(box)
        .setPositiveButton(R.string.save, (x, w) -> {
          String u = e.getText().toString().trim();
          String n = nameEd.getText().toString().trim();
          if (u.isEmpty() || !u.matches("(?i)https?://.+") || !u.contains("{z}") || !u.contains("{x}") || !u.contains("{y}")) {
            Toast.makeText(this, R.string.server_invalid, Toast.LENGTH_LONG).show();
            return;
          }
          String id = "custom_m_" + System.currentTimeMillis();
          List<ServerDef> list = loadCustomServers("custom_map_servers_json", "url");
          list.add(new ServerDef(id, n.isEmpty() ? "Özel Harita" : n, u, u, "url", false));
          saveCustomServers("custom_map_servers_json", list);
          getSharedPreferences("home", MODE_PRIVATE).edit()
              .putString("tile_server", id)
              .putString("tile_url", u)
              .apply();
          reloadTiles();
          fillSettings();
          Toast.makeText(this, "Harita sunucusu eklendi", Toast.LENGTH_SHORT).show();
        })
        .setNegativeButton(R.string.cancel, null)
        .create();
    d.show();
  }

  String detailName(int zoom) {
    int[] names = {R.string.detail_low, R.string.detail_medium, R.string.detail_high, R.string.detail_max};
    for (int i = 0; i < OfflineMaps.DETAIL.length; i++) if (OfflineMaps.DETAIL[i] == zoom) return getString(names[i]);
    return "z" + zoom;
  }

  FrameLayout areaBox;
  AreaFrame areaFrame;
  TextView areaInfo, areaDetail, areaGo;
  EditText areaSearch;
  String areaName;
  boolean areaOk;
  MapListener areaListener;
  final Runnable areaUpdate = this::updateArea;

  class AreaFrame extends View {
    final Paint dim = new Paint(), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Rect r = new Rect();
    AreaFrame(Context c) {
      super(c);
      dim.setColor(0x8C000000);
      line.setColor(Color.WHITE);
      line.setStyle(Paint.Style.STROKE);
      line.setStrokeWidth(dp(3));
    }
    Rect hole() {
      r.set(dp(30), dp(88), getWidth() - dp(30), getHeight() - dp(150));
      return r;
    }
    @Override protected void onDraw(Canvas c) {
      Rect h = hole();
      int w = getWidth(), ht = getHeight();
      c.drawRect(0, 0, w, h.top, dim);
      c.drawRect(0, h.bottom, w, ht, dim);
      c.drawRect(0, h.top, h.left, h.bottom, dim);
      c.drawRect(h.right, h.top, w, h.bottom, dim);
      c.drawRoundRect(h.left, h.top, h.right, h.bottom, dp(6), dp(6), line);
    }
  }

  void startAreaPicker() {
    if (areaBox != null || dlArea != null) return;
    showPage(0);
    following = false;
    if (rotAnim != null) rotAnim.cancel();
    map.setMapOrientation(0);
    map.setMapCenterOffset(0, 0);
    if (map.getZoomLevelDouble() > 13 || map.getZoomLevelDouble() < 9) map.getController().setZoom(12.0);
    for (View v : new View[]{speedBox, recenterBtn, gearBtn, streetBar, dotsBar}) v.setVisibility(View.GONE);
    areaName = null;

    areaBox = new FrameLayout(this);
    areaFrame = new AreaFrame(this);
    areaBox.addView(areaFrame, new FrameLayout.LayoutParams(-1, -1));

    LinearLayout top = new LinearLayout(this);
    top.setGravity(Gravity.CENTER_VERTICAL);
    areaSearch = new EditText(this);
    areaSearch.setSingleLine(true);
    areaSearch.setHint(R.string.area_search_hint);
    areaSearch.setTextColor(0xFF0F172A);
    areaSearch.setHintTextColor(0xFF64748B);
    areaSearch.setTextSize(17);
    areaSearch.setPadding(dp(18), 0, dp(18), 0);
    areaSearch.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
    GradientDrawable sbg = new GradientDrawable();
    sbg.setColor(0xF7FFFFFF);
    sbg.setCornerRadius(dp(16));
    areaSearch.setBackground(sbg);
    areaSearch.setOnEditorActionListener((v, id, ev) -> { searchArea(); return true; });
    top.addView(areaSearch, new LinearLayout.LayoutParams(0, dp(52), 1));
    TextView find = chip(getString(R.string.area_search));
    find.setGravity(Gravity.CENTER);
    find.setOnClickListener(v -> searchArea());
    GradientDrawable fbg = new GradientDrawable();
    fbg.setColor(0xE6111827);
    fbg.setCornerRadius(dp(16));
    find.setBackground(fbg);
    LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(-2, dp(52));
    fl.leftMargin = dp(10);
    top.addView(find, fl);
    FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
    tl.setMargins(dp(14), dp(20), dp(14), 0);
    areaBox.addView(top, tl);

    LinearLayout card = new LinearLayout(this);
    card.setOrientation(LinearLayout.VERTICAL);
    card.setPadding(dp(20), dp(12), dp(12), dp(12));
    GradientDrawable cb = new GradientDrawable();
    cb.setColor(0xF7FFFFFF);
    cb.setCornerRadius(dp(22));
    card.setBackground(cb);
    card.setElevation(dp(6));
    card.setClickable(true);
    TextView head = text(11, 0xFF64748B, "sans-serif-medium");
    head.setLetterSpacing(0.12f);
    head.setText(R.string.area_title);
    card.addView(head);
    areaInfo = text(15, 0xFF0F172A, "sans-serif-medium");
    areaInfo.setMaxLines(2);
    card.addView(areaInfo);
    LinearLayout btns = new LinearLayout(this);
    btns.setGravity(Gravity.CENTER_VERTICAL);
    btns.setPadding(0, dp(8), 0, 0);
    areaDetail = lightChip("");
    areaDetail.setOnClickListener(v -> {
      int i = detailIndex();
      getSharedPreferences("home", MODE_PRIVATE).edit().putInt("offline_detail", (i + 1) % OfflineMaps.DETAIL.length).apply();
      updateArea();
    });
    btns.addView(areaDetail);
    btns.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
    TextView cancel = lightChip(getString(R.string.cancel));
    cancel.setOnClickListener(v -> closeAreaPicker());
    btns.addView(cancel);
    areaGo = text(16, Color.WHITE, "sans-serif-medium");
    areaGo.setText(R.string.area_download);
    areaGo.setGravity(Gravity.CENTER);
    areaGo.setPadding(dp(20), 0, dp(20), 0);
    GradientDrawable gb = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFF0284C7, 0xFF2563EB});
    gb.setCornerRadius(dp(14));
    areaGo.setBackground(gb);
    areaGo.setOnClickListener(v -> { if (areaOk) askAreaName(); });
    press(areaGo);
    LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-2, dp(46));
    gl.leftMargin = dp(10);
    btns.addView(areaGo, gl);
    card.addView(btns);
    FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
    cl.setMargins(dp(14), 0, dp(14), dp(14));
    areaBox.addView(card, cl);

    mapBox.addView(areaBox, new FrameLayout.LayoutParams(-1, -1));
    areaListener = new MapListener() {
      @Override public boolean onScroll(ScrollEvent e) { ui.removeCallbacks(areaUpdate); ui.postDelayed(areaUpdate, 150); return false; }
      @Override public boolean onZoom(ZoomEvent e) { ui.removeCallbacks(areaUpdate); ui.postDelayed(areaUpdate, 150); return false; }
    };
    map.addMapListener(areaListener);
    areaBox.post(this::updateArea);
  }

  TextView lightChip(String label) {
    TextView t = text(15, 0xFF0F172A, "sans-serif-medium");
    t.setText(label);
    t.setGravity(Gravity.CENTER_VERTICAL);
    t.setPadding(dp(16), dp(11), dp(16), dp(11));
    GradientDrawable g = new GradientDrawable();
    g.setColor(0xFFE2E8F0);
    g.setCornerRadius(dp(14));
    t.setBackground(g);
    press(t);
    return t;
  }

  void closeAreaPicker() {
    if (areaBox == null) return;
    hideKeyboard();
    ui.removeCallbacks(areaUpdate);
    map.removeMapListener(areaListener);
    mapBox.removeView(areaBox);
    areaBox = null;
    for (View v : new View[]{speedBox, recenterBtn, gearBtn, streetBar, dotsBar}) v.setVisibility(View.VISIBLE);
    map.setMapCenterOffset(0, mapOffsetY);
    following = true;
    if (lastLoc != null) { map.getController().setZoom(16.5); map.getController().setCenter(new GeoPoint(lastLoc)); }
    if (headingOk) rotateMap(-heading);
  }

  void hideKeyboard() {
    try {
      ((android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(mapBox.getWindowToken(), 0);
    } catch (Exception ignored) {}
  }

  int detailIndex() {
    int i = getSharedPreferences("home", MODE_PRIVATE).getInt("offline_detail", 1);
    return i < 0 || i >= OfflineMaps.DETAIL.length ? 1 : i;
  }

  BoundingBox areaBounds() {
    Rect h = areaFrame.hole();
    org.osmdroid.api.IGeoPoint a = map.getProjection().fromPixels(h.left, h.top), b = map.getProjection().fromPixels(h.right, h.bottom);
    return new BoundingBox(a.getLatitude(), b.getLongitude(), b.getLatitude(), a.getLongitude());
  }

  void updateArea() {
    if (areaBox == null || areaFrame.getWidth() == 0) return;
    int zmax = OfflineMaps.DETAIL[detailIndex()];
    areaDetail.setText(getString(R.string.area_detail, detailName(zmax)));
    BoundingBox bb = areaBounds();
    long total = OfflineMaps.tileCount(bb.getLatNorth(), bb.getLatSouth(), bb.getLonEast(), bb.getLonWest(), OfflineMaps.MIN_ZOOM, zmax);
    long detail = OfflineMaps.tileCount(bb.getLatNorth(), bb.getLatSouth(), bb.getLonEast(), bb.getLonWest(), OfflineMaps.OSM_DETAIL_ZOOM, zmax);
    boolean osm = tileUrl().isEmpty();
    areaOk = false;
    if (osm && detail > OfflineMaps.OSM_MAX_DETAIL_TILES * 3) {
      areaInfo.setTextColor(0xFFE11D48);
      areaInfo.setText(R.string.area_osm_limit);
    } else if (total > OfflineMaps.MAX_TILES) {
      areaInfo.setTextColor(0xFFE11D48);
      areaInfo.setText(R.string.area_too_big);
    } else {
      areaOk = true;
      areaInfo.setTextColor(0xFF0F172A);
      areaInfo.setText(getString(R.string.area_size, String.format(Locale.getDefault(), "%,d", total),
          android.text.format.Formatter.formatShortFileSize(this, total * OfflineMaps.AVG_TILE_BYTES)));
    }
    areaGo.setAlpha(areaOk ? 1f : 0.4f);
  }

  void searchArea() {
    final String q = areaSearch.getText().toString().trim();
    if (q.isEmpty()) return;
    hideKeyboard();
    new Thread(() -> {
      String name = null;
      BoundingBox bb = null;
      try {
        URL u = new URL("https://nominatim.openstreetmap.org/search?format=jsonv2&limit=1&accept-language="
            + Locale.getDefault().toLanguageTag() + "&q=" + java.net.URLEncoder.encode(q, "UTF-8"));
        HttpURLConnection c = (HttpURLConnection) u.openConnection();
        c.setRequestProperty("User-Agent", USER_AGENT);
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        String body;
        try (InputStream in = c.getInputStream(); Scanner sc = new Scanner(in, "UTF-8").useDelimiter("\\A")) { body = sc.hasNext() ? sc.next() : "[]"; }
        JSONArray a = new JSONArray(body);
        if (a.length() > 0) {
          JSONObject o = a.getJSONObject(0);
          JSONArray b = o.getJSONArray("boundingbox");
          bb = new BoundingBox(b.getDouble(1), b.getDouble(3), b.getDouble(0), b.getDouble(2));
          name = o.optString("name", "");
          if (name.isEmpty()) name = o.optString("display_name", q).split(",")[0];
        }
      } catch (Exception ignored) {}
      final BoundingBox fb = bb;
      final String fn = name;
      ui.post(() -> {
        if (areaBox == null) return;
        if (fb == null) { Toast.makeText(this, R.string.area_not_found, Toast.LENGTH_LONG).show(); return; }
        areaName = fn;
        double pad = 0.02;
        double dl = (fb.getLatNorth() - fb.getLatSouth()) * pad, dn = (fb.getLonEast() - fb.getLonWest()) * pad;
        map.zoomToBoundingBox(new BoundingBox(fb.getLatNorth() + dl, fb.getLonEast() + dn, fb.getLatSouth() - dl, fb.getLonWest() - dn), true, dp(160));
      });
    }).start();
  }

  void askAreaName() {
    final EditText e = new EditText(this);
    e.setSingleLine(true);
    e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
    e.setHint(R.string.area_name_hint);
    e.setText(areaName != null ? areaName : "");
    FrameLayout f = new FrameLayout(this);
    f.setPadding(dp(24), dp(8), dp(24), 0);
    f.addView(e);
    AlertDialog d = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle(R.string.area_name_title)
        .setView(f)
        .setPositiveButton(R.string.area_download, (x, w) -> {
          String n = e.getText().toString().trim();
          startDownload(areaBounds(), OfflineMaps.DETAIL[detailIndex()], n.isEmpty() ? getString(R.string.area_default_name, OfflineMaps.load(this).size() + 1) : n);
          closeAreaPicker();
        })
        .setNegativeButton(R.string.cancel, null)
        .create();
    d.setOnDismissListener(x -> immersive());
    d.show();
  }

  OfflineMaps.Area dlArea;
  CacheManager dlManager;
  SqliteArchiveTileWriter dlWriter;
  TextView dlChip;
  int dlTotal;

  void startDownload(BoundingBox bb, int zmax, String name) {
    if (dlArea != null) return;
    final OfflineMaps.Area a = new OfflineMaps.Area();
    a.id = Long.toString(System.currentTimeMillis(), 36);
    a.name = name;
    a.north = bb.getLatNorth();
    a.south = bb.getLatSouth();
    a.east = bb.getLonEast();
    a.west = bb.getLonWest();
    a.maxZoom = zmax;
    OnlineTileSourceBase src = tiles();
    a.source = src.name();
    try {
      dlWriter = new SqliteArchiveTileWriter(a.file(this).getPath());
      dlManager = new CacheManager(src, dlWriter, OfflineMaps.MIN_ZOOM, zmax);
    } catch (Exception e) {
      if (dlWriter != null) dlWriter.onDetach();
      dlWriter = null;
      a.file(this).delete();
      Toast.makeText(this, R.string.offline_failed, Toast.LENGTH_LONG).show();
      return;
    }
    dlArea = a;
    dlTotal = 0;
    dlProgress(0);
    dlChip.setVisibility(View.VISIBLE);
    final CacheManager mgr = dlManager;
    dlManager.downloadAreaAsyncNoUI(getApplicationContext(), bb, OfflineMaps.MIN_ZOOM, zmax, new CacheManager.CacheManagerCallback() {
      @Override public void onTaskComplete() { if (dlManager == mgr) finishDownload(0); }
      @Override public void onTaskFailed(int errors) { if (dlManager == mgr) finishDownload(errors); }
      @Override public void updateProgress(int progress, int zoom, int zmin, int zmax2) { if (dlManager == mgr) dlProgress(progress); }
      @Override public void downloadStarted() {}
      @Override public void setPossibleTilesInArea(int total) { dlTotal = total; }
    });
  }

  void dlProgress(int done) {
    int pct = dlTotal > 0 ? Math.min(100, done * 100 / dlTotal) : 0;
    dlChip.setText(getString(R.string.offline_downloading, dlArea.name, pct));
  }

  void finishDownload(int errors) {
    OfflineMaps.Area a = dlArea;
    if (dlWriter != null) dlWriter.onDetach();
    dlWriter = null;
    dlManager = null;
    dlArea = null;
    dlChip.setVisibility(View.GONE);
    if (a == null) return;
    if (dlTotal > 0 && errors >= dlTotal) {
      a.file(this).delete();
      Toast.makeText(this, R.string.offline_failed, Toast.LENGTH_LONG).show();
    } else {
      a.tiles = dlTotal - errors;
      OfflineMaps.add(this, a);
      reloadTiles();
      Toast.makeText(this, errors > 0 ? getString(R.string.offline_partial, a.name, errors) : getString(R.string.offline_done, a.name), Toast.LENGTH_LONG).show();
    }
    fillSettings();
  }

  void confirmCancelDownload() {
    if (dlArea == null) return;
    new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setMessage(getString(R.string.offline_cancel_confirm, dlArea.name))
        .setPositiveButton(R.string.offline_stop, (x, w) -> cancelDownload())
        .setNegativeButton(R.string.offline_keep, null)
        .show();
  }

  void cancelDownload() {
    if (dlManager == null) return;
    final OfflineMaps.Area a = dlArea;
    final SqliteArchiveTileWriter w = dlWriter;
    dlManager.cancelAllJobs();
    dlManager = null;
    dlWriter = null;
    dlArea = null;
    dlChip.setVisibility(View.GONE);
    ui.postDelayed(() -> { try { w.onDetach(); } catch (Exception ignored) {} a.file(this).delete(); new File(a.file(this).getPath() + "-journal").delete(); }, 3000);
  }

  void settingsHead(LinearLayout col, int res) {
    TextView h = text(12, MUTED, "sans-serif-medium");
    h.setLetterSpacing(0.12f);
    h.setText(res);
    h.setPadding(0, dp(col.getChildCount() == 0 ? 8 : 22), 0, dp(8));
    col.addView(h);
  }

  TextView choice(String label, boolean on) {
    TextView t = chip(label);
    GradientDrawable g = new GradientDrawable();
    g.setColor(on ? 0xFF0284C7 : 0xCC1E293B);
    g.setStroke(1, on ? 0xFF38BDF8 : 0x3894A3B8);
    g.setCornerRadius(dp(14));
    t.setBackground(g);
    return t;
  }

  void updateClock() {
    Date now = new Date();
    Locale loc = Locale.getDefault();
    setIfChanged(clock, new SimpleDateFormat(DateFormat.is24HourFormat(this) ? "HH:mm" : "h:mm", loc).format(now));
    if (datePattern == null) datePattern = DateFormat.getBestDateTimePattern(loc, "EEEddMM");
    setIfChanged(dockTemp, new SimpleDateFormat(datePattern, loc).format(now).replace(".", "").replace(",", "").toUpperCase(loc));
    boolean n = isNight();
    if (roadView != null) roadView.setHeadlightGlow(n);
    if (n != dark) {
      dark = n;
      if (map != null && tileUrl().isEmpty()) map.setTileSource(tiles());
      applyNight();
    }
  }

  String datePattern;

  boolean isNight() {
    if (driveNightTestOverride == 0) return false;
    if (driveNightTestOverride == 1) return true;
    int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
    return h >= 18 || h < 6;
  }

  OnlineTileSourceBase tiles() {
    String url = tileUrl();
    if (!url.isEmpty()) return new UrlTiles(url);
    String id = selectedMapServer();
    if ("esri".equals(id)) {
      return new OnlineTileSourceBase("esri-world-street", 3, 19, 256, "", new String[]{"https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/"}, "Tiles © Esri") {
        @Override public String getTileURLString(long index) {
          return "https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/" + MapTileIndex.getZoom(index) + "/" + MapTileIndex.getY(index) + "/" + MapTileIndex.getX(index);
        }
      };
    }
    if ("esri_sat".equals(id)) {
      return new OnlineTileSourceBase("esri-world-imagery", 3, 19, 256, "", new String[]{"https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/"}, "Tiles © Esri") {
        @Override public String getTileURLString(long index) {
          return "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/" + MapTileIndex.getZoom(index) + "/" + MapTileIndex.getY(index) + "/" + MapTileIndex.getX(index);
        }
      };
    }
    if ("esri_topo".equals(id)) {
      return new OnlineTileSourceBase("esri-world-topo", 3, 19, 256, "", new String[]{"https://server.arcgisonline.com/ArcGIS/rest/services/World_Topo_Map/MapServer/tile/"}, "Tiles © Esri") {
        @Override public String getTileURLString(long index) {
          return "https://server.arcgisonline.com/ArcGIS/rest/services/World_Topo_Map/MapServer/tile/" + MapTileIndex.getZoom(index) + "/" + MapTileIndex.getY(index) + "/" + MapTileIndex.getX(index);
        }
      };
    }
    if ("carto_voyager".equals(id)) {
      return new XYTileSource("carto-voyager", 3, 19, 256, ".png",
          new String[]{"https://a.basemaps.cartocdn.com/rastertiles/voyager/", "https://b.basemaps.cartocdn.com/rastertiles/voyager/", "https://c.basemaps.cartocdn.com/rastertiles/voyager/"},
          "© OpenStreetMap contributors © CARTO");
    }
    if ("carto_light".equals(id)) {
      return new XYTileSource("carto-light", 3, 19, 256, ".png",
          new String[]{"https://a.basemaps.cartocdn.com/light_all/", "https://b.basemaps.cartocdn.com/light_all/", "https://c.basemaps.cartocdn.com/light_all/"},
          "© OpenStreetMap contributors © CARTO");
    }
    if ("carto_dark".equals(id)) {
      return new XYTileSource("carto-dark", 3, 19, 256, ".png",
          new String[]{"https://a.basemaps.cartocdn.com/dark_all/", "https://b.basemaps.cartocdn.com/dark_all/", "https://c.basemaps.cartocdn.com/dark_all/"},
          "© OpenStreetMap contributors © CARTO");
    }
    if ("topo".equals(id)) {
      return new XYTileSource("opentopomap", 3, 17, 256, ".png",
          new String[]{"https://a.tile.opentopomap.org/", "https://b.tile.opentopomap.org/", "https://c.tile.opentopomap.org/"},
          "© OpenStreetMap contributors, SRTM");
    }
    if ("hot".equals(id)) {
      return new XYTileSource("osm-hot", 3, 19, 256, ".png",
          new String[]{"https://a.tile.openstreetmap.fr/hot/", "https://b.tile.openstreetmap.fr/hot/", "https://c.tile.openstreetmap.fr/hot/"},
          "© OpenStreetMap contributors · HOT");
    }
    if ("cyclosm".equals(id)) {
      return new XYTileSource("cyclosm", 3, 20, 256, ".png",
          new String[]{"https://a.tile-cyclosm.openstreetmap.fr/cyclosm/", "https://b.tile-cyclosm.openstreetmap.fr/cyclosm/", "https://c.tile-cyclosm.openstreetmap.fr/cyclosm/"},
          "© CyclOSM · OpenStreetMap contributors");
    }
    if ("wikimedia".equals(id)) {
      return new XYTileSource("wikimedia", 3, 19, 256, ".png",
          new String[]{"https://maps.wikimedia.org/osm-intl/"},
          "© Wikimedia · OpenStreetMap contributors");
    }
    if ("memomaps".equals(id)) {
      return new XYTileSource("memomaps", 3, 18, 256, ".png",
          new String[]{"https://tileserver.memomaps.de/tilegen/"},
          "© ÖPNVKarte · OpenStreetMap contributors");
    }
    return new XYTileSource("osm-standard", 3, 19, 256, ".png",
        new String[]{"https://a.tile.openstreetmap.org/", "https://b.tile.openstreetmap.org/", "https://c.tile.openstreetmap.org/"},
        "© OpenStreetMap contributors");
  }

  String tileUrl() { return getSharedPreferences("home", MODE_PRIVATE).getString("tile_url", ""); }

  static class UrlTiles extends OnlineTileSourceBase {
    final String tpl;
    UrlTiles(String tpl) {
      super("url-" + Integer.toHexString(tpl.hashCode()), 3, 19, 256, "", new String[]{tpl}, "© OpenStreetMap contributors");
      this.tpl = tpl;
    }
    @Override public String getTileURLString(long i) {
      return tpl.replace("{z}", String.valueOf(MapTileIndex.getZoom(i))).replace("{x}", String.valueOf(MapTileIndex.getX(i)))
          .replace("{y}", String.valueOf(MapTileIndex.getY(i))).replace("{s}", "a");
    }
  }

  void reloadTiles() {
    if (map == null) return;
    map.setTileProvider(new MapTileProviderBasic(getApplicationContext(), tiles()));
    applyNight();
  }

  void applyNight() {
    if (map == null) return;
    map.getOverlayManager().getTilesOverlay().setColorFilter(null);
    map.invalidate();
  }

  static ColorMatrixColorFilter night() {
    return null;
  }

  final LocationListener gps = new LocationListener() {
    @Override public void onLocationChanged(Location l) { onLocation(l); }
    @Override public void onStatusChanged(String p, int s, Bundle e) {}
    @Override public void onProviderEnabled(String p) { if (!hasFix) { streetLabel.setText(gpsLabel()); if (lastLoc == null) street.setText(R.string.searching_gps); } }
    @Override public void onProviderDisabled(String p) { hasFix = false; lastMps = -1; speedNum.setText("--"); streetLabel.setText(R.string.gps_off_label); }
  };

  boolean hasFix;
  int satsSeen, satsUsed;
  long lastSavedAt;

  final android.location.GnssStatus.Callback gnss = new android.location.GnssStatus.Callback() {
    @Override public void onSatelliteStatusChanged(android.location.GnssStatus st) {
      int seen = st.getSatelliteCount(), used = 0;
      for (int i = 0; i < seen; i++) if (st.usedInFix(i)) used++;
      satsSeen = seen;
      satsUsed = used;
      if (!hasFix) setIfChanged(streetLabel, gpsLabel());
    }
  };

  String gpsLabel() {
    String base = getString(lastLoc != null ? R.string.gps_last_position_label : R.string.gps_searching_label);
    return satsSeen > 0 ? base + " · " + getResources().getQuantityString(R.plurals.satellites, satsSeen, satsSeen) : base;
  }

  void saveLoc(Location l) {
    long now = SystemClock.elapsedRealtime();
    if (lastSavedAt != 0 && now - lastSavedAt < 30_000) return;
    lastSavedAt = now;
    if (tripLoaded) saveTrip();
    getSharedPreferences("home", MODE_PRIVATE).edit()
        .putString("loc", l.getLatitude() + "," + l.getLongitude() + "," + l.getTime()).apply();
  }

  Location savedLoc() {
    String raw = getSharedPreferences("home", MODE_PRIVATE).getString("loc", null);
    if (raw == null) return null;
    try {
      String[] f = raw.split(",");
      Location l = new Location("saved");
      l.setLatitude(Double.parseDouble(f[0]));
      l.setLongitude(Double.parseDouble(f[1]));
      l.setTime(Long.parseLong(f[2]));
      return l;
    } catch (Exception e) { return null; }
  }

  void showSavedLoc(Location l) {
    lastLoc = l;
    me.set(l, Float.NaN);
    zoomInIfWorld();
    map.getController().setCenter(new GeoPoint(l));
    streetLabel.setText(gpsLabel());
    refreshHomeMarkerOnMap();
    maybeWeather();
    maybeStreet();
  }

  Location prevLoc, mapLoc;
  float heading;
  boolean headingOk;
  android.animation.ValueAnimator rotAnim;

  void onLocation(Location l) {
    boolean first = !hasFix;
    hasFix = true;
    lastLoc = l;
    saveLoc(l);
    if (first) { streetLabel.setText(R.string.you_are_on); lastWeatherAt = 0; zoomInIfWorld(); }
    float dist = prevLoc == null ? 0 : prevLoc.distanceTo(l);
    float secs = prevLoc == null ? 0 : (l.getTime() - prevLoc.getTime()) / 1000f;
    float mps = l.hasSpeed() ? l.getSpeed() : (secs > 0 ? dist / secs : 0);
    int kmh = Math.round(mps * 3.6f);
    if (!simMotionActive) {
      lastMps = mps;
      showSpeed();
      if (roadView != null) roadView.setSpeedMps(mps);
    }
    if (carImg != null) {
      float activeMps = simMotionActive ? simSpeedMps : mps;
      File stateFile = new File(getFilesDir(), activeMps >= 0.65f ? CAR_ON_PHOTO : CAR_OFF_PHOTO);
      if (!stateFile.isFile()) {
        File photo = new File(getFilesDir(), CAR_PHOTO);
        if (!photo.isFile()) {
          carImg.setImageResource(activeMps >= 0.65f ? R.drawable.car_on : R.drawable.car_off);
        }
      } else {
        loadCarImage();
      }
    }
    if (l.hasBearing() && mps > 1.5f) { heading = l.getBearing(); headingOk = true; }
    else if (prevLoc != null && dist >= 8) { heading = (prevLoc.bearingTo(l) + 360) % 360; headingOk = true; }
    if (prevLoc != null && dist >= 5 && kmh >= 4 && (!l.hasAccuracy() || l.getAccuracy() < 35)) addTrip(dist, secs, kmh);
    if (prevLoc == null || dist >= 5) prevLoc = l;
    float moved = mapLoc == null ? Float.MAX_VALUE : mapLoc.distanceTo(l);
    if (moved >= 4) {
      mapLoc = l;
      me.set(l, headingOk ? heading : Float.NaN);
      if (following) {
        GeoPoint gp = new GeoPoint(l);
        if (moved > 60 && moved < 300) map.getController().animateTo(gp, null, 500L);
        else map.getController().setCenter(gp);
        if (headingOk) rotateMap(-heading);
      } else map.invalidate();
    }
    updateLiveNavGuidance();
    maybeWeather();
    maybeStreet();
  }

  void zoomInIfWorld() {
    if (map.getZoomLevelDouble() < 10) map.getController().setZoom(16.5);
  }

  void rotateMap(float target) {
    float from = map.getMapOrientation();
    float diff = ((target - from) % 360 + 540) % 360 - 180;
    if (Math.abs(diff) < 6) return;
    if (rotAnim != null) rotAnim.cancel();
    rotAnim = android.animation.ValueAnimator.ofFloat(from, from + diff);
    rotAnim.setDuration(600);
    rotAnim.addUpdateListener(a -> map.setMapOrientation((Float) a.getAnimatedValue()));
    rotAnim.start();
  }

  void startGps() {
    if (lm == null) return;
    try {
      if (checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
          || checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
        if (lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
          lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, gps, Looper.getMainLooper());
        }
      }
      Location best = null;
      for (String p : new String[]{LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER}) {
        try {
          Location l = lm.getLastKnownLocation(p);
          if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
        } catch (Exception ignored) {}
      }
      try { lm.registerGnssStatusCallback(gnss, ui); } catch (Exception ignored) {}
      boolean fresh = best != null && System.currentTimeMillis() - best.getTime() < 10 * 60_000L;
      if (fresh) { onLocation(best); map.getController().setCenter(new GeoPoint(best)); }
      else if (!hasFix) {
        Location saved = savedLoc();
        if (best != null && (saved == null || best.getTime() > saved.getTime())) saved = best;
        if (saved != null) showSavedLoc(saved);
        else { streetLabel.setText(gpsLabel()); street.setText(lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ? R.string.searching_gps : R.string.gps_off); refreshHomeMarkerOnMap(); maybeWeather(); }
      }
    } catch (SecurityException e) {
      street.setText(R.string.no_location_permission);
    } catch (Exception ignored) {}
  }

  Location streetOkLoc;
  boolean streetBusy;
  volatile Streets streets = new Streets();
  String offlineShown;

  void maybeStreet() {
    if (lastLoc == null) return;
    final Streets st = streets;
    if (st.ready) {
      String name = st.street(lastLoc.getLatitude(), lastLoc.getLongitude(), headingOk && lastLoc.getSpeed() > 1.5f ? heading : Float.NaN);
      if (name != null) {
        String city = st.city(lastLoc.getLatitude(), lastLoc.getLongitude());
        String txt = city != null ? name + " · " + city : name;
        if (!txt.equals(offlineShown)) { street.setText(txt); offlineShown = txt; }
        setIfChanged(streetLabel, hasFix ? getString(R.string.you_are_on) : gpsLabel());
        streetOkLoc = lastLoc;
        return;
      }
    }
    offlineShown = null;
    if (hasFix && streetOkLoc != null && lastLoc.distanceTo(streetOkLoc) > 150) streetLabel.setText(R.string.offline_last_street);
    long now = SystemClock.elapsedRealtime();
    if (streetBusy || (geoLoc != null && now - lastGeoAt < 15_000 && lastLoc.distanceTo(geoLoc) < 60)) return;
    lastGeoAt = now;
    geoLoc = lastLoc;
    streetBusy = true;
    final Location at = lastLoc;
    final double lat = at.getLatitude(), lon = at.getLongitude();
    new Thread(() -> {
      String s = null;
      try {
        if (Geocoder.isPresent()) {
          List<Address> a = new Geocoder(this, Locale.getDefault()).getFromLocation(lat, lon, 1);
          if (a != null && !a.isEmpty()) {
            Address ad = a.get(0);
            String road = ad.getThoroughfare();
            String city = ad.getSubAdminArea() != null ? ad.getSubAdminArea() : ad.getLocality();
            s = road != null ? road + (city != null ? " · " + city : "") : city;
          }
        }
      } catch (Exception ignored) {}
      if (s == null) s = nominatim(lat, lon);
      final String r = s;
      ui.post(() -> {
        streetBusy = false;
        if (r == null) return;
        street.setText(r);
        streetLabel.setText(hasFix ? getString(R.string.you_are_on) : gpsLabel());
        streetOkLoc = at;
      });
    }).start();
  }

  static long nominatimAt, nominatimWait = 10_000;

  static String nominatim(double lat, double lon) {
    long now = SystemClock.elapsedRealtime();
    if (nominatimAt != 0 && now - nominatimAt < nominatimWait) return null;
    nominatimAt = now;
    try {
      URL u = new URL(String.format(Locale.US, "https://nominatim.openstreetmap.org/reverse?format=jsonv2&zoom=17&accept-language=%s&lat=%.6f&lon=%.6f",
          Locale.getDefault().toLanguageTag(), lat, lon));
      HttpURLConnection c = (HttpURLConnection) u.openConnection();
      c.setRequestProperty("User-Agent", USER_AGENT);
      c.setConnectTimeout(7000);
      c.setReadTimeout(7000);
      String body;
      try (InputStream in = c.getInputStream(); Scanner sc = new Scanner(in, "UTF-8").useDelimiter("\\A")) { body = sc.hasNext() ? sc.next() : ""; }
      nominatimWait = 10_000;
      JSONObject ad = new JSONObject(body).optJSONObject("address");
      if (ad == null) return null;
      String road = ad.optString("road", null);
      String city = ad.optString("city", ad.optString("town", ad.optString("village", ad.optString("municipality", null))));
      if (road == null && city == null) return null;
      return road != null ? road + (city != null ? " · " + city : "") : city;
    } catch (Exception e) {
      nominatimWait = Math.min(nominatimWait * 2, 5 * 60_000L);
      return null;
    }
  }

  void maybeWeather() {
    if (testWeatherOverride) return;
    long now = SystemClock.elapsedRealtime();
    if (lastWeatherAt != 0 && now - lastWeatherAt < 30 * 60_000L) return;
    if (lastLoc == null) return;
    lastWeatherAt = now;
    final double lat = lastLoc.getLatitude(), lon = lastLoc.getLongitude();
    new Thread(() -> {
      try {
        URL u = new URL(String.format(Locale.US,
            "https://api.open-meteo.com/v1/forecast?latitude=%.3f&longitude=%.3f&current=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min&forecast_days=1&timezone=auto", lat, lon));
        HttpURLConnection c = (HttpURLConnection) u.openConnection();
        c.setRequestProperty("User-Agent", USER_AGENT);
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        String body;
        try (InputStream in = c.getInputStream(); Scanner s = new Scanner(in, "UTF-8").useDelimiter("\\A")) { body = s.hasNext() ? s.next() : ""; }
        JSONObject j = new JSONObject(body), cur = j.getJSONObject("current"), day = j.getJSONObject("daily");
        final int t = (int) Math.round(cur.getDouble("temperature_2m"));
        final int code = cur.getInt("weather_code");
        final int max = (int) Math.round(day.getJSONArray("temperature_2m_max").getDouble(0));
        final int min = (int) Math.round(day.getJSONArray("temperature_2m_min").getDouble(0));
        ui.post(() -> {
          if (testWeatherOverride) return;
          wIc.kind = code == 0 ? Glyph.SUN : (code >= 71 && code <= 86 ? Glyph.SNOW : (code >= 51 ? Glyph.RAIN : Glyph.CLOUD));
          wIc.invalidateSelf();
          String extra = "   ↑" + max + "° ↓" + min + "°";
          android.text.SpannableString sp = new android.text.SpannableString(t + "°" + extra);
          int st = sp.length() - extra.length();
          sp.setSpan(new android.text.style.RelativeSizeSpan(0.75f), st, sp.length(), 0);
          sp.setSpan(new android.text.style.ForegroundColorSpan(MUTED), st, sp.length(), 0);
          wVal.setText(sp);
          String cond = weatherText(code);
          wSub.setText(cond);
          syncWeatherFxFromLabel(cond);
          refreshIcingAlertStatus();
        });
      } catch (Exception e) {
        lastWeatherAt = SystemClock.elapsedRealtime() - 25 * 60_000L;
      }
    }).start();
  }

  void syncWeatherFxFromLabel(CharSequence labelCs) {
    String s = labelCs == null ? "" : labelCs.toString().toLowerCase(Locale.ROOT);
    int fx = RoadMotionView.FX_NONE;
    boolean icy = false;
    if (s.contains("kar") || s.contains("snow") || s.contains("sleet")) { fx = RoadMotionView.FX_SNOW; icy = true; }
    else if (s.contains("yağmur") || s.contains("sağanak") || s.contains("çise") || s.contains("fırtına")
        || s.contains("rain") || s.contains("drizzle") || s.contains("shower") || s.contains("thunder")) { fx = RoadMotionView.FX_RAIN; }
    else if (s.contains("sis") || s.contains("fog") || s.contains("mist")) { fx = RoadMotionView.FX_FOG; icy = true; }
    syncWeatherIconKind(s);
    if (roadView != null) {
      roadView.setFrostyRoad(icy);
      roadView.setWeatherMode(fx);
      roadView.invalidate();
    }
  }

  String weatherText(int c) {
    int id;
    if (c == 0) id = R.string.weather_clear;
    else if (c <= 2) id = R.string.weather_partly_cloudy;
    else if (c == 3) id = R.string.weather_overcast;
    else if (c == 45 || c == 48) id = R.string.weather_fog;
    else if (c >= 95) id = R.string.weather_thunderstorm;
    else if (c >= 80) id = R.string.weather_showers;
    else if (c >= 61) id = R.string.weather_rain;
    else if (c >= 51) id = R.string.weather_drizzle;
    else id = R.string.weather_overcast;
    return getString(id);
  }

  TextView wifiVal, wifiSub, btVal, btSub, wVal, wSub;
  Glyph wifiIc, btIc, wIc;
  GradientDrawable wifiBg, btBg, weatherBg;
  final Set<String> btNames = new java.util.LinkedHashSet<>();

  void buildStatus() {
    wifiIc = new Glyph(Glyph.WIFI);
    btIc = new Glyph(Glyph.BT);
    wIc = new Glyph(Glyph.CLOUD);
    wifiBg = circleBg(0xFF1E293B, 0xFF38BDF8);
    btBg = circleBg(0xFF1E293B, 0xFF818CF8);
    weatherBg = circleBg(0xFF1E293B, 0xFFFBBF24);
    View w = statusTile(wifiBg, wifiIc, getString(R.string.wifi), 0);
    View b = statusTile(btBg, btIc, getString(R.string.bluetooth), 1);
    View t = statusTile(weatherBg, wIc, "--°", 2);
    w.setOnClickListener(v -> { if (!start(new Intent("android.settings.panel.action.WIFI"))) start(new Intent(android.provider.Settings.ACTION_WIFI_SETTINGS)); });
    b.setOnClickListener(v -> { if (!open("com.jancar.bluetooth", "com.jancar.bluetooth.activity.MainActivity")) start(new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)); });
    t.setOnClickListener(v -> { testWeatherOverride = false; lastWeatherAt = 0; maybeWeather(); });
    wSub.setText(R.string.weather_searching);
  }

  GradientDrawable circleBg(int fillColor, int strokeColor) {
    GradientDrawable g = new GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        new int[]{fillColor, 0xFF090D16});
    g.setShape(GradientDrawable.OVAL);
    g.setStroke(dp(1.5f), strokeColor);
    return g;
  }

  View statusTile(GradientDrawable bg, Glyph icon, String title, int idx) {
    LinearLayout q = new LinearLayout(this);
    q.setOrientation(LinearLayout.VERTICAL);
    q.setGravity(Gravity.CENTER);
    q.setPadding(dp(6), 0, dp(6), 0);
    ImageView iv = new ImageView(this);
    iv.setBackground(bg);
    iv.setImageDrawable(icon);
    iv.setPadding(dp(15), dp(15), dp(15), dp(15));
    iv.setElevation(dp(6));
    q.addView(iv, new LinearLayout.LayoutParams(dp(68), dp(68)));
    TextView v = text(16, TXT, "sans-serif-medium");
    v.setText(title);
    v.setSingleLine(true);
    v.setEllipsize(TextUtils.TruncateAt.END);
    v.setGravity(Gravity.CENTER);
    v.setPadding(0, dp(10), 0, 0);
    q.addView(v, new LinearLayout.LayoutParams(-1, -2));
    TextView sub = text(13, MUTED, "sans-serif");
    sub.setSingleLine(true);
    sub.setEllipsize(TextUtils.TruncateAt.END);
    sub.setGravity(Gravity.CENTER);
    q.addView(sub, new LinearLayout.LayoutParams(-1, -2));
    if (idx == 0) { wifiVal = v; wifiSub = sub; } else if (idx == 1) { btVal = v; btSub = sub; } else { wVal = v; wSub = sub; }
    press(q);
    quick.addView(q, new LinearLayout.LayoutParams(0, -1, 1));
    return q;
  }

  final BroadcastReceiver netBt = new BroadcastReceiver() {
    @Override public void onReceive(Context c, Intent i) {
      android.bluetooth.BluetoothDevice d = i.getParcelableExtra(android.bluetooth.BluetoothDevice.EXTRA_DEVICE);
      if (d != null && android.bluetooth.BluetoothDevice.ACTION_ACL_CONNECTED.equals(i.getAction())) btNames.add(btName(d));
      if (d != null && android.bluetooth.BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(i.getAction())) btNames.remove(btName(d));
      updateStatus();
    }
  };

  void startStatus() {
    IntentFilter f = new IntentFilter(android.net.wifi.WifiManager.WIFI_STATE_CHANGED_ACTION);
    f.addAction(android.net.wifi.WifiManager.NETWORK_STATE_CHANGED_ACTION);
    f.addAction(android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED);
    f.addAction(android.bluetooth.BluetoothDevice.ACTION_ACL_CONNECTED);
    f.addAction(android.bluetooth.BluetoothDevice.ACTION_ACL_DISCONNECTED);
    registerReceiverCompat(netBt, f, true);
    android.bluetooth.BluetoothAdapter ad = android.bluetooth.BluetoothAdapter.getDefaultAdapter();
    if (ad != null && ad.isEnabled()) {
      for (int prof : new int[]{1, 2, 11, 16}) {
        try {
          ad.getProfileProxy(this, new android.bluetooth.BluetoothProfile.ServiceListener() {
            @Override public void onServiceConnected(int p, android.bluetooth.BluetoothProfile proxy) {
              for (android.bluetooth.BluetoothDevice d : proxy.getConnectedDevices()) btNames.add(btName(d));
              ad.closeProfileProxy(p, proxy);
              ui.post(Home.this::updateStatus);
            }
            @Override public void onServiceDisconnected(int p) {}
          }, prof);
        } catch (Exception ignored) {}
      }
    }
    updateStatus();
  }

  String btName(android.bluetooth.BluetoothDevice d) {
    try { String n = d.getName(); return n == null ? d.getAddress() : n; } catch (Exception e) { return getString(R.string.bt_device); }
  }

  void updateStatus() {
    if (wifiSub == null) return;
    android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
    boolean on = wm != null && wm.isWifiEnabled();
    String ssid = null;
    if (on) {
      try {
        android.net.wifi.WifiInfo wi = wm.getConnectionInfo();
        if (wi != null && wi.getNetworkId() != -1) {
          ssid = wi.getSSID();
          if (ssid != null) ssid = ssid.replace("\"", "");
          if (ssid == null || ssid.contains("unknown ssid")) ssid = getString(R.string.wifi_connected);
        }
      } catch (Exception ignored) {}
    }
    wifiSub.setText(!on ? getString(R.string.state_off) : ssid == null ? getString(R.string.wifi_no_network) : ssid);
    wifiIc.off = !on || ssid == null;
    wifiBg.setStroke(dp(1.5f), wifiIc.off ? 0x4494A3B8 : 0xFF38BDF8);
    wifiIc.invalidateSelf();

    android.bluetooth.BluetoothAdapter ad = android.bluetooth.BluetoothAdapter.getDefaultAdapter();
    boolean bt = ad != null && ad.isEnabled();
    if (!bt) btNames.clear();
    String dev = btNames.isEmpty() ? null : btNames.iterator().next();
    btSub.setText(!bt ? getString(R.string.state_off) : dev == null ? getString(R.string.bt_none_connected) : dev);
    btIc.off = !bt || dev == null;
    btBg.setStroke(dp(1.5f), !bt ? 0x4494A3B8 : dev == null ? 0x80818CF8 : 0xFF818CF8);
    btIc.invalidateSelf();
  }

  final MediaSessionManager.OnActiveSessionsChangedListener sessions = this::pickSession;

  final MediaController.Callback ctlCb = new MediaController.Callback() {
    @Override public void onPlaybackStateChanged(PlaybackState s) { showMedia(); }
    @Override public void onMetadataChanged(MediaMetadata m) { showMedia(); }
    @Override public void onSessionDestroyed() { setCtl(null); refreshMediaSessionIfNeeded(); }
  };

  boolean noMediaAccess;

  void startMedia() {
    noMediaAccess = false;
    try {
      if (msm != null) {
        msm.addOnActiveSessionsChangedListener(sessions, listener, ui);
        pickSession(msm.getActiveSessions(listener));
      }
    } catch (SecurityException e) {
      noMediaAccess = true;
      setCtl(null);
    } catch (Exception ignored) {
      setCtl(null);
    }
    ui.post(progress);
    if (ctl == null) wakeLastPlayer();
  }

  void wakeLastPlayer() {
    SharedPreferences sp = getSharedPreferences("home", MODE_PRIVATE);
    final String pkg = sp.getString("last_pkg", null);
    ComponentName svc = pkg == null ? null : browserService(pkg);
    if (svc == null) return;
    long off = System.currentTimeMillis() - sp.getLong("stopped_at", 0);
    final boolean autoplay = sp.getBoolean("last_playing", false) && (off > 60_000 || SystemClock.elapsedRealtime() < 5 * 60_000);
    if (browser != null) try { browser.disconnect(); } catch (Exception ignored) {}
    browser = new android.media.browse.MediaBrowser(this, svc, new android.media.browse.MediaBrowser.ConnectionCallback() {
      @Override public void onConnected() {
        try {
          MediaController c = new MediaController(Home.this, browser.getSessionToken());
          if (ctl == null) setCtl(c);
        } catch (Exception ignored) {}
        if (autoplay) ui.postDelayed(() -> {
          if (ctl != null && ctl.getPlaybackState() != null && ctl.getPlaybackState().getState() == PlaybackState.STATE_PLAYING) return;
          mediaButton(pkg, android.view.KeyEvent.KEYCODE_MEDIA_PLAY);
        }, 1500);
      }
      @Override public void onConnectionFailed() {}
    }, null);
    try { browser.connect(); } catch (Exception ignored) {}
  }

  void mediaButton(String pkg, int code) {
    for (int action : new int[]{android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.ACTION_UP}) {
      Intent i = new Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(pkg)
          .putExtra(Intent.EXTRA_KEY_EVENT, new android.view.KeyEvent(action, code));
      List<ResolveInfo> r = getPackageManager().queryBroadcastReceivers(i, 0);
      if (r != null && !r.isEmpty()) {
        i.setComponent(new ComponentName(pkg, r.get(0).activityInfo.name));
        sendBroadcast(i);
      } else if (ctl != null) {
        ctl.getTransportControls().play();
        return;
      }
    }
  }

  @SuppressWarnings("deprecation")
  boolean btAudio() {
    try { return ((android.media.AudioManager) getSystemService(AUDIO_SERVICE)).isBluetoothA2dpOn(); }
    catch (Exception e) { return false; }
  }

  void systemKey(int code) {
    android.media.AudioManager am = (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
    try {
      am.dispatchMediaKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, code));
      am.dispatchMediaKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, code));
    } catch (Exception ignored) {}
  }

  void stopMedia() {
    try { if (msm != null) msm.removeOnActiveSessionsChangedListener(sessions); } catch (Exception ignored) {}
    if (ctl != null) ctl.unregisterCallback(ctlCb);
    ctl = null;
    ui.removeCallbacks(progress);
  }

  void pickSession(List<MediaController> list) {
    MediaController best = null;
    if (list != null) {
      for (MediaController c : list) {
        PlaybackState s = c.getPlaybackState();
        if (s != null && s.getState() == PlaybackState.STATE_PLAYING) { best = c; break; }
      }
      if (best == null && !list.isEmpty()) best = list.get(0);
    }
    setCtl(best);
  }

  void setCtl(MediaController c) {
    if (ctl != null) ctl.unregisterCallback(ctlCb);
    ctl = c;
    if (ctl != null) ctl.registerCallback(ctlCb, ui);
    showMedia();
  }

  String shownKey;

  static void setIfChanged(TextView t, CharSequence v) {
    if (!TextUtils.equals(t.getText(), v)) t.setText(v);
  }

  void showMedia() {
    if (mTitle == null) return;
    MediaMetadata m = ctl == null ? null : ctl.getMetadata();
    PlaybackState s = ctl == null ? null : ctl.getPlaybackState();
    boolean playing = s != null && s.getState() == PlaybackState.STATE_PLAYING;
    if (ctl != null && s != null && s.getState() != PlaybackState.STATE_BUFFERING && s.getState() != PlaybackState.STATE_CONNECTING) {
      SharedPreferences sp = getSharedPreferences("home", MODE_PRIVATE);
      if (sp.getBoolean("last_playing", false) != playing) sp.edit().putBoolean("last_playing", playing).apply();
    }
    bPlay.setKind(playing ? Btn.PAUSE : Btn.PLAY);
    if (ctl == null || m == null) {
      setProgress(0);
      lastArt = null;
      shownKey = null;
      if (!noMediaAccess && showSaved()) return;
      mApp.setText(R.string.media_music);
      boolean bt = !noMediaAccess && btAudio();
      mTitle.setText(noMediaAccess ? R.string.media_need_access : bt ? R.string.media_bluetooth : R.string.media_nothing_playing);
      mArtist.setText(noMediaAccess ? R.string.media_tap_to_allow : bt ? R.string.media_bluetooth_hint : R.string.media_tap_to_open);
      mArt.setImageDrawable(new Note());
      mArt.setPadding(dp(50), dp(50), dp(50), dp(50));
      mBg.setImageDrawable(null);
      return;
    }
    String app = appLabel(ctl.getPackageName());
    setIfChanged(mApp, getString(playing ? R.string.media_playing : R.string.media_paused, app.toUpperCase(Locale.getDefault())));
    CharSequence title = m.getText(MediaMetadata.METADATA_KEY_TITLE);
    if (TextUtils.isEmpty(title)) title = m.getText(MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
    CharSequence artist = m.getText(MediaMetadata.METADATA_KEY_ARTIST);
    if (TextUtils.isEmpty(artist)) artist = m.getText(MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
    if (TextUtils.isEmpty(artist)) artist = m.getText(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE);
    setIfChanged(mTitle, TextUtils.isEmpty(title) ? app : title);
    setIfChanged(mArtist, TextUtils.isEmpty(artist) ? "" : artist);
    Bitmap art = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
    if (art == null) art = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
    if (art == null) art = m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
    art = trimBars(art);
    String key = ctl.getPackageName() + "|" + title + "|" + artist + "|" + (art == null ? 0 : art.getWidth() * 10000 + art.getHeight());
    boolean changed = !key.equals(shownKey);
    shownKey = key;
    if (art != null) {
      mArt.setPadding(0, 0, 0, 0);
      mArt.setImageBitmap(art);
      if (changed) {
        mBg.setImageBitmap(blur(art));
        saveLast(ctl.getPackageName(), title, artist, art);
      }
      lastArt = art;
      return;
    }
    if (!changed) return;
    Bitmap saved = TextUtils.equals(title, getSharedPreferences("home", MODE_PRIVATE).getString("last_title", null))
        ? BitmapFactory.decodeFile(new File(getFilesDir(), "last_art.jpg").getPath()) : null;
    if (saved != null) {
      mArt.setPadding(0, 0, 0, 0);
      mArt.setImageBitmap(saved);
      mBg.setImageBitmap(blur(saved));
    } else {
      mArt.setPadding(dp(40), dp(40), dp(40), dp(40));
      try { mArt.setImageDrawable(getPackageManager().getApplicationIcon(ctl.getPackageName())); }
      catch (Exception e) { mArt.setImageDrawable(new Note()); }
      mBg.setImageDrawable(null);
      saveLast(ctl.getPackageName(), title, artist, null);
    }
    lastArt = null;
  }

  CharSequence savedTitle;

  void saveLast(String pkg, CharSequence title, CharSequence artist, Bitmap art) {
    savedTitle = title;
    getSharedPreferences("home", MODE_PRIVATE).edit()
        .putString("last_pkg", pkg)
        .putString("last_title", title == null ? "" : title.toString())
        .putString("last_artist", artist == null ? "" : artist.toString()).apply();
    final Bitmap a = art;
    new Thread(() -> {
      File f = new File(getFilesDir(), "last_art.jpg");
      if (a == null) { f.delete(); return; }
      try (FileOutputStream o = new FileOutputStream(f)) {
        Bitmap small = a.getWidth() > 400 ? Bitmap.createScaledBitmap(a, 400, 400 * a.getHeight() / a.getWidth(), true) : a;
        small.compress(Bitmap.CompressFormat.JPEG, 88, o);
      } catch (Exception ignored) {}
    }).start();
  }

  boolean showSaved() {
    SharedPreferences sp = getSharedPreferences("home", MODE_PRIVATE);
    String pkg = sp.getString("last_pkg", null), title = sp.getString("last_title", "");
    if (pkg == null || title.isEmpty() || launchIntent(pkg, null) == null) return false;
    mApp.setText(getString(R.string.media_last_played, appLabel(pkg).toUpperCase(Locale.getDefault())));
    mTitle.setText(title);
    mArtist.setText(sp.getString("last_artist", ""));
    Bitmap art = BitmapFactory.decodeFile(new File(getFilesDir(), "last_art.jpg").getPath());
    if (art != null) {
      mArt.setPadding(0, 0, 0, 0);
      mArt.setImageBitmap(art);
      mBg.setImageBitmap(blur(art));
    } else {
      mArt.setPadding(dp(40), dp(40), dp(40), dp(40));
      try { mArt.setImageDrawable(getPackageManager().getApplicationIcon(pkg)); } catch (Exception e) { mArt.setImageDrawable(new Note()); }
      mBg.setImageDrawable(null);
    }
    return true;
  }

  android.media.browse.MediaBrowser browser;

  void resumeLast() {
    String pkg = getSharedPreferences("home", MODE_PRIVATE).getString("last_pkg", null);
    ComponentName svc = pkg == null ? null : browserService(pkg);
    if (svc == null) { openPlayer(); return; }
    if (browser != null) try { browser.disconnect(); } catch (Exception ignored) {}
    final Runnable fallback = () -> {
      if (ctl == null || ctl.getPlaybackState() == null || ctl.getPlaybackState().getState() != PlaybackState.STATE_PLAYING) openPlayer();
    };
    browser = new android.media.browse.MediaBrowser(this, svc, new android.media.browse.MediaBrowser.ConnectionCallback() {
      @Override public void onConnected() {
        try {
          MediaController c = new MediaController(Home.this, browser.getSessionToken());
          setCtl(c);
          if (c.getMetadata() != null) c.getTransportControls().play();
          else mediaButton(pkg, android.view.KeyEvent.KEYCODE_MEDIA_PLAY);
        } catch (Exception ignored) {}
        ui.postDelayed(fallback, 6000);
      }
      @Override public void onConnectionFailed() { openPlayer(); }
    }, null);
    try { browser.connect(); } catch (Exception e) { openPlayer(); }
  }

  ComponentName browserService(String pkg) {
    Intent i = new Intent("android.media.browse.MediaBrowserService").setPackage(pkg);
    List<ResolveInfo> r = getPackageManager().queryIntentServices(i, 0);
    if (r == null || r.isEmpty()) return null;
    return new ComponentName(pkg, r.get(0).serviceInfo.name);
  }

  Bitmap trimSrc, trimOut;

  Bitmap trimBars(Bitmap b) {
    if (b == null) return null;
    if (b == trimSrc) return trimOut;
    trimSrc = b;
    trimOut = b;
    try {
      int w = b.getWidth(), h = b.getHeight(), top = 0, bot = h - 1;
      while (top < h / 3 && darkRow(b, top, w)) top++;
      while (bot > h * 2 / 3 && darkRow(b, bot, w)) bot--;
      if (top > h / 20 || h - 1 - bot > h / 20) trimOut = Bitmap.createBitmap(b, 0, top, w, bot - top + 1);
    } catch (Exception ignored) {}
    return trimOut;
  }

  static boolean darkRow(Bitmap b, int y, int w) {
    for (int i = 0; i < 16; i++) {
      int c = b.getPixel(w * (2 * i + 1) / 32, y);
      if (Color.red(c) + Color.green(c) + Color.blue(c) > 60) return false;
    }
    return true;
  }

  static Bitmap blur(Bitmap b) {
    try {
      Bitmap small = Bitmap.createScaledBitmap(b, 12, 12, true);
      return Bitmap.createScaledBitmap(small, 96, 96, true);
    } catch (Exception e) { return null; }
  }

  final Runnable progress = new Runnable() {
    @Override public void run() {
      float f = 0;
      long shownPos = -1, shownDur = -1;
      if (ctl != null && ctl.getMetadata() != null && ctl.getPlaybackState() != null) {
        long dur = ctl.getMetadata().getLong(MediaMetadata.METADATA_KEY_DURATION);
        PlaybackState s = ctl.getPlaybackState();
        long pos = s.getPosition();
        if (s.getState() == PlaybackState.STATE_PLAYING && s.getLastPositionUpdateTime() > 0)
          pos += (long) ((SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime()) * s.getPlaybackSpeed());
        if (dur > 0) { f = Math.max(0, Math.min(1, pos / (float) dur)); shownPos = Math.min(pos, dur); shownDur = dur; }
      }
      setProgress(f);
      if (mPos != null) { setIfChanged(mPos, shownDur > 0 ? mmss(shownPos) : ""); setIfChanged(mDur, shownDur > 0 ? mmss(shownDur) : ""); }
      boolean playing = ctl != null && ctl.getPlaybackState() != null && ctl.getPlaybackState().getState() == PlaybackState.STATE_PLAYING;
      ui.postDelayed(this, playing ? 1000 : 3000);
    }
  };

  static String mmss(long ms) {
    long t = Math.max(0, ms / 1000);
    return t >= 3600 ? String.format(Locale.US, "%d:%02d:%02d", t / 3600, t / 60 % 60, t % 60) : String.format(Locale.US, "%d:%02d", t / 60, t % 60);
  }

  void setProgress(float f) {
    if (mBar == null) return;
    if (Math.abs(mBar.getScaleX() - f) > 0.001f) mBar.setScaleX(f);
  }

  void openPlayer() {
    if (noMediaAccess && start(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))) return;
    if (ctl != null) {
      if (ctl.getSessionActivity() != null) {
        try { ctl.getSessionActivity().send(); return; } catch (Exception ignored) {}
      }
      if (open(ctl.getPackageName(), null)) return;
    }
    if (!start(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC)))
      open("com.jancar.music", "com.jancar.music.activity.MainActivity");
  }

  Intent launchIntent(String pkg, String act) {
    PackageManager pm = getPackageManager();
    try {
      if (!pm.getApplicationInfo(pkg, 0).enabled) return null;
    } catch (Exception e) { return null; }
    if (act != null && pm.resolveActivity(new Intent(Intent.ACTION_MAIN).setClassName(pkg, act), 0) == null) act = null;
    if (act != null) return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(pkg, act);
    return pm.getLaunchIntentForPackage(pkg);
  }

  boolean open(String pkg, String act) {
    Intent i = launchIntent(pkg, act);
    return i != null && start(i);
  }

  boolean start(Intent i) {
    try {
      i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
      startActivity(i);
      return true;
    } catch (Exception e) { return false; }
  }

  String appLabel(String pkg) {
    for (String[] f : loadFavs()) if (f != null && f[1].equals(pkg)) return f[0];
    return pmLabel(pkg);
  }

  String pmLabel(String pkg) {
    try {
      PackageManager pm = getPackageManager();
      return String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
    } catch (Exception e) { return pkg; }
  }

  int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

  TextView text(float sp, int color, String family) {
    TextView t = new TextView(this);
    t.setTextSize(sp);
    t.setTextColor(color);
    t.setTypeface(Typeface.create(family, Typeface.NORMAL));
    return t;
  }

  LinearLayout glassBg(int radius) {
    LinearLayout c = new LinearLayout(this);
    c.setOrientation(LinearLayout.VERTICAL);
    GradientDrawable d = new GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        new int[]{0xE6111827, 0xF2090D16});
    d.setCornerRadius(radius);
    d.setStroke(dp(1), LINE);
    c.setBackground(d);
    return c;
  }

  void clip(View v, int radius) {
    v.setOutlineProvider(new ViewOutlineProvider() {
      @Override public void getOutline(View x, Outline o) { o.setRoundRect(0, 0, x.getWidth(), x.getHeight(), radius); }
    });
    v.setClipToOutline(true);
  }

  View glow(int color, int size) {
    View g = new View(this);
    GradientDrawable d = new GradientDrawable();
    d.setGradientType(GradientDrawable.RADIAL_GRADIENT);
    d.setColors(new int[]{color, color & 0x00FFFFFF});
    d.setGradientRadius(dp(size / 2f));
    g.setBackground(d);
    return g;
  }

  FrameLayout.LayoutParams glowLp(int size, int gravity, int dx, int dy) {
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(size), dp(size), gravity);
    if ((gravity & Gravity.END) == Gravity.END) lp.rightMargin = -dp(dx); else lp.leftMargin = dp(dx);
    if ((gravity & Gravity.BOTTOM) == Gravity.BOTTOM) lp.bottomMargin = -dp(dy); else lp.topMargin = dp(dy);
    return lp;
  }

  void press(View v) {
    v.setOnTouchListener((x, e) -> {
      switch (e.getActionMasked()) {
        case MotionEvent.ACTION_DOWN: x.animate().scaleX(0.92f).scaleY(0.92f).setDuration(70).start(); break;
        case MotionEvent.ACTION_UP:
        case MotionEvent.ACTION_CANCEL: x.animate().scaleX(1f).scaleY(1f).setDuration(110).start(); break;
      }
      return false;
    });
  }

  class Me extends Overlay {
    GeoPoint at;
    float bearing;
    boolean hasBearing;
    final Paint halo = new Paint(Paint.ANTI_ALIAS_FLAG), ring = new Paint(Paint.ANTI_ALIAS_FLAG),
        fill = new Paint(Paint.ANTI_ALIAS_FLAG), glass = new Paint(Paint.ANTI_ALIAS_FLAG),
        trim = new Paint(Paint.ANTI_ALIAS_FLAG), lamp = new Paint(Paint.ANTI_ALIAS_FLAG),
        shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG), beamPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Point pt = new Point();
    final Path body = new Path(), windshield = new Path(), lampBeam = new Path();
    Me() {
      halo.setColor(0x22F8FAFC); ring.setColor(0xBFFFFFFF);
      fill.setColor(0xFFF7F8FA); glass.setColor(0xFF263746);
      trim.setColor(0xFF9AA7B4); trim.setStyle(Paint.Style.STROKE); trim.setStrokeWidth(dp(1f));
      lamp.setColor(0xFFFFE7A3); shadowPaint.setColor(0x55000000);
      beamPaint.setColor(0x22FFE7A3);
    }
    void set(Location l, float b) {
      at = new GeoPoint(l);
      if (!Float.isNaN(b)) { bearing = b; hasBearing = true; }
    }
    @Override public void draw(Canvas c, MapView mv, boolean shadow) {
      if (shadow || at == null) return;
      mv.getProjection().toPixels(at, pt);
      float r = dp(14.5f);
      c.drawCircle(pt.x, pt.y, r * 2.35f, halo);
      c.save();
      if (hasBearing) c.rotate(bearing, pt.x, pt.y);
      lampBeam.reset();
      lampBeam.moveTo(pt.x-r*0.43f, pt.y-r*1.05f);
      lampBeam.lineTo(pt.x-r*1.35f, pt.y-r*3.15f);
      lampBeam.lineTo(pt.x+r*1.35f, pt.y-r*3.15f);
      lampBeam.lineTo(pt.x+r*0.43f, pt.y-r*1.05f);
      lampBeam.close();
      c.save();
      c.translate(pt.x, pt.y);
      c.scale(r/11.5f, r/11.5f);
      c.translate(-pt.x, -pt.y);
      c.drawPath(lampBeam, beamPaint);
      c.restore();
      c.drawRoundRect(pt.x-r*0.70f, pt.y-r*0.82f, pt.x+r*0.70f, pt.y+r*0.92f, r*0.36f, r*0.36f, shadowPaint);
      body.reset();
      body.moveTo(pt.x, pt.y-r*1.48f);
      body.cubicTo(pt.x+r*0.42f, pt.y-r*1.43f, pt.x+r*0.70f, pt.y-r*1.02f, pt.x+r*0.70f, pt.y-r*0.48f);
      body.lineTo(pt.x+r*0.68f, pt.y+r*0.72f);
      body.quadTo(pt.x+r*0.64f, pt.y+r*1.12f, pt.x+r*0.35f, pt.y+r*1.18f);
      body.lineTo(pt.x-r*0.35f, pt.y+r*1.18f);
      body.quadTo(pt.x-r*0.64f, pt.y+r*1.12f, pt.x-r*0.68f, pt.y+r*0.72f);
      body.lineTo(pt.x-r*0.68f, pt.y-r*0.45f);
      body.cubicTo(pt.x-r*0.70f, pt.y-r*1.02f, pt.x-r*0.42f, pt.y-r*1.43f, pt.x, pt.y-r*1.48f);
      body.close();
      c.drawPath(body, fill); c.drawPath(body, trim);
      windshield.reset();
      windshield.moveTo(pt.x-r*0.48f, pt.y-r*0.48f);
      windshield.quadTo(pt.x, pt.y-r*0.76f, pt.x+r*0.48f, pt.y-r*0.48f);
      windshield.lineTo(pt.x+r*0.40f, pt.y+r*0.05f);
      windshield.quadTo(pt.x, pt.y+r*0.18f, pt.x-r*0.40f, pt.y+r*0.05f);
      windshield.close();
      c.drawPath(windshield, glass);
      c.drawRoundRect(pt.x-r*0.39f, pt.y+r*0.43f, pt.x+r*0.39f, pt.y+r*0.78f, r*0.12f, r*0.12f, glass);
      trim.setStrokeWidth(dp(0.75f));
      c.drawLine(pt.x-r*0.50f, pt.y-r*0.86f, pt.x+r*0.50f, pt.y-r*0.86f, trim);
      c.drawRoundRect(pt.x-r*0.88f, pt.y-r*0.48f, pt.x-r*0.68f, pt.y-r*0.18f, r*.08f, r*.08f, trim);
      c.drawRoundRect(pt.x+r*0.68f, pt.y-r*0.48f, pt.x+r*0.88f, pt.y-r*0.18f, r*.08f, r*.08f, trim);
      lamp.setColor(0xFFB91C1C);
      c.drawRoundRect(pt.x-r*.57f, pt.y+r*.86f, pt.x-r*.28f, pt.y+r*1.06f, r*.07f, r*.07f, lamp);
      c.drawRoundRect(pt.x+r*.28f, pt.y+r*.86f, pt.x+r*.57f, pt.y+r*1.06f, r*.07f, r*.07f, lamp);
      lamp.setColor(0xFFFFE7A3);
      c.drawRoundRect(pt.x-r*0.53f, pt.y-r*1.02f, pt.x-r*0.25f, pt.y-r*0.82f, r*0.07f, r*0.07f, lamp);
      c.drawRoundRect(pt.x+r*0.25f, pt.y-r*1.02f, pt.x+r*0.53f, pt.y-r*0.82f, r*0.07f, r*0.07f, lamp);
      c.restore();
    }
  }

  static class Btn extends View {
    static final int PREV = 0, PLAY = 1, PAUSE = 2, NEXT = 3;
    int kind;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), bg = new Paint(Paint.ANTI_ALIAS_FLAG), rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path = new Path();
    Btn(Context c, int kind, boolean filled) {
      super(c);
      this.kind = kind;
      p.setColor(filled ? 0xFF090D16 : 0xFFF8FAFC);
      bg.setColor(filled ? 0xFFF8FAFC : 0xFF1E293B);
      rim.setStyle(Paint.Style.STROKE);
      rim.setStrokeWidth(1.5f);
      rim.setColor(filled ? 0x8038BDF8 : 0x4094A3B8);
      setClickable(true);
    }
    void setKind(int k) { if (k != kind) { kind = k; invalidate(); } }
    @Override protected void onDraw(Canvas c) {
      float w = getWidth(), h = getHeight(), cx = w / 2, cy = h / 2, r = Math.min(w, h) / 2;
      c.drawCircle(cx, cy, r - 1f, bg);
      c.drawCircle(cx, cy, r - 1f, rim);
      float s = r * 0.4f;
      path.reset();
      if (kind == PLAY) {
        path.moveTo(cx - s * 0.6f, cy - s); path.lineTo(cx + s, cy); path.lineTo(cx - s * 0.6f, cy + s); path.close();
        c.drawPath(path, p);
      } else if (kind == PAUSE) {
        c.drawRoundRect(cx - s * 0.8f, cy - s, cx - s * 0.2f, cy + s, 3, 3, p);
        c.drawRoundRect(cx + s * 0.2f, cy - s, cx + s * 0.8f, cy + s, 3, 3, p);
      } else {
        float d = kind == NEXT ? 1 : -1;
        path.moveTo(cx - d * s * 0.8f, cy - s * 0.8f); path.lineTo(cx + d * s * 0.4f, cy); path.lineTo(cx - d * s * 0.8f, cy + s * 0.8f); path.close();
        c.drawPath(path, p);
        float x = cx + d * s * 0.5f;
        c.drawRect(Math.min(x, x + d * s * 0.3f), cy - s * 0.8f, Math.max(x, x + d * s * 0.3f), cy + s * 0.8f, p);
      }
    }
    @Override public void setPressed(boolean pr) { super.setPressed(pr); setAlpha(pr ? 0.6f : 1f); }
  }

  static abstract class Shape extends Drawable {
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    @Override public void setAlpha(int a) {}
    @Override public void setColorFilter(android.graphics.ColorFilter f) {}
    @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
  }

  static class HomeHouse extends Shape {
    final boolean mapBadge;
    final Path roof = new Path();
    HomeHouse(boolean mapBadge) {
      this.mapBadge = mapBadge;
    }
    @Override public void draw(Canvas c) {
      float w = getBounds().width(), h = getBounds().height();
      float l = getBounds().left, t = getBounds().top;
      float cx = l + w * 0.5f, cy = t + h * 0.5f;
      if (mapBadge) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x660284C7);
        c.drawCircle(cx, cy, Math.min(w, h) * 0.48f, p);
        p.setColor(0xFF0F172A);
        c.drawCircle(cx, cy, Math.min(w, h) * 0.40f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.min(w, h) * 0.055f);
        p.setColor(0xFF38BDF8);
        c.drawCircle(cx, cy, Math.min(w, h) * 0.40f, p);
      }
      float s = Math.min(w, h) * (mapBadge ? 0.54f : 0.72f);
      float ox = cx - s * 0.5f, oy = cy - s * 0.5f;
      p.setStyle(Paint.Style.FILL);
      p.setColor(mapBadge ? 0xFFFDE047 : 0xFFE2E8F0);
      roof.reset();
      roof.moveTo(ox + s * 0.50f, oy + s * 0.08f);
      roof.lineTo(ox + s * 0.94f, oy + s * 0.48f);
      roof.lineTo(ox + s * 0.82f, oy + s * 0.48f);
      roof.lineTo(ox + s * 0.82f, oy + s * 0.90f);
      roof.lineTo(ox + s * 0.18f, oy + s * 0.90f);
      roof.lineTo(ox + s * 0.18f, oy + s * 0.48f);
      roof.lineTo(ox + s * 0.06f, oy + s * 0.48f);
      roof.close();
      c.drawPath(roof, p);

      p.setColor(mapBadge ? 0xFF0F172A : 0xFF0B1120);
      c.drawRoundRect(ox + s * 0.41f, oy + s * 0.56f, ox + s * 0.59f, oy + s * 0.90f, s * 0.05f, s * 0.05f, p);
    }
  }

  static class Dots extends Shape {
    @Override public void draw(Canvas c) {
      float w = getBounds().width(), h = getBounds().height();
      p.setColor(0xFFE2E8F0);
      float r = w * 0.085f;
      for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++)
        c.drawCircle(getBounds().left + w * (0.18f + 0.32f * i), getBounds().top + h * (0.18f + 0.32f * j), r, p);
    }
  }

  static class Plus extends Shape {
    @Override public void draw(Canvas c) {
      float w = getBounds().width(), h = getBounds().height(), x = getBounds().left, y = getBounds().top;
      p.setStyle(Paint.Style.STROKE);
      p.setColor(0xCC94A3B8);
      p.setStrokeWidth(w * 0.07f);
      p.setStrokeCap(Paint.Cap.ROUND);
      c.drawLine(x + w * 0.5f, y + h * 0.28f, x + w * 0.5f, y + h * 0.72f, p);
      c.drawLine(x + w * 0.28f, y + h * 0.5f, x + w * 0.72f, y + h * 0.5f, p);
    }
  }

  static class Gear extends Shape {
    @Override public void draw(Canvas c) {
      float w = getBounds().width(), x = getBounds().left + w / 2, y = getBounds().top + getBounds().height() / 2f;
      p.setStyle(Paint.Style.FILL);
      p.setColor(0xFF334155);
      for (int i = 0; i < 8; i++) {
        c.save();
        c.rotate(i * 45, x, y);
        c.drawRoundRect(x - w * 0.08f, y - w * 0.48f, x + w * 0.08f, y - w * 0.25f, w * 0.03f, w * 0.03f, p);
        c.restore();
      }
      c.drawCircle(x, y, w * 0.33f, p);
      p.setColor(0xFFFFFFFF);
      c.drawCircle(x, y, w * 0.13f, p);
    }
  }

  static class Target extends Shape {
    @Override public void draw(Canvas c) {
      float w = getBounds().width(), x = getBounds().left + w / 2, y = getBounds().top + getBounds().height() / 2f;
      p.setColor(0xFF2563EB);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(w * 0.1f);
      c.drawCircle(x, y, w * 0.3f, p);
      p.setStyle(Paint.Style.FILL);
      c.drawCircle(x, y, w * 0.12f, p);
      p.setStyle(Paint.Style.STROKE);
      c.drawLine(x, y - w * 0.5f, x, y - w * 0.32f, p);
      c.drawLine(x, y + w * 0.32f, x, y + w * 0.5f, p);
      c.drawLine(x - w * 0.5f, y, x - w * 0.32f, y, p);
      c.drawLine(x + w * 0.32f, y, x + w * 0.5f, y, p);
    }
  }

  static class Note extends Shape {
    @Override public void draw(Canvas c) {
      float w = getBounds().width(), h = getBounds().height(), x = getBounds().left, y = getBounds().top;
      p.setColor(0xCC94A3B8);
      c.drawCircle(x + w * 0.36f, y + h * 0.7f, w * 0.14f, p);
      c.drawRect(x + w * 0.46f, y + h * 0.2f, x + w * 0.5f, y + h * 0.7f, p);
      Path t = new Path();
      t.moveTo(x + w * 0.46f, y + h * 0.2f); t.lineTo(x + w * 0.74f, y + h * 0.28f); t.lineTo(x + w * 0.74f, y + h * 0.4f); t.lineTo(x + w * 0.5f, y + h * 0.33f); t.close();
      c.drawPath(t, p);
    }
  }

  static class Glyph extends Shape {
    static final int WIFI = 0, BT = 1, SUN = 2, CLOUD = 3, RAIN = 4, SNOW = 5;
    int kind;
    boolean off;
    final Path path = new Path();
    Glyph(int k) { kind = k; }
    @Override public void draw(Canvas c) {
      float w = getBounds().width(), h = getBounds().height(), x = getBounds().left, y = getBounds().top;
      p.setColor(off ? 0x8094A3B8 : 0xFFF8FAFC);
      p.setStrokeCap(Paint.Cap.ROUND);
      p.setStrokeJoin(Paint.Join.ROUND);
      if (kind == WIFI) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(w * 0.085f);
        float cx = x + w / 2, cy = y + h * 0.80f;
        for (int i = 1; i <= 3; i++) {
          float r = w * 0.19f * i;
          c.drawArc(cx - r, cy - r, cx + r, cy + r, 225, 90, false, p);
        }
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(cx, cy, w * 0.068f, p);
        if (off) {
          p.setStyle(Paint.Style.STROKE);
          p.setColor(0x99F87171);
          c.drawLine(x + w * 0.18f, y + h * 0.18f, x + w * 0.82f, y + h * 0.82f, p);
        }
      } else if (kind == BT) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(w * 0.078f);
        path.reset();
        path.moveTo(x + w * 0.30f, y + h * 0.31f);
        path.lineTo(x + w * 0.69f, y + h * 0.67f);
        path.lineTo(x + w * 0.50f, y + h * 0.86f);
        path.lineTo(x + w * 0.50f, y + h * 0.14f);
        path.lineTo(x + w * 0.69f, y + h * 0.33f);
        path.lineTo(x + w * 0.30f, y + h * 0.69f);
        c.drawPath(path, p);
      } else if (kind == SUN) {
        float cx = x + w * 0.5f, cy = y + h * 0.5f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x40FBBF24);
        c.drawCircle(cx, cy, w * 0.34f, p);
        p.setColor(0xFFFDE047);
        c.drawCircle(cx, cy, w * 0.21f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(w * 0.065f);
        p.setColor(0xFFFEF08A);
        for (int i = 0; i < 8; i++) {
          double a = Math.PI / 4 * i;
          c.drawLine(cx + (float) Math.cos(a) * w * 0.30f, cy + (float) Math.sin(a) * w * 0.30f,
              cx + (float) Math.cos(a) * w * 0.43f, cy + (float) Math.sin(a) * w * 0.43f, p);
        }
      } else {
        float by = (kind == RAIN || kind == SNOW) ? y + h * 0.53f : y + h * 0.64f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x3338BDF8);
        c.drawCircle(x + w * 0.50f, by - h * 0.04f, w * 0.34f, p);
        p.setColor(0xFFF1F5F9);
        c.drawCircle(x + w * 0.36f, by - h * 0.06f, w * 0.16f, p);
        c.drawCircle(x + w * 0.57f, by - h * 0.13f, w * 0.21f, p);
        c.drawRoundRect(x + w * 0.15f, by - h * 0.07f, x + w * 0.85f, by + h * 0.11f, h * 0.09f, h * 0.09f, p);
        if (kind == RAIN) {
          p.setStyle(Paint.Style.STROKE);
          p.setColor(0xFF38BDF8);
          p.setStrokeWidth(w * 0.058f);
          for (int i = 0; i < 3; i++) {
            float lx = x + w * (0.33f + 0.17f * i);
            c.drawLine(lx, y + h * 0.72f, lx - w * 0.05f, y + h * 0.87f, p);
          }
        } else if (kind == SNOW) {
          p.setStyle(Paint.Style.FILL);
          p.setColor(0xFFBAE6FD);
          for (int i = 0; i < 3; i++) {
            float sx = x + w * (0.32f + 0.18f * i);
            float sy = y + h * (i == 1 ? 0.83f : 0.76f);
            c.drawCircle(sx, sy, w * 0.045f, p);
          }
        }
      }
    }
  }

  class RoadMotionView extends View {
    static final int FX_NONE = 0;
    static final int FX_RAIN = 1;
    static final int FX_SNOW = 2;
    static final int FX_FOG = 3;
    static final int PARTICLE_COUNT = 72;

    final Paint roadFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint roadSheen = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint roadEdgeAO = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint horizonLine = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint horizonGlow = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint horizonBadgeBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint horizonBadgeBorder = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint horizonSpeedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint centerDash = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint curbTopFace = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint curbRiserFace = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint curbOuterWall = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint curbContactShadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint sideLine = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint rainPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint snowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint snowHaloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint fogPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint.FontMetrics speedFm = new Paint.FontMetrics();

    final Path roadPath = new Path();
    final Path topFacePath = new Path();
    final Path riserFacePath = new Path();
    final Path outerWallPath = new Path();
    final Path contactShadowPath = new Path();
    final Path mountainFarPath = new Path(), mountainNearPath = new Path(), snowPeakPath = new Path();
    final Paint mountainFarPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint mountainNearPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint snowPeakPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint skyAccentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final java.util.Random rng = new java.util.Random(42L);

    final float[] rx = new float[PARTICLE_COUNT];
    final float[] ry = new float[PARTICLE_COUNT];
    final float[] rspeed = new float[PARTICLE_COUNT];
    final float[] rsize = new float[PARTICLE_COUNT];
    final float[] rphase = new float[PARTICLE_COUNT];

    float phase = 0f, speedMps = 0f;
    float cachedW = -1f, cachedH = -1f;
    int cachedShaderWeather = -99;
    boolean cachedShaderNight = false;
    android.graphics.LinearGradient cachedAsphalt, cachedSheen, cachedFog, cachedNightGlow;
    int weatherMode = FX_NONE;
    boolean headlightGlow = false;
    boolean frostyRoad = false;
    long lastFrame = 0L;

    RoadMotionView(Context c) {
      super(c);
      setClickable(false);
      setFocusable(false);

      roadFill.setStyle(Paint.Style.FILL);
      roadSheen.setStyle(Paint.Style.FILL);

      roadEdgeAO.setStyle(Paint.Style.STROKE);
      roadEdgeAO.setStrokeCap(Paint.Cap.ROUND);
      roadEdgeAO.setColor(0x99020617);

      horizonGlow.setStyle(Paint.Style.STROKE);
      horizonGlow.setStrokeCap(Paint.Cap.ROUND);
      horizonGlow.setColor(0x3038BDF8);

      horizonLine.setStyle(Paint.Style.STROKE);
      horizonLine.setStrokeCap(Paint.Cap.ROUND);
      horizonLine.setColor(0xA694A3B8);

      horizonBadgeBg.setStyle(Paint.Style.FILL);
      horizonBadgeBg.setColor(0xF50B1120);

      horizonBadgeBorder.setStyle(Paint.Style.STROKE);
      horizonBadgeBorder.setColor(0xE638BDF8);
      horizonBadgeBorder.setStrokeWidth(dp(1.8f));

      horizonSpeedPaint.setColor(0xFFF8FAFC);
      horizonSpeedPaint.setTextSize(dp(24f));
      horizonSpeedPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
      horizonSpeedPaint.setTextAlign(Paint.Align.CENTER);

      centerDash.setStyle(Paint.Style.STROKE);
      centerDash.setStrokeCap(Paint.Cap.ROUND);

      curbTopFace.setStyle(Paint.Style.FILL);
      curbRiserFace.setStyle(Paint.Style.FILL);
      curbOuterWall.setStyle(Paint.Style.FILL);
      curbContactShadow.setStyle(Paint.Style.FILL);

      sideLine.setStyle(Paint.Style.STROKE);
      sideLine.setStrokeCap(Paint.Cap.ROUND);
      sideLine.setColor(0xE6E2E8F0);

      rainPaint.setColor(0xB893C5FD);
      rainPaint.setStyle(Paint.Style.STROKE);
      rainPaint.setStrokeCap(Paint.Cap.ROUND);

      snowPaint.setColor(0xF2F8FAFC);
      snowPaint.setStyle(Paint.Style.FILL);
      snowHaloPaint.setColor(0x33BAE6FD);
      snowHaloPaint.setStyle(Paint.Style.FILL);

      fogPaint.setStyle(Paint.Style.FILL);

      for (int i = 0; i < PARTICLE_COUNT; i++) {
        rx[i] = rng.nextFloat();
        ry[i] = rng.nextFloat();
        rspeed[i] = 0.72f + rng.nextFloat() * 0.76f;
        rsize[i] = 0.75f + rng.nextFloat() * 0.85f;
        rphase[i] = rng.nextFloat() * 6.2831853f;
      }
    }

    @Override public boolean dispatchTouchEvent(MotionEvent ev) {
      return false;
    }

    float roadPerspective(float t) {
      float c = Math.max(0f, Math.min(1f, t));
      return c * c * 0.64f + c * 0.36f;
    }

    void setSpeedMps(float mps) {
      speedMps = Math.max(0f, Math.min(61.1f, mps));
      lastFrame = SystemClock.uptimeMillis();
      invalidate();
    }

    void setHeadlightGlow(boolean active) {
      if (headlightGlow != active) {
        headlightGlow = active;
        cachedAsphalt = null;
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
      cachedAsphalt = null;
      lastFrame = SystemClock.uptimeMillis();
      invalidate();
    }

    void ensureShaders(float w, float h, float cx, float topY, float botY) {
      if (w == cachedW && h == cachedH && cachedAsphalt != null
          && cachedShaderWeather == weatherMode && cachedShaderNight == headlightGlow) return;
      cachedW = w;
      cachedH = h;
      cachedShaderWeather = weatherMode;
      cachedShaderNight = headlightGlow;
      int asphaltTop = headlightGlow ? 0xFF1B2939 : 0xFFB7C2C8;
      int asphaltMid = headlightGlow ? 0xFF111C2B : 0xFF929FA6;
      int asphaltBottom = headlightGlow ? 0xFF080F1A : 0xFF6D7A82;
      if (weatherMode == FX_RAIN) {
        asphaltTop = headlightGlow ? 0xFF172638 : 0xFF91AAB5;
        asphaltMid = headlightGlow ? 0xFF101B2A : 0xFF718C98;
        asphaltBottom = headlightGlow ? 0xFF080F19 : 0xFF526B77;
      } else if (weatherMode == FX_SNOW) {
        asphaltTop = headlightGlow ? 0xFF263747 : 0xFFD0DADF;
        asphaltMid = headlightGlow ? 0xFF172535 : 0xFFABB8C0;
        asphaltBottom = headlightGlow ? 0xFF0A1420 : 0xFF8998A1;
      } else if (weatherMode == FX_FOG) {
        asphaltTop = headlightGlow ? 0xFF263747 : 0xFFB8C2C8;
        asphaltMid = headlightGlow ? 0xFF172535 : 0xFF9EABB2;
        asphaltBottom = headlightGlow ? 0xFF0A1420 : 0xFF7E8C94;
      }
      cachedAsphalt = new android.graphics.LinearGradient(
          cx, topY, cx, botY,
          new int[]{asphaltTop, asphaltMid, asphaltBottom},
          new float[]{0f, 0.54f, 1f},
          android.graphics.Shader.TileMode.CLAMP);
      cachedSheen = new android.graphics.LinearGradient(
          cx - w * 0.22f, topY, cx + w * 0.22f, botY,
          new int[]{0x0038BDF8, 0x2B7DD3FC, 0x0038BDF8},
          new float[]{0f, 0.5f, 1f},
          android.graphics.Shader.TileMode.CLAMP);
      cachedFog = new android.graphics.LinearGradient(
          0f, 0f, 0f, h,
          new int[]{0x80CBD5E1, 0x5994A3B8, 0x8CE2E8F0},
          new float[]{0f, 0.5f, 1f},
          android.graphics.Shader.TileMode.CLAMP);
      cachedNightGlow = new android.graphics.LinearGradient(
          0f, 0f, 0f, h,
          new int[]{0x1438BDF8, 0x00000000, 0x1C38BDF8},
          new float[]{0f, 0.55f, 1f},
          android.graphics.Shader.TileMode.CLAMP);
    }

    @Override protected void onDraw(Canvas cv) {
      float w = getWidth(), h = getHeight();
      if (w <= 0 || h <= 0) return;

      float cx = w * 0.5f;
      float topY = h * 0.225f;
      float roadTopY = topY + dp(4f);
      float botY = h * 0.90f;
      float topHalf = w * 0.085f;
      float botHalf = w * 0.43f;
      ensureShaders(w, h, cx, topY, botY);

      long now = SystemClock.uptimeMillis();
      float dt = lastFrame > 0L ? Math.min(0.05f, (now - lastFrame) / 1000f) : 0.016f;
      lastFrame = now;

      float effSpeed = speedMps > 0.05f ? speedMps : 0f;
      boolean drivingFast = effSpeed > 0.05f;
      boolean weatherAnim = weatherMode == FX_RAIN || weatherMode == FX_SNOW;

      mountainFarPaint.setStyle(Paint.Style.FILL);
      mountainNearPaint.setStyle(Paint.Style.FILL);
      if (weatherMode == FX_FOG) {
        mountainFarPaint.setColor(headlightGlow ? 0xFF344354 : 0xFF9AA9B7);
        mountainNearPaint.setColor(headlightGlow ? 0xFF26384A : 0xFF718394);
      } else if (weatherMode == FX_RAIN) {
        mountainFarPaint.setColor(headlightGlow ? 0xFF172638 : 0xFF536879);
        mountainNearPaint.setColor(headlightGlow ? 0xFF101B29 : 0xFF344B5C);
      } else if (weatherMode == FX_SNOW) {
        mountainFarPaint.setColor(headlightGlow ? 0xFF293C50 : 0xFF8196A8);
        mountainNearPaint.setColor(headlightGlow ? 0xFF1B2B3D : 0xFF5C7184);
      } else {
        mountainFarPaint.setColor(headlightGlow ? 0xFF18283B : 0xFF60758A);
        mountainNearPaint.setColor(headlightGlow ? 0xFF101D2D : 0xFF405A70);
      }
      snowPeakPaint.setStyle(Paint.Style.FILL);
      snowPeakPaint.setColor(headlightGlow ? 0xFF9EADBD : 0xFFE7F0F7);

      mountainFarPath.reset();
      mountainFarPath.moveTo(0f, roadTopY);
      mountainFarPath.lineTo(w*.07f, topY-dp(12f));
      mountainFarPath.lineTo(w*.16f, topY-dp(3f));
      mountainFarPath.lineTo(w*.27f, topY-dp(58f));
      mountainFarPath.lineTo(w*.34f, topY-dp(28f));
      mountainFarPath.lineTo(w*.43f, topY-dp(44f));
      mountainFarPath.lineTo(w*.51f, topY-dp(8f));
      mountainFarPath.lineTo(w*.63f, topY-dp(52f));
      mountainFarPath.lineTo(w*.72f, topY-dp(16f));
      mountainFarPath.lineTo(w*.83f, topY-dp(64f));
      mountainFarPath.lineTo(w*.91f, topY-dp(22f));
      mountainFarPath.lineTo(w, topY-dp(8f));
      mountainFarPath.lineTo(w, roadTopY);
      mountainFarPath.close();
      cv.drawPath(mountainFarPath, mountainFarPaint);

      mountainNearPath.reset();
      mountainNearPath.moveTo(0f, roadTopY);
      mountainNearPath.lineTo(w*.10f, topY+dp(1f));
      mountainNearPath.lineTo(w*.21f, topY-dp(22f));
      mountainNearPath.lineTo(w*.30f, topY+dp(1f));
      mountainNearPath.lineTo(w*.42f, topY-dp(18f));
      mountainNearPath.lineTo(w*.53f, topY+dp(1f));
      mountainNearPath.lineTo(w*.66f, topY-dp(26f));
      mountainNearPath.lineTo(w*.77f, topY+dp(1f));
      mountainNearPath.lineTo(w*.89f, topY-dp(19f));
      mountainNearPath.lineTo(w, topY+dp(1f));
      mountainNearPath.lineTo(w, roadTopY);
      mountainNearPath.close();
      cv.drawPath(mountainNearPath, mountainNearPaint);

      snowPeakPath.reset();
      snowPeakPath.moveTo(w*.27f, topY-dp(58f));
      snowPeakPath.lineTo(w*.238f, topY-dp(37f));
      snowPeakPath.lineTo(w*.265f, topY-dp(44f));
      snowPeakPath.lineTo(w*.29f, topY-dp(40f));
      snowPeakPath.close();
      cv.drawPath(snowPeakPath, snowPeakPaint);
      snowPeakPath.reset();
      snowPeakPath.moveTo(w*.63f, topY-dp(52f));
      snowPeakPath.lineTo(w*.602f, topY-dp(34f));
      snowPeakPath.lineTo(w*.63f, topY-dp(40f));
      snowPeakPath.lineTo(w*.658f, topY-dp(36f));
      snowPeakPath.close();
      cv.drawPath(snowPeakPath, snowPeakPaint);
      snowPeakPath.reset();
      snowPeakPath.moveTo(w*.83f, topY-dp(64f));
      snowPeakPath.lineTo(w*.802f, topY-dp(44f));
      snowPeakPath.lineTo(w*.83f, topY-dp(50f));
      snowPeakPath.lineTo(w*.858f, topY-dp(45f));
      snowPeakPath.close();
      cv.drawPath(snowPeakPath, snowPeakPaint);

      skyAccentPaint.setStyle(Paint.Style.FILL);
      float skyCenterX = cx;
      float skyCenterY = topY - dp(44f);
      if (headlightGlow) {
        skyAccentPaint.setColor(0xFFE7F0FA);
        cv.drawCircle(skyCenterX, skyCenterY, dp(11f), skyAccentPaint);
        skyAccentPaint.setColor(0xFF101D2D);
        cv.drawCircle(skyCenterX + dp(5f), skyCenterY - dp(3f), dp(9.5f), skyAccentPaint);
        skyAccentPaint.setColor(0xBBDCEBFA);
        cv.drawCircle(w*.36f, topY-dp(62f), dp(1.4f), skyAccentPaint);
        cv.drawCircle(w*.64f, topY-dp(66f), dp(1.2f), skyAccentPaint);
      } else {
        skyAccentPaint.setColor(0x55FFF0C2);
        cv.drawCircle(skyCenterX, skyCenterY, dp(22f), skyAccentPaint);
        skyAccentPaint.setColor(0xFFFFD98A);
        cv.drawCircle(skyCenterX, skyCenterY, dp(12f), skyAccentPaint);
        skyAccentPaint.setStyle(Paint.Style.STROKE);
        skyAccentPaint.setStrokeWidth(dp(2f));
        for (int ray = 0; ray < 8; ray++) {
          double a = Math.PI * ray / 4.0;
          float x1 = skyCenterX + (float)Math.cos(a) * dp(16f);
          float y1 = skyCenterY + (float)Math.sin(a) * dp(16f);
          float x2 = skyCenterX + (float)Math.cos(a) * dp(21f);
          float y2 = skyCenterY + (float)Math.sin(a) * dp(21f);
          cv.drawLine(x1, y1, x2, y2, skyAccentPaint);
        }
        skyAccentPaint.setStyle(Paint.Style.FILL);
      }

      roadPath.reset();
      roadPath.moveTo(cx - topHalf, roadTopY);
      roadPath.lineTo(cx + topHalf, roadTopY);
      roadPath.lineTo(cx + botHalf, botY);
      roadPath.lineTo(cx - botHalf, botY);
      roadPath.close();

      roadFill.setShader(cachedAsphalt);
      cv.drawPath(roadPath, roadFill);

      if (weatherMode == FX_RAIN || frostyRoad) {
        roadSheen.setShader(cachedSheen);
        cv.drawPath(roadPath, roadSheen);
      }

      float span = botY - roadTopY;
      curbOuterWall.setStyle(Paint.Style.FILL);
      curbOuterWall.setColor(weatherMode == FX_SNOW ? 0xFFD7E1E8 : (weatherMode == FX_RAIN ? 0xFF27343A : 0xFF343C40));

      for (int side = -1; side <= 1; side += 2) {
        topFacePath.reset();
        topFacePath.moveTo(cx + side * topHalf, roadTopY);
        topFacePath.lineTo(cx + side * (topHalf + w * 0.075f), roadTopY);
        topFacePath.lineTo(cx + side * (botHalf + w * 0.16f), botY);
        topFacePath.lineTo(cx + side * botHalf, botY);
        topFacePath.close();
        cv.drawPath(topFacePath, curbOuterWall);
      }

      if (weatherMode == FX_RAIN) {
        curbTopFace.setStyle(Paint.Style.FILL);
        curbTopFace.setColor(headlightGlow ? 0x6655BCEB : 0x9956B4C8);
        for (int side = -1; side <= 1; side += 2) {
          for (int i = 0; i < 5; i++) {
            float t = (i * 0.23f + phase * 0.30f) % 1f;
            float q = roadPerspective(t);
            float y = roadTopY + (botY-roadTopY) * q;
            float half = topHalf + (botHalf - topHalf) * q;
            float x = cx + side * (half + w * (0.055f + 0.075f*q));
            float pw = dp(7f+13f*q), ph = dp(2.2f+2.2f*q);
            cv.drawOval(x-pw, y-ph, x+pw, y+ph, curbTopFace);
            curbContactShadow.setColor(headlightGlow ? 0x6655BCEB : 0x667CE6F6);
            curbContactShadow.setStrokeWidth(dp(1f+q));
            cv.drawLine(x-pw*.55f, y, x+pw*.55f, y-dp(1f), curbContactShadow);
          }
        }
      } else if (weatherMode == FX_SNOW || frostyRoad) {
        curbTopFace.setStyle(Paint.Style.STROKE);
        curbTopFace.setColor(headlightGlow ? 0x6686A9C4 : 0x99FFFFFF);
        curbTopFace.setStrokeWidth(dp(1.4f));
        for (int side = -1; side <= 1; side += 2) {
          cv.drawLine(cx + side*(topHalf+w*.075f), roadTopY,
              cx + side*(botHalf+w*.16f), botY, curbTopFace);
        }
        curbTopFace.setStyle(Paint.Style.FILL);
      }

      curbRiserFace.setStyle(Paint.Style.FILL);
      curbRiserFace.setColor(0xFF59636D);
      curbTopFace.setStyle(Paint.Style.FILL);
      curbTopFace.setColor(0xFFADB5BC);

      for (int side = -1; side <= 1; side += 2) {
        float innerTop = cx + side * topHalf;
        float innerBot = cx + side * botHalf;
        float outerTop = innerTop + side * dp(5f);
        float outerBot = innerBot + side * dp(11f);

        topFacePath.reset();
        topFacePath.moveTo(innerTop, roadTopY);
        topFacePath.lineTo(outerTop, roadTopY);
        topFacePath.lineTo(outerBot, botY);
        topFacePath.lineTo(innerBot, botY);
        topFacePath.close();
        cv.drawPath(topFacePath, curbRiserFace);

        outerWallPath.reset();
        outerWallPath.moveTo(innerTop, roadTopY);
        outerWallPath.lineTo(outerTop, roadTopY);
        outerWallPath.lineTo(outerBot, botY);
        outerWallPath.lineTo(innerBot, botY);
        outerWallPath.close();
        cv.drawPath(outerWallPath, curbTopFace);
      }

      curbContactShadow.setStyle(Paint.Style.STROKE);
      curbContactShadow.setStrokeCap(Paint.Cap.ROUND);
      curbContactShadow.setColor(0xFF87939B);

      for (int side = -1; side <= 1; side += 2) {
        float railTopX = cx + side * (topHalf + w * 0.052f);
        float railBotX = cx + side * (botHalf + w * 0.105f);

        curbContactShadow.setStrokeWidth(dp(1.7f));
        cv.drawLine(railTopX, roadTopY + dp(3f), railBotX, botY, curbContactShadow);

        curbContactShadow.setColor(0xFF52616B);
        curbContactShadow.setStrokeWidth(dp(1.1f));
        cv.drawLine(railTopX + side * dp(1f), roadTopY + dp(4.5f), railBotX + side * dp(2.2f), botY, curbContactShadow);

        curbContactShadow.setColor(0xFF9EA6AD);
        for (int i = 0; i < 6; i++) {
          float t = (i * 0.167f + phase * 0.45f) % 1f;
          float q = roadPerspective(t);
          float py = roadTopY + span * q;
          float px = railTopX + (railBotX - railTopX) * q;
          float postH = dp(4f + 7f * q);
          curbContactShadow.setStrokeWidth(dp(1.2f + 1.3f * q));
          cv.drawLine(px, py - postH * 0.4f, px, py + postH, curbContactShadow);
        }

        curbContactShadow.setColor(0xFF6B7D65);
        for (int i = 0; i < 6; i++) {
          float t = ((i * 0.167f + 0.08f) + phase * 0.45f) % 1f;
          float q = roadPerspective(t);
          float gy = roadTopY + span * q;
          float gx = cx + side * ((topHalf + w * 0.072f) + ((botHalf + w * 0.15f) - (topHalf + w * 0.072f)) * q);
          float gh = dp(3f + 4.5f * q);
          curbContactShadow.setStrokeWidth(dp(1.1f + 0.9f * q));
          cv.drawLine(gx, gy, gx - side * dp(1.5f), gy - gh, curbContactShadow);
          cv.drawLine(gx + side * dp(1.2f), gy, gx + side * dp(2.2f), gy - gh * 0.85f, curbContactShadow);
        }

        curbContactShadow.setColor(0xFF87939B);
      }

      if (weatherMode == FX_SNOW) {
        curbTopFace.setStyle(Paint.Style.STROKE);
        curbTopFace.setColor(0x88FFFFFF);
        for (int side = -1; side <= 1; side += 2) {
          float rTop = cx + side * (topHalf + w * 0.052f);
          float rBot = cx + side * (botHalf + w * 0.105f);
          curbTopFace.setStrokeWidth(dp(1.1f));
          cv.drawLine(rTop, roadTopY + dp(2.5f), rBot, botY - dp(1f), curbTopFace);
        }
        curbTopFace.setStyle(Paint.Style.FILL);
      }

      horizonLine.setStrokeWidth(dp(2.0f));
      horizonLine.setColor(0xD6CBD5E1);
      cv.drawLine(cx - topHalf - w * 0.075f, roadTopY, cx + topHalf + w * 0.075f, roadTopY, horizonLine);

      sideLine.setColor(frostyRoad ? 0xF2E0F2FE : 0xF7FFFFFF);
      sideLine.setStrokeWidth(dp(3.2f));
      cv.drawLine(cx - topHalf * 0.93f, roadTopY, cx - botHalf * 0.925f, botY, sideLine);
      cv.drawLine(cx + topHalf * 0.93f, roadTopY, cx + botHalf * 0.925f, botY, sideLine);

      if (drivingFast) {
        float rate = (0.36f + effSpeed * 0.11f) * 2.1f;
        phase = (phase + dt * rate) % 1f;
      }

      int segments = 6;
      centerDash.setColor(frostyRoad ? 0xFFF0F9FF : 0xFFF8FAFC);
      for (int i = 0; i < segments; i++) {
        float t1 = (i + phase) / (float) segments;
        float t2 = Math.min(1f, t1 + 0.068f);
        if (t1 >= 1f) continue;

        float q1 = roadPerspective(t1);
        float q2 = roadPerspective(t2);
        float y1 = roadTopY + span * q1;
        float y2 = roadTopY + span * q2;
        if (y2 <= y1 + dp(1.5f)) continue;

        centerDash.setStrokeWidth(dp(2.1f + 4.3f * ((q1 + q2) * 0.5f)));
        centerDash.setAlpha((int) (130 + 125 * ((q1 + q2) * 0.5f)));
        cv.drawLine(cx, y1, cx, y2, centerDash);
      }

      String speedText = horizonSpeedText();
      float textW = horizonSpeedPaint.measureText(speedText);
      float badgeW = Math.max(dp(116f), textW + dp(34f));
      float badgeH = dp(40f);
      float badgeTop = Math.max(dp(6f), topY - badgeH - dp(8f));
      float badgeBot = badgeTop + badgeH;
      float badgeLeft = cx - badgeW * 0.5f;
      float badgeRight = cx + badgeW * 0.5f;
      float badgeR = badgeH * 0.5f;

      cv.drawRoundRect(badgeLeft, badgeTop, badgeRight, badgeBot, badgeR, badgeR, horizonBadgeBg);
      cv.drawRoundRect(badgeLeft, badgeTop, badgeRight, badgeBot, badgeR, badgeR, horizonBadgeBorder);

      horizonSpeedPaint.getFontMetrics(speedFm);
      float textBaseline = (badgeTop + badgeBot) * 0.5f - (speedFm.ascent + speedFm.descent) * 0.5f;
      cv.drawText(speedText, cx, textBaseline, horizonSpeedPaint);

      if (headlightGlow) {
        fogPaint.setShader(cachedNightGlow);
        cv.drawRect(0f, 0f, w, h, fogPaint);
        fogPaint.setShader(null);
      }

      if (weatherMode == FX_FOG) {
        fogPaint.setShader(cachedFog);
        cv.drawRect(0f, 0f, w, h, fogPaint);
        fogPaint.setShader(null);
      }

      if (weatherMode == FX_RAIN) {
        for (int i = 0; i < PARTICLE_COUNT; i++) {
          ry[i] = (ry[i] + dt * (1.28f * rspeed[i] + effSpeed * 0.02f)) % 1f;
          rx[i] = (rx[i] - dt * 0.16f * rspeed[i] + 1f) % 1f;
          float x = rx[i] * w;
          float y = ry[i] * h;
          float len = dp(11f + 10f * rsize[i]);
          rainPaint.setStrokeWidth(dp(1.0f + 0.75f * rsize[i]));
          rainPaint.setAlpha((int) (135 + 95 * (rsize[i] / 1.6f)));
          cv.drawLine(x, y, x - len * 0.25f, y + len, rainPaint);
        }
      } else if (weatherMode == FX_SNOW) {
        float timeSec = now / 1000f;
        for (int i = 0; i < PARTICLE_COUNT; i++) {
          ry[i] = (ry[i] + dt * (0.20f * rspeed[i] + effSpeed * 0.004f)) % 1f;
          float sway = (float) Math.sin(timeSec * 1.85f + rphase[i]) * dp(9f);
          float x = (rx[i] * w + sway + w) % w;
          float y = ry[i] * h;
          float rad = dp(2.0f + 2.2f * rsize[i]);
          snowHaloPaint.setAlpha((int) (45 + 35 * (rsize[i] / 1.6f)));
          snowPaint.setAlpha((int) (195 + 60 * (rsize[i] / 1.6f)));
          cv.drawCircle(x, y, rad * 1.8f, snowHaloPaint);
          cv.drawCircle(x, y, rad, snowPaint);
        }
      }

      if (drivingFast || weatherAnim) postInvalidateOnAnimation();
    }
  }

  static class NavStep {
    final GeoPoint point;
    final String instruction;
    final double distanceMeters;
    NavStep(GeoPoint point, String instruction, double distanceMeters) {
      this.point = point;
      this.instruction = instruction;
      this.distanceMeters = distanceMeters;
    }
  }

  GeoPoint getSavedHomePoint() {
    SharedPreferences sp = getSharedPreferences("home", MODE_PRIVATE);
    if (!sp.contains("saved_home_lat") || !sp.contains("saved_home_lon")) return null;
    double lat = Double.longBitsToDouble(sp.getLong("saved_home_lat", 0L));
    double lon = Double.longBitsToDouble(sp.getLong("saved_home_lon", 0L));
    if (Math.abs(lat) < 0.0001 && Math.abs(lon) < 0.0001) return null;
    return new GeoPoint(lat, lon);
  }

  String getSavedHomeLabel() {
    return getSharedPreferences("home", MODE_PRIVATE).getString("saved_home_label", "Evim");
  }

  void saveCurrentLocationAsHome() {
    GeoPoint gp = lastLoc != null ? new GeoPoint(lastLoc.getLatitude(), lastLoc.getLongitude())
        : (map != null && map.getMapCenter() != null ? new GeoPoint(map.getMapCenter().getLatitude(), map.getMapCenter().getLongitude()) : null);
    if (gp == null) {
      Toast.makeText(this, "Konum bulunamadı", Toast.LENGTH_SHORT).show();
      return;
    }
    String label = street != null && street.getText() != null ? street.getText().toString().trim() : "Evim";
    if (label.isEmpty() || label.contains("GPS")) label = "Evim";
    getSharedPreferences("home", MODE_PRIVATE).edit()
        .putLong("saved_home_lat", Double.doubleToRawLongBits(gp.getLatitude()))
        .putLong("saved_home_lon", Double.doubleToRawLongBits(gp.getLongitude()))
        .putString("saved_home_label", label)
        .apply();
    refreshHomeMarkerOnMap();
    Toast.makeText(this, "Ev konumu kaydedildi: " + label, Toast.LENGTH_SHORT).show();
  }

  void refreshHomeMarkerOnMap() {
    if (map == null) return;
    if (homeMapMarker != null) {
      try { map.getOverlays().remove(homeMapMarker); } catch (Exception ignored) {}
      homeMapMarker = null;
    }
    GeoPoint hp = getSavedHomePoint();
    if (hp == null) {
      map.invalidate();
      return;
    }
    homeMapMarker = new org.osmdroid.views.overlay.Marker(map);
    homeMapMarker.setPosition(hp);
    homeMapMarker.setTitle("🏠 " + getSavedHomeLabel());
    homeMapMarker.setAnchor(org.osmdroid.views.overlay.Marker.ANCHOR_CENTER, org.osmdroid.views.overlay.Marker.ANCHOR_CENTER);
    try {
      int sz = dp(44);
      Bitmap bm = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888);
      Canvas cv = new Canvas(bm);
      HomeHouse houseDrawable = new HomeHouse(true);
      houseDrawable.setBounds(0, 0, sz, sz);
      houseDrawable.draw(cv);
      homeMapMarker.setIcon(new android.graphics.drawable.BitmapDrawable(getResources(), bm));
    } catch (Exception ignored) {}
    map.getOverlays().add(homeMapMarker);
    map.invalidate();
  }

  boolean isNavVoiceEnabled() {
    return getSharedPreferences("home", MODE_PRIVATE).getBoolean("nav_voice_enabled", true);
  }

  void setNavVoiceEnabled(boolean enabled) {
    getSharedPreferences("home", MODE_PRIVATE).edit().putBoolean("nav_voice_enabled", enabled).apply();
    if (!enabled && navTts != null) {
      try { navTts.stop(); } catch (Exception ignored) {}
    }
    updateNavVoiceButton();
  }

  void updateNavVoiceButton() {
    if (navVoiceToggleTv == null) return;
    boolean on = isNavVoiceEnabled();
    navVoiceToggleTv.setText(on ? "🔊 Ses Açık" : "🔇 Ses Kapalı");
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(on ? 0xFF0369A1 : 0xFF334155);
    bg.setCornerRadius(dp(12));
    navVoiceToggleTv.setBackground(bg);
  }

  void speakNavTurkish(String text) {
    if (text == null || text.trim().isEmpty()) return;
    if (!isNavVoiceEnabled()) return;
    long now = SystemClock.elapsedRealtime();
    if (text.equals(lastNavSpoken) && now - lastNavVoiceMs < 12000L) return;
    lastNavSpoken = text;
    lastNavVoiceMs = now;
    if (navTts == null) {
      navTts = new android.speech.tts.TextToSpeech(getApplicationContext(), status -> {
        if (status == android.speech.tts.TextToSpeech.SUCCESS) {
          navTtsReady = true;
          try { navTts.setLanguage(new Locale("tr", "TR")); } catch (Exception ignored) {}
          try { navTts.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "kesh_nav"); } catch (Exception ignored) {}
        }
      });
      return;
    }
    if (navTtsReady) {
      try { navTts.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "kesh_nav"); } catch (Exception ignored) {}
    }
  }

  void ensureNavBanner() {
    if (navBannerBox != null || mapBox == null) return;
    navBannerBox = new LinearLayout(this);
    navBannerBox.setOrientation(LinearLayout.HORIZONTAL);
    navBannerBox.setGravity(Gravity.CENTER_VERTICAL);
    navBannerBox.setPadding(dp(16), dp(10), dp(12), dp(10));
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(0xEE0F172A);
    bg.setStroke(dp(1.5f), 0xFF38BDF8);
    bg.setCornerRadius(dp(16));
    navBannerBox.setBackground(bg);
    navBannerBox.setElevation(dp(10));

    navBannerTv = text(17, 0xFFF8FAFC, "sans-serif-medium");
    navBannerTv.setSingleLine(true);
    navBannerTv.setEllipsize(TextUtils.TruncateAt.END);
    navBannerBox.addView(navBannerTv, new LinearLayout.LayoutParams(0, -2, 1f));

    navVoiceToggleTv = text(14, 0xFFFFFFFF, "sans-serif-medium");
    navVoiceToggleTv.setPadding(dp(12), dp(8), dp(12), dp(8));
    press(navVoiceToggleTv);
    navVoiceToggleTv.setOnClickListener(v -> {
      boolean next = !isNavVoiceEnabled();
      setNavVoiceEnabled(next);
      Toast.makeText(this, next ? "Sesli yönlendirme açıldı" : "Sesli yönlendirme kapatıldı", Toast.LENGTH_SHORT).show();
    });
    LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(-2, -2);
    vlp.leftMargin = dp(8);
    navBannerBox.addView(navVoiceToggleTv, vlp);
    updateNavVoiceButton();

    navCancelTv = text(14, 0xFFFFFFFF, "sans-serif-medium");
    navCancelTv.setText("✕ İptal");
    navCancelTv.setPadding(dp(12), dp(8), dp(12), dp(8));
    GradientDrawable cBg = new GradientDrawable();
    cBg.setColor(0xFF991B1B);
    cBg.setCornerRadius(dp(12));
    navCancelTv.setBackground(cBg);
    press(navCancelTv);
    navCancelTv.setOnClickListener(v -> clearNavRoute());
    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, -2);
    clp.leftMargin = dp(8);
    navBannerBox.addView(navCancelTv, clp);

    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
    lp.setMargins(dp(14), dp(46), dp(126), 0);
    mapBox.addView(navBannerBox, lp);
  }

  void clearNavRoute() {
    navTargetPt = null;
    navTargetLabel = "";
    navSteps.clear();
    navStepIdx = 0;
    if (navRouteLine != null && map != null) {
      try { map.getOverlays().remove(navRouteLine); } catch (Exception ignored) {}
      navRouteLine = null;
      map.invalidate();
    }
    if (navBannerBox != null) navBannerBox.setVisibility(View.GONE);
    if (navTts != null) { try { navTts.stop(); } catch (Exception ignored) {} }
  }

  String formatTurkishManeuver(String type, String modifier, String roadName) {
    String road = (roadName != null && !roadName.trim().isEmpty()) ? " (" + roadName.trim() + ")" : "";
    if ("arrive".equals(type)) return "Hedefe ulaştınız" + road;
    if ("depart".equals(type)) return "Yola çıkın" + road;
    if ("roundabout".equals(type) || "rotary".equals(type)) return "Dönel kavşağa girin" + road;
    if (modifier != null) {
      if (modifier.contains("sharp left")) return "Keskin sola dönün" + road;
      if (modifier.contains("slight left")) return "Hafif sola yönelin" + road;
      if (modifier.contains("left")) return "Sola dönün" + road;
      if (modifier.contains("sharp right")) return "Keskin sağa dönün" + road;
      if (modifier.contains("slight right")) return "Hafif sağa yönelin" + road;
      if (modifier.contains("right")) return "Sağa dönün" + road;
      if (modifier.contains("uturn")) return "U dönüşü yapın" + road;
    }
    return "Düz devam edin" + road;
  }

  void searchAndNavigateQuery(final String query) {
    if (query == null || query.trim().isEmpty()) return;
    final String q = query.trim();
    lastSpokenNavQuery = q;
    ensureNavBanner();
    navBannerBox.setVisibility(View.VISIBLE);
    navBannerTv.setText("🔍 Aranıyor: " + q);
    new Thread(() -> {
      GeoPoint found = null;
      String foundLabel = q;
      try {
        URL u = new URL("https://nominatim.openstreetmap.org/search?format=jsonv2&limit=1&accept-language=tr&q="
            + java.net.URLEncoder.encode(q, "UTF-8"));
        HttpURLConnection c = (HttpURLConnection) u.openConnection();
        c.setRequestProperty("User-Agent", USER_AGENT);
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        String body;
        try (InputStream in = c.getInputStream(); Scanner sc = new Scanner(in, "UTF-8").useDelimiter("\\A")) {
          body = sc.hasNext() ? sc.next() : "[]";
        }
        JSONArray a = new JSONArray(body);
        if (a.length() > 0) {
          JSONObject o = a.getJSONObject(0);
          found = new GeoPoint(Double.parseDouble(o.getString("lat")), Double.parseDouble(o.getString("lon")));
          String dn = o.optString("name", "");
          if (dn.isEmpty()) dn = o.optString("display_name", q).split(",")[0];
          foundLabel = dn;
        }
      } catch (Exception ignored) {}

      if (found == null) {
        try {
          if (Geocoder.isPresent()) {
            List<Address> list = new Geocoder(this, new Locale("tr", "TR")).getFromLocationName(q, 1);
            if (list != null && !list.isEmpty()) {
              Address ad = list.get(0);
              found = new GeoPoint(ad.getLatitude(), ad.getLongitude());
              if (ad.getFeatureName() != null) foundLabel = ad.getFeatureName();
            }
          }
        } catch (Exception ignored) {}
      }

      final GeoPoint target = found;
      final String targetName = foundLabel;
      ui.post(() -> {
        if (target == null) {
          navBannerTv.setText("❌ Konum bulunamadı: " + q);
          Toast.makeText(this, "Konum bulunamadı: " + q, Toast.LENGTH_LONG).show();
          return;
        }
        startNavigationToPoint(target, targetName);
      });
    }).start();
  }

  void startNavigationToPoint(final GeoPoint target, final String label) {
    if (target == null || map == null) return;
    navTargetPt = target;
    navTargetLabel = (label == null || label.trim().isEmpty()) ? "Hedef" : label.trim();
    ensureNavBanner();
    navBannerBox.setVisibility(View.VISIBLE);
    navBannerTv.setText("🧭 Rota hesaplanıyor: " + navTargetLabel);

    GeoPoint origin = lastLoc != null ? new GeoPoint(lastLoc.getLatitude(), lastLoc.getLongitude())
        : (map.getMapCenter() != null ? new GeoPoint(map.getMapCenter().getLatitude(), map.getMapCenter().getLongitude()) : null);
    if (origin == null) {
      navBannerTv.setText("📍 GPS konumu bekleniyor...");
      return;
    }

    final GeoPoint startPt = origin;
    final String routePref = getSharedPreferences("home", MODE_PRIVATE).getString("route_provider", "auto");
    new Thread(() -> {
      List<GeoPoint> routePts = new ArrayList<>();
      List<NavStep> parsedSteps = new ArrayList<>();
      String usedEngine = fetchRouteWithFallback(routePref, startPt, target, routePts, parsedSteps);

      if (routePts.size() < 2) {
        routePts.clear();
        routePts.add(startPt);
        routePts.add(target);
        parsedSteps.clear();
        parsedSteps.add(new NavStep(target, navTargetLabel + " yönüne ilerleyin", startPt.distanceToAsDouble(target)));
        usedEngine = "Kuş Uçuşu";
      }

      final List<GeoPoint> finalPts = routePts;
      final List<NavStep> finalSteps = parsedSteps;
      final String engineTag = usedEngine;
      ui.post(() -> {
        if (navRouteLine != null) {
          try { map.getOverlays().remove(navRouteLine); } catch (Exception ignored) {}
        }
        navRouteLine = new org.osmdroid.views.overlay.Polyline(map);
        navRouteLine.setPoints(finalPts);
        navRouteLine.getOutlinePaint().setColor(0xFF0284C7);
        navRouteLine.getOutlinePaint().setStrokeWidth(dp(8));
        navRouteLine.getOutlinePaint().setStrokeCap(Paint.Cap.ROUND);
        navRouteLine.getOutlinePaint().setStrokeJoin(Paint.Join.ROUND);
        map.getOverlays().add(navRouteLine);
        map.invalidate();

        navSteps.clear();
        navSteps.addAll(finalSteps);
        navStepIdx = 0;

        String firstInst = navSteps.isEmpty() ? (navTargetLabel + " rotası hazır") : navSteps.get(0).instruction;
        navBannerTv.setText("🧭 [" + engineTag + "] " + firstInst);
        speakNavTurkish(navTargetLabel + " için rota oluşturuldu. " + firstInst);
      });
    }).start();
  }

  String fetchRouteWithFallback(String pref, GeoPoint startPt, GeoPoint target,
                                List<GeoPoint> routePts, List<NavStep> parsedSteps) {
    List<ServerDef> ordered = new ArrayList<>();
    if (!"auto".equals(pref)) {
      ordered.add(findRouteServerById(pref));
    }
    for (ServerDef s : allVisibleRouteServers()) {
      if ("auto".equals(s.type)) continue;
      boolean exists = false;
      for (ServerDef ex : ordered) if (ex.id.equals(s.id)) { exists = true; break; }
      if (!exists) ordered.add(s);
    }
    for (ServerDef s : ordered) {
      routePts.clear();
      parsedSteps.clear();
      if ("osrm".equals(s.type)) {
        String base = s.url.endsWith("/") ? s.url : (s.url + "/");
        if (tryOsrmBaseUrl(base, startPt, target, routePts, parsedSteps)) return s.name;
      } else if ("valhalla".equals(s.type)) {
        if (tryValhallaUrl(s.url, startPt, target, routePts, parsedSteps)) return s.name;
      } else if ("brouter".equals(s.type)) {
        if (tryBrouterUrl(s.url, startPt, target, routePts, parsedSteps)) return s.name;
      }
    }
    return "Yedek";
  }

  boolean tryOsrmBaseUrl(String baseUrl, GeoPoint startPt, GeoPoint target,
                         List<GeoPoint> routePts, List<NavStep> parsedSteps) {
    HttpURLConnection c = null;
    try {
      String uStr = String.format(Locale.US,
          "%s%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson&steps=true",
          baseUrl, startPt.getLongitude(), startPt.getLatitude(), target.getLongitude(), target.getLatitude());
      c = (HttpURLConnection) new URL(uStr).openConnection();
      c.setRequestProperty("User-Agent", USER_AGENT);
      c.setConnectTimeout(6500);
      c.setReadTimeout(7500);
      if (c.getResponseCode() != 200) return false;
      String body;
      try (InputStream in = c.getInputStream(); Scanner sc = new Scanner(in, "UTF-8").useDelimiter("\\A")) {
        body = sc.hasNext() ? sc.next() : "";
      }
      JSONObject j = new JSONObject(body);
      JSONArray routes = j.optJSONArray("routes");
      if (routes == null || routes.length() == 0) return false;
      JSONObject r0 = routes.getJSONObject(0);
      JSONArray coords = r0.getJSONObject("geometry").getJSONArray("coordinates");
      for (int i = 0; i < coords.length(); i++) {
        JSONArray pt = coords.getJSONArray(i);
        routePts.add(new GeoPoint(pt.getDouble(1), pt.getDouble(0)));
      }
      JSONArray legs = r0.optJSONArray("legs");
      if (legs != null && legs.length() > 0) {
        JSONArray steps = legs.getJSONObject(0).optJSONArray("steps");
        if (steps != null) {
          for (int i = 0; i < steps.length(); i++) {
            JSONObject st = steps.getJSONObject(i);
            JSONObject man = st.optJSONObject("maneuver");
            String type = man != null ? man.optString("type", "") : "";
            String mod = man != null ? man.optString("modifier", "") : "";
            String road = st.optString("name", "");
            double dist = st.optDouble("distance", 0);
            GeoPoint sp = target;
            if (man != null && man.has("location")) {
              JSONArray loc = man.getJSONArray("location");
              sp = new GeoPoint(loc.getDouble(1), loc.getDouble(0));
            }
            parsedSteps.add(new NavStep(sp, formatTurkishManeuver(type, mod, road), dist));
          }
        }
      }
      return routePts.size() >= 2;
    } catch (Exception ignored) {
      return false;
    } finally {
      if (c != null) c.disconnect();
    }
  }

  boolean tryValhallaUrl(String endpointUrl, GeoPoint startPt, GeoPoint target,
                         List<GeoPoint> routePts, List<NavStep> parsedSteps) {
    HttpURLConnection c = null;
    try {
      JSONObject payload = new JSONObject();
      JSONArray locs = new JSONArray();
      JSONObject p1 = new JSONObject();
      p1.put("lat", startPt.getLatitude());
      p1.put("lon", startPt.getLongitude());
      JSONObject p2 = new JSONObject();
      p2.put("lat", target.getLatitude());
      p2.put("lon", target.getLongitude());
      locs.put(p1);
      locs.put(p2);
      payload.put("locations", locs);
      payload.put("costing", "auto");
      payload.put("language", "tr-TR");
      JSONObject dirsOpt = new JSONObject();
      dirsOpt.put("units", "kilometers");
      payload.put("directions_options", dirsOpt);

      String uStr = endpointUrl + (endpointUrl.contains("?") ? "&" : "?")
          + "json=" + java.net.URLEncoder.encode(payload.toString(), "UTF-8");
      c = (HttpURLConnection) new URL(uStr).openConnection();
      c.setRequestProperty("User-Agent", USER_AGENT);
      c.setConnectTimeout(6500);
      c.setReadTimeout(7500);
      if (c.getResponseCode() != 200) return false;
      String body;
      try (InputStream in = c.getInputStream(); Scanner sc = new Scanner(in, "UTF-8").useDelimiter("\\A")) {
        body = sc.hasNext() ? sc.next() : "";
      }
      JSONObject j = new JSONObject(body);
      JSONObject trip = j.optJSONObject("trip");
      if (trip == null) return false;
      JSONArray legs = trip.optJSONArray("legs");
      if (legs == null || legs.length() == 0) return false;
      JSONObject leg0 = legs.getJSONObject(0);
      String shape = leg0.optString("shape", "");
      if (!shape.isEmpty()) {
        routePts.addAll(decodePolyline6(shape));
      }
      JSONArray mans = leg0.optJSONArray("maneuvers");
      if (mans != null) {
        for (int i = 0; i < mans.length(); i++) {
          JSONObject m = mans.getJSONObject(i);
          String inst = m.optString("instruction", "Devam edin");
          double distM = m.optDouble("length", 0.0) * 1000.0;
          int beginIdx = m.optInt("begin_shape_index", 0);
          GeoPoint sp = (beginIdx >= 0 && beginIdx < routePts.size()) ? routePts.get(beginIdx) : target;
          parsedSteps.add(new NavStep(sp, inst, distM));
        }
      }
      return routePts.size() >= 2;
    } catch (Exception ignored) {
      return false;
    } finally {
      if (c != null) c.disconnect();
    }
  }

  boolean tryBrouterUrl(String baseProfileUrl, GeoPoint startPt, GeoPoint target,
                        List<GeoPoint> routePts, List<NavStep> parsedSteps) {
    HttpURLConnection c = null;
    try {
      String sep = baseProfileUrl.contains("?") ? "&" : "?";
      String uStr = String.format(Locale.US,
          "%s%slonlats=%.6f,%.6f|%.6f,%.6f&alternativeidx=0&format=geojson",
          baseProfileUrl, sep, startPt.getLongitude(), startPt.getLatitude(), target.getLongitude(), target.getLatitude());
      c = (HttpURLConnection) new URL(uStr).openConnection();
      c.setRequestProperty("User-Agent", USER_AGENT);
      c.setConnectTimeout(6500);
      c.setReadTimeout(7500);
      if (c.getResponseCode() != 200) return false;
      String body;
      try (InputStream in = c.getInputStream(); Scanner sc = new Scanner(in, "UTF-8").useDelimiter("\\A")) {
        body = sc.hasNext() ? sc.next() : "";
      }
      JSONObject j = new JSONObject(body);
      JSONArray feats = j.optJSONArray("features");
      if (feats == null || feats.length() == 0) return false;
      JSONObject f0 = feats.getJSONObject(0);
      JSONArray coords = f0.getJSONObject("geometry").getJSONArray("coordinates");
      for (int i = 0; i < coords.length(); i++) {
        JSONArray pt = coords.getJSONArray(i);
        routePts.add(new GeoPoint(pt.getDouble(1), pt.getDouble(0)));
      }
      if (routePts.size() >= 2) {
        double dist = startPt.distanceToAsDouble(target);
        parsedSteps.add(new NavStep(target, navTargetLabel + " yönüne rotayı takip edin", dist));
        return true;
      }
      return false;
    } catch (Exception ignored) {
      return false;
    } finally {
      if (c != null) c.disconnect();
    }
  }

  List<GeoPoint> decodePolyline6(String encoded) {
    List<GeoPoint> poly = new ArrayList<>();
    int index = 0, len = encoded.length();
    int lat = 0, lng = 0;
    while (index < len) {
      int b, shift = 0, result = 0;
      do {
        b = encoded.charAt(index++) - 63;
        result |= (b & 0x1f) << shift;
        shift += 5;
      } while (b >= 0x20 && index < len);
      int dlat = ((result & 1) != 0 ? ~(result >> 1) : (result >> 1));
      lat += dlat;

      shift = 0;
      result = 0;
      do {
        b = encoded.charAt(index++) - 63;
        result |= (b & 0x1f) << shift;
        shift += 5;
      } while (b >= 0x20 && index < len);
      int dlng = ((result & 1) != 0 ? ~(result >> 1) : (result >> 1));
      lng += dlng;

      poly.add(new GeoPoint(lat / 1e6, lng / 1e6));
    }
    return poly;
  }

  void updateLiveNavGuidance() {
    if (navTargetPt == null || lastLoc == null) return;
    GeoPoint cur = new GeoPoint(lastLoc.getLatitude(), lastLoc.getLongitude());
    double distToTarget = cur.distanceToAsDouble(navTargetPt);
    if (distToTarget < 35.0) {
      if (navBannerTv != null) navBannerTv.setText("🏁 Hedefe ulaştınız: " + navTargetLabel);
      speakNavTurkish("Hedefe ulaştınız: " + navTargetLabel);
      navTargetPt = null;
      return;
    }
    if (navSteps.isEmpty() || navStepIdx >= navSteps.size()) return;
    NavStep step = navSteps.get(navStepIdx);
    double dStep = cur.distanceToAsDouble(step.point);
    if (dStep < 28.0 && navStepIdx + 1 < navSteps.size()) {
      navStepIdx++;
      step = navSteps.get(navStepIdx);
      dStep = cur.distanceToAsDouble(step.point);
    }
    int meters = (int) Math.round(dStep);
    String distTxt = meters >= 1000 ? String.format(Locale.US, "%.1f km", meters / 1000.0) : meters + " m";
    if (navBannerTv != null) navBannerTv.setText("🧭 " + distTxt + " sonra · " + step.instruction);
    if (meters <= 150 && meters >= 20) {
      speakNavTurkish(meters + " metre sonra " + step.instruction);
    }
  }

  void ensureIcingWeatherIndicator() {
    if (weatherAlertView != null || quick == null) return;
    View wTile = quick.getChildCount() >= 3 ? quick.getChildAt(2) : null;
    if (!(wTile instanceof ViewGroup)) return;
    ViewGroup vg = (ViewGroup) wTile;
    View first = vg.getChildCount() > 0 ? vg.getChildAt(0) : null;
    if (first instanceof ImageView) {
      int idx = vg.indexOfChild(first);
      ViewGroup.LayoutParams lp = first.getLayoutParams();
      vg.removeView(first);

      FrameLayout iconWrap = new FrameLayout(this);
      vg.addView(iconWrap, idx, lp);
      iconWrap.addView(first, new FrameLayout.LayoutParams(-1, -1));

      winterIconView = new TextView(this);
      winterIconView.setText("❄️");
      winterIconView.setTextSize(13);
      winterIconView.setGravity(Gravity.CENTER);
      GradientDrawable badge = new GradientDrawable();
      badge.setShape(GradientDrawable.OVAL);
      badge.setColor(0xE60C4A6E);
      badge.setStroke(dp(1), 0xFF7DD3FC);
      winterIconView.setBackground(badge);
      winterIconView.setVisibility(View.GONE);
      FrameLayout.LayoutParams wlp = new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.TOP | Gravity.END);
      iconWrap.addView(winterIconView, wlp);
    }
    weatherAlertView = text(11, 0xFF7DD3FC, "sans-serif-medium");
    weatherAlertView.setGravity(Gravity.CENTER);
    weatherAlertView.setSingleLine(true);
    weatherAlertView.setEllipsize(TextUtils.TruncateAt.END);
    weatherAlertView.setVisibility(View.GONE);
    vg.addView(weatherAlertView, new LinearLayout.LayoutParams(-1, -2));
  }

  void syncWeatherIconKind(String condLower) {
    if (wIc == null) return;
    if (condLower.contains("güneş") || condLower.contains("açık") || condLower.contains("clear")) {
      wIc.kind = Glyph.SUN;
    } else if (condLower.contains("kar") || condLower.contains("snow") || condLower.contains("don")) {
      wIc.kind = Glyph.SNOW;
    } else if (condLower.contains("yağmur") || condLower.contains("sağanak") || condLower.contains("rain")) {
      wIc.kind = Glyph.RAIN;
    } else {
      wIc.kind = Glyph.CLOUD;
    }
    wIc.invalidateSelf();
  }

  void refreshIcingAlertStatus() {
    ensureIcingWeatherIndicator();
    if (weatherAlertView == null) return;
    String raw = wVal != null && wVal.getText() != null ? wVal.getText().toString() : "";
    String cond = wSub != null && wSub.getText() != null ? wSub.getText().toString().toLowerCase(Locale.ROOT) : "";
    Integer tempC = null;
    try {
      int deg = raw.indexOf('°');
      if (deg > 0) {
        String num = raw.substring(0, deg).replaceAll("[^0-9\\-]", "");
        if (!num.isEmpty()) tempC = Integer.parseInt(num);
      }
    } catch (Exception ignored) {}

    boolean winter = cond.contains("kar") || cond.contains("snow") || cond.contains("don")
        || (tempC != null && tempC <= 4);
    boolean icy = (tempC != null && tempC <= 2) || cond.contains("buz") || cond.contains("don");
    if (winterIconView != null) winterIconView.setVisibility(winter ? View.VISIBLE : View.GONE);
    if (icy) {
      weatherAlertView.setText("⚠ Buzlanma Riski");
      weatherAlertView.setVisibility(View.VISIBLE);
    } else if (winter) {
      weatherAlertView.setText("❄ Soğuk / Kış");
      weatherAlertView.setVisibility(View.VISIBLE);
    } else {
      weatherAlertView.setVisibility(View.GONE);
    }
  }

  void enlargeWifiBluetoothIcons(View rootView) {
    if (quick == null) return;
    for (int i = 0; i < Math.min(2, quick.getChildCount()); i++) {
      View child = quick.getChildAt(i);
      if (child instanceof ViewGroup) {
        ViewGroup tile = (ViewGroup) child;
        if (tile.getChildCount() > 0 && tile.getChildAt(0) instanceof ImageView) {
          ImageView iv = (ImageView) tile.getChildAt(0);
          ViewGroup.LayoutParams lp = iv.getLayoutParams();
          if (lp != null && lp.width < dp(78)) {
            lp.width = dp(78);
            lp.height = dp(78);
            iv.setPadding(dp(11), dp(11), dp(11), dp(11));
            iv.setLayoutParams(lp);
          }
        }
      }
    }
  }

  boolean simMotionActive = false;
  float simSpeedMps = 0f;
  boolean testWeatherOverride = false;
  final Runnable simSpeedTick = new Runnable() {
    @Override public void run() {
      if (!simMotionActive) return;
      showSpeed();
      if (roadView != null) roadView.setSpeedMps(simSpeedMps);
      loadCarImage();
      ui.postDelayed(this, 100);
    }
  };

  void setSimulatedSpeedKmh(int kmh) {
    ui.removeCallbacks(simSpeedTick);
    if (kmh <= 0) {
      simMotionActive = false;
      simSpeedMps = 0f;
      if (lastMps >= 0f) showSpeed();
      else if (speedNum != null) speedNum.setText("--");
      if (roadView != null) roadView.setSpeedMps(Math.max(0f, lastMps));
      loadCarImage();
      return;
    }
    simMotionActive = true;
    simSpeedMps = kmh / 3.6f;
    showSpeed();
    if (roadView != null) roadView.setSpeedMps(simSpeedMps);
    loadCarImage();
    ui.postDelayed(simSpeedTick, 100);
  }

  void applyTestWeatherScenario(int tempC, int glyphKind, String label, int roadFx, boolean frosty) {
    testWeatherOverride = true;
    if (wIc != null) {
      wIc.kind = glyphKind;
      wIc.invalidateSelf();
    }
    if (wVal != null) {
      String extra = "   ↑" + (tempC + 3) + "° ↓" + (tempC - 3) + "°";
      android.text.SpannableString sp = new android.text.SpannableString(tempC + "°" + extra);
      int st = sp.length() - extra.length();
      sp.setSpan(new android.text.style.RelativeSizeSpan(0.75f), st, sp.length(), 0);
      sp.setSpan(new android.text.style.ForegroundColorSpan(MUTED), st, sp.length(), 0);
      wVal.setText(sp);
    }
    if (wSub != null) wSub.setText(label);
    if (roadView != null) {
      roadView.setFrostyRoad(frosty);
      roadView.setWeatherMode(roadFx);
      roadView.invalidate();
    }
    refreshIcingAlertStatus();
  }

  void setTestDayNightMode(int mode) {
    driveNightTestOverride = mode;
    updateClock();
    if (roadView != null) {
      roadView.setHeadlightGlow(isNight());
      roadView.invalidate();
    }
  }

  void openSimulationTestMenu() {
    ScrollView sv = new ScrollView(this);
    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(dp(22), dp(12), dp(22), dp(16));
    sv.addView(col);

    TextView h0 = text(13, MUTED, "sans-serif-medium");
    h0.setText("GECE / GÜNDÜZ SÜRÜŞ MODU");
    col.addView(h0);

    LinearLayout dnRow = new LinearLayout(this);
    dnRow.setOrientation(LinearLayout.HORIZONTAL);
    LinearLayout.LayoutParams dnl = new LinearLayout.LayoutParams(-1, -2);
    dnl.topMargin = dp(8);
    dnl.bottomMargin = dp(14);
    Object[][] dnOpts = new Object[][]{
        {"☀ Gündüz", 0},
        {"🌙 Gece", 1},
        {"🕒 Otomatik", -1}
    };
    for (int i = 0; i < dnOpts.length; i++) {
      final int mode = (Integer) dnOpts[i][1];
      TextView b = choice((String) dnOpts[i][0], driveNightTestOverride == mode);
      b.setOnClickListener(v -> {
        setTestDayNightMode(mode);
        Toast.makeText(this, "Sürüş modu güncellendi", Toast.LENGTH_SHORT).show();
      });
      LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, -2, 1f);
      if (i > 0) bl.leftMargin = dp(8);
      dnRow.addView(b, bl);
    }
    col.addView(dnRow, dnl);

    TextView h1 = text(13, MUTED, "sans-serif-medium");
    h1.setText("SİMÜLE HIZ TESTİ (Yol Çizgileri + car_on/car_off)");
    col.addView(h1);

    LinearLayout spdRow = new LinearLayout(this);
    spdRow.setOrientation(LinearLayout.HORIZONTAL);
    LinearLayout.LayoutParams srl = new LinearLayout.LayoutParams(-1, -2);
    srl.topMargin = dp(8);
    srl.bottomMargin = dp(14);
    int[] speeds = {0, 45, 90, 140};
    for (int i = 0; i < speeds.length; i++) {
      final int sp = speeds[i];
      TextView b = chip(sp == 0 ? "Durdur (0)" : sp + " km/h");
      b.setOnClickListener(v -> setSimulatedSpeedKmh(sp));
      LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(0, -2, 1f);
      if (i > 0) bl.leftMargin = dp(8);
      spdRow.addView(b, bl);
    }
    col.addView(spdRow, srl);

    TextView h2 = text(13, MUTED, "sans-serif-medium");
    h2.setText("HAVA DURUMU & YOL EFEKTİ TESTİ");
    col.addView(h2);

    LinearLayout wRow1 = new LinearLayout(this);
    wRow1.setOrientation(LinearLayout.HORIZONTAL);
    LinearLayout.LayoutParams wr1 = new LinearLayout.LayoutParams(-1, -2);
    wr1.topMargin = dp(8);
    TextView sunB = chip("☀ Açık (22°)");
    sunB.setOnClickListener(v -> applyTestWeatherScenario(22, Glyph.SUN, "Açık", RoadMotionView.FX_NONE, false));
    TextView rainB = chip("🌧 Yağmurlu (11°)");
    rainB.setOnClickListener(v -> applyTestWeatherScenario(11, Glyph.RAIN, "Yağmur", RoadMotionView.FX_RAIN, false));
    wRow1.addView(sunB, new LinearLayout.LayoutParams(0, -2, 1f));
    LinearLayout.LayoutParams rbl = new LinearLayout.LayoutParams(0, -2, 1f);
    rbl.leftMargin = dp(8);
    wRow1.addView(rainB, rbl);
    col.addView(wRow1, wr1);

    LinearLayout wRow2 = new LinearLayout(this);
    wRow2.setOrientation(LinearLayout.HORIZONTAL);
    LinearLayout.LayoutParams wr2 = new LinearLayout.LayoutParams(-1, -2);
    wr2.topMargin = dp(8);
    TextView snowB = chip("❄ Karlı (-3°)");
    snowB.setOnClickListener(v -> applyTestWeatherScenario(-3, Glyph.SNOW, "Kar yağışı", RoadMotionView.FX_SNOW, true));
    TextView fogB = chip("🌫 Sisli (2°)");
    fogB.setOnClickListener(v -> applyTestWeatherScenario(2, Glyph.CLOUD, "Sisli · Buzlanma", RoadMotionView.FX_FOG, true));
    wRow2.addView(snowB, new LinearLayout.LayoutParams(0, -2, 1f));
    LinearLayout.LayoutParams fbl = new LinearLayout.LayoutParams(0, -2, 1f);
    fbl.leftMargin = dp(8);
    wRow2.addView(fogB, fbl);
    col.addView(wRow2, wr2);

    TextView realWeatherBtn = chip("↻ Gerçek Hava Durumuna Dön");
    LinearLayout.LayoutParams rwl = new LinearLayout.LayoutParams(-1, -2);
    rwl.topMargin = dp(10);
    realWeatherBtn.setOnClickListener(v -> {
      testWeatherOverride = false;
      lastWeatherAt = 0;
      maybeWeather();
      Toast.makeText(this, "Gerçek hava durumu yenileniyor...", Toast.LENGTH_SHORT).show();
    });
    col.addView(realWeatherBtn, rwl);

    new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle("Sürüş & Hava Simülasyon Testi")
        .setView(sv)
        .setPositiveButton("Kapat", null)
        .show();
  }
}
