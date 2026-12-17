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
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Point;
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
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.util.TypedValue;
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

import org.osmdroid.config.Configuration;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Overlay;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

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

  static final int REQ_VOICE_SEARCH = 45;

  final CarController carController = new CarController(this);
  final MapController mapController = new MapController(this);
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
  MapSearchHelper mapSearchHelper;
  boolean dark, following = true;
  int driveNightTestOverride = -1;
  boolean smoothMode = true;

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
    mapSearchHelper = new MapSearchHelper(this);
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
    SharedPreferences spInit = getSharedPreferences("home", MODE_PRIVATE);
    mph = spInit.getBoolean("mph", false);
    smoothMode = spInit.getBoolean("smooth_mode", true);
    carController.loadTrip();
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
    if (carController.tripLoaded) carController.saveTrip();
    if (mapSearchHelper != null) mapSearchHelper.releaseNavAudioDucking();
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
    if (carController.tripLoaded) carController.saveTrip();
    if (browser != null) { try { browser.disconnect(); } catch (Exception ignored) {} browser = null; }
  }

  @Override protected void onDestroy() {
    super.onDestroy();
    if (navTts != null) {
      try { navTts.stop(); navTts.shutdown(); } catch (Exception ignored) {}
      navTts = null;
    }
    if (mapSearchHelper != null) {
      try { mapSearchHelper.releaseAll(); } catch (Exception ignored) {}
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

  @Override public void onBackPressed() {
    if (drawer != null) closeDrawer();
    else if (mapController.areaBox != null) mapController.closeAreaPicker();
    else showPage(0);
  }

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
    @Override public void onReceive(Context c, Intent i) { favsCache = null; fillApps(); carController.updateCanChip(); }
  };

  View build() {
    root = new FrameLayout(this);
    root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFF060913, 0xFF0F172A, 0xFF18122B, 0xFF090D16}));
    root.addView(glow(0x3338BDF8, 620), glowLp(620, Gravity.TOP | Gravity.END, 220, -260));
    root.addView(glow(0x286366F1, 560), glowLp(560, Gravity.BOTTOM | Gravity.START, -220, 220));

    LinearLayout main = new LinearLayout(this);
    main.setPadding(dp(12), dp(12), dp(12), dp(12));
    root.addView(main, new FrameLayout.LayoutParams(-1, -1));

    main.addView(buildDock(), new LinearLayout.LayoutParams(dp(102), -1));
    LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(0, -1, 1);
    mp.leftMargin = dp(12);
    main.addView(buildPager(), mp);

    LinearLayout right = new LinearLayout(this);
    right.setOrientation(LinearLayout.VERTICAL);
    LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(dp(470), -1);
    rp.leftMargin = dp(12);
    main.addView(right, rp);
    rightPanel = right;
    quick = glassBg(dp(26));
    quick.setOrientation(LinearLayout.HORIZONTAL);
    quick.setGravity(Gravity.CENTER);
    right.addView(quick, new LinearLayout.LayoutParams(-1, dp(170)));
    buildStatus();
    enlargeWifiBluetoothIcons(quick);
    LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-1, 0, 1);
    mlp.topMargin = dp(12);
    right.addView(buildMedia(), mlp);
    panelSize = getSharedPreferences("home", MODE_PRIVATE).getInt("panel_size", 32);
    root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
      if (r - l != or - ol || b - t != ob - ot) ui.post(this::fitPanel);
    });
    return root;
  }

  static final int PANEL_AUTO = -1, PANEL_HIDDEN = 0;
  static final int[] PANEL_CHOICES = {32, PANEL_AUTO, 20, PANEL_HIDDEN};
  int panelSize = 32;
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
    int innerH = h - dp(24);
    boolean shortScreen = innerH < dp(560);
    int quickH = shortScreen ? dp(124) : dp(170);
    int mediaH = innerH - quickH - dp(12);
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
    d.setPadding(dp(4), dp(12), dp(4), dp(10));
    clock = text(24, TXT, "sans-serif-medium");
    clock.setGravity(Gravity.CENTER);
    clock.setSingleLine(true);
    clock.setOnLongClickListener(v -> { if (!open("com.jancar.settings", null)) start(new Intent(android.provider.Settings.ACTION_SETTINGS)); return true; });
    d.addView(clock);
    dockTemp = text(10, MUTED, "sans-serif-medium");
    dockTemp.setGravity(Gravity.CENTER);
    dockTemp.setSingleLine(true);
    dockTemp.setMaxLines(1);
    dockTemp.setLetterSpacing(0.02f);
    dockTemp.setPadding(0, dp(1), 0, dp(4));
    d.addView(dockTemp);

    ScrollView dockScroll = new ScrollView(this);
    dockScroll.setVerticalScrollBarEnabled(false);
    dockScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
    dockScroll.setFillViewport(true);

    dockApps = new LinearLayout(this);
    dockApps.setOrientation(LinearLayout.VERTICAL);
    dockApps.setGravity(Gravity.CENTER_HORIZONTAL);
    dockApps.setPadding(0, dp(2), 0, dp(4));
    dockScroll.addView(dockApps, new FrameLayout.LayoutParams(-1, -2));

    d.addView(dockScroll, new LinearLayout.LayoutParams(-1, 0, 1));

    ImageView all = new ImageView(this);
    all.setImageDrawable(new Dots());
    all.setPadding(dp(12), dp(10), dp(12), dp(10));
    all.setOnClickListener(v -> openDrawer(-1));
    press(all);
    d.addView(all, new LinearLayout.LayoutParams(dp(52), dp(52)));
    return d;
  }

  Pager pager;
  View carPage;
  View[] dots, dotsBar;
  int page;

  View buildPager() {
    pager = new Pager(this);
    clip(pager, dp(26));
    pager.addView(mapController.buildMapView(), new FrameLayout.LayoutParams(-1, -1));
    carPage = carController.buildCarView(v -> openConsolidatedCarMenu());
    pager.addView(carPage, new FrameLayout.LayoutParams(-1, -1));
    LinearLayout dl = new LinearLayout(this);
    dl.setGravity(Gravity.CENTER);
    dl.setPadding(dp(8), dp(4), dp(8), dp(4));
    GradientDrawable db = new GradientDrawable();
    db.setColor(0x99090D16);
    db.setStroke(1, 0x3394A3B8);
    db.setCornerRadius(dp(12));
    dl.setBackground(db);
    dots = new View[2];
    for (int i = 0; i < 2; i++) {
      final int pg = i;
      View d = new View(this);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(7), dp(7));
      lp.leftMargin = lp.rightMargin = dp(4);
      dl.addView(d, lp);
      d.setOnClickListener(v -> showPage(pg));
      dots[i] = d;
    }
    dl.setOnClickListener(v -> showPage(1 - page));
    FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
    dlp.topMargin = dp(8);
    pager.addView(dl, dlp);
    dotsBar = new View[]{dl};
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
    if (p == 1) carController.updateTrip();
  }

  void placePages(boolean anim) {
    int w = pager.getWidth();
    if (w == 0) return;
    View mapBoxView = pager.getChildAt(0);
    float mx = page == 0 ? 0 : -w, cx = page == 0 ? w : 0;
    if (anim) {
      mapBoxView.animate().translationX(mx).setDuration(smoothMode ? 180 : 240).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
      carPage.animate().translationX(cx).setDuration(smoothMode ? 180 : 240).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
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
      ImageView cImg = carController.getCarImageView();
      if (cImg != null) {
        cImg.bringToFront();
        cImg.setAlpha(1f);
        cImg.setElevation(dp(8));
      }
      if (page == 1) roadView.invalidate();
    }
  }

  class Pager extends FrameLayout {
    float x0, y0;
    long t0;
    boolean multi, wasFollowing;
    Pager(Context c) { super(c); }
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
      if (mapController.areaBox != null) return super.dispatchTouchEvent(e);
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

  void openConsolidatedCarMenu() {
    String[] items = {
        "✏️ Araç Bilgileri ve Görsel Düzenle",
        "🧪 Canlı Sürüş & Efekt Test Menüsü",
        "🔄 Sürüş Verilerini Sıfırla"
    };
    new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle("Araç Menüsü")
        .setItems(items, (d, which) -> {
          if (which == 0) carController.editCar();
          else if (which == 1) openSimulationTestMenu();
          else if (which == 2) carController.confirmResetTripData();
        })
        .setOnDismissListener(x -> immersive())
        .show();
  }

  TextView chip(String label) {
    TextView t = text(14, TXT, "sans-serif-medium");
    t.setText(label);
    t.setPadding(dp(14), dp(8), dp(14), dp(8));
    GradientDrawable cb = new GradientDrawable();
    cb.setColor(0xCC1E293B);
    cb.setStroke(1, 0x3894A3B8);
    cb.setCornerRadius(dp(12));
    t.setBackground(cb);
    press(t);
    return t;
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
    if (carController.handleActivityResult(req, res, data)) return;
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
    if (req == PICK_STREETS) importStreets(data.getData());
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
    if (roadView != null && page == 1) roadView.invalidate();
  }

  void setMph(boolean on) {
    if (on == mph) return;
    mph = on;
    getSharedPreferences("home", MODE_PRIVATE).edit().putBoolean("mph", on).apply();
    speedUnit.setText(speedUnitLabel());
    showSpeed();
    carController.updateTrip();
  }

  AlertDialog settingsDlg;
  LinearLayout settingsBody;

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

  void fillSettings() {
    LinearLayout col = settingsBody;
    if (col == null) return;
    col.removeAllViews();

    mapController.fillMapSettings(col);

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
    int[] labels = {R.string.panel_medium, R.string.panel_auto, R.string.panel_small, R.string.panel_hidden};
    for (int i = 0; i < PANEL_CHOICES.length; i++) {
      final int v = PANEL_CHOICES[i];
      TextView t = choice(getString(labels[i]), panelSize == v);
      t.setOnClickListener(x -> { setPanelSize(v); fillSettings(); });
      LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-2, -2);
      if (i > 0) pl.leftMargin = dp(10);
      panel.addView(t, pl);
    }
    col.addView(panel);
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
  // --- Harita Döşemeleri & Gece Modu ---

  String tileUrl() {
    SharedPreferences sp = getSharedPreferences("home", MODE_PRIVATE);
    String id = sp.getString("tile_server", "osm");
    String custom = sp.getString("tile_url", "");
    if ("url".equals(id) || id.startsWith("custom_m_")) {
      return custom != null ? custom.trim() : "";
    }
    for (ServerDef s : BUILTIN_MAP_SERVERS) {
      if (s.id.equals(id)) {
        if ("osm".equals(s.id) && !dark) return "";
        return s.url;
      }
    }
    return "";
  }

  OnlineTileSourceBase tiles() {
    String u = tileUrl();
    if (!u.isEmpty()) {
      String base = u.replaceAll("/\\{z\\}/\\{x\\}/\\{y\\}.*$", "");
      if (base.equals(u)) base = "https://tile.openstreetmap.org";
      String ext = u.contains(".jpg") ? ".jpg" : (u.contains(".webp") ? ".webp" : ".png");
      return new XYTileSource("CustomTiles", 4, 19, 256, ext, new String[]{base});
    }
    return dark ? new XYTileSource("DarkDrive", 4, 19, 256, ".png",
        new String[]{"https://a.basemaps.cartocdn.com/dark_all/", "https://b.basemaps.cartocdn.com/dark_all/", "https://c.basemaps.cartocdn.com/dark_all/"}) {
      @Override public String getTileURLString(long pTileIndex) {
        return getBaseUrl() + org.osmdroid.util.MapTileIndex.getZoom(pTileIndex)
            + "/" + org.osmdroid.util.MapTileIndex.getX(pTileIndex)
            + "/" + org.osmdroid.util.MapTileIndex.getY(pTileIndex) + mImageFilenameEnding;
      }
    } : org.osmdroid.tileprovider.tilesource.TileSourceFactory.MAPNIK;
  }

  void reloadTiles() {
    if (map == null) return;
    map.setTileSource(tiles());
    applyNight();
    map.invalidate();
  }

  void applyNight() {
    if (map == null) return;
    boolean invert = dark && tileUrl().isEmpty() && !tiles().name().equals("DarkDrive");
    float[] m = invert ? new float[]{
        -1f, 0f, 0f, 0f, 255f,
        0f, -1f, 0f, 0f, 255f,
        0f, 0f, -1f, 0f, 255f,
        0f, 0f, 0f, 1f, 0f
    } : new float[]{
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    };
    map.getOverlayManager().getTilesOverlay().setColorFilter(new android.graphics.ColorMatrixColorFilter(m));
  }

  float heading;
  boolean headingOk;
  android.animation.ValueAnimator rotAnim;

  void rotateMap(float deg) {
    if (map == null || mapController.areaBox != null) return;
    deg = ((deg % 360) + 360) % 360;
    float cur = ((map.getMapOrientation() % 360) + 360) % 360;
    float diff = deg - cur;
    if (diff > 180) diff -= 360;
    if (diff < -180) diff += 360;
    if (Math.abs(diff) < 1.5f) return;
    if (rotAnim != null) rotAnim.cancel();
    rotAnim = android.animation.ValueAnimator.ofFloat(cur, cur + diff);
    rotAnim.setDuration(smoothMode ? 220 : 320);
    rotAnim.addUpdateListener(a -> {
      if (map != null && mapController.areaBox == null) map.setMapOrientation((Float) a.getAnimatedValue());
    });
    rotAnim.start();
  }

  // --- Konum, GPS & Sokak Bilgisi ---

  Streets streets = new Streets();
  String offlineShown;

  String gpsLabel() {
    return checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        ? getString(R.string.you_are_on) : getString(R.string.gps_permission);
  }

  void startGps() {
    if (lm == null || checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return;
    try {
      Location last = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);
      if (last == null) last = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
      if (last != null) onLoc(last);
      lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 500L, 0f, gps);
      if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
        lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 2000L, 5f, gps);
      }
      if (Build.VERSION.SDK_INT >= 30) {
        lm.registerGnssStatusCallback(getMainExecutor(), gnss);
      }
    } catch (Exception ignored) {}
  }

  final android.location.GnssStatus.Callback gnss = new android.location.GnssStatus.Callback() {
    @Override public void onSatelliteStatusChanged(android.location.GnssStatus status) {
      int used = 0;
      for (int i = 0; i < status.getSatelliteCount(); i++) {
        if (status.usedInFix(i)) used++;
      }
      if (used == 0 && lastLoc != null && System.currentTimeMillis() - lastLoc.getTime() > 8000 && !simMotionActive) {
        lastMps = 0;
        showSpeed();
      }
    }
  };

  final LocationListener gps = new LocationListener() {
    @Override public void onLocationChanged(Location l) { onLoc(l); }
    @Override public void onStatusChanged(String p, int s, Bundle e) {}
    @Override public void onProviderEnabled(String p) {}
    @Override public void onProviderDisabled(String p) {}
  };

  void onLoc(Location l) {
    if (l == null || simMotionActive) return;
    float dt = lastLoc != null ? Math.max(0.05f, (l.getTime() - lastLoc.getTime()) / 1000f) : 1f;
    float dist = lastLoc != null ? lastLoc.distanceTo(l) : 0f;
    float mps = l.hasSpeed() ? l.getSpeed() : (lastLoc != null && dt > 0 && dist > 1.5f ? dist / dt : 0f);
    if (l.hasAccuracy() && l.getAccuracy() > 45f && mps < 1.5f) mps = 0f;
    if (mps < 0.55f) mps = 0f;
    lastMps = mps;

    int kmh = Math.round(mps * 3.6f);
    if (lastLoc != null && dist > 1f && dist < 400f && mps >= 0.65f) {
      carController.addTrip(dist, Math.min(dt, 10f), kmh);
    }
    lastLoc = l;
    showSpeed();
    carController.loadCarImage();

    if (l.hasBearing() && mps >= 1.2f) {
      heading = l.getBearing();
      headingOk = true;
      if (following && mapController.areaBox == null) rotateMap(-heading);
    }

    GeoPoint gp = new GeoPoint(l.getLatitude(), l.getLongitude());
    if (me != null) {
      me.setPos(gp, heading, headingOk, mps);
      if (map != null) map.invalidate();
    }
    if (following && map != null && mapController.areaBox == null) {
      if (map.getZoomLevelDouble() < 14.0) map.getController().setZoom(16.5);
      map.getController().animateTo(gp);
    }
    maybeStreet();
    maybeWeather();
    updateNavigationProgress(l);
  }

  void maybeStreet() {
    if (lastLoc == null || street == null) return;
    String hit = streets.find(lastLoc.getLatitude(), lastLoc.getLongitude());
    if (hit != null && !hit.isEmpty()) {
      offlineShown = hit;
      setIfChanged(street, hit);
      setIfChanged(streetLabel, getString(R.string.you_are_on));
      return;
    }
    long now = SystemClock.elapsedRealtime();
    if (geoLoc != null && geoLoc.distanceTo(lastLoc) < 35f && now - lastGeoAt < 25_000L) return;
    if (now - lastGeoAt < 5_000L) return;
    lastGeoAt = now;
    final double lat = lastLoc.getLatitude(), lon = lastLoc.getLongitude();
    geoLoc = new Location(lastLoc);
    new Thread(() -> {
      String found = null;
      try {
        if (Geocoder.isPresent()) {
          List<Address> list = new Geocoder(this, Locale.getDefault()).getFromLocation(lat, lon, 1);
          if (list != null && !list.isEmpty()) {
            Address a = list.get(0);
            found = a.getThoroughfare();
            if (TextUtils.isEmpty(found)) found = a.getSubLocality();
            if (TextUtils.isEmpty(found)) found = a.getLocality();
          }
        }
      } catch (Exception ignored) {}
      final String res = found;
      ui.post(() -> {
        if (res != null && !res.trim().isEmpty()) {
          setIfChanged(street, res.trim());
          setIfChanged(streetLabel, getString(R.string.you_are_on));
        } else if (offlineShown == null) {
          setIfChanged(street, String.format(Locale.US, "%.4f, %.4f", lat, lon));
        }
      });
    }).start();
  }

  // --- Ev Konumu, Arama ve Navigasyon / Rota ---

  static class NavStep {
    final GeoPoint point;
    final String instruction;
    NavStep(GeoPoint point, String instruction) {
      this.point = point;
      this.instruction = instruction;
    }
  }

  GeoPoint getSavedHomePoint() {
    SharedPreferences sp = getSharedPreferences("home", MODE_PRIVATE);
    if (!sp.getBoolean("has_home", false)) return null;
    return new GeoPoint(sp.getFloat("home_lat", 0f), sp.getFloat("home_lon", 0f));
  }

  String getSavedHomeLabel() {
    String s = getSharedPreferences("home", MODE_PRIVATE).getString("home_label", "Evim");
    return (s == null || s.trim().isEmpty()) ? "Evim" : s.trim();
  }

  void saveCurrentLocationAsHome() {
    GeoPoint pt = null;
    if (lastLoc != null) pt = new GeoPoint(lastLoc.getLatitude(), lastLoc.getLongitude());
    else if (map != null && map.getMapCenter() != null) pt = new GeoPoint(map.getMapCenter().getLatitude(), map.getMapCenter().getLongitude());
    if (pt == null) {
      Toast.makeText(this, "Konum henüz alınamadı", Toast.LENGTH_SHORT).show();
      return;
    }
    getSharedPreferences("home", MODE_PRIVATE).edit()
        .putBoolean("has_home", true)
        .putFloat("home_lat", (float) pt.getLatitude())
        .putFloat("home_lon", (float) pt.getLongitude())
        .putString("home_label", "Evim")
        .apply();
    refreshHomeMarkerOnMap();
    Toast.makeText(this, "Ev konumu kaydedildi", Toast.LENGTH_SHORT).show();
  }

  void refreshHomeMarkerOnMap() {
    if (map == null) return;
    if (homeMapMarker != null) {
      map.getOverlays().remove(homeMapMarker);
      homeMapMarker = null;
    }
    GeoPoint hp = getSavedHomePoint();
    if (hp == null) return;
    org.osmdroid.views.overlay.Marker m = new org.osmdroid.views.overlay.Marker(map);
    m.setPosition(hp);
    m.setAnchor(org.osmdroid.views.overlay.Marker.ANCHOR_CENTER, org.osmdroid.views.overlay.Marker.ANCHOR_BOTTOM);
    m.setTitle(getSavedHomeLabel());
    android.graphics.Bitmap bm = android.graphics.Bitmap.createBitmap(dp(44), dp(44), android.graphics.Bitmap.Config.ARGB_8888);
    Canvas cv = new Canvas(bm);
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    p.setColor(0xFF047857);
    cv.drawCircle(dp(22), dp(22), dp(19), p);
    p.setColor(0xFFFFFFFF);
    p.setStyle(Paint.Style.STROKE);
    p.setStrokeWidth(dp(2.5f));
    cv.drawCircle(dp(22), dp(22), dp(19), p);
    p.setStyle(Paint.Style.FILL);
    Path house = new Path();
    house.moveTo(dp(22), dp(10));
    house.lineTo(dp(11), dp(20));
    house.lineTo(dp(15), dp(20));
    house.lineTo(dp(15), dp(32));
    house.lineTo(dp(29), dp(32));
    house.lineTo(dp(29), dp(20));
    house.lineTo(dp(33), dp(20));
    house.close();
    cv.drawPath(house, p);
    m.setIcon(new android.graphics.drawable.BitmapDrawable(getResources(), bm));
    map.getOverlays().add(m);
    homeMapMarker = m;
    map.invalidate();
  }

  void clearNavRoute() {
    navTargetPt = null;
    navTargetLabel = "";
    navSteps.clear();
    navStepIdx = 0;
    lastNavSpoken = "";
    if (map != null && navRouteLine != null) {
      map.getOverlays().remove(navRouteLine);
      navRouteLine = null;
      map.invalidate();
    }
    if (navBannerBox != null) navBannerBox.setVisibility(View.GONE);
  }

  void searchAndNavigateQuery(final String query) {
    if (query == null || query.trim().isEmpty()) return;
    final String q = query.trim();
    Toast.makeText(this, "Konum aranıyor: " + q, Toast.LENGTH_SHORT).show();
    new Thread(() -> {
      GeoPoint target = null;
      String foundName = q;
      try {
        String urlStr = "https://nominatim.openstreetmap.org/search?format=jsonv2&limit=1&accept-language=tr&q="
            + java.net.URLEncoder.encode(q, "UTF-8");
        java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(urlStr).openConnection();
        c.setRequestProperty("User-Agent", USER_AGENT);
        c.setConnectTimeout(7000);
        c.setReadTimeout(7000);
        if (c.getResponseCode() == 200) {
          String body;
          try (InputStream in = c.getInputStream(); java.util.Scanner sc = new java.util.Scanner(in, "UTF-8").useDelimiter("\\A")) {
            body = sc.hasNext() ? sc.next() : "[]";
          }
          org.json.JSONArray arr = new org.json.JSONArray(body);
          if (arr.length() > 0) {
            org.json.JSONObject o = arr.getJSONObject(0);
            target = new GeoPoint(o.getDouble("lat"), o.getDouble("lon"));
            String dn = o.optString("display_name", q);
            foundName = dn.split(",")[0].trim();
          }
        }
        c.disconnect();
      } catch (Exception ignored) {}
      final GeoPoint ft = target;
      final String fn = foundName;
      ui.post(() -> {
        if (ft == null) {
          Toast.makeText(this, "Yer bulunamadı: " + q, Toast.LENGTH_SHORT).show();
          return;
        }
        startNavigationToPoint(ft, fn);
      });
    }).start();
  }

  void startNavigationToPoint(final GeoPoint dest, final String label) {
    if (dest == null) return;
    GeoPoint origin = lastLoc != null
        ? new GeoPoint(lastLoc.getLatitude(), lastLoc.getLongitude())
        : (map != null && map.getMapCenter() != null ? new GeoPoint(map.getMapCenter().getLatitude(), map.getMapCenter().getLongitude()) : null);
    if (origin == null) {
      Toast.makeText(this, "Başlangıç konumu alınamadı", Toast.LENGTH_SHORT).show();
      return;
    }
    showPage(0);
    navTargetPt = dest;
    navTargetLabel = (label == null || label.isEmpty()) ? "Hedef" : label;
    Toast.makeText(this, "Rota hesaplanıyor: " + navTargetLabel, Toast.LENGTH_SHORT).show();
    final GeoPoint startPt = origin;
    new Thread(() -> {
      List<GeoPoint> poly = new ArrayList<>();
      List<NavStep> steps = new ArrayList<>();
      String prefId = getSharedPreferences("home", MODE_PRIVATE).getString("route_provider", "auto");
      ServerDef pref = mapController.findRouteServerById(prefId);
      List<ServerDef> order = new ArrayList<>();
      if ("auto".equals(pref.type)) {
        for (ServerDef s : mapController.allVisibleRouteServers()) {
          if (!"auto".equals(s.type)) order.add(s);
        }
      } else {
        order.add(pref);
        for (ServerDef s : mapController.allVisibleRouteServers()) {
          if (!"auto".equals(s.type) && !s.id.equals(pref.id)) order.add(s);
        }
      }
      boolean ok = false;
      for (ServerDef s : order) {
        poly.clear();
        steps.clear();
        if ("osrm".equals(s.type)) ok = tryOsrmRoute(s.url, startPt, dest, poly, steps);
        else if ("valhalla".equals(s.type)) ok = tryValhallaUrl(s.url, startPt, dest, poly, steps);
        else if ("brouter".equals(s.type)) ok = tryBrouterUrl(s.url, startPt, dest, poly, steps);
        if (ok && !poly.isEmpty()) break;
      }
      if (!ok || poly.isEmpty()) {
        poly.clear();
        poly.add(startPt);
        poly.add(dest);
        steps.clear();
        steps.add(new NavStep(dest, navTargetLabel + " yönüne ilerleyin"));
      }
      final List<GeoPoint> finalPoly = poly;
      final List<NavStep> finalSteps = steps;
      ui.post(() -> {
        navSteps.clear();
        navSteps.addAll(finalSteps);
        navStepIdx = 0;
        drawRouteOnMap(finalPoly);
        ensureNavBanner();
        String firstInst = navSteps.isEmpty() ? (navTargetLabel + " rotası hazır") : navSteps.get(0).instruction;
        if (navBannerTv != null) navBannerTv.setText("🧭 " + firstInst);
        speakNavInstruction(firstInst, true);
      });
    }).start();
  }

  private boolean tryOsrmRoute(String baseUrl, GeoPoint a, GeoPoint b, List<GeoPoint> outPoly, List<NavStep> outSteps) {
    java.net.HttpURLConnection c = null;
    try {
      String base = baseUrl.endsWith("/") ? baseUrl : (baseUrl + "/");
      String u = base + Locale.US.getLanguage() + "";
      String url = base + String.format(Locale.US, "%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson&steps=true",
          a.getLongitude(), a.getLatitude(), b.getLongitude(), b.getLatitude());
      c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
      c.setConnectTimeout(6500);
      c.setReadTimeout(7500);
      c.setRequestProperty("User-Agent", USER_AGENT);
      c.setRequestProperty("Connection", "close");
      if (c.getResponseCode() != 200) return false;
      String body;
      try (InputStream in = c.getInputStream(); java.util.Scanner sc = new java.util.Scanner(in, "UTF-8").useDelimiter("\\A")) {
        body = sc.hasNext() ? sc.next() : "";
      }
      org.json.JSONObject j = new org.json.JSONObject(body);
      org.json.JSONArray routes = j.optJSONArray("routes");
      if (!"Ok".equalsIgnoreCase(j.optString("code")) || routes == null || routes.length() == 0) return false;
      org.json.JSONObject r0 = routes.getJSONObject(0);
      org.json.JSONArray coords = r0.getJSONObject("geometry").getJSONArray("coordinates");
      for (int i = 0; i < coords.length(); i++) {
        org.json.JSONArray pt = coords.getJSONArray(i);
        outPoly.add(new GeoPoint(pt.getDouble(1), pt.getDouble(0)));
      }
      org.json.JSONArray legs = r0.optJSONArray("legs");
      if (legs != null && legs.length() > 0) {
        org.json.JSONArray stArr = legs.getJSONObject(0).optJSONArray("steps");
        if (stArr != null) {
          for (int i = 0; i < stArr.length(); i++) {
            org.json.JSONObject st = stArr.getJSONObject(i);
            org.json.JSONObject man = st.optJSONObject("maneuver");
            if (man != null) {
              org.json.JSONArray loc = man.optJSONArray("location");
              String road = st.optString("name", "");
              String type = man.optString("type", "");
              String mod = man.optString("modifier", "");
              String text = formatTurnText(type, mod, road);
              if (loc != null && loc.length() >= 2) {
                outSteps.add(new NavStep(new GeoPoint(loc.getDouble(1), loc.getDouble(0)), text));
              }
            }
          }
        }
      }
      return !outPoly.isEmpty();
    } catch (Exception ignored) {
      return false;
    } finally {
      if (c != null) c.disconnect();
    }
  }

  boolean tryValhallaUrl(String endpoint, GeoPoint a, GeoPoint b, List<GeoPoint> outPoly, List<NavStep> outSteps) {
    java.net.HttpURLConnection c = null;
    try {
      c = (java.net.HttpURLConnection) new java.net.URL(endpoint).openConnection();
      c.setRequestMethod("POST");
      c.setDoOutput(true);
      c.setConnectTimeout(6500);
      c.setReadTimeout(7500);
      c.setRequestProperty("Content-Type", "application/json");
      c.setRequestProperty("User-Agent", USER_AGENT);
      c.setRequestProperty("Connection", "close");
      String payload = String.format(Locale.US,
          "{\"locations\":[{\"lat\":%.6f,\"lon\":%.6f},{\"lat\":%.6f,\"lon\":%.6f}],\"costing\":\"auto\",\"directions_options\":{\"language\":\"tr-TR\"}}",
          a.getLatitude(), a.getLongitude(), b.getLatitude(), b.getLongitude());
      try (java.io.OutputStream os = c.getOutputStream()) {
        os.write(payload.getBytes("UTF-8"));
      }
      if (c.getResponseCode() != 200) return false;
      String body;
      try (InputStream in = c.getInputStream(); java.util.Scanner sc = new java.util.Scanner(in, "UTF-8").useDelimiter("\\A")) {
        body = sc.hasNext() ? sc.next() : "";
      }
      org.json.JSONObject j = new org.json.JSONObject(body);
      org.json.JSONObject trip = j.optJSONObject("trip");
      if (trip == null) return false;
      org.json.JSONArray legs = trip.optJSONArray("legs");
      if (legs == null || legs.length() == 0) return false;
      for (int i = 0; i < legs.length(); i++) {
        org.json.JSONObject leg = legs.getJSONObject(i);
        decodeValhallaPolyline(leg.optString("shape", ""), outPoly);
        org.json.JSONArray mans = leg.optJSONArray("maneuvers");
        if (mans != null) {
          for (int m = 0; m < mans.length(); m++) {
            org.json.JSONObject mn = mans.getJSONObject(m);
            String inst = mn.optString("instruction", "");
            int bIdx = mn.optInt("begin_shape_index", 0);
            if (!inst.isEmpty() && bIdx >= 0 && bIdx < outPoly.size()) {
              outSteps.add(new NavStep(outPoly.get(bIdx), inst));
            }
          }
        }
      }
      return !outPoly.isEmpty();
    } catch (Exception ignored) {
      return false;
    } finally {
      if (c != null) c.disconnect();
    }
  }

  private void decodeValhallaPolyline(String encoded, List<GeoPoint> out) {
    int index = 0, len = encoded.length(), lat = 0, lng = 0;
    while (index < len) {
      int b, shift = 0, result = 0;
      do {
        b = encoded.charAt(index++) - 63;
        result |= (b & 0x1f) << shift;
        shift += 5;
      } while (b >= 0x20);
      int dlat = ((result & 1) != 0 ? ~(result >> 1) : (result >> 1));
      lat += dlat;
      shift = 0;
      result = 0;
      do {
        b = encoded.charAt(index++) - 63;
        result |= (b & 0x1f) << shift;
        shift += 5;
      } while (b >= 0x20);
      int dlng = ((result & 1) != 0 ? ~(result >> 1) : (result >> 1));
      lng += dlng;
      out.add(new GeoPoint(lat * 1e-6, lng * 1e-6));
    }
  }

  boolean tryBrouterUrl(String base, GeoPoint a, GeoPoint b, List<GeoPoint> outPoly, List<NavStep> outSteps) {
    java.net.HttpURLConnection c = null;
    try {
      String sep = base.contains("?") ? "&" : "?";
      String url = base + sep + String.format(Locale.US, "lonlats=%.6f,%.6f|%.6f,%.6f&format=geojson",
          a.getLongitude(), a.getLatitude(), b.getLongitude(), b.getLatitude());
      c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
      c.setConnectTimeout(6500);
      c.setReadTimeout(7500);
      c.setRequestProperty("User-Agent", USER_AGENT);
      c.setRequestProperty("Connection", "close");
      if (c.getResponseCode() != 200) return false;
      String body;
      try (InputStream in = c.getInputStream(); java.util.Scanner sc = new java.util.Scanner(in, "UTF-8").useDelimiter("\\A")) {
        body = sc.hasNext() ? sc.next() : "";
      }
      org.json.JSONObject j = new org.json.JSONObject(body);
      org.json.JSONArray feats = j.optJSONArray("features");
      if (feats == null || feats.length() == 0) return false;
      org.json.JSONArray coords = feats.getJSONObject(0).getJSONObject("geometry").getJSONArray("coordinates");
      for (int i = 0; i < coords.length(); i++) {
        org.json.JSONArray pt = coords.getJSONArray(i);
        outPoly.add(new GeoPoint(pt.getDouble(1), pt.getDouble(0)));
      }
      if (!outPoly.isEmpty()) {
        outSteps.add(new NavStep(outPoly.get(outPoly.size() - 1), navTargetLabel + " hedefine ilerleyin"));
      }
      return !outPoly.isEmpty();
    } catch (Exception ignored) {
      return false;
    } finally {
      if (c != null) c.disconnect();
    }
  }

  private String formatTurnText(String type, String mod, String road) {
    String dir = "";
    if ("left".equals(mod) || "slight left".equals(mod) || "sharp left".equals(mod)) dir = "sola dönün";
    else if ("right".equals(mod) || "slight right".equals(mod) || "sharp right".equals(mod)) dir = "sağa dönün";
    else if ("arrive".equals(type)) dir = "hedefe ulaştınız";
    else dir = "düz devam edin";
    return (road != null && !road.isEmpty() && !"arrive".equals(type)) ? (road + " üzerinde " + dir) : dir;
  }

  private void drawRouteOnMap(List<GeoPoint> pts) {
    if (map == null) return;
    if (navRouteLine != null) {
      map.getOverlays().remove(navRouteLine);
      navRouteLine = null;
    }
    org.osmdroid.views.overlay.Polyline line = new org.osmdroid.views.overlay.Polyline();
    line.setPoints(pts);
    line.getOutlinePaint().setColor(0xFF2563EB);
    line.getOutlinePaint().setStrokeWidth(dp(7));
    map.getOverlays().add(line);
    navRouteLine = line;
    following = false;
    map.getController().setZoom(14.5);
    if (!pts.isEmpty()) map.getController().animateTo(pts.get(0));
    map.invalidate();
  }

  private void ensureNavBanner() {
    if (mapController.mapBox == null || navBannerBox != null) return;
    LinearLayout box = new LinearLayout(this);
    box.setOrientation(LinearLayout.HORIZONTAL);
    box.setGravity(Gravity.CENTER_VERTICAL);
    box.setPadding(dp(14), dp(8), dp(10), dp(8));
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(0xF20F172A);
    bg.setStroke(dp(1), 0x6638BDF8);
    bg.setCornerRadius(dp(16));
    box.setBackground(bg);
    box.setElevation(dp(9));

    navBannerTv = text(14, TXT, "sans-serif-medium");
    navBannerTv.setMaxLines(2);
    navBannerTv.setEllipsize(TextUtils.TruncateAt.END);
    box.addView(navBannerTv, new LinearLayout.LayoutParams(0, -2, 1f));

    navVoiceToggleTv = chip(isNavVoiceEnabled() ? "🔊" : "🔇");
    navVoiceToggleTv.setOnClickListener(v -> {
      boolean next = !isNavVoiceEnabled();
      setNavVoiceEnabled(next);
      navVoiceToggleTv.setText(next ? "🔊" : "🔇");
    });
    LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(-2, -2);
    vlp.leftMargin = dp(6);
    box.addView(navVoiceToggleTv, vlp);

    navCancelTv = chip("✕");
    navCancelTv.setOnClickListener(v -> clearNavRoute());
    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, -2);
    clp.leftMargin = dp(6);
    box.addView(navCancelTv, clp);

    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
    lp.setMargins(dp(14), dp(124), dp(14), 0);
    mapController.mapBox.addView(box, lp);
    navBannerBox = box;
  }

  private void updateNavigationProgress(Location loc) {
    if (navTargetPt == null || loc == null) return;
    GeoPoint cur = new GeoPoint(loc.getLatitude(), loc.getLongitude());
    float toDest = cur.distanceToAsDouble(navTargetPt) > 0 ? (float) cur.distanceToAsDouble(navTargetPt) : 0f;
    if (toDest < 35f) {
      Toast.makeText(this, navTargetLabel + " hedefine ulaştınız", Toast.LENGTH_LONG).show();
      speakNavInstruction(navTargetLabel + " hedefine ulaştınız", true);
      clearNavRoute();
      return;
    }
    if (!navSteps.isEmpty() && navStepIdx < navSteps.size()) {
      NavStep st = navSteps.get(navStepIdx);
      double distStep = cur.distanceToAsDouble(st.point);
      if (distStep < 45f && navStepIdx + 1 < navSteps.size()) {
        navStepIdx++;
        st = navSteps.get(navStepIdx);
      }
      if (navBannerTv != null) {
        navBannerTv.setText(String.format(Locale.getDefault(), "🧭 %s (%.0f m)", st.instruction, distStep));
      }
      if (distStep < 140f) {
        speakNavInstruction(st.instruction, false);
      }
    }
  }

  boolean isNavVoiceEnabled() {
    return getSharedPreferences("home", MODE_PRIVATE).getBoolean("nav_voice", true);
  }

  void setNavVoiceEnabled(boolean on) {
    getSharedPreferences("home", MODE_PRIVATE).edit().putBoolean("nav_voice", on).apply();
  }

  void speakNavInstruction(final String text, boolean force) {
    if (!isNavVoiceEnabled() || text == null || text.trim().isEmpty()) return;
    long now = SystemClock.elapsedRealtime();
    if (!force && text.equals(lastNavSpoken) && now - lastNavVoiceMs < 15_000L) return;
    lastNavSpoken = text;
    lastNavVoiceMs = now;
    if (navTts == null) {
      navTts = new android.speech.tts.TextToSpeech(this, status -> {
        if (status == android.speech.tts.TextToSpeech.SUCCESS && navTts != null) {
          navTts.setLanguage(new Locale("tr", "TR"));
          navTtsReady = true;
          navTts.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "nav_utt");
        }
      });
    } else if (navTtsReady) {
      navTts.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "nav_utt");
    }
  }

  // --- Hava Durumu & Simülasyon ---

  int weatherCode = -1;
  float weatherTempC = Float.NaN;

  void maybeWeather() {
    if (lastLoc == null) return;
    long now = SystemClock.elapsedRealtime();
    if (now - lastWeatherAt < 15 * 60_000L) return;
    lastWeatherAt = now;
    final double lat = lastLoc.getLatitude(), lon = lastLoc.getLongitude();
    new Thread(() -> {
      try {
        String u = String.format(Locale.US, "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current_weather=true", lat, lon);
        java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(u).openConnection();
        c.setConnectTimeout(6000);
        c.setReadTimeout(6000);
        c.setRequestProperty("User-Agent", USER_AGENT);
        if (c.getResponseCode() == 200) {
          String body;
          try (InputStream in = c.getInputStream(); java.util.Scanner sc = new java.util.Scanner(in, "UTF-8").useDelimiter("\\A")) {
            body = sc.hasNext() ? sc.next() : "";
          }
          org.json.JSONObject j = new org.json.JSONObject(body).optJSONObject("current_weather");
          if (j != null) {
            final int code = j.optInt("weathercode", -1);
            final float temp = (float) j.optDouble("temperature", Double.NaN);
            ui.post(() -> applyWeatherState(code, temp));
          }
        }
        c.disconnect();
      } catch (Exception ignored) {}
    }).start();
  }

  private void applyWeatherState(int code, float temp) {
    weatherCode = code;
    weatherTempC = temp;
    if (roadView != null) {
      roadView.setWeatherCode(code);
    }
    if (weatherAlertView != null) {
      boolean snowOrIce = (code >= 71 && code <= 77) || code == 85 || code == 86 || (!Float.isNaN(temp) && temp <= 0f);
      boolean rain = (code >= 51 && code <= 67) || (code >= 80 && code <= 82) || code >= 95;
      if (snowOrIce) {
        weatherAlertView.setText("❄️ Buzlanma / Kar Uyarısı");
        weatherAlertView.setVisibility(View.VISIBLE);
      } else if (rain) {
        weatherAlertView.setText("🌧️ Yağışlı Yol");
        weatherAlertView.setVisibility(View.VISIBLE);
      } else {
        weatherAlertView.setVisibility(View.GONE);
      }
    }
  }

  boolean simMotionActive = false;
  float simSpeedMps = 0f;

  void openSimulationTestMenu() {
    String[] items = {
        "🚗 Hareket Testi (65 km/h)",
        "🛑 Durma Testi (0 km/h)",
        "🌧️ Yağmur Efekti Testi",
        "❄️ Kar Efekti Testi",
        "☀️ Açık Hava Efekti",
        "🌙 Gece Far Modu Aç/Kapat",
        "↩️ Canlı GPS Moduna Dön"
    };
    new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle("Canlı Sürüş & Efekt Test Menüsü")
        .setItems(items, (d, w) -> {
          if (w == 0) {
            simMotionActive = true;
            simSpeedMps = 65f / 3.6f;
            showSpeed();
            carController.loadCarImage();
            if (roadView != null) roadView.setSimulatedMotion(true, simSpeedMps);
          } else if (w == 1) {
            simMotionActive = true;
            simSpeedMps = 0f;
            showSpeed();
            carController.loadCarImage();
            if (roadView != null) roadView.setSimulatedMotion(true, 0f);
          } else if (w == 2) {
            applyWeatherState(61, 8f);
          } else if (w == 3) {
            applyWeatherState(71, -2f);
          } else if (w == 4) {
            applyWeatherState(0, 18f);
          } else if (w == 5) {
            driveNightTestOverride = (driveNightTestOverride == 1) ? 0 : 1;
            updateClock();
          } else if (w == 6) {
            simMotionActive = false;
            simSpeedMps = 0f;
            driveNightTestOverride = -1;
            if (roadView != null) roadView.setSimulatedMotion(false, 0f);
            showSpeed();
            carController.loadCarImage();
            updateClock();
          }
        })
        .setOnDismissListener(x -> immersive())
        .show();
  }

  // --- Uygulama Çekmecesi (Drawer) & Kısayollar ---

  List<ResolveInfo> favsCache;

  List<ResolveInfo> favs() {
    if (favsCache != null) return favsCache;
    Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
    List<ResolveInfo> all = getPackageManager().queryIntentActivities(q, 0);
    Collections.sort(all, (a, b) -> a.loadLabel(getPackageManager()).toString().compareToIgnoreCase(b.loadLabel(getPackageManager()).toString()));
    favsCache = all;
    return all;
  }

  void fillApps() {
    if (dockApps == null) return;
    dockApps.removeAllViews();
    SharedPreferences sp = getSharedPreferences("home", MODE_PRIVATE);
    for (int i = 0; i < SLOTS; i++) {
      final int slot = i;
      String saved = sp.getString("slot_" + i, null);
      Intent launch = null;
      Drawable icon = null;
      if (saved != null) {
        String[] parts = saved.split("/", 2);
        launch = launchIntent(parts[0], parts.length > 1 ? parts[1] : null);
      }
      if (launch == null && i < DEFAULTS.length) {
        for (String[] cand : DEFAULTS[i]) {
          launch = launchIntent(cand[0], cand[1]);
          if (launch != null) break;
        }
      }
      if (launch != null) {
        try { icon = getPackageManager().getActivityIcon(launch); } catch (Exception ignored) {}
        if (icon == null) {
          try { icon = getPackageManager().getApplicationIcon(launch.getComponent().getPackageName()); } catch (Exception ignored) {}
        }
      }
      final Intent go = launch;
      ImageView iv = new ImageView(this);
      iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
      if (icon != null) {
        iv.setImageDrawable(icon);
      } else {
        GradientDrawable empty = new GradientDrawable();
        empty.setShape(GradientDrawable.OVAL);
        empty.setColor(0x22FFFFFF);
        empty.setStroke(1, 0x3394A3B8);
        iv.setImageDrawable(empty);
      }
      iv.setPadding(dp(10), dp(8), dp(10), dp(8));
      press(iv);
      iv.setOnClickListener(v -> {
        if (go != null) start(go);
        else openDrawer(slot);
      });
      iv.setOnLongClickListener(v -> {
        openDrawer(slot);
        return true;
      });
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(64), dp(60));
      lp.topMargin = dp(2);
      lp.bottomMargin = dp(2);
      dockApps.addView(iv, lp);
    }
  }

  void openDrawer(final int targetSlot) {
    if (drawer != null) closeDrawer();
    final List<ResolveInfo> list = favs();
    FrameLayout d = new FrameLayout(this);
    d.setBackgroundColor(0xEB060913);
    d.setClickable(true);

    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(dp(20), dp(16), dp(20), dp(16));
    d.addView(col, new FrameLayout.LayoutParams(-1, -1));

    LinearLayout top = new LinearLayout(this);
    top.setGravity(Gravity.CENTER_VERTICAL);
    TextView title = text(20, TXT, "sans-serif-medium");
    title.setText(targetSlot >= 0 ? ("Slot " + (targetSlot + 1) + " için uygulama seç") : "Tüm Uygulamalar");
    top.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));

    if (targetSlot >= 0) {
      TextView clr = chip("Temizle");
      clr.setOnClickListener(v -> {
        getSharedPreferences("home", MODE_PRIVATE).edit().remove("slot_" + targetSlot).apply();
        fillApps();
        closeDrawer();
      });
      top.addView(clr);
    }

    TextView cls = chip("Kapat");
    cls.setOnClickListener(v -> closeDrawer());
    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, -2);
    clp.leftMargin = dp(8);
    top.addView(cls, clp);
    col.addView(top);

    GridView grid = new GridView(this);
    grid.setNumColumns(5);
    grid.setVerticalSpacing(dp(12));
    grid.setHorizontalSpacing(dp(12));
    grid.setPadding(0, dp(16), 0, 0);
    grid.setAdapter(new BaseAdapter() {
      @Override public int getCount() { return list.size(); }
      @Override public Object getItem(int p) { return list.get(p); }
      @Override public long getItemId(int p) { return p; }
      @Override public View getView(int p, View cv, ViewGroup parent) {
        ResolveInfo ri = list.get(p);
        LinearLayout item = new LinearLayout(Home.this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        item.setPadding(dp(8), dp(8), dp(8), dp(8));
        ImageView ic = new ImageView(Home.this);
        ic.setImageDrawable(ri.loadIcon(getPackageManager()));
        ic.setScaleType(ImageView.ScaleType.FIT_CENTER);
        item.addView(ic, new LinearLayout.LayoutParams(dp(52), dp(52)));
        TextView lb = text(12, TXT, "sans-serif");
        lb.setText(ri.loadLabel(getPackageManager()));
        lb.setSingleLine(true);
        lb.setEllipsize(TextUtils.TruncateAt.END);
        lb.setGravity(Gravity.CENTER);
        lb.setPadding(0, dp(4), 0, 0);
        item.addView(lb);
        press(item);
        item.setOnClickListener(v -> {
          String pkg = ri.activityInfo.packageName;
          String clsName = ri.activityInfo.name;
          if (targetSlot >= 0) {
            getSharedPreferences("home", MODE_PRIVATE).edit().putString("slot_" + targetSlot, pkg + "/" + clsName).apply();
            fillApps();
            closeDrawer();
          } else {
            closeDrawer();
            open(pkg, clsName);
          }
        });
        return item;
      }
    });
    col.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1f));

    root.addView(d, new FrameLayout.LayoutParams(-1, -1));
    drawer = d;
  }

  void closeDrawer() {
    if (drawer != null && root != null) {
      root.removeView(drawer);
      drawer = null;
    }
    immersive();
  }

  // --- Durum Çubuğu (Wi-Fi / Bluetooth / Ses) ---

  TextView wifiTv, btTv;
  final BroadcastReceiver netBt = new BroadcastReceiver() {
    @Override public void onReceive(Context c, Intent i) { refreshStatusIcons(); }
  };

  void buildStatus() {
    if (quick == null) return;
    quick.removeAllViews();
    wifiTv = text(14, TXT, "sans-serif-medium");
    wifiTv.setGravity(Gravity.CENTER);
    wifiTv.setPadding(dp(12), dp(10), dp(12), dp(10));
    wifiTv.setOnClickListener(v -> start(new Intent(android.provider.Settings.ACTION_WIFI_SETTINGS)));
    press(wifiTv);
    quick.addView(wifiTv, new LinearLayout.LayoutParams(0, -2, 1f));

    btTv = text(14, TXT, "sans-serif-medium");
    btTv.setGravity(Gravity.CENTER);
    btTv.setPadding(dp(12), dp(10), dp(12), dp(10));
    btTv.setOnClickListener(v -> start(new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS)));
    press(btTv);
    quick.addView(btTv, new LinearLayout.LayoutParams(0, -2, 1f));

    TextView vol = chip("🔊");
    vol.setOnClickListener(v -> {
      android.media.AudioManager am = (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
      if (am != null) am.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, android.media.AudioManager.ADJUST_SAME, android.media.AudioManager.FLAG_SHOW_UI);
    });
    quick.addView(vol);
  }

  void startStatus() {
    IntentFilter f = new IntentFilter();
    f.addAction(android.net.wifi.WifiManager.WIFI_STATE_CHANGED_ACTION);
    f.addAction(android.bluetooth.BluetoothAdapter.ACTION_STATE_CHANGED);
    f.addAction(android.bluetooth.BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED);
    registerReceiverCompat(netBt, f, true);
    refreshStatusIcons();
  }

  void refreshStatusIcons() {
    boolean wifiOn = false;
    try {
      android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
      wifiOn = wm != null && wm.isWifiEnabled();
    } catch (Exception ignored) {}
    boolean btOn = false;
    try {
      android.bluetooth.BluetoothAdapter ba = android.bluetooth.BluetoothAdapter.getDefaultAdapter();
      btOn = ba != null && ba.isEnabled();
    } catch (Exception ignored) {}
    if (wifiTv != null) {
      setIfChanged(wifiTv, wifiOn ? "📶 Wi-Fi" : "Wi-Fi Kapalı");
      wifiTv.setTextColor(wifiOn ? ACCENT : MUTED);
    }
    if (btTv != null) {
      setIfChanged(btTv, btOn ? "🔵 BT Açık" : "BT Kapalı");
      btTv.setTextColor(btOn ? ACCENT : MUTED);
    }
  }

  void enlargeWifiBluetoothIcons(View v) {
    if (v instanceof TextView) {
      TextView tv = (TextView) v;
      CharSequence cs = tv.getText();
      if (cs != null && (cs.toString().contains("Wi-Fi") || cs.toString().contains("BT"))) {
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
      }
    } else if (v instanceof ViewGroup) {
      ViewGroup vg = (ViewGroup) v;
      for (int i = 0; i < vg.getChildCount(); i++) enlargeWifiBluetoothIcons(vg.getChildAt(i));
    }
  }

  // --- Medya Oynatıcı ---

  android.media.browse.MediaBrowser browser;

  View buildMedia() {
    FrameLayout box = glassBg(dp(26));
    mBg = new ImageView(this);
    mBg.setScaleType(ImageView.ScaleType.CENTER_CROP);
    mBg.setAlpha(0.18f);
    box.addView(mBg, new FrameLayout.LayoutParams(-1, -1));

    LinearLayout col = new LinearLayout(this);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setGravity(Gravity.CENTER_HORIZONTAL);
    col.setPadding(dp(26), dp(22), dp(26), dp(18));
    mCol = col;

    mApp = text(11, MUTED, "sans-serif-medium");
    mApp.setLetterSpacing(0.14f);
    mApp.setSingleLine(true);
    mApp.setText("MEDYA");
    col.addView(mApp);

    mArt = new ImageView(this);
    mArt.setScaleType(ImageView.ScaleType.CENTER_CROP);
    clip(mArt, dp(18));
    LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(dp(160), dp(160));
    al.topMargin = dp(12);
    col.addView(mArt, al);

    mTitle = text(18, TXT, "sans-serif-medium");
    mTitle.setSingleLine(true);
    mTitle.setEllipsize(TextUtils.TruncateAt.END);
    mTitle.setGravity(Gravity.CENTER);
    mTitle.setText(R.string.nothing_playing);
    LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-1, -2);
    tl.topMargin = dp(12);
    col.addView(mTitle, tl);

    mArtist = text(13, MUTED, "sans-serif");
    mArtist.setSingleLine(true);
    mArtist.setEllipsize(TextUtils.TruncateAt.END);
    mArtist.setGravity(Gravity.CENTER);
    col.addView(mArtist, new LinearLayout.LayoutParams(-1, -2));

    mBarBox = new FrameLayout(this);
    mBar = new View(this);
    mBar.setBackgroundColor(ACCENT);
    mBarBox.addView(mBar, new FrameLayout.LayoutParams(0, dp(4), Gravity.START | Gravity.CENTER_VERTICAL));
    LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, dp(14));
    bl.topMargin = dp(10);
    col.addView(mBarBox, bl);

    LinearLayout times = new LinearLayout(this);
    mTimes = times;
    mPos = text(11, MUTED, "sans-serif");
    mPos.setText("0:00");
    mDur = text(11, MUTED, "sans-serif");
    mDur.setText("0:00");
    times.addView(mPos, new LinearLayout.LayoutParams(0, -2, 1f));
    times.addView(mDur);
    col.addView(times, new LinearLayout.LayoutParams(-1, -2));

    LinearLayout ctrls = new LinearLayout(this);
    ctrls.setGravity(Gravity.CENTER);
    bPrev = new Btn(this, "prev");
    bPlay = new Btn(this, "play");
    bNext = new Btn(this, "next");
    bPrev.setOnClickListener(v -> { if (ctl != null) ctl.getTransportControls().skipToPrevious(); });
    bPlay.setOnClickListener(v -> {
      if (ctl == null) return;
      PlaybackState st = ctl.getPlaybackState();
      if (st != null && st.getState() == PlaybackState.STATE_PLAYING) ctl.getTransportControls().pause();
      else ctl.getTransportControls().play();
    });
    bNext.setOnClickListener(v -> { if (ctl != null) ctl.getTransportControls().skipToNext(); });
    ctrls.addView(bPrev, new LinearLayout.LayoutParams(dp(58), dp(58)));
    LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(dp(70), dp(70));
    plp.leftMargin = plp.rightMargin = dp(20);
    ctrls.addView(bPlay, plp);
    ctrls.addView(bNext, new LinearLayout.LayoutParams(dp(58), dp(58)));
    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
    clp.topMargin = dp(10);
    col.addView(ctrls, clp);

    box.addView(col, new FrameLayout.LayoutParams(-1, -1));
    return box;
  }

  void startMedia() {
    refreshMediaSessionIfNeeded();
    ui.removeCallbacks(mediaTicker);
    ui.postDelayed(mediaTicker, 1000);
  }

  void refreshMediaSessionIfNeeded() {
    if (msm == null || listener == null) return;
    try {
      List<MediaController> list = msm.getActiveSessions(listener);
      if (list != null && !list.isEmpty()) {
        bindController(list.get(0));
      }
      msm.addOnActiveSessionsChangedListener(activeSessionsChanged, listener);
    } catch (SecurityException ignored) {}
  }

  final MediaSessionManager.OnActiveSessionsChangedListener activeSessionsChanged = controllers -> {
    if (controllers != null && !controllers.isEmpty()) {
      ui.post(() -> bindController(controllers.get(0)));
    }
  };

  void bindController(MediaController next) {
    if (ctl == next && next != null) {
      syncMedia(next);
      return;
    }
    if (ctl != null) {
      try { ctl.unregisterCallback(mediaCb); } catch (Exception ignored) {}
    }
    ctl = next;
    if (ctl != null) {
      try { ctl.registerCallback(mediaCb); } catch (Exception ignored) {}
      syncMedia(ctl);
    } else {
      clearMediaUi();
    }
  }

  void stopMedia() {
    ui.removeCallbacks(mediaTicker);
    if (msm != null) {
      try { msm.removeOnActiveSessionsChangedListener(activeSessionsChanged); } catch (Exception ignored) {}
    }
    if (ctl != null) {
      try { ctl.unregisterCallback(mediaCb); } catch (Exception ignored) {}
    }
  }

  final Runnable mediaTicker = new Runnable() {
    @Override public void run() {
      if (ctl != null) syncMedia(ctl);
      ui.postDelayed(this, 1000);
    }
  };

  final MediaController.Callback mediaCb = new MediaController.Callback() {
    @Override public void onPlaybackStateChanged(PlaybackState state) { if (ctl != null) syncMedia(ctl); }
    @Override public void onMetadataChanged(MediaMetadata metadata) { if (ctl != null) syncMedia(ctl); }
  };

  void syncMedia(MediaController c) {
    if (c == null || mTitle == null) return;
    MediaMetadata md = c.getMetadata();
    PlaybackState st = c.getPlaybackState();
    String title = md != null ? md.getString(MediaMetadata.METADATA_KEY_TITLE) : null;
    String artist = md != null ? md.getString(MediaMetadata.METADATA_KEY_ARTIST) : null;
    if (TextUtils.isEmpty(artist) && md != null) artist = md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
    setIfChanged(mTitle, !TextUtils.isEmpty(title) ? title : getString(R.string.nothing_playing));
    setIfChanged(mArtist, !TextUtils.isEmpty(artist) ? artist : "");
    String pkg = c.getPackageName();
    if (!TextUtils.isEmpty(pkg) && mApp != null) {
      try {
        CharSequence al = getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0));
        setIfChanged(mApp, al.toString().toUpperCase(Locale.getDefault()));
      } catch (Exception ignored) {}
    }
    Bitmap art = md != null ? md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) : null;
    if (art == null && md != null) art = md.getBitmap(MediaMetadata.METADATA_KEY_ART);
    if (art != lastArt) {
      lastArt = art;
      if (mArt != null) mArt.setImageBitmap(art);
      if (mBg != null) mBg.setImageBitmap(art);
    }
    boolean playing = st != null && st.getState() == PlaybackState.STATE_PLAYING;
    if (bPlay != null) bPlay.setPlaying(playing);
    long dur = md != null ? md.getLong(MediaMetadata.METADATA_KEY_DURATION) : 0L;
    long pos = st != null ? st.getPosition() : 0L;
    if (st != null && playing && st.getLastPositionUpdateTime() > 0) {
      pos += Math.max(0L, SystemClock.elapsedRealtime() - st.getLastPositionUpdateTime());
    }
    if (mPos != null) setIfChanged(mPos, fmtMs(pos));
    if (mDur != null) setIfChanged(mDur, fmtMs(dur));
    if (mBar != null && mBarBox != null && mBarBox.getWidth() > 0) {
      int targetW = dur > 0 ? (int) (mBarBox.getWidth() * Math.max(0f, Math.min(1f, (float) pos / dur))) : 0;
      ViewGroup.LayoutParams lp = mBar.getLayoutParams();
      if (lp.width != targetW) {
        lp.width = targetW;
        mBar.setLayoutParams(lp);
      }
    }
  }

  void clearMediaUi() {
    if (mTitle != null) setIfChanged(mTitle, getString(R.string.nothing_playing));
    if (mArtist != null) setIfChanged(mArtist, "");
    if (mArt != null) mArt.setImageBitmap(null);
    if (mBg != null) mBg.setImageBitmap(null);
    if (mPos != null) setIfChanged(mPos, "0:00");
    if (mDur != null) setIfChanged(mDur, "0:00");
    if (bPlay != null) bPlay.setPlaying(false);
  }

  String fmtMs(long ms) {
    if (ms <= 0) return "0:00";
    long sec = ms / 1000;
    long min = sec / 60;
    sec %= 60;
    return min + ":" + String.format(Locale.US, "%02d", sec);
  }

  // --- Yardımcı Görseller, Çizimler ve Başlatıcılar ---

  int dp(float v) { return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics())); }

  TextView text(float sp, int color, String family) {
    TextView t = new TextView(this);
    t.setTextColor(color);
    t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
    if (family != null) t.setTypeface(Typeface.create(family, Typeface.NORMAL));
    return t;
  }

  void setIfChanged(TextView tv, String s) {
    if (tv == null || s == null) return;
    if (!s.contentEquals(tv.getText())) tv.setText(s);
  }

  LinearLayout glassBg(int radius) {
    LinearLayout l = new LinearLayout(this);
    GradientDrawable g = new GradientDrawable();
    g.setColor(GLASS);
    g.setStroke(dp(1), LINE);
    g.setCornerRadius(radius);
    l.setBackground(g);
    return l;
  }

  View glow(int color, int sizeDp) {
    View v = new View(this);
    GradientDrawable g = new GradientDrawable();
    g.setShape(GradientDrawable.OVAL);
    g.setColor(color);
    v.setBackground(g);
    v.setAlpha(0.75f);
    return v;
  }

  FrameLayout.LayoutParams glowLp(int sizeDp, int gravity, int xDp, int yDp) {
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(sizeDp), dp(sizeDp), gravity);
    lp.leftMargin = xDp > 0 ? dp(xDp) : 0;
    lp.rightMargin = xDp < 0 ? dp(-xDp) : 0;
    lp.topMargin = yDp > 0 ? dp(yDp) : 0;
    lp.bottomMargin = yDp < 0 ? dp(-yDp) : 0;
    return lp;
  }

  void clip(View v, final int radius) {
    v.setClipToOutline(true);
    v.setOutlineProvider(new ViewOutlineProvider() {
      @Override public void getOutline(View view, Outline outline) {
        outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
      }
    });
  }

  void press(View v) {
    StateListDrawable sld = new StateListDrawable();
    GradientDrawable down = new GradientDrawable();
    down.setColor(0x33FFFFFF);
    down.setCornerRadius(dp(14));
    sld.addState(new int[]{android.R.attr.state_pressed}, down);
    sld.addState(new int[]{}, new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
    v.setForeground(sld);
  }

  Intent launchIntent(String pkg, String clsName) {
    try {
      Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
      if (clsName != null && !clsName.isEmpty()) {
        i.setComponent(new ComponentName(pkg, clsName));
        if (getPackageManager().resolveActivity(i, 0) != null) return i;
      }
      Intent q = getPackageManager().getLaunchIntentForPackage(pkg);
      if (q != null) return q;
    } catch (Exception ignored) {}
    return null;
  }

  boolean open(String pkg, String clsName) {
    Intent i = launchIntent(pkg, clsName);
    if (i == null) return false;
    start(i);
    return true;
  }

  void start(Intent i) {
    try {
      i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      startActivity(i);
    } catch (Exception e) {
      Toast.makeText(this, "Uygulama açılamadı", Toast.LENGTH_SHORT).show();
    }
  }

  class Me extends Overlay {
    GeoPoint pt;
    float brg;
    boolean hasBrg;
    final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);

    Me() {
      fill.setColor(ACCENT);
      stroke.setColor(Color.WHITE);
      stroke.setStyle(Paint.Style.STROKE);
      stroke.setStrokeWidth(dp(3));
    }

    void setPos(GeoPoint p, float bearing, boolean ok, float mps) {
      pt = p;
      brg = bearing;
      hasBrg = ok;
    }

    @Override public void draw(Canvas c, MapView mv, boolean shadow) {
      if (shadow || pt == null) return;
      Point px = mv.getProjection().toPixels(pt, null);
      c.save();
      c.translate(px.x, px.y);
      if (hasBrg) c.rotate(brg);
      Path tri = new Path();
      tri.moveTo(0, -dp(15));
      tri.lineTo(dp(11), dp(12));
      tri.lineTo(0, dp(7));
      tri.lineTo(-dp(11), dp(12));
      tri.close();
      c.drawPath(tri, fill);
      c.drawPath(tri, stroke);
      c.restore();
    }
  }

  class Target extends Drawable {
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    Target() { p.setColor(0xFF0F172A); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(2.2f)); }
    @Override public void draw(Canvas c) {
      Rect b = getBounds();
      float cx = b.exactCenterX(), cy = b.exactCenterY(), r = Math.min(b.width(), b.height()) * 0.34f;
      c.drawCircle(cx, cy, r, p);
      c.drawCircle(cx, cy, r * 0.25f, p);
      c.drawLine(cx - r * 1.35f, cy, cx - r * 0.65f, cy, p);
      c.drawLine(cx + r * 0.65f, cy, cx + r * 1.35f, cy, p);
      c.drawLine(cx, cy - r * 1.35f, cx, cy - r * 0.65f, p);
      c.drawLine(cx, cy + r * 0.65f, cx, cy + r * 1.35f, p);
    }
    @Override public void setAlpha(int a) { p.setAlpha(a); }
    @Override public void setColorFilter(android.graphics.ColorFilter cf) { p.setColorFilter(cf); }
    @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
  }

  class Gear extends Drawable {
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    Gear() { p.setColor(0xFF0F172A); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(2.2f)); }
    @Override public void draw(Canvas c) {
      Rect b = getBounds();
      float cx = b.exactCenterX(), cy = b.exactCenterY(), r = Math.min(b.width(), b.height()) * 0.28f;
      c.drawCircle(cx, cy, r, p);
      for (int i = 0; i < 8; i++) {
        double ang = i * Math.PI / 4.0;
        float x1 = cx + (float) Math.cos(ang) * (r * 1.05f);
        float y1 = cy + (float) Math.sin(ang) * (r * 1.05f);
        float x2 = cx + (float) Math.cos(ang) * (r * 1.45f);
        float y2 = cy + (float) Math.sin(ang) * (r * 1.45f);
        c.drawLine(x1, y1, x2, y2, p);
      }
    }
    @Override public void setAlpha(int a) { p.setAlpha(a); }
    @Override public void setColorFilter(android.graphics.ColorFilter cf) { p.setColorFilter(cf); }
    @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
  }

  class Dots extends Drawable {
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    Dots() { p.setColor(TXT); p.setStyle(Paint.Style.FILL); }
    @Override public void draw(Canvas c) {
      Rect b = getBounds();
      float cx = b.exactCenterX(), cy = b.exactCenterY(), sp = dp(8), r = dp(2.4f);
      for (int row = -1; row <= 1; row++) {
        for (int col = -1; col <= 1; col++) {
          c.drawCircle(cx + col * sp, cy + row * sp, r, p);
        }
      }
    }
    @Override public void setAlpha(int a) { p.setAlpha(a); }
    @Override public void setColorFilter(android.graphics.ColorFilter cf) { p.setColorFilter(cf); }
    @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
  }

  static class Btn extends View {
    final String kind;
    boolean playing;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);

    Btn(Context c, String kind) {
      super(c);
      this.kind = kind;
      p.setColor(TXT);
      p.setStyle(Paint.Style.FILL);
      bg.setColor(0x3338BDF8);
      setClickable(true);
    }

    void setPlaying(boolean pl) {
      playing = pl;
      invalidate();
    }

    @Override protected void onDraw(Canvas c) {
      float w = getWidth(), h = getHeight(), cx = w / 2f, cy = h / 2f;
      if ("play".equals(kind)) {
        c.drawCircle(cx, cy, Math.min(w, h) * 0.48f, bg);
        if (playing) {
          float bw = w * 0.09f, bh = h * 0.34f, gap = bw * 1.4f;
          c.drawRoundRect(cx - gap - bw / 2f, cy - bh / 2f, cx - gap + bw / 2f, cy + bh / 2f, bw / 2f, bw / 2f, p);
          c.drawRoundRect(cx + gap - bw / 2f, cy - bh / 2f, cx + gap + bw / 2f, cy + bh / 2f, bw / 2f, bw / 2f, p);
        } else {
          Path tri = new Path();
          float s = h * 0.22f;
          tri.moveTo(cx - s * 0.6f, cy - s);
          tri.lineTo(cx + s * 1.1f, cy);
          tri.lineTo(cx - s * 0.6f, cy + s);
          tri.close();
          c.drawPath(tri, p);
        }
      } else {
        float dir = "next".equals(kind) ? 1f : -1f;
        float s = h * 0.16f;
        Path tri = new Path();
        tri.moveTo(cx - dir * s * 0.7f, cy - s);
        tri.lineTo(cx + dir * s * 0.8f, cy);
        tri.lineTo(cx - dir * s * 0.7f, cy + s);
        tri.close();
        c.drawPath(tri, p);
        float barX = cx + dir * s * 1.05f;
        c.drawRect(barX - s * 0.2f, cy - s, barX + s * 0.2f, cy + s, p);
      }
    }
  }
}
