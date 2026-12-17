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
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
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
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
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
    d.setPadding(0, dp(12), 0, dp(10));
    clock = text(24, TXT, "sans-serif-medium");
    clock.setGravity(Gravity.CENTER);
    clock.setOnLongClickListener(v -> { if (!open("com.jancar.settings", null)) start(new Intent(android.provider.Settings.ACTION_SETTINGS)); return true; });
    d.addView(clock);
    dockTemp = text(10, MUTED, "sans-serif-medium");
    dockTemp.setGravity(Gravity.CENTER);
    dockTemp.setLetterSpacing(0.04f);
    dockTemp.setPadding(0, dp(1), 0, dp(4));
    d.addView(dockTemp);

    ScrollView dockScroll = new ScrollView(this);
    dockScroll.setVerticalScrollBarEnabled(false);
    dockScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
    dockScroll.setFillViewport(true);

    dockApps = new LinearLayout(this);
    dockApps.setOrientation(LinearLayout.VERTICAL);
    dockApps.setGravity(Gravity.CENTER_HORIZONTAL);
    dockApps.setPadding(0, dp(2), 0, dp(2));
    dockScroll.addView(dockApps, new FrameLayout.LayoutParams(-1, -2));

    d.addView(dockScroll, new LinearLayout.LayoutParams(-1, 0, 1));

    ImageView all = new ImageView(this);
    all.setImageDrawable(new Dots());
    all.setPadding(dp(12), dp(12), dp(12), dp(12));
    all.setOnClickListener(v -> openDrawer(-1));
    press(all);
    d.addView(all, new LinearLayout.LayoutParams(dp(52), dp(52)));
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
      if (carImg != null) {
        carImg.bringToFront();
        carImg.setAlpha(1f);
        carImg.setElevation(dp(8));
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
    col.setPadding(dp(22), dp(24), dp(22), dp(10));
    col.setElevation(dp(12));
    c.addView(col, new FrameLayout.LayoutParams(-1, -1));

    LinearLayout head = new LinearLayout(this);
    head.setGravity(Gravity.TOP | Gravity.CENTER_VERTICAL);
    LinearLayout names = new LinearLayout(this);
    names.setOrientation(LinearLayout.VERTICAL);
    carName = text(19, TXT, "sans-serif-black");
    carName.setIncludeFontPadding(false);
    carName.setSingleLine(true);
    carName.setEllipsize(TextUtils.TruncateAt.END);
    names.addView(carName);
    carDetails = text(11, MUTED, "sans-serif");
    carDetails.setSingleLine(true);
    carDetails.setEllipsize(TextUtils.TruncateAt.END);
    names.addView(carDetails);
    head.addView(names, new LinearLayout.LayoutParams(0, -2, 1));

    ImageView quickSettingsBtn = new ImageView(this);
    quickSettingsBtn.setImageDrawable(new Gear());
    quickSettingsBtn.setPadding(dp(11), dp(11), dp(11), dp(11));
    GradientDrawable qsb = new GradientDrawable();
    qsb.setShape(GradientDrawable.OVAL);
    qsb.setColor(0xCC1E293B);
    qsb.setStroke(1, 0x4094A3B8);
    quickSettingsBtn.setBackground(qsb);
    quickSettingsBtn.setElevation(dp(4));
    press(quickSettingsBtn);
    quickSettingsBtn.setOnClickListener(v -> openQuickCarSettingsMenu());
    LinearLayout.LayoutParams qslp = new LinearLayout.LayoutParams(dp(42), dp(42));
    head.addView(quickSettingsBtn, qslp);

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
    carImg.setScaleX(1.05f);
    carImg.setScaleY(1.05f);
    carImg.setTranslationY(dp(18f));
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
    stats.setPadding(0, dp(4), 0, 0);
    tripKm = stat(stats, getString(R.string.trip));
    tripTime = stat(stats, getString(R.string.driving));
    tripMax = stat(stats, getString(R.string.top_speed));
    totalKm = stat(stats, getString(R.string.total));
    col.addView(stats, new LinearLayout.LayoutParams(-1, dp(64)));

    LinearLayout foot = new LinearLayout(this);
    foot.setGravity(Gravity.CENTER_VERTICAL);
    foot.setPadding(0, dp(6), 0, 0);
    tripSince = text(11, MUTED, "sans-serif");
    foot.addView(tripSince, new LinearLayout.LayoutParams(0, -2, 1));
    canChip = chip(getString(R.string.vehicle_data));
    canChip.setPadding(dp(12), dp(6), dp(12), dp(6));
    canChip.setTextSize(12);
    canChip.setOnClickListener(v -> open("com.can.activity", "com.can.ui.CanActivity"));
    foot.addView(canChip);
    updateCanChip();
    col.addView(foot);

    updateTrip();
    return c;
  }

  void openQuickCarSettingsMenu() {
    String[] options = {"✏️ Aracı Düzenle", "🧪 Test Menüsü", "↩ Kilometre Sıfırla"};
    new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle("Araç Ayarları")
        .setItems(options, (dialog, which) -> {
          if (which == 0) editCar();
          else if (which == 1) openSimulationTestMenu();
          else if (which == 2) confirmResetTripData();
        })
        .setNegativeButton("Kapat", null)
        .show();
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
              triggerPlacesSearch(spoken);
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
    g.setCornerRadius(dp(12));
    b.setBackground(g);
    TextView v = text(17, TXT, "sans-serif-medium");
    v.setGravity(Gravity.CENTER);
    v.setSingleLine(true);
    b.addView(v);
    TextView l = text(9, MUTED, "sans-serif-medium");
    l.setLetterSpacing(0.06f);
    l.setText(label);
    l.setGravity(Gravity.CENTER);
    l.setPadding(0, dp(1), 0, 0);
    b.addView(l);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
    if (row.getChildCount() > 0) lp.leftMargin = dp(6);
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
    if (roadView != null && page == 1) roadView.invalidate();
  }

  void setMph(boolean on) {
    if (on == mph) return;
    mph = on;
    getSharedPreferences("home", MODE_PRIVATE).edit().putBoolean("mph", on).apply();
    speedUnit.setText(speedUnitLabel());
    showSpeed();
    updateTrip();
  }

  static class SuggestionItem {
    final String label;
    final GeoPoint point;
    SuggestionItem(String label, GeoPoint point) {
      this.label = label;
      this.point = point;
    }
    @Override public String toString() { return label; }
  }

  private void triggerPlacesSearch(final String query) {
    if (query.trim().isEmpty()) return;
    new Thread(() -> {
      final List<SuggestionItem> results = new ArrayList<>();
      try {
        double nearLat = lastLoc != null ? lastLoc.getLatitude() : 39.9208;
        double nearLon = lastLoc != null ? lastLoc.getLongitude() : 32.8541;
        URL u = new URL("https://nominatim.openstreetmap.org/search?format=jsonv2&limit=8&accept-language=tr&lat="
            + nearLat + "&lon=" + nearLon + "&q=" + java.net.URLEncoder.encode(query, "UTF-8"));
        HttpURLConnection c = (HttpURLConnection) u.openConnection();
        c.setRequestProperty("User-Agent", USER_AGENT);
        c.setConnectTimeout(6500);
        c.setReadTimeout(6500);
        String body;
        try (InputStream in = c.getInputStream(); Scanner sc = new Scanner(in, "UTF-8").useDelimiter("\\A")) {
          body = sc.hasNext() ? sc.next() : "[]";
        }
        JSONArray arr = new JSONArray(body);
        for (int i = 0; i < arr.length(); i++) {
          JSONObject o = arr.getJSONObject(i);
          GeoPoint gp = new GeoPoint(Double.parseDouble(o.getString("lat")), Double.parseDouble(o.getString("lon")));
          String disp = o.optString("display_name", "");
          if (!disp.isEmpty()) {
            results.add(new SuggestionItem(disp, gp));
          }
        }
      } catch (Exception ignored) {}

      if (results.isEmpty()) {
        try {
          if (Geocoder.isPresent()) {
            List<Address> list = new Geocoder(this, new Locale("tr", "TR")).getFromLocationName(query, 8);
            if (list != null) {
              for (Address a : list) {
                String line = a.getAddressLine(0);
                if (line == null) line = (a.getFeatureName() != null ? a.getFeatureName() : "") + ", " + (a.getLocality() != null ? a.getLocality() : "");
                results.add(new SuggestionItem(line, new GeoPoint(a.getLatitude(), a.getLongitude())));
              }
            }
          }
        } catch (Exception ignored) {}
      }

      ui.post(() -> {
        if (suggestionsAdapter != null) {
          suggestionsAdapter.clear();
          if (results.isEmpty()) {
            suggestionsAdapter.add(new SuggestionItem("Sonuç bulunamadı", null));
          } else {
            suggestionsAdapter.addAll(results);
          }
          suggestionsAdapter.notifyDataSetChanged();
        }
      });
    }).start();
  }

  ArrayAdapter<SuggestionItem> suggestionsAdapter;

  void openWhereToDialog() {
    LinearLayout box = new LinearLayout(this);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setPadding(dp(18), dp(12), dp(18), dp(12));

    final AlertDialog[] dlgRef = new AlertDialog[1];

    LinearLayout searchRow = new LinearLayout(this);
    searchRow.setOrientation(LinearLayout.HORIZONTAL);
    searchRow.setGravity(Gravity.CENTER_VERTICAL);

    final EditText input = new EditText(this);
    input.setSingleLine(true);
    input.setTextSize(18);
    input.setMinHeight(dp(54));
    input.setPadding(dp(14), dp(10), dp(14), dp(10));
    input.setHint("Şehir, ilçe veya yer ara...");
    activeWhereToInput = input;
    searchRow.addView(input, new LinearLayout.LayoutParams(0, -2, 1f));

    TextView voiceBtn = new TextView(this);
    voiceBtn.setText("🎙️ Sesli");
    voiceBtn.setTextColor(0xFFFFFFFF);
    voiceBtn.setTextSize(15);
    voiceBtn.setTypeface(voiceBtn.getTypeface(), Typeface.BOLD);
    voiceBtn.setGravity(Gravity.CENTER);
    voiceBtn.setPadding(dp(14), dp(10), dp(14), dp(10));
    GradientDrawable vBg = new GradientDrawable();
    vBg.setColor(0xFF0F766E);
    vBg.setCornerRadius(dp(12));
    voiceBtn.setBackground(vBg);
    press(voiceBtn);
    voiceBtn.setOnClickListener(v -> {
      activeWhereToInput = input;
      startVoiceSearchIntoInput();
    });
    LinearLayout.LayoutParams vbl = new LinearLayout.LayoutParams(-2, -2);
    vbl.leftMargin = dp(8);
    searchRow.addView(voiceBtn, vbl);

    TextView araBtn = new TextView(this);
    araBtn.setText("Ara");
    araBtn.setTextColor(0xFFFFFFFF);
    araBtn.setTextSize(16);
    araBtn.setTypeface(araBtn.getTypeface(), Typeface.BOLD);
    araBtn.setGravity(Gravity.CENTER);
    araBtn.setPadding(dp(18), dp(10), dp(18), dp(10));
    GradientDrawable abg = new GradientDrawable();
    abg.setColor(0xFF2563EB);
    abg.setCornerRadius(dp(12));
    araBtn.setBackground(abg);
    press(araBtn);
    LinearLayout.LayoutParams abl = new LinearLayout.LayoutParams(-2, -2);
    abl.leftMargin = dp(6);
    searchRow.addView(araBtn, abl);

    box.addView(searchRow, new LinearLayout.LayoutParams(-1, -2));

    suggestionsAdapter = new ArrayAdapter<SuggestionItem>(this, android.R.layout.simple_list_item_1, new ArrayList<>()) {
      @Override public View getView(int pos, View cv, ViewGroup parent) {
        TextView tv = (TextView) super.getView(pos, cv, parent);
        tv.setTextColor(0xFFF8FAFC);
        tv.setTextSize(14);
        tv.setPadding(dp(12), dp(10), dp(12), dp(10));
        return tv;
      }
    };

    ListView lv = new ListView(this);
    lv.setAdapter(suggestionsAdapter);
    LinearLayout.LayoutParams lvLp = new LinearLayout.LayoutParams(-1, dp(150));
    lvLp.topMargin = dp(10);
    box.addView(lv, lvLp);

    araBtn.setOnClickListener(v -> triggerPlacesSearch(input.getText().toString()));

    lv.setOnItemClickListener((parent, view, position, id) -> {
      SuggestionItem item = suggestionsAdapter.getItem(position);
      if (item != null && item.point != null) {
        if (dlgRef[0] != null) dlgRef[0].dismiss();
        String simpleName = item.label.split(",")[0].trim();
        startNavigationToPoint(item.point, simpleName);
      }
    });

    LinearLayout homeRow = new LinearLayout(this);
    homeRow.setOrientation(LinearLayout.HORIZONTAL);
    LinearLayout.LayoutParams hrl = new LinearLayout.LayoutParams(-1, -2);
    hrl.topMargin = dp(10);

    TextView markHomeBtn = new TextView(this);
    markHomeBtn.setText("🏠 Evim Burasını İşaretle");
    markHomeBtn.setTextColor(0xFFFFFFFF);
    markHomeBtn.setTextSize(14);
    markHomeBtn.setTypeface(markHomeBtn.getTypeface(), Typeface.BOLD);
    markHomeBtn.setGravity(Gravity.CENTER);
    markHomeBtn.setPadding(dp(12), dp(10), dp(12), dp(10));
    GradientDrawable mBg = new GradientDrawable();
    mBg.setColor(0xFF0369A1);
    mBg.setCornerRadius(dp(12));
    markHomeBtn.setBackground(mBg);
    press(markHomeBtn);
    markHomeBtn.setOnClickListener(v -> {
      saveCurrentLocationAsHome();
      if (dlgRef[0] != null) dlgRef[0].dismiss();
    });
    homeRow.addView(markHomeBtn, new LinearLayout.LayoutParams(0, -2, 1f));

    TextView goHomeBtn = new TextView(this);
    goHomeBtn.setText("🧭 Evime Git");
    goHomeBtn.setTextColor(0xFFFFFFFF);
    goHomeBtn.setTextSize(14);
    goHomeBtn.setTypeface(goHomeBtn.getTypeface(), Typeface.BOLD);
    goHomeBtn.setGravity(Gravity.CENTER);
    goHomeBtn.setPadding(dp(12), dp(10), dp(12), dp(10));
    GradientDrawable gBg = new GradientDrawable();
    gBg.setColor(0xFF047857);
    gBg.setCornerRadius(dp(12));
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
    LinearLayout.LayoutParams gbl = new LinearLayout.LayoutParams(0, -2, 1f);
    gbl.leftMargin = dp(8);
    homeRow.addView(goHomeBtn, gbl);

    box.addView(homeRow, hrl);

    if (navTargetPt != null || !navSteps.isEmpty()) {
      TextView cancelRouteBtn = new TextView(this);
      cancelRouteBtn.setText("✕ Rotayı İptal Et");
      cancelRouteBtn.setTextColor(0xFFFFFFFF);
      cancelRouteBtn.setTextSize(14);
      cancelRouteBtn.setTypeface(cancelRouteBtn.getTypeface(), Typeface.BOLD);
      cancelRouteBtn.setGravity(Gravity.CENTER);
      cancelRouteBtn.setPadding(dp(12), dp(10), dp(12), dp(10));
      GradientDrawable cBg = new GradientDrawable();
      cBg.setColor(0xFF991B1B);
      cBg.setCornerRadius(dp(12));
      cancelRouteBtn.setBackground(cBg);
      press(cancelRouteBtn);
      cancelRouteBtn.setOnClickListener(v -> {
        clearNavRoute();
        if (dlgRef[0] != null) dlgRef[0].dismiss();
        Toast.makeText(this, "Rota iptal edildi", Toast.LENGTH_SHORT).show();
      });
      LinearLayout.LayoutParams crl = new LinearLayout.LayoutParams(-1, -2);
      crl.topMargin = dp(8);
      box.addView(cancelRouteBtn, crl);
    }

    AlertDialog dlg = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle("Nereye Gitmek İstiyorsun?")
        .setView(box)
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
        URL u = new URL
