package io.github.kesh2k.keshcar;

import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.api.IGeoPoint;
import org.osmdroid.events.MapListener;
import org.osmdroid.events.ScrollEvent;
import org.osmdroid.events.ZoomEvent;
import org.osmdroid.tileprovider.cachemanager.CacheManager;
import org.osmdroid.tileprovider.modules.SqliteArchiveTileWriter;
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase;
import org.osmdroid.util.BoundingBox;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.CustomZoomButtonsController;
import org.osmdroid.views.MapView;

import java.io.File;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;
import java.util.Set;

public class MapController {
  private final Home home;

  public FrameLayout mapBox;
  public View speedBox;
  public View recenterBtn;
  public View gearBtn;
  public View streetBar;
  public int mapOffsetY;

  public FrameLayout areaBox;
  public AreaFrame areaFrame;
  public TextView areaInfo;
  public TextView areaDetail;
  public TextView areaGo;
  public EditText areaSearch;
  public String areaName;
  public boolean areaOk;
  public MapListener areaListener;
  public final Runnable areaUpdate = this::updateArea;

  public OfflineMaps.Area dlArea;
  public CacheManager dlManager;
  public SqliteArchiveTileWriter dlWriter;
  public TextView dlChip;
  public int dlTotal;

  public boolean mapServersExpanded = false;
  public boolean routeServersExpanded = true;

  public MapController(Home home) {
    this.home = home;
  }

  public View buildMapView() {
    FrameLayout box = new FrameLayout(home);
    mapBox = box;
    home.clip(box, home.dp(26));

    home.map = new MapView(home);
    home.dark = home.isNight();
    home.map.setTileSource(home.tiles());
    home.applyNight();
    home.map.setMultiTouchControls(true);
    home.map.setTilesScaledToDpi(false);
    home.map.getZoomController().setVisibility(CustomZoomButtonsController.Visibility.NEVER);
    home.map.setMinZoomLevel(4.0);
    home.map.setMaxZoomLevel(19.0);
    home.map.getController().setZoom(4.0);
    home.map.getController().setCenter(new GeoPoint(20.0, 0.0));

    home.me = home.new Me();
    home.map.addOnFirstLayoutListener((v, l, t, r, b) -> {
      mapOffsetY = (b - t) / 5;
      if (areaBox == null) home.map.setMapCenterOffset(0, mapOffsetY);
    });
    home.map.getOverlays().add(home.me);
    home.map.setOnTouchListener((v, e) -> {
      if (e.getActionMasked() == MotionEvent.ACTION_MOVE) home.following = false;
      return false;
    });
    box.addView(home.map, new FrameLayout.LayoutParams(-1, -1));

    home.roadView = new RoadMotionView(home);
    home.roadView.setElevation(home.dp(3));
    home.roadView.setVisibility(View.INVISIBLE);

    TextView attr = home.text(10, 0xCCFFFFFF, "sans-serif");
    attr.setText(R.string.osm_attribution);
    attr.setPadding(home.dp(8), home.dp(3), home.dp(8), home.dp(3));
    GradientDrawable ab = new GradientDrawable();
    ab.setColor(0x80000000);
    ab.setCornerRadius(home.dp(8));
    attr.setBackground(ab);
    FrameLayout.LayoutParams al = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
    al.setMargins(home.dp(14), home.dp(14), 0, 0);
    box.addView(attr, al);

    dlChip = home.text(13, Home.TXT, "sans-serif-medium");
    dlChip.setPadding(home.dp(12), home.dp(6), home.dp(12), home.dp(6));
    GradientDrawable dcb = new GradientDrawable();
    dcb.setColor(0xE6111827);
    dcb.setCornerRadius(home.dp(10));
    dlChip.setBackground(dcb);
    dlChip.setVisibility(View.GONE);
    dlChip.setOnClickListener(v -> confirmCancelDownload());
    FrameLayout.LayoutParams dcl = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START);
    dcl.setMargins(home.dp(14), home.dp(44), 0, 0);
    box.addView(dlChip, dcl);

    LinearLayout sp = new LinearLayout(home);
    sp.setOrientation(LinearLayout.VERTICAL);
    sp.setGravity(Gravity.CENTER);
    GradientDrawable sb = new GradientDrawable();
    sb.setShape(GradientDrawable.OVAL);
    sb.setColor(0xF20B1120);
    sb.setStroke(home.dp(4), Home.ACCENT);
    sp.setBackground(sb);
    sp.setElevation(home.dp(8));

    home.speedNum = home.text(34, Home.TXT, "sans-serif-medium");
    home.speedNum.setIncludeFontPadding(false);
    home.speedNum.setGravity(Gravity.CENTER);
    home.speedNum.setText("--");
    sp.addView(home.speedNum, new LinearLayout.LayoutParams(-2, -2));

    home.speedUnit = home.text(12, Home.MUTED, "sans-serif");
    home.speedUnit.setText(home.speedUnitLabel());
    sp.addView(home.speedUnit, new LinearLayout.LayoutParams(-2, -2));

    FrameLayout.LayoutParams spl = new FrameLayout.LayoutParams(home.dp(100), home.dp(100), Gravity.TOP | Gravity.END);
    spl.setMargins(0, home.dp(16), home.dp(16), 0);
    box.addView(sp, spl);
    speedBox = sp;

    ImageView rc = new ImageView(home);
    rc.setImageDrawable(home.new Target());
    rc.setPadding(home.dp(14), home.dp(14), home.dp(14), home.dp(14));
    GradientDrawable rb = new GradientDrawable();
    rb.setShape(GradientDrawable.OVAL);
    rb.setColor(0xF2FFFFFF);
    rc.setBackground(rb);
    rc.setElevation(home.dp(6));
    rc.setOnClickListener(v -> {
      home.following = true;
      home.map.getController().setZoom(16.5);
      if (home.lastLoc != null) home.map.getController().animateTo(new GeoPoint(home.lastLoc));
      if (home.headingOk) home.rotateMap(-home.heading);
    });
    home.press(rc);
    FrameLayout.LayoutParams rcl = new FrameLayout.LayoutParams(home.dp(54), home.dp(54), Gravity.BOTTOM | Gravity.END);
    rcl.setMargins(0, 0, home.dp(18), home.dp(104));
    box.addView(rc, rcl);
    recenterBtn = rc;

    ImageView gear = new ImageView(home);
    gear.setImageDrawable(home.new Gear());
    gear.setPadding(home.dp(14), home.dp(14), home.dp(14), home.dp(14));
    GradientDrawable gb0 = new GradientDrawable();
    gb0.setShape(GradientDrawable.OVAL);
    gb0.setColor(0xF2FFFFFF);
    gear.setBackground(gb0);
    gear.setElevation(home.dp(6));
    gear.setContentDescription(home.getString(R.string.settings));
    gear.setOnClickListener(v -> home.openSettings());
    home.press(gear);
    FrameLayout.LayoutParams gl = new FrameLayout.LayoutParams(home.dp(54), home.dp(54), Gravity.BOTTOM | Gravity.END);
    gl.setMargins(0, 0, home.dp(18), home.dp(170));
    box.addView(gear, gl);
    gearBtn = gear;

