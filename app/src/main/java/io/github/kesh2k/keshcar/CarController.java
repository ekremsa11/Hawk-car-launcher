package io.github.kesh2k.keshcar;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.SystemClock;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Date;

public class CarController {
  private final Home home;

  private TextView carTitle, carSub, carTrip, carTime, carMax, carTotal, carStart;
  private LinearLayout carCard;
  private GradientDrawable carBg;
  private View carShade;
  private ImageView carPhotoView;
  private CarSceneView sceneView;

  private boolean isNightGlow = false;
  private boolean isFrostyRoad = false;
  private int weatherMode = Home.RoadMotionView.FX_NONE;
  private float currentSpeedMps = 0f;

  public CarController(Home home) {
    this.home = home;
  }

  public ImageView getCarImageView() {
    return carPhotoView;
  }

  public void updateCanChip() {
  }

  public void setHeadlightGlow(boolean active) {
    if (isNightGlow != active) {
      isNightGlow = active;
      if (sceneView != null) {
        sceneView.setNightGlow(active);
      }
      applyCarTheme();
      showCar();
    }
  }

  public void setFrostyRoad(boolean icy) {
    if (isFrostyRoad != icy) {
      isFrostyRoad = icy;
      if (sceneView != null) {
        sceneView.setFrostyRoad(icy);
      }
    }
  }

  public void setWeatherMode(int mode) {
    if (weatherMode != mode) {
      weatherMode = mode;
      if (sceneView != null) {
        sceneView.setWeatherMode(mode);
      }
    }
  }

  public void setSpeedMps(float mps) {
    currentSpeedMps = Math.max(0f, Math.min(61.1f, mps));
    if (sceneView != null) {
      sceneView.setSpeedMps(currentSpeedMps);
    }
  }

  public View buildCarView(View.OnClickListener onTestMenuClick) {
    home.loadTrip();
    FrameLayout c = new FrameLayout(home) {
      @Override
      public boolean onInterceptTouchEvent(MotionEvent ev) {
        return false;
      }
    };
    home.clip(c, home.dp(26));

    sceneView = new CarSceneView(home);
    sceneView.setNightGlow(isNightGlow);
    sceneView.setFrostyRoad(isFrostyRoad);
    sceneView.setWeatherMode(weatherMode);
    sceneView.setSpeedMps(currentSpeedMps);
    c.addView(sceneView, new FrameLayout.LayoutParams(-1, -1));

    carShade = new View(home) {
      @Override
      public boolean dispatchTouchEvent(MotionEvent ev) {
        return false;
      }
    };
    carShade.setClickable(false);
    carShade.setFocusable(false);
    c.addView(carShade, new FrameLayout.LayoutParams(-1, -1));

    carPhotoView = new ImageView(home) {
      @Override
      public boolean dispatchTouchEvent(MotionEvent ev) {
        return false;
      }
    };
    carPhotoView.setClickable(false);
    carPhotoView.setFocusable(false);
    carPhotoView.setScaleType(ImageView.ScaleType.FIT_CENTER);
    carPhotoView.setAdjustViewBounds(true);
    carPhotoView.setElevation(home.dp(8));
    FrameLayout.LayoutParams carLp = new FrameLayout.LayoutParams(
        home.dp(296), home.dp(200), Gravity.CENTER);
    carLp.topMargin = home.dp(26);
    c.addView(carPhotoView, carLp);

    LinearLayout col = new LinearLayout(home);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(home.dp(22), home.dp(18), home.dp(22), home.dp(14));
    col.setElevation(home.dp(10));
    c.addView(col, new FrameLayout.LayoutParams(-1, -1));

    LinearLayout head = new LinearLayout(home);
    head.setGravity(Gravity.TOP);

    LinearLayout titles = new LinearLayout(home);
    titles.setOrientation(LinearLayout.VERTICAL);
    TextView k = home.text(11, Home.MUTED, "sans-serif-medium");
    k.setLetterSpacing(0.14f);
    k.setText("ARABAM");
    titles.addView(k);

    carTitle = home.text(28, Home.TXT, "sans-serif-black");
    carTitle.setSingleLine(true);
    carTitle.setEllipsize(TextUtils.TruncateAt.END);
    titles.addView(carTitle);

    carSub = home.text(14, Home.MUTED, "sans-serif");
    carSub.setSingleLine(true);
    carSub.setEllipsize(TextUtils.TruncateAt.END);
    titles.addView(carSub);

    head.addView(titles, new LinearLayout.LayoutParams(0, -2, 1f));

    ImageView settingsGear = new ImageView(home);
    settingsGear.setImageDrawable(new Home.Gear());
    settingsGear.setPadding(home.dp(11), home.dp(11), home.dp(11), home.dp(11));
    GradientDrawable gearBg = new GradientDrawable();
    gearBg.setShape(GradientDrawable.OVAL);
    gearBg.setColor(0x991E293B);
    gearBg.setStroke(home.dp(1), 0x4494A3B8);
    settingsGear.setBackground(gearBg);
    home.press(settingsGear);
    settingsGear.setOnClickListener(v -> {
      String[] opts = {"Aracı / Fotoğrafı Düzenle", "Test Menüsü", "Yolculuk Verilerini Sıfırla"};
      new AlertDialog.Builder(home, android.R.style.Theme_DeviceDefault_Dialog_Alert)
          .setTitle("Araç Ekranı")
          .setItems(opts, (d, which) -> {
            if (which == 0) {
              editCar();
            } else if (which == 1) {
              if (onTestMenuClick != null) onTestMenuClick.onClick(v);
              else home.openSimulationTestMenu();
            } else if (which == 2) {
              confirmResetTripData();
            }
          })
          .setOnDismissListener(d -> home.immersive())
          .show();
    });
    head.addView(settingsGear, new LinearLayout.LayoutParams(home.dp(46), home.dp(46)));

    col.addView(head);
    col.addView(new View(home) {
      @Override
      public boolean dispatchTouchEvent(MotionEvent ev) {
        return false;
      }
    }, new LinearLayout.LayoutParams(-1, 0, 1f));

    LinearLayout stats = new LinearLayout(home);
    stats.setGravity(Gravity.CENTER_VERTICAL);
    carCard = stats;

    carBg = new GradientDrawable();
    carBg.setCornerRadius(home.dp(16));
    stats.setBackground(carBg);
    stats.setPadding(home.dp(12), home.dp(8), home.dp(12), home.dp(8));

    carTrip = stat(stats, "YOLCULUK", true);
    carTime = stat(stats, "SÜRÜŞ", false);
    carMax = stat(stats, "EN YÜKSEK HIZ", false);
    carTotal = stat(stats, "TOPLAM", false);

    col.addView(stats, new LinearLayout.LayoutParams(-1, home.dp(66)));

    carStart = home.text(12, Home.MUTED, "sans-serif");
    carStart.setPadding(home.dp(4), home.dp(5), 0, 0);
    col.addView(carStart);

    applyCarTheme();
    showCar();
    updateTrip();
    return c;
  }