    LinearLayout bar = new LinearLayout(home);
    bar.setGravity(Gravity.CENTER_VERTICAL);
    bar.setPadding(home.dp(22), 0, home.dp(10), 0);
    GradientDrawable bb = new GradientDrawable();
    bb.setColor(0xF7FFFFFF);
    bb.setCornerRadius(home.dp(22));
    bar.setBackground(bb);
    bar.setElevation(home.dp(8));

    LinearLayout st = new LinearLayout(home);
    st.setOrientation(LinearLayout.VERTICAL);
    TextView sl = home.text(11, 0xFF64748B, "sans-serif-medium");
    sl.setLetterSpacing(0.12f);
    sl.setText(R.string.you_are_on);
    home.streetLabel = sl;
    st.addView(sl);

    home.street = home.text(19, 0xFF0F172A, "sans-serif-medium");
    home.street.setSingleLine(true);
    home.street.setEllipsize(TextUtils.TruncateAt.END);
    home.street.setText(R.string.searching_gps);
    st.addView(home.street);
    st.setOnLongClickListener(v -> {
      home.pickStreets();
      return true;
    });
    bar.addView(st, new LinearLayout.LayoutParams(0, -2, 1));

    TextView go = home.text(17, Color.WHITE, "sans-serif-medium");
    go.setText(R.string.where_to);
    go.setGravity(Gravity.CENTER);
    go.setPadding(home.dp(22), 0, home.dp(22), 0);
    GradientDrawable gb = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFF0284C7, 0xFF2563EB});
    gb.setCornerRadius(home.dp(16));
    go.setBackground(gb);
    go.setOnClickListener(v -> openWhereToDialog());
    home.press(go);
    bar.addView(go, new LinearLayout.LayoutParams(-2, home.dp(52)));

    FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(-1, home.dp(76), Gravity.BOTTOM);
    bl.setMargins(home.dp(14), 0, home.dp(14), home.dp(14));
    box.addView(bar, bl);
    streetBar = bar;

    home.refreshHomeMarkerOnMap();
    return box;
  }

  public void openWhereToDialog() {
    if (home.mapSearchHelper != null) {
      home.mapSearchHelper.showSearchSuggestionsDialog(home, "Eskişehir", suggestion -> {
        if (suggestion == null) return;
        home.startNavigationToPoint(new GeoPoint(suggestion.lat, suggestion.lng), suggestion.title);
      });
      return;
    }

    ScrollView scroller = new ScrollView(home);
    scroller.setFillViewport(true);
    LinearLayout box = new LinearLayout(home);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setPadding(home.dp(26), home.dp(22), home.dp(26), home.dp(22));
    scroller.addView(box, new FrameLayout.LayoutParams(-1, -2));

    final AlertDialog[] dlgRef = new AlertDialog[1];

    LinearLayout searchRow = new LinearLayout(home);
    searchRow.setOrientation(LinearLayout.HORIZONTAL);
    searchRow.setGravity(Gravity.CENTER_VERTICAL);

    final EditText input = new EditText(home);
    input.setSingleLine(true);
    input.setTextSize(20);
    input.setMinHeight(home.dp(64));
    input.setPadding(home.dp(16), home.dp(12), home.dp(16), home.dp(12));
    input.setHint("Şehir, ilçe veya yer ara...");
    home.activeWhereToInput = input;
    searchRow.addView(input, new LinearLayout.LayoutParams(0, -2, 1f));

    TextView voiceBtn = new TextView(home);
    voiceBtn.setText("🎙️ Sesli");
    voiceBtn.setTextColor(0xFFFFFFFF);
    voiceBtn.setTextSize(16);
    voiceBtn.setTypeface(voiceBtn.getTypeface(), Typeface.BOLD);
    voiceBtn.setGravity(Gravity.CENTER);
    voiceBtn.setMinHeight(home.dp(64));
    voiceBtn.setPadding(home.dp(16), home.dp(12), home.dp(16), home.dp(12));
    GradientDrawable vBg = new GradientDrawable();
    vBg.setColor(0xFF0F766E);
    vBg.setCornerRadius(home.dp(16));
    voiceBtn.setBackground(vBg);
    home.press(voiceBtn);
    voiceBtn.setOnClickListener(v -> {
      home.activeWhereToInput = input;
      home.startVoiceSearchIntoInput();
    });
    LinearLayout.LayoutParams vbl = new LinearLayout.LayoutParams(-2, home.dp(64));
    vbl.leftMargin = home.dp(10);
    searchRow.addView(voiceBtn, vbl);

    box.addView(searchRow, new LinearLayout.LayoutParams(-1, -2));

    TextView araBtn = new TextView(home);
    araBtn.setText("Ara");
    araBtn.setTextColor(0xFFFFFFFF);
    araBtn.setTextSize(17);
    araBtn.setTypeface(araBtn.getTypeface(), Typeface.BOLD);
    araBtn.setGravity(Gravity.CENTER);
    araBtn.setMinHeight(home.dp(60));
    araBtn.setPadding(home.dp(18), home.dp(14), home.dp(18), home.dp(14));
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(0xFF2563EB);
    bg.setCornerRadius(home.dp(16));
    araBtn.setBackground(bg);
    home.press(araBtn);
    araBtn.setOnClickListener(v -> {
      final String q = input.getText().toString().trim();
      if (q.isEmpty()) return;
      if (dlgRef[0] != null) dlgRef[0].dismiss();
      home.searchAndNavigateQuery(q);
    });
    LinearLayout.LayoutParams alb = new LinearLayout.LayoutParams(-1, home.dp(60));
    alb.topMargin = home.dp(12);
    box.addView(araBtn, alb);

    LinearLayout homeRow = new LinearLayout(home);
    homeRow.setOrientation(LinearLayout.HORIZONTAL);
    LinearLayout.LayoutParams hrl = new LinearLayout.LayoutParams(-1, -2);
    hrl.topMargin = home.dp(14);

    TextView markHomeBtn = new TextView(home);
    markHomeBtn.setText("🏠 Evim Burasını İşaretle");
    markHomeBtn.setTextColor(0xFFFFFFFF);
    markHomeBtn.setTextSize(16);
    markHomeBtn.setTypeface(markHomeBtn.getTypeface(), Typeface.BOLD);
    markHomeBtn.setGravity(Gravity.CENTER);
    markHomeBtn.setMinHeight(home.dp(62));
    markHomeBtn.setPadding(home.dp(14), home.dp(12), home.dp(14), home.dp(12));
    GradientDrawable mBg = new GradientDrawable();
    mBg.setColor(0xFF0369A1);
    mBg.setCornerRadius(home.dp(16));
    markHomeBtn.setBackground(mBg);
    home.press(markHomeBtn);
    markHomeBtn.setOnClickListener(v -> {
      home.saveCurrentLocationAsHome();
      if (dlgRef[0] != null) dlgRef[0].dismiss();
    });
    homeRow.addView(markHomeBtn, new LinearLayout.LayoutParams(0, home.dp(62), 1f));

    TextView goHomeBtn = new TextView(home);
    goHomeBtn.setText("🧭 Evime Git");
    goHomeBtn.setTextColor(0xFFFFFFFF);
    goHomeBtn.setTextSize(16);
    goHomeBtn.setTypeface(goHomeBtn.getTypeface(), Typeface.BOLD);
    goHomeBtn.setGravity(Gravity.CENTER);
    goHomeBtn.setMinHeight(home.dp(62));
    goHomeBtn.setPadding(home.dp(14), home.dp(12), home.dp(14), home.dp(12));
    GradientDrawable gBg = new GradientDrawable();
    gBg.setColor(0xFF047857);
    gBg.setCornerRadius(home.dp(16));
    goHomeBtn.setBackground(gBg);
    home.press(goHomeBtn);
    goHomeBtn.setOnClickListener(v -> {
      GeoPoint hp = home.getSavedHomePoint();
      if (hp == null) {
        Toast.makeText(home, "Önce 'Evim Burasını İşaretle' butonuna bas", Toast.LENGTH_SHORT).show();
        return;
      }
      if (dlgRef[0] != null) dlgRef[0].dismiss();
      home.startNavigationToPoint(hp, home.getSavedHomeLabel());
    });
    LinearLayout.LayoutParams gbl = new LinearLayout.LayoutParams(0, home.dp(62), 1f);
    gbl.leftMargin = home.dp(10);
    homeRow.addView(goHomeBtn, gbl);

    box.addView(homeRow, hrl);

    if (home.navTargetPt != null || !home.navSteps.isEmpty()) {
      TextView cancelRouteBtn = new TextView(home);
      cancelRouteBtn.setText("✕ Rotayı İptal Et");
      cancelRouteBtn.setTextColor(0xFFFFFFFF);
      cancelRouteBtn.setTextSize(16);
      cancelRouteBtn.setTypeface(cancelRouteBtn.getTypeface(), Typeface.BOLD);
      cancelRouteBtn.setGravity(Gravity.CENTER);
      cancelRouteBtn.setMinHeight(home.dp(60));
      cancelRouteBtn.setPadding(home.dp(14), home.dp(12), home.dp(14), home.dp(12));
      GradientDrawable cBg = new GradientDrawable();
      cBg.setColor(0xFF991B1B);
      cBg.setCornerRadius(home.dp(16));
      cancelRouteBtn.setBackground(cBg);
      home.press(cancelRouteBtn);
      cancelRouteBtn.setOnClickListener(v -> {
        home.clearNavRoute();
        if (dlgRef[0] != null) dlgRef[0].dismiss();
        Toast.makeText(home, "Rota iptal edildi", Toast.LENGTH_SHORT).show();
      });
      LinearLayout.LayoutParams crl = new LinearLayout.LayoutParams(-1, home.dp(60));
      crl.topMargin = home.dp(12);
      box.addView(cancelRouteBtn, crl);
    }

    AlertDialog dlg = new AlertDialog.Builder(home, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle("Nereye Gitmek İstiyorsun?")
        .setView(scroller)
        .setNegativeButton("Kapat", null)
        .create();
    dlgRef[0] = dlg;
    dlg.setOnDismissListener(x -> {
      if (home.activeWhereToInput == input) home.activeWhereToInput = null;
      home.immersive();
    });
    dlg.show();
  }

  public void fillMapSettings(LinearLayout col) {
    LinearLayout mapServerGroup = new LinearLayout(home);
    mapServerGroup.setOrientation(LinearLayout.VERTICAL);
    List<Home.ServerDef> mapList = allVisibleMapServers();
    TextView mapServerToggle = home.chip((mapServersExpanded ? "▾  " : "▸  ") + "HARİTA SUNUCULARI (" + mapList.size() + ")");
    mapServerToggle.setOnClickListener(v -> {
      mapServersExpanded = !mapServersExpanded;
      home.fillSettings();
    });
    col.addView(mapServerToggle);
    if (mapServersExpanded) {
      TextView serverIntro = home.text(13, Home.MUTED, "sans-serif");
      serverIntro.setText("Harita katmanı sunucuları. İstediğini seçebilir, ekleyebilir veya silebilirsin.");
      mapServerGroup.addView(serverIntro);
      for (Home.ServerDef s : mapList) {
        addMapServerRow(mapServerGroup, s);
      }

      LinearLayout mapActions = new LinearLayout(home);
      mapActions.setOrientation(LinearLayout.HORIZONTAL);
      LinearLayout.LayoutParams mal = new LinearLayout.LayoutParams(-1, -2);
      mal.topMargin = home.dp(8);
      TextView addMapBtn = home.chip("＋ Harita Sunucusu Ekle");
      addMapBtn.setOnClickListener(v -> editMapServer());
      mapActions.addView(addMapBtn);

      if (!hiddenServerIds("hidden_map_servers").isEmpty()) {
        TextView restoreMapBtn = home.chip("↺ Silinenleri Geri Getir");
        restoreMapBtn.setOnClickListener(v -> {
          restoreHiddenServers("hidden_map_servers");
          home.fillSettings();
          Toast.makeText(home, "Gizlenen harita sunucuları geri getirildi", Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams rml = new LinearLayout.LayoutParams(-2, -2);
        rml.leftMargin = home.dp(8);
        mapActions.addView(restoreMapBtn, rml);
      }
      mapServerGroup.addView(mapActions, mal);
      col.addView(mapServerGroup);
    }

    LinearLayout routeGroup = new LinearLayout(home);
    routeGroup.setOrientation(LinearLayout.VERTICAL);
    List<Home.ServerDef> routeList = allVisibleRouteServers();
    TextView routeToggle = home.chip((routeServersExpanded ? "▾  " : "▸  ") + "NAVİGASYON / ROTA SUNUCULARI (" + routeList.size() + ")");
    LinearLayout.LayoutParams rtHead = new LinearLayout.LayoutParams(-1, -2);
    rtHead.topMargin = home.dp(8);
    col.addView(routeToggle, rtHead);
    routeToggle.setOnClickListener(v -> {
      routeServersExpanded = !routeServersExpanded;
      home.fillSettings();
    });
    if (routeServersExpanded) {
      TextView routeInfo = home.text(13, Home.MUTED, "sans-serif");
      routeInfo.setText("Yol tarifi motorları (OSRM, FOSSGIS, Valhalla, BRouter + HTTP yedekler). TEST ile hangisinin çalıştığını anında gör.");
      routeGroup.addView(routeInfo);
      for (Home.ServerDef s : routeList) {
        addRouteServerRow(routeGroup, s);
      }

      LinearLayout routeActions = new LinearLayout(home);
      routeActions.setOrientation(LinearLayout.HORIZONTAL);
      LinearLayout.LayoutParams ral = new LinearLayout.LayoutParams(-1, -2);
      ral.topMargin = home.dp(8);
      TextView addRouteBtn = home.chip("＋ Rota Sunucusu Ekle");
      addRouteBtn.setOnClickListener(v -> editCustomRouteServer());
      routeActions.addView(addRouteBtn);

      if (!hiddenServerIds("hidden_route_servers").isEmpty()) {
        TextView restoreRouteBtn = home.chip("↺ Silinenleri Geri Getir");
        restoreRouteBtn.setOnClickListener(v -> {
          restoreHiddenServers("hidden_route_servers");
          home.fillSettings();
          Toast.makeText(home, "Silinen rota sunucuları geri getirildi", Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams rrl = new LinearLayout.LayoutParams(-2, -2);
        rrl.leftMargin = home.dp(8);
        routeActions.addView(restoreRouteBtn, rrl);
      }
      routeGroup.addView(routeActions, ral);
      col.addView(routeGroup);
    }

    home.settingsHead(col, R.string.settings_offline_maps);
    List<OfflineMaps.Area> areas = OfflineMaps.load(home);
    if (areas.isEmpty() && dlArea == null) {
      TextView none = home.text(14, Home.MUTED, "sans-serif");
      none.setText(R.string.offline_none);
      col.addView(none);
    }
    for (final OfflineMaps.Area a : areas) {
      LinearLayout row = new LinearLayout(home);
      row.setGravity(Gravity.CENTER_VERTICAL);
      row.setPadding(0, home.dp(4), 0, home.dp(4));
      LinearLayout t = new LinearLayout(home);
      t.setOrientation(LinearLayout.VERTICAL);
      TextView n = home.text(16, Home.TXT, "sans-serif-medium");
      n.setText(a.name);
      n.setSingleLine(true);
      n.setEllipsize(TextUtils.TruncateAt.END);
      t.addView(n);
      TextView d = home.text(13, Home.MUTED, "sans-serif");
      d.setText(home.getString(R.string.offline_area_info,
          android.text.format.Formatter.formatShortFileSize(home, a.file(home).length()),
          detailName(a.maxZoom),
          a.source.equals(home.tiles().name()) ? "" : " · " + home.getString(R.string.offline_other_server)));
      t.addView(d);
      row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));

      TextView show = home.text(15, Home.TXT, "sans-serif-medium");
      show.setText(R.string.offline_show);
      show.setPadding(home.dp(14), home.dp(10), home.dp(14), home.dp(10));
      show.setOnClickListener(v -> {
        if (home.settingsDlg != null) home.settingsDlg.dismiss();
        home.following = false;
        home.map.zoomToBoundingBox(new BoundingBox(a.north, a.east, a.south, a.west), true, home.dp(30));
      });
      row.addView(show);

      TextView rm = home.text(15, 0xFFFDA4AF, "sans-serif-medium");
      rm.setText(R.string.offline_delete);
      rm.setPadding(home.dp(14), home.dp(10), 0, home.dp(10));
      rm.setOnClickListener(v -> new AlertDialog.Builder(home, android.R.style.Theme_DeviceDefault_Dialog_Alert)
          .setMessage(home.getString(R.string.offline_delete_confirm, a.name))
          .setPositiveButton(R.string.offline_delete, (x, w) -> {
            OfflineMaps.remove(home, a);
            home.reloadTiles();
            home.fillSettings();
          })
          .setNegativeButton(R.string.cancel, null).show());
      row.addView(rm);
      col.addView(row);
    }

    if (dlArea != null) {
      TextView p = home.text(14, Home.TXT, "sans-serif");
      p.setText(dlChip.getText());
      col.addView(p);
    } else {
      TextView add = home.chip(home.getString(R.string.offline_choose_area));
      add.setOnClickListener(v -> {
        if (home.settingsDlg != null) home.settingsDlg.dismiss();
        startAreaPicker();
      });
      LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(-2, -2);
      al.topMargin = home.dp(10);
      col.addView(add, al);
    }

    home.settingsHead(col, R.string.settings_streets);
    TextView sh = home.text(14, Home.MUTED, "sans-serif");
    sh.setText(R.string.settings_streets_hint);
    col.addView(sh);
    TextView imp = home.chip(home.getString(R.string.settings_streets_import));
    imp.setOnClickListener(v -> {
      if (home.settingsDlg != null) home.settingsDlg.dismiss();
      home.pickStreets();
    });
    LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(-2, -2);
    il.topMargin = home.dp(10);
    col.addView(imp, il);
  }

  public Set<String> hiddenServerIds(String prefKey) {
    return new HashSet<>(home.getSharedPreferences("home", Context.MODE_PRIVATE).getStringSet(prefKey, Collections.emptySet()));
  }

  public void hideServerId(String prefKey, String id) {
    SharedPreferences sp = home.getSharedPreferences("home", Context.MODE_PRIVATE);
    Set<String> set = new HashSet<>(sp.getStringSet(prefKey, Collections.emptySet()));
    set.add(id);
    sp.edit().putStringSet(prefKey, set).apply();
  }

  public void restoreHiddenServers(String prefKey) {
    home.getSharedPreferences("home", Context.MODE_PRIVATE).edit().remove(prefKey).apply();
  }

  public List<Home.ServerDef> loadCustomServers(String prefKey, String defaultType) {
    List<Home.ServerDef> out = new ArrayList<>();
    String raw = home.getSharedPreferences("home", Context.MODE_PRIVATE).getString(prefKey, "");
    if (raw == null || raw.trim().isEmpty()) return out;
    try {
      JSONArray arr = new JSONArray(raw);
      for (int i = 0; i < arr.length(); i++) {
        JSONObject o = arr.getJSONObject(i);
        String id = o.optString("id", "custom_" + i);
        String name = o.optString("name", "Özel Sunucu");
        String url = o.optString("url", "");
        String type = o.optString("type", defaultType);
        if (!url.isEmpty()) out.add(new Home.ServerDef(id, name, url, url, type, false));
      }
    } catch (Exception ignored) {}
    return out;
  }

  public void saveCustomServers(String prefKey, List<Home.ServerDef> list) {
    JSONArray arr = new JSONArray();
    for (Home.ServerDef s : list) {
      try {
        JSONObject o = new JSONObject();
        o.put("id", s.id);
        o.put("name", s.name);
        o.put("url", s.url);
        o.put("type", s.type);
        arr.put(o);
      } catch (Exception ignored) {}
    }
    home.getSharedPreferences("home", Context.MODE_PRIVATE).edit().putString(prefKey, arr.toString()).apply();
  }

  public List<Home.ServerDef> allVisibleMapServers() {
    Set<String> hidden = hiddenServerIds("hidden_map_servers");
    List<Home.ServerDef> list = new ArrayList<>();
    for (Home.ServerDef s : Home.BUILTIN_MAP_SERVERS) {
      if (!hidden.contains(s.id)) list.add(s);
    }
    list.addAll(loadCustomServers("custom_map_servers_json", "url"));
    return list;
  }

  public List<Home.ServerDef> allVisibleRouteServers() {
    Set<String> hidden = hiddenServerIds("hidden_route_servers");
    List<Home.ServerDef> list = new ArrayList<>();
    for (Home.ServerDef s : Home.BUILTIN_ROUTE_SERVERS) {
      if (!hidden.contains(s.id)) list.add(s);
    }
    list.addAll(loadCustomServers("custom_route_servers_json", "osrm"));
    return list;
  }

  public Home.ServerDef findRouteServerById(String id) {
    for (Home.ServerDef s : allVisibleRouteServers()) {
      if (s.id.equals(id)) return s;
    }
    for (Home.ServerDef s : Home.BUILTIN_ROUTE_SERVERS) {
      if (s.id.equals(id)) return s;
    }
    return Home.BUILTIN_ROUTE_SERVERS.get(0);
  }

  private String selectedMapServer() {
    return home.getSharedPreferences("home", Context.MODE_PRIVATE).getString("tile_server", "osm");
  }

  private void editCustomRouteServer() {
    LinearLayout box = new LinearLayout(home);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setPadding(home.dp(24), home.dp(8), home.dp(24), 0);
    final EditText nameEd = new EditText(home);
    nameEd.setSingleLine(true);
    nameEd.setHint("Sunucu adı (ör: Özel OSRM Türkiye)");
    box.addView(nameEd);

    final EditText urlEd = new EditText(home);
    urlEd.setSingleLine(true);
    urlEd.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
    urlEd.setHint("https://router.project-osrm.org/route/v1/driving/");
    box.addView(urlEd);

    new AlertDialog.Builder(home, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle("Yeni Rota Sunucusu Ekle")
        .setView(box)
        .setPositiveButton(R.string.save, (d, w) -> {
          String u = urlEd.getText().toString().trim();
          String n = nameEd.getText().toString().trim();
          if (!u.matches("(?i)https?://.+")) {
            Toast.makeText(home, "Geçerli bir http/https adresi girin", Toast.LENGTH_LONG).show();
            return;
          }
          String type = u.contains("valhalla") ? "valhalla" : (u.contains("brouter") ? "brouter" : "osrm");
          if ("osrm".equals(type) && !u.endsWith("/")) u = u + "/";
          String id = "custom_r_" + System.currentTimeMillis();
          List<Home.ServerDef> list = loadCustomServers("custom_route_servers_json", "osrm");
          list.add(new Home.ServerDef(id, n.isEmpty() ? "Özel Rota Sunucusu" : n, u, u, type, false));
          saveCustomServers("custom_route_servers_json", list);
          home.getSharedPreferences("home", Context.MODE_PRIVATE).edit().putString("route_provider", id).apply();
          home.fillSettings();
          Toast.makeText(home, "Rota sunucusu eklendi ve seçildi", Toast.LENGTH_SHORT).show();
        })
        .setNegativeButton(R.string.cancel, null)
        .show();
  }

  private void deleteRouteServer(Home.ServerDef s) {
    SharedPreferences sp = home.getSharedPreferences("home", Context.MODE_PRIVATE);
    if (s.builtin) {
      if ("auto".equals(s.id)) {
        Toast.makeText(home, "Otomatik modu silinemez", Toast.LENGTH_SHORT).show();
        return;
      }
      hideServerId("hidden_route_servers", s.id);
    } else {
      List<Home.ServerDef> list = loadCustomServers("custom_route_servers_json", "osrm");
      for (int i = 0; i < list.size(); i++) {
        if (list.get(i).id.equals(s.id)) {
          list.remove(i);
          break;
        }
      }
      saveCustomServers("custom_route_servers_json", list);
    }
    if (s.id.equals(sp.getString("route_provider", "auto"))) {
      sp.edit().putString("route_provider", "auto").apply();
    }
    home.fillSettings();
    Toast.makeText(home, s.name + " silindi", Toast.LENGTH_SHORT).show();
  }

  private void deleteMapServer(Home.ServerDef s) {
    SharedPreferences sp = home.getSharedPreferences("home", Context.MODE_PRIVATE);
    if (s.builtin) {
      if ("osm".equals(s.id)) {
        Toast.makeText(home, "Varsayılan OpenStreetMap silinemez", Toast.LENGTH_SHORT).show();
        return;
      }
      hideServerId("hidden_map_servers", s.id);
    } else {
      List<Home.ServerDef> list = loadCustomServers("custom_map_servers_json", "url");
      for (int i = 0; i < list.size(); i++) {
        if (list.get(i).id.equals(s.id)) {
          list.remove(i);
          break;
        }
      }
      saveCustomServers("custom_map_servers_json", list);
    }
    if (s.id.equals(selectedMapServer())) {
      sp.edit().putString("tile_server", "osm").putString("tile_url", "").apply();
      home.reloadTiles();
    }
    home.fillSettings();
    Toast.makeText(home, s.name + " silindi", Toast.LENGTH_SHORT).show();
  }

  private void addRouteServerRow(LinearLayout parent, final Home.ServerDef s) {
    String pref = home.getSharedPreferences("home", Context.MODE_PRIVATE).getString("route_provider", "auto");
    boolean selected = pref.equals(s.id);
    LinearLayout row = new LinearLayout(home);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(home.dp(10), home.dp(8), home.dp(6), home.dp(8));
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(selected ? 0x3322C55E : 0x221E293B);
    bg.setCornerRadius(home.dp(12));
    bg.setStroke(home.dp(1), selected ? 0xAA22C55E : 0x335B7188);
    row.setBackground(bg);

    LinearLayout names = new LinearLayout(home);
    names.setOrientation(LinearLayout.VERTICAL);
    TextView title = home.text(15, selected ? 0xFF86EFAC : Home.TXT, "sans-serif-medium");
    title.setText((selected ? "●  " : "○  ") + s.name);
    TextView sub = home.text(11, Home.MUTED, "sans-serif");
    sub.setText(s.desc);
    sub.setSingleLine(true);
    sub.setEllipsize(TextUtils.TruncateAt.END);
    names.addView(title);
    names.addView(sub);
    row.addView(names, new LinearLayout.LayoutParams(0, -2, 1f));

    TextView test = home.chip("TEST");
    TextView status = home.text(12, Home.MUTED, "sans-serif-medium");
    status.setText("● ?");
    LinearLayout right = new LinearLayout(home);
    right.setGravity(Gravity.CENTER_VERTICAL);
    right.setOrientation(LinearLayout.VERTICAL);
    right.addView(test);
    right.addView(status);
    row.addView(right);

    if (!"auto".equals(s.id)) {
      TextView del = home.text(14, 0xFFFDA4AF, "sans-serif-medium");
      del.setText("🗑 Sil");
      del.setPadding(home.dp(10), home.dp(8), home.dp(8), home.dp(8));
      del.setOnClickListener(v -> deleteRouteServer(s));
      LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-2, -2);
      dlp.leftMargin = home.dp(6);
      row.addView(del, dlp);
    }

    row.setOnClickListener(v -> {
      home.getSharedPreferences("home", Context.MODE_PRIVATE).edit().putString("route_provider", s.id).apply();
      home.fillSettings();
      Toast.makeText(home, s.name + " seçildi", Toast.LENGTH_SHORT).show();
    });

    test.setOnClickListener(v -> {
      test.setEnabled(false);
      status.setTextColor(0xFFFFD166);
      status.setText("● Kontrol...");
      new Thread(() -> {
        boolean ok = testRouteProviderConnection(s);
        home.runOnUiThread(() -> {
          test.setEnabled(true);
          status.setText(ok ? "● ÇALIŞIYOR" : "● BAĞLANTI YOK");
          status.setTextColor(ok ? 0xFF22C55E : 0xFFEF4444);
        });
      }).start();
    });

    LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
    rp.topMargin = home.dp(7);
    parent.addView(row, rp);
  }

  private boolean testRouteProviderConnection(Home.ServerDef s) {
    GeoPoint a = new GeoPoint(39.9208, 32.8541);
    GeoPoint b = new GeoPoint(39.9255, 32.8662);
    if ("auto".equals(s.type)) {
      for (Home.ServerDef cand : allVisibleRouteServers()) {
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
      return home.tryValhallaUrl(s.url, a, b, new ArrayList<>(), new ArrayList<>());
    }
    if ("brouter".equals(s.type)) {
      return home.tryBrouterUrl(s.url, a, b, new ArrayList<>(), new ArrayList<>());
    }
    return false;
  }

  private boolean probeOsrmUrl(String urlStr) {
    HttpURLConnection c = null;
    try {
      c = (HttpURLConnection) new URL(urlStr).openConnection();
      c.setConnectTimeout(6000);
      c.setReadTimeout(6500);
      c.setRequestProperty("User-Agent", Home.USER_AGENT);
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

  private void addMapServerRow(LinearLayout parent, final Home.ServerDef s) {
    boolean selected = selectedMapServer().equals(s.id);
    LinearLayout row = new LinearLayout(home);
    row.setGravity(Gravity.CENTER_VERTICAL);
    row.setPadding(home.dp(10), home.dp(8), home.dp(6), home.dp(8));
    GradientDrawable bg = new GradientDrawable();
    bg.setColor(selected ? 0x3322C55E : 0x221E293B);
    bg.setCornerRadius(home.dp(12));
    bg.setStroke(home.dp(1), selected ? 0xAA22C55E : 0x335B7188);
    row.setBackground(bg);

    LinearLayout names = new LinearLayout(home);
    names.setOrientation(LinearLayout.VERTICAL);
    TextView title = home.text(15, selected ? 0xFF86EFAC : Home.TXT, "sans-serif-medium");
    title.setText((selected ? "●  " : "○  ") + s.name);
    TextView sub = home.text(11, Home.MUTED, "sans-serif");
    sub.setText(s.desc);
    sub.setSingleLine(true);
    sub.setEllipsize(TextUtils.TruncateAt.END);
    names.addView(title);
    names.addView(sub);
    row.addView(names, new LinearLayout.LayoutParams(0, -2, 1f));

    TextView test = home.chip("TEST");
    TextView status = home.text(12, Home.MUTED, "sans-serif-medium");
    status.setText("● ?");
    LinearLayout right = new LinearLayout(home);
    right.setGravity(Gravity.CENTER_VERTICAL);
    right.setOrientation(LinearLayout.VERTICAL);
    right.addView(test);
    right.addView(status);
    row.addView(right);

    if (!"osm".equals(s.id)) {
      TextView del = home.text(14, 0xFFFDA4AF, "sans-serif-medium");
      del.setText("🗑 Sil");
      del.setPadding(home.dp(10), home.dp(8), home.dp(8), home.dp(8));
      del.setOnClickListener(v -> deleteMapServer(s));
      LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-2, -2);
      dlp.leftMargin = home.dp(6);
      row.addView(del, dlp);
    }

    row.setOnClickListener(v -> {
      home.getSharedPreferences("home", Context.MODE_PRIVATE).edit()
          .putString("tile_server", s.id)
          .putString("tile_url", s.builtin ? "" : s.url)
          .apply();
      home.reloadTiles();
      home.fillSettings();
      Toast.makeText(home, s.name + " seçildi", Toast.LENGTH_SHORT).show();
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
          c.setRequestProperty("User-Agent", Home.USER_AGENT);
          c.setRequestProperty("Accept", "image/avif,image/webp,image/png,image/*,*/*;q=0.8");
          c.setRequestProperty("Connection", "close");
          c.connect();
          int code = c.getResponseCode();
          String type = c.getContentType();
          ok = code == 200 && type != null && type.toLowerCase(Locale.ROOT).contains("image");
          if (ok) {
            InputStream in = c.getInputStream();
            byte[] b = new byte[128];
            int n = in.read(b);
            in.close();
            ok = n > 0;
          }
        } catch (Exception ignored) {
          ok = false;
        } finally {
          if (c != null) c.disconnect();
        }
        final boolean result = ok;
        home.runOnUiThread(() -> {
          test.setEnabled(true);
          status.setText(result ? "● ÇALIŞIYOR" : "● BAĞLANTI YOK");
          status.setTextColor(result ? 0xFF22C55E : 0xFFEF4444);
        });
      }).start();
    });

    LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
    rp.topMargin = home.dp(7);
    parent.addView(row, rp);
  }

  private void editMapServer() {
    LinearLayout box = new LinearLayout(home);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setPadding(home.dp(24), home.dp(8), home.dp(24), 0);
    final EditText nameEd = new EditText(home);
    nameEd.setSingleLine(true);
    nameEd.setHint("Harita adı (ör: Özel Harita)");
    box.addView(nameEd);

    final EditText e = new EditText(home);
    e.setSingleLine(true);
    e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
    e.setHint("https://tile.example.com/{z}/{x}/{y}.png");
    box.addView(e);

    AlertDialog d = new AlertDialog.Builder(home, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle("Yeni Harita Sunucusu Ekle")
        .setMessage(R.string.server_help)
        .setView(box)
        .setPositiveButton(R.string.save, (x, w) -> {
          String u = e.getText().toString().trim();
          String n = nameEd.getText().toString().trim();
          if (u.isEmpty() || !u.matches("(?i)https?://.+") || !u.contains("{z}") || !u.contains("{x}") || !u.contains("{y}")) {
            Toast.makeText(home, R.string.server_invalid, Toast.LENGTH_LONG).show();
            return;
          }
          String id = "custom_m_" + System.currentTimeMillis();
          List<Home.ServerDef> list = loadCustomServers("custom_map_servers_json", "url");
          list.add(new Home.ServerDef(id, n.isEmpty() ? "Özel Harita" : n, u, u, "url", false));
          saveCustomServers("custom_map_servers_json", list);
          home.getSharedPreferences("home", Context.MODE_PRIVATE).edit()
              .putString("tile_server", id)
              .putString("tile_url", u)
              .apply();
          home.reloadTiles();
          home.fillSettings();
          Toast.makeText(home, "Harita sunucusu eklendi", Toast.LENGTH_SHORT).show();
        })
        .setNegativeButton(R.string.cancel, null)
        .create();
    d.show();
  }

  public String detailName(int zoom) {
    int[] names = {R.string.detail_low, R.string.detail_medium, R.string.detail_high, R.string.detail_max};
    for (int i = 0; i < OfflineMaps.DETAIL.length; i++) {
      if (OfflineMaps.DETAIL[i] == zoom) return home.getString(names[i]);
    }
    return "z" + zoom;
  }

  public class AreaFrame extends View {
    final Paint dim = new Paint(), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Rect r = new Rect();

    public AreaFrame(Context c) {
      super(c);
      dim.setColor(0x8C000000);
      line.setColor(Color.WHITE);
      line.setStyle(Paint.Style.STROKE);
      line.setStrokeWidth(home.dp(3));
    }

    public Rect hole() {
      r.set(home.dp(30), home.dp(88), getWidth() - home.dp(30), getHeight() - home.dp(150));
      return r;
    }

    @Override
    protected void onDraw(Canvas c) {
      Rect h = hole();
      int w = getWidth(), ht = getHeight();
      c.drawRect(0, 0, w, h.top, dim);
      c.drawRect(0, h.bottom, w, ht, dim);
      c.drawRect(0, h.top, h.left, h.bottom, dim);
      c.drawRect(h.right, h.top, w, h.bottom, dim);
      c.drawRoundRect(h.left, h.top, h.right, h.bottom, home.dp(6), home.dp(6), line);
    }
  }

  public void startAreaPicker() {
    if (areaBox != null || dlArea != null) return;
    home.showPage(0);
    home.following = false;
    if (home.rotAnim != null) home.rotAnim.cancel();
    home.map.setMapOrientation(0);
    home.map.setMapCenterOffset(0, 0);
    if (home.map.getZoomLevelDouble() > 13 || home.map.getZoomLevelDouble() < 9) home.map.getController().setZoom(12.0);
    for (View v : new View[]{speedBox, recenterBtn, gearBtn, streetBar, home.dotsBar}) v.setVisibility(View.GONE);
    areaName = null;

    areaBox = new FrameLayout(home);
    areaFrame = new AreaFrame(home);
    areaBox.addView(areaFrame, new FrameLayout.LayoutParams(-1, -1));

    LinearLayout top = new LinearLayout(home);
    top.setGravity(Gravity.CENTER_VERTICAL);
    areaSearch = new EditText(home);
    areaSearch.setSingleLine(true);
    areaSearch.setHint(R.string.area_search_hint);
    areaSearch.setTextColor(0xFF0F172A);
    areaSearch.setHintTextColor(0xFF64748B);
    areaSearch.setTextSize(17);
    areaSearch.setPadding(home.dp(18), 0, home.dp(18), 0);
    areaSearch.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
    GradientDrawable sbg = new GradientDrawable();
    sbg.setColor(0xF7FFFFFF);
    sbg.setCornerRadius(home.dp(16));
    areaSearch.setBackground(sbg);
    areaSearch.setOnEditorActionListener((v, id, ev) -> {
      searchArea();
      return true;
    });
    top.addView(areaSearch, new LinearLayout.LayoutParams(0, home.dp(52), 1));

    TextView find = home.chip(home.getString(R.string.area_search));
    find.setGravity(Gravity.CENTER);
    find.setOnClickListener(v -> searchArea());
    GradientDrawable fbg = new GradientDrawable();
    fbg.setColor(0xE6111827);
    fbg.setCornerRadius(home.dp(16));
    find.setBackground(fbg);
    LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(-2, home.dp(52));
    fl.leftMargin = home.dp(10);
    top.addView(find, fl);

    FrameLayout.LayoutParams tl = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
    tl.setMargins(home.dp(14), home.dp(20), home.dp(14), 0);
    areaBox.addView(top, tl);

    LinearLayout card = new LinearLayout(home);
    card.setOrientation(LinearLayout.VERTICAL);
    card.setPadding(home.dp(20), home.dp(12), home.dp(12), home.dp(12));
    GradientDrawable cb = new GradientDrawable();
    cb.setColor(0xF7FFFFFF);
    cb.setCornerRadius(home.dp(22));
    card.setBackground(cb);
    card.setElevation(home.dp(6));
    card.setClickable(true);

    TextView head = home.text(11, 0xFF64748B, "sans-serif-medium");
    head.setLetterSpacing(0.12f);
    head.setText(R.string.area_title);
    card.addView(head);

    areaInfo = home.text(15, 0xFF0F172A, "sans-serif-medium");
    areaInfo.setMaxLines(2);
    card.addView(areaInfo);

    LinearLayout btns = new LinearLayout(home);
    btns.setGravity(Gravity.CENTER_VERTICAL);
    btns.setPadding(0, home.dp(8), 0, 0);

    areaDetail = lightChip("");
    areaDetail.setOnClickListener(v -> {
      int i = detailIndex();
      home.getSharedPreferences("home", Context.MODE_PRIVATE).edit().putInt("offline_detail", (i + 1) % OfflineMaps.DETAIL.length).apply();
      updateArea();
    });
    btns.addView(areaDetail);
    btns.addView(new View(home), new LinearLayout.LayoutParams(0, 1, 1));

    TextView cancel = lightChip(home.getString(R.string.cancel));
    cancel.setOnClickListener(v -> closeAreaPicker());
    btns.addView(cancel);

    areaGo = home.text(16, Color.WHITE, "sans-serif-medium");
    areaGo.setText(R.string.area_download);
    areaGo.setGravity(Gravity.CENTER);
    areaGo.setPadding(home.dp(20), 0, home.dp(20), 0);
    GradientDrawable gb = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFF0284C7, 0xFF2563EB});
    gb.setCornerRadius(home.dp(14));
    areaGo.setBackground(gb);
    areaGo.setOnClickListener(v -> {
      if (areaOk) askAreaName();
    });
    home.press(areaGo);
    LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-2, home.dp(46));
    gl.leftMargin = home.dp(10);
    btns.addView(areaGo, gl);
    card.addView(btns);

    FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
    cl.setMargins(home.dp(14), 0, home.dp(14), home.dp(14));
    areaBox.addView(card, cl);

    mapBox.addView(areaBox, new FrameLayout.LayoutParams(-1, -1));
    areaListener = new MapListener() {
      @Override
      public boolean onScroll(ScrollEvent e) {
        home.ui.removeCallbacks(areaUpdate);
        home.ui.postDelayed(areaUpdate, 150);
        return false;
      }

      @Override
      public boolean onZoom(ZoomEvent e) {
        home.ui.removeCallbacks(areaUpdate);
        home.ui.postDelayed(areaUpdate, 150);
        return false;
      }
    };
    home.map.addMapListener(areaListener);
    areaBox.post(this::updateArea);
  }

  private TextView lightChip(String label) {
    TextView t = home.text(15, 0xFF0F172A, "sans-serif-medium");
    t.setText(label);
    t.setGravity(Gravity.CENTER_VERTICAL);
    t.setPadding(home.dp(16), home.dp(11), home.dp(16), home.dp(11));
    GradientDrawable g = new GradientDrawable();
    g.setColor(0xFFE2E8F0);
    g.setCornerRadius(home.dp(14));
    t.setBackground(g);
    home.press(t);
    return t;
  }

  public void closeAreaPicker() {
    if (areaBox == null) return;
    hideKeyboard();
    home.ui.removeCallbacks(areaUpdate);
    home.map.removeMapListener(areaListener);
    mapBox.removeView(areaBox);
    areaBox = null;
    for (View v : new View[]{speedBox, recenterBtn, gearBtn, streetBar, home.dotsBar}) v.setVisibility(View.VISIBLE);
    home.map.setMapCenterOffset(0, mapOffsetY);
    home.following = true;
    if (home.lastLoc != null) {
      home.map.getController().setZoom(16.5);
      home.map.getController().setCenter(new GeoPoint(home.lastLoc));
    }
    if (home.headingOk) home.rotateMap(-home.heading);
  }

  private void hideKeyboard() {
    try {
      ((InputMethodManager) home.getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(mapBox.getWindowToken(), 0);
    } catch (Exception ignored) {}
  }

  private int detailIndex() {
    int i = home.getSharedPreferences("home", Context.MODE_PRIVATE).getInt("offline_detail", 1);
    return i < 0 || i >= OfflineMaps.DETAIL.length ? 1 : i;
  }

  private BoundingBox areaBounds() {
    Rect h = areaFrame.hole();
    IGeoPoint a = home.map.getProjection().fromPixels(h.left, h.top);
    IGeoPoint b = home.map.getProjection().fromPixels(h.right, h.bottom);
    return new BoundingBox(a.getLatitude(), b.getLongitude(), b.getLatitude(), a.getLongitude());
  }

  public void updateArea() {
    if (areaBox == null || areaFrame.getWidth() == 0) return;
    int zmax = OfflineMaps.DETAIL[detailIndex()];
    areaDetail.setText(home.getString(R.string.area_detail, detailName(zmax)));
    BoundingBox bb = areaBounds();
    long total = OfflineMaps.tileCount(bb.getLatNorth(), bb.getLatSouth(), bb.getLonEast(), bb.getLonWest(), OfflineMaps.MIN_ZOOM, zmax);
    long detail = OfflineMaps.tileCount(bb.getLatNorth(), bb.getLatSouth(), bb.getLonEast(), bb.getLonWest(), OfflineMaps.OSM_DETAIL_ZOOM, zmax);
    boolean osm = home.tileUrl().isEmpty();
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
      areaInfo.setText(home.getString(R.string.area_size,
          String.format(Locale.getDefault(), "%,d", total),
          android.text.format.Formatter.formatShortFileSize(home, total * OfflineMaps.AVG_TILE_BYTES)));
    }
    areaGo.setAlpha(areaOk ? 1f : 0.4f);
  }

  private void searchArea() {
    final String q = areaSearch.getText().toString().trim();
    if (q.isEmpty()) return;
    hideKeyboard();
    new Thread(() -> {
      String name = null;
      BoundingBox bb = null;
      try {
        URL u = new URL("https://nominatim.openstreetmap.org/search?format=jsonv2&limit=1&accept-language="
            + Locale.getDefault().toLanguageTag() + "&q=" + URLEncoder.encode(q, "UTF-8"));
        HttpURLConnection c = (HttpURLConnection) u.openConnection();
        c.setRequestProperty("User-Agent", Home.USER_AGENT);
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        String body;
        try (InputStream in = c.getInputStream(); Scanner sc = new Scanner(in, "UTF-8").useDelimiter("\\A")) {
          body = sc.hasNext() ? sc.next() : "[]";
        }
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
      home.ui.post(() -> {
        if (areaBox == null) return;
        if (fb == null) {
          Toast.makeText(home, R.string.area_not_found, Toast.LENGTH_LONG).show();
          return;
        }
        areaName = fn;
        double pad = 0.02;
        double dl = (fb.getLatNorth() - fb.getLatSouth()) * pad;
        double dn = (fb.getLonEast() - fb.getLonWest()) * pad;
        home.map.zoomToBoundingBox(new BoundingBox(fb.getLatNorth() + dl, fb.getLonEast() + dn, fb.getLatSouth() - dl, fb.getLonWest() - dn), true, home.dp(160));
      });
    }).start();
  }

  private void askAreaName() {
    final EditText e = new EditText(home);
    e.setSingleLine(true);
    e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
    e.setHint(R.string.area_name_hint);
    e.setText(areaName != null ? areaName : "");
    FrameLayout f = new FrameLayout(home);
    f.setPadding(home.dp(24), home.dp(8), home.dp(24), 0);
    f.addView(e);
    AlertDialog d = new AlertDialog.Builder(home, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle(R.string.area_name_title)
        .setView(f)
        .setPositiveButton(R.string.area_download, (x, w) -> {
          String n = e.getText().toString().trim();
          startDownload(areaBounds(), OfflineMaps.DETAIL[detailIndex()],
              n.isEmpty() ? home.getString(R.string.area_default_name, OfflineMaps.load(home).size() + 1) : n);
          closeAreaPicker();
        })
        .setNegativeButton(R.string.cancel, null)
        .create();
    d.setOnDismissListener(x -> home.immersive());
    d.show();
  }

  public void startDownload(BoundingBox bb, int zmax, String name) {
    if (dlArea != null) return;
    final OfflineMaps.Area a = new OfflineMaps.Area();
    a.id = Long.toString(System.currentTimeMillis(), 36);
    a.name = name;
    a.north = bb.getLatNorth();
    a.south = bb.getLatSouth();
    a.east = bb.getLonEast();
    a.west = bb.getLonWest();
    a.maxZoom = zmax;
    OnlineTileSourceBase src = home.tiles();
    a.source = src.name();
    try {
      dlWriter = new SqliteArchiveTileWriter(a.file(home).getPath());
      dlManager = new CacheManager(src, dlWriter, OfflineMaps.MIN_ZOOM, zmax);
    } catch (Exception e) {
      if (dlWriter != null) dlWriter.onDetach();
      dlWriter = null;
      a.file(home).delete();
      Toast.makeText(home, R.string.offline_failed, Toast.LENGTH_LONG).show();
      return;
    }
    dlArea = a;
    dlTotal = 0;
    dlProgress(0);
    dlChip.setVisibility(View.VISIBLE);
    final CacheManager mgr = dlManager;
    dlManager.downloadAreaAsyncNoUI(home.getApplicationContext(), bb, OfflineMaps.MIN_ZOOM, zmax, new CacheManager.CacheManagerCallback() {
      @Override
      public void onTaskComplete() {
        if (dlManager == mgr) finishDownload(0);
      }

      @Override
      public void onTaskFailed(int errors) {
        if (dlManager == mgr) finishDownload(errors);
      }

      @Override
      public void updateProgress(int progress, int zoom, int zmin, int zmax2) {
        if (dlManager == mgr) dlProgress(progress);
      }

      @Override
      public void downloadStarted() {}

      @Override
      public void setPossibleTilesInArea(int total) {
        dlTotal = total;
      }
    });
  }

  private void dlProgress(int done) {
    int pct = dlTotal > 0 ? Math.min(100, done * 100 / dlTotal) : 0;
    dlChip.setText(home.getString(R.string.offline_downloading, dlArea.name, pct));
  }

  private void finishDownload(int errors) {
    OfflineMaps.Area a = dlArea;
    if (dlWriter != null) dlWriter.onDetach();
    dlWriter = null;
    dlManager = null;
    dlArea = null;
    dlChip.setVisibility(View.GONE);
    if (a == null) return;
    if (dlTotal > 0 && errors >= dlTotal) {
      a.file(home).delete();
      Toast.makeText(home, R.string.offline_failed, Toast.LENGTH_LONG).show();
    } else {
      a.tiles = dlTotal - errors;
      OfflineMaps.add(home, a);
      home.reloadTiles();
      Toast.makeText(home,
          errors > 0 ? home.getString(R.string.offline_partial, a.name, errors) : home.getString(R.string.offline_done, a.name),
          Toast.LENGTH_LONG).show();
    }
    home.fillSettings();
  }

  public void confirmCancelDownload() {
    if (dlArea == null) return;
    new AlertDialog.Builder(home, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setMessage(home.getString(R.string.offline_cancel_confirm, dlArea.name))
        .setPositiveButton(R.string.offline_stop, (x, w) -> cancelDownload())
        .setNegativeButton(R.string.offline_keep, null)
        .show();
  }

  private void cancelDownload() {
    if (dlManager == null) return;
    final OfflineMaps.Area a = dlArea;
    final SqliteArchiveTileWriter w = dlWriter;
    dlManager.cancelAllJobs();
    dlManager = null;
    dlWriter = null;
    dlArea = null;
    dlChip.setVisibility(View.GONE);
    home.ui.postDelayed(() -> {
      try {
        w.onDetach();
      } catch (Exception ignored) {}
      a.file(home).delete();
      new File(a.file(home).getPath() + "-journal").delete();
    }, 3000);
  }
}