  public void applyCarTheme() {
    if (carBg == null || carShade == null) return;
    boolean night = isNightGlow;
    carBg.setColor(night ? 0xA60B1120 : 0x801E293B);
    carBg.setStroke(home.dp(1), night ? 0x4D38BDF8 : 0x55E2E8F0);
    carShade.setBackground(new GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        night
            ? new int[]{0x4D060913, 0x1A090D16, 0x66060913}
            : new int[]{0x260F172A, 0x0A1E293B, 0x380F172A}));
    if (sceneView != null) {
      sceneView.invalidate();
    }
  }

  private TextView stat(LinearLayout parent, String label, boolean first) {
    LinearLayout col = new LinearLayout(home);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setGravity(Gravity.CENTER);
    TextView v = home.text(19, Home.TXT, "sans-serif-medium");
    v.setSingleLine(true);
    v.setGravity(Gravity.CENTER);
    col.addView(v);
    TextView l = home.text(10, Home.MUTED, "sans-serif-medium");
    l.setLetterSpacing(0.08f);
    l.setText(label);
    l.setGravity(Gravity.CENTER);
    col.addView(l);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
    if (!first) {
      View div = new View(home);
      div.setBackgroundColor(0x3394A3B8);
      parent.addView(div, new LinearLayout.LayoutParams(home.dp(1), home.dp(34)));
    }
    parent.addView(col, lp);
    return v;
  }

  public void showCar() {
    if (carTitle == null) return;
    SharedPreferences sp = home.getSharedPreferences("home", Context.MODE_PRIVATE);
    String name = sp.getString("car_name", "").trim();
    String plate = sp.getString("car_plate", "").trim();
    String color = sp.getString("car_color", "").trim();
    carTitle.setText(name.isEmpty() ? "Fiat Linea 2012" : name);
    String sub = TextUtils.join(" · ", new String[]{plate, color}).replaceAll("^( · )+|( · )+$", "");
    carSub.setText(sub.isEmpty() ? "16 ALJ 169 · Beyaz" : sub);

    boolean active = isNightGlow;
    String activeKey = active ? Home.CAR_ON_PHOTO : Home.CAR_OFF_PHOTO;
    String fallbackKey = active ? Home.CAR_OFF_PHOTO : Home.CAR_ON_PHOTO;
    String uriStr = sp.getString(activeKey, null);
    if (TextUtils.isEmpty(uriStr)) uriStr = sp.getString(fallbackKey, null);
    if (TextUtils.isEmpty(uriStr)) uriStr = sp.getString(Home.CAR_PHOTO, null);

    Bitmap bmp = loadCarBitmap(active, uriStr);
    if (bmp != null) {
      carPhotoView.setImageBitmap(bmp);
      carPhotoView.setVisibility(View.VISIBLE);
    } else {
      carPhotoView.setImageDrawable(null);
      carPhotoView.setVisibility(View.INVISIBLE);
    }
    applyCarTheme();
  }

  private Bitmap loadCarBitmap(boolean night, String uriStr) {
    File cached = new File(home.getFilesDir(), night ? "car_photo_night.jpg" : "car_photo_day.jpg");
    if (cached.exists() && cached.length() > 0) {
      Bitmap b = BitmapFactory.decodeFile(cached.getAbsolutePath());
      if (b != null) return b;
    }
    if (!TextUtils.isEmpty(uriStr)) {
      try {
        Uri uri = Uri.parse(uriStr);
        try (InputStream in = home.getContentResolver().openInputStream(uri)) {
          if (in != null) {
            Bitmap b = BitmapFactory.decodeStream(in);
            if (b != null) return b;
          }
        }
      } catch (Exception ignored) {}
    }
    return null;
  }

  public void handleActivityResult(int req, int res, Intent data) {
    if (res != android.app.Activity.RESULT_OK || data == null || data.getData() == null) return;
    Uri uri = data.getData();
    try {
      int takeFlags = data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
      if (takeFlags != 0) {
        home.getContentResolver().takePersistableUriPermission(uri, takeFlags);
      }
    } catch (Exception ignored) {}

    String prefKey = req == Home.PICK_CAR_ON ? Home.CAR_ON_PHOTO : Home.CAR_OFF_PHOTO;
    String cacheName = req == Home.PICK_CAR_ON ? "car_photo_night.jpg" : "car_photo_day.jpg";
    home.getSharedPreferences("home", Context.MODE_PRIVATE).edit().putString(prefKey, uri.toString()).apply();

    new Thread(() -> {
      try (InputStream in = home.getContentResolver().openInputStream(uri)) {
        if (in != null) {
          Bitmap raw = BitmapFactory.decodeStream(in);
          if (raw != null) {
            File outFile = new File(home.getFilesDir(), cacheName);
            try (FileOutputStream fos = new FileOutputStream(outFile)) {
              Bitmap scaled = raw.getWidth() > 1024
                  ? Bitmap.createScaledBitmap(raw, 1024, 1024 * raw.getHeight() / raw.getWidth(), true)
                  : raw;
              scaled.compress(Bitmap.CompressFormat.JPEG, 90, fos);
            }
          }
        }
      } catch (Exception ignored) {}
      home.runOnUiThread(this::showCar);
    }).start();
  }

  public void editCar() {
    SharedPreferences sp = home.getSharedPreferences("home", Context.MODE_PRIVATE);
    LinearLayout box = new LinearLayout(home);
    box.setOrientation(LinearLayout.VERTICAL);
    box.setPadding(home.dp(24), home.dp(10), home.dp(24), home.dp(6));

    final EditText nameEd = new EditText(home);
    nameEd.setSingleLine(true);
    nameEd.setHint("Araç modeli (ör. Fiat Linea 2012)");
    nameEd.setText(sp.getString("car_name", "Fiat Linea 2012"));
    box.addView(nameEd);

    final EditText plateEd = new EditText(home);
    plateEd.setSingleLine(true);
    plateEd.setHint("Plaka (ör. 16 ALJ 169)");
    plateEd.setText(sp.getString("car_plate", "16 ALJ 169"));
    box.addView(plateEd);

    final EditText colorEd = new EditText(home);
    colorEd.setSingleLine(true);
    colorEd.setHint("Renk (ör. Beyaz)");
    colorEd.setText(sp.getString("car_color", "Beyaz"));
    box.addView(colorEd);

    TextView pickDay = home.chip("☀️ Gündüz Araç Fotoğrafı Seç");
    pickDay.setOnClickListener(v -> pickCarPhoto(Home.PICK_CAR_OFF));
    LinearLayout.LayoutParams pdl = new LinearLayout.LayoutParams(-1, -2);
    pdl.topMargin = home.dp(12);
    box.addView(pickDay, pdl);

    TextView pickNight = home.chip("🌙 Gece Araç Fotoğrafı Seç");
    pickNight.setOnClickListener(v -> pickCarPhoto(Home.PICK_CAR_ON));
    LinearLayout.LayoutParams pnl = new LinearLayout.LayoutParams(-1, -2);
    pnl.topMargin = home.dp(8);
    box.addView(pickNight, pnl);

    new AlertDialog.Builder(home, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle("Araç Bilgileri")
        .setView(box)
        .setPositiveButton(R.string.save, (d, w) -> {
          sp.edit()
              .putString("car_name", nameEd.getText().toString().trim())
              .putString("car_plate", plateEd.getText().toString().trim())
              .putString("car_color", colorEd.getText().toString().trim())
              .apply();
          showCar();
        })
        .setNegativeButton(R.string.cancel, null)
        .setOnDismissListener(d -> home.immersive())
        .show();
  }

  private void pickCarPhoto(int reqCode) {
    Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
    intent.addCategory(Intent.CATEGORY_OPENABLE);
    intent.setType("image/*");
    try {
      home.startActivityForResult(intent, reqCode);
    } catch (Exception e) {
      Intent fallback = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*");
      try {
        home.startActivityForResult(fallback, reqCode);
      } catch (Exception ignored) {
        Toast.makeText(home, R.string.car_no_gallery, Toast.LENGTH_LONG).show();
      }
    }
  }

  public void confirmResetTripData() {
    new AlertDialog.Builder(home, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle("Yolculuk Verilerini Sıfırla")
        .setMessage("Yolculuk mesafesi, süre, en yüksek hız ve toplam kilometre sıfırlansın mı?")
        .setPositiveButton("Sıfırla", (d, w) -> home.resetAllTripData())
        .setNegativeButton(R.string.cancel, null)
        .setOnDismissListener(d -> home.immersive())
        .show();
  }

  public void loadTrip() {
    home.loadTrip();
  }

  public void saveTrip() {
    home.saveTrip();
  }

  public void addTrip(float meters, float secs, int kmh) {
    home.addTrip(meters, secs, kmh);
  }

  public void updateTrip() {
    if (carTrip == null) return;
    home.loadTrip();
    long now = System.currentTimeMillis();
    boolean active = home.tripStart != 0 && home.tripLastAt != 0 && now - home.tripLastAt <= 20 * 60_000L;
    float m = active ? home.tripM : 0;
    long ms = active ? home.tripMs : 0;
    float max = active ? home.tripMaxKmh : 0;
    carTrip.setText(home.distance(m, false));
    long mins = ms / 60_000L;
    carTime.setText(mins >= 60 ? (mins / 60) + "h " + (mins % 60) + "m" : mins + " min");
    int maxShown = Math.round(max / (home.mph ? Home.KM_PER_MI : 1f));
    carMax.setText(maxShown + " " + home.speedUnitLabel());
    carTotal.setText(home.distance(home.totalM, true));
    carStart.setText(active ? "Başlangıç: " + DateFormat.getTimeFormat(home).format(new Date(home.tripStart)) : "");
    if (sceneView != null) sceneView.invalidate();
  }

  private class CarSceneView extends View {
    private static final int PARTICLE_COUNT = 34;

    private final Paint skyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint leftTerrainPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rightTerrainPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ridgeFarPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ridgeNearPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint snowCapPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sunGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sunCorePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tempTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Paint roadPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shoulderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edgeLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint badgeBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint badgeBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint speedTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rainPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint snowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fogPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path leftTerrainPath = new Path();
    private final Path rightTerrainPath = new Path();
    private final Path farRidgePath = new Path();
    private final Path nearRidgePath = new Path();
    private final Path snowCapPath = new Path();
    private final Path roadPath = new Path();
    private final Path leftShoulderPath = new Path();
    private final Path rightShoulderPath = new Path();
    private final Paint.FontMetrics speedFm = new Paint.FontMetrics();

    private final java.util.Random rng = new java.util.Random(108L);
    private final float[] px = new float[PARTICLE_COUNT];
    private final float[] py = new float[PARTICLE_COUNT];
    private final float[] pSpeed = new float[PARTICLE_COUNT];
    private final float[] pSize = new float[PARTICLE_COUNT];
    private final float[] pPhase = new float[PARTICLE_COUNT];

    private boolean night = false;
    private boolean icy = false;
    private int fxMode = Home.RoadMotionView.FX_NONE;
    private float speedMps = 0f;
    private float dashPhase = 0f;
    private long lastTick = 0L;

    CarSceneView(Context context) {
      super(context);
      setClickable(false);
      setFocusable(false);

      tempTextPaint.setColor(0xFFF8FAFC);
      tempTextPaint.setTextSize(home.dp(15f));
      tempTextPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));

      edgeLinePaint.setStyle(Paint.Style.STROKE);
      edgeLinePaint.setStrokeCap(Paint.Cap.ROUND);
      edgeLinePaint.setColor(0xE6E2E8F0);

      dashPaint.setStyle(Paint.Style.STROKE);
      dashPaint.setStrokeCap(Paint.Cap.ROUND);
      dashPaint.setColor(0xF5FFFFFF);

      badgeBgPaint.setStyle(Paint.Style.FILL);
      badgeBgPaint.setColor(0xEE0B1120);

      badgeBorderPaint.setStyle(Paint.Style.STROKE);
      badgeBorderPaint.setColor(0xE638BDF8);
      badgeBorderPaint.setStrokeWidth(home.dp(1.8f));

      speedTextPaint.setColor(0xFFF8FAFC);
      speedTextPaint.setTextSize(home.dp(23f));
      speedTextPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
      speedTextPaint.setTextAlign(Paint.Align.CENTER);

      rainPaint.setStyle(Paint.Style.STROKE);
      rainPaint.setStrokeCap(Paint.Cap.ROUND);
      rainPaint.setColor(0xA893C5FD);

      snowPaint.setStyle(Paint.Style.FILL);
      snowPaint.setColor(0xEBF8FAFC);

      for (int i = 0; i < PARTICLE_COUNT; i++) {
        px[i] = rng.nextFloat();
        py[i] = rng.nextFloat();
        pSpeed[i] = 0.7f + rng.nextFloat() * 0.7f;
        pSize[i] = 0.75f + rng.nextFloat() * 0.75f;
        pPhase[i] = rng.nextFloat() * 6.2831853f;
      }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
      return false;
    }

    void setNightGlow(boolean value) {
      night = value;
      invalidate();
    }

    void setFrostyRoad(boolean value) {
      icy = value;
      invalidate();
    }

    void setWeatherMode(int mode) {
      fxMode = mode;
      lastTick = SystemClock.uptimeMillis();
      invalidate();
    }

    void setSpeedMps(float mps) {
      speedMps = mps;
      lastTick = SystemClock.uptimeMillis();
      invalidate();
    }

    private float perspective(float t) {
      float c = Math.max(0f, Math.min(1f, t));
      return c * c * 0.65f + c * 0.35f;
    }

    private String resolveTempLabel() {
      if (home.wVal != null && home.wVal.getText() != null) {
        String raw = home.wVal.getText().toString().trim();
        int deg = raw.indexOf('°');
        if (deg > 0) {
          return raw.substring(0, deg + 1).trim();
        }
      }
      return "2°";
    }

    @Override
    protected void onDraw(Canvas cv) {
      float w = getWidth();
      float h = getHeight();
      if (w <= 0 || h <= 0) return;

      long now = SystemClock.uptimeMillis();
      float dt = lastTick > 0L ? Math.min(0.05f, (now - lastTick) / 1000f) : 0.016f;
      lastTick = now;

      float horizonY = h * 0.25f;
      float roadTopY = horizonY + home.dp(3f);
      float roadBotY = h * 0.89f;
      float cx = w * 0.5f;
      float topHalf = w * 0.082f;
      float botHalf = w * 0.37f;

      int skyTop = night ? 0xFF060B16 : 0xFF1D3B5E;
      int skyBot = night ? 0xFF132238 : 0xFF4A729B;
      skyPaint.setShader(new LinearGradient(0f, 0f, 0f, horizonY + home.dp(10f), skyTop, skyBot, Shader.TileMode.CLAMP));
      cv.drawRect(0f, 0f, w, horizonY + home.dp(10f), skyPaint);

      float sunX = w * 0.23f;
      float sunY = horizonY - home.dp(24f);
      if (!night) {
        sunGlowPaint.setColor(0x4DFBBF24);
        cv.drawCircle(sunX, sunY, home.dp(20f), sunGlowPaint);
        sunCorePaint.setColor(0xFFFDE047);
        cv.drawCircle(sunX, sunY, home.dp(9.5f), sunCorePaint);
      } else {
        sunCorePaint.setColor(0xFFE2E8F0);
        cv.drawCircle(sunX, sunY, home.dp(8.5f), sunCorePaint);
      }

      String tempOnly = resolveTempLabel();
      if (!tempOnly.isEmpty()) {
        cv.drawText(tempOnly, sunX + home.dp(18f), sunY + home.dp(5f), tempTextPaint);
      }

      ridgeFarPaint.setColor(night ? 0xFF18283C : 0xFF607991);
      farRidgePath.reset();
      farRidgePath.moveTo(0f, roadTopY);
      farRidgePath.lineTo(w * 0.12f, horizonY - home.dp(10f));
      farRidgePath.lineTo(w * 0.28f, horizonY - home.dp(34f));
      farRidgePath.lineTo(w * 0.44f, horizonY - home.dp(14f));
      farRidgePath.lineTo(w * 0.62f, horizonY - home.dp(36f));
      farRidgePath.lineTo(w * 0.80f, horizonY - home.dp(16f));
      farRidgePath.lineTo(w, horizonY - home.dp(8f));
      farRidgePath.lineTo(w, roadTopY);
      farRidgePath.close();
      cv.drawPath(farRidgePath, ridgeFarPaint);

      snowCapPaint.setColor(night ? 0xFF8FA3B8 : 0xFFE6EFF7);
      snowCapPath.reset();
      snowCapPath.moveTo(w * 0.28f, horizonY - home.dp(34f));
      snowCapPath.lineTo(w * 0.255f, horizonY - home.dp(20f));
      snowCapPath.lineTo(w * 0.305f, horizonY - home.dp(20f));
      snowCapPath.close();
      cv.drawPath(snowCapPath, snowCapPaint);

      snowCapPath.reset();
      snowCapPath.moveTo(w * 0.62f, horizonY - home.dp(36f));
      snowCapPath.lineTo(w * 0.595f, horizonY - home.dp(21f));
      snowCapPath.lineTo(w * 0.645f, horizonY - home.dp(21f));
      snowCapPath.close();
      cv.drawPath(snowCapPath, snowCapPaint);

      ridgeNearPaint.setColor(night ? 0xFF111D2E : 0xFF3E566E);
      nearRidgePath.reset();
      nearRidgePath.moveTo(0f, roadTopY);
      nearRidgePath.lineTo(w * 0.18f, horizonY - home.dp(12f));
      nearRidgePath.lineTo(w * 0.35f, roadTopY);
      nearRidgePath.lineTo(w * 0.54f, horizonY - home.dp(14f));
      nearRidgePath.lineTo(w * 0.73f, roadTopY);
      nearRidgePath.lineTo(w * 0.90f, horizonY - home.dp(10f));
      nearRidgePath.lineTo(w, roadTopY);
      nearRidgePath.close();
      cv.drawPath(nearRidgePath, ridgeNearPaint);

      leftTerrainPaint.setShader(new LinearGradient(
          0f, roadTopY, cx - topHalf, roadBotY,
          night ? 0xFF152236 : 0xFF354B60,
          night ? 0xFF0A111C : 0xFF1B2938,
          Shader.TileMode.CLAMP));
      leftTerrainPath.reset();
      leftTerrainPath.moveTo(0f, roadTopY);
      leftTerrainPath.lineTo(cx - topHalf, roadTopY);
      leftTerrainPath.lineTo(cx - botHalf, roadBotY);
      leftTerrainPath.lineTo(0f, roadBotY);
      leftTerrainPath.close();
      cv.drawPath(leftTerrainPath, leftTerrainPaint);

      rightTerrainPaint.setShader(new LinearGradient(
          w, roadTopY, cx + topHalf, roadBotY,
          night ? 0xFF152236 : 0xFF354B60,
          night ? 0xFF0A111C : 0xFF1B2938,
          Shader.TileMode.CLAMP));
      rightTerrainPath.reset();
      rightTerrainPath.moveTo(cx + topHalf, roadTopY);
      rightTerrainPath.lineTo(w, roadTopY);
      rightTerrainPath.lineTo(w, roadBotY);
      rightTerrainPath.lineTo(cx + botHalf, roadBotY);
      rightTerrainPath.close();
      cv.drawPath(rightTerrainPath, rightTerrainPaint);

      shoulderPaint.setColor(fxMode == Home.RoadMotionView.FX_SNOW
          ? (night ? 0xFF28394B : 0xFFC7D4DE)
          : (night ? 0xFF1D293B : 0xFF667580));

      leftShoulderPath.reset();
      leftShoulderPath.moveTo(cx - topHalf - home.dp(12f), roadTopY);
      leftShoulderPath.lineTo(cx - topHalf, roadTopY);
      leftShoulderPath.lineTo(cx - botHalf, roadBotY);
      leftShoulderPath.lineTo(cx - botHalf - home.dp(54f), roadBotY);
      leftShoulderPath.close();
      cv.drawPath(leftShoulderPath, shoulderPaint);

      rightShoulderPath.reset();
      rightShoulderPath.moveTo(cx + topHalf, roadTopY);
      rightShoulderPath.lineTo(cx + topHalf + home.dp(12f), roadTopY);
      rightShoulderPath.lineTo(cx + botHalf + home.dp(54f), roadBotY);
      rightShoulderPath.lineTo(cx + botHalf, roadBotY);
      rightShoulderPath.close();
      cv.drawPath(rightShoulderPath, shoulderPaint);

      int roadTopCol = night ? 0xFF1C293B : 0xFFA7B3BA;
      int roadBotCol = night ? 0xFF0B111C : 0xFF6E7B83;
      roadPaint.setShader(new LinearGradient(cx, roadTopY, cx, roadBotY, roadTopCol, roadBotCol, Shader.TileMode.CLAMP));
      roadPath.reset();
      roadPath.moveTo(cx - topHalf, roadTopY);
      roadPath.lineTo(cx + topHalf, roadTopY);
      roadPath.lineTo(cx + botHalf, roadBotY);
      roadPath.lineTo(cx - botHalf, roadBotY);
      roadPath.close();
      cv.drawPath(roadPath, roadPaint);

      edgeLinePaint.setStrokeWidth(home.dp(2f));
      cv.drawLine(cx - topHalf, roadTopY, cx - botHalf, roadBotY, edgeLinePaint);
      cv.drawLine(cx + topHalf, roadTopY, cx + botHalf, roadBotY, edgeLinePaint);

      float span = roadBotY - roadTopY;
      int dashes = 6;
      for (int i = 0; i < dashes; i++) {
        float t0 = (i + dashPhase) / dashes;
        if (t0 >= 1f) continue;
        float t1 = Math.min(1f, t0 + 0.085f);
        float q0 = perspective(t0);
        float q1 = perspective(t1);
        float y0 = roadTopY + span * q0;
        float y1 = roadTopY + span * q1;
        if (y1 <= y0) continue;
        dashPaint.setStrokeWidth(home.dp(1.6f + 4.4f * ((q0 + q1) * 0.5f)));
        cv.drawLine(cx, y0, cx, y1, dashPaint);
      }

      float bw = home.dp(106f);
      float bh = home.dp(38f);
      float bl = cx - bw * 0.5f;
      float bt = horizonY - bh * 0.5f;
      cv.drawRoundRect(bl, bt, bl + bw, bt + bh, home.dp(11f), home.dp(11f), badgeBgPaint);
      cv.drawRoundRect(bl, bt, bl + bw, bt + bh, home.dp(11f), home.dp(11f), badgeBorderPaint);
      speedTextPaint.getFontMetrics(speedFm);
      float baseline = bt + bh * 0.5f - (speedFm.ascent + speedFm.descent) * 0.5f;
      cv.drawText(home.horizonSpeedText(), cx, baseline, speedTextPaint);

      boolean moving = speedMps > 0.05f;
      if (moving) {
        float step = Math.min(0.11f, (speedMps / 12.5f) * dt * 1.15f);
        dashPhase = (dashPhase + step) % 1f;
      }

      if (fxMode == Home.RoadMotionView.FX_FOG) {
        fogPaint.setShader(new LinearGradient(0f, 0f, 0f, h, 0x66CBD5E1, 0x7394A3B8, Shader.TileMode.CLAMP));
        cv.drawRect(0f, 0f, w, h, fogPaint);
      }

      boolean weatherAnim = fxMode == Home.RoadMotionView.FX_RAIN || fxMode == Home.RoadMotionView.FX_SNOW;
      if (weatherAnim) {
        for (int i = 0; i < PARTICLE_COUNT; i++) {
          float x = px[i] * w;
          float y = py[i] * h;
          if (fxMode == Home.RoadMotionView.FX_RAIN) {
            rainPaint.setStrokeWidth(home.dp(1.1f * pSize[i]));
            cv.drawLine(x, y, x - home.dp(2.4f * pSize[i]), y + home.dp(12f * pSize[i]), rainPaint);
            py[i] += dt * (1.2f + 0.6f * pSpeed[i]);
            px[i] -= dt * 0.1f;
            if (py[i] > 1.04f) {
              py[i] = -0.04f;
              px[i] = rng.nextFloat();
            }
            if (px[i] < -0.04f) px[i] += 1.04f;
          } else {
            float sway = (float) Math.sin(py[i] * 8.0f + pPhase[i]) * home.dp(5f);
            cv.drawCircle(x + sway, y, home.dp(1.8f * pSize[i]), snowPaint);
            py[i] += dt * (0.22f + 0.14f * pSpeed[i]);
            if (py[i] > 1.03f) {
              py[i] = -0.03f;
              px[i] = rng.nextFloat();
            }
          }
        }
      }

      if (moving || weatherAnim) {
        postInvalidateOnAnimation();
      }
    }
  }
}
