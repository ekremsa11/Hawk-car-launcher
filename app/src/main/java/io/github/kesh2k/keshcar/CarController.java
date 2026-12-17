package io.github.kesh2k.keshcar;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.SystemClock;
import android.text.InputType;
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
import java.util.Locale;
import java.util.Random;

public class CarController {
  private final Home home;

  private FrameLayout carRoot;
  private CarSceneView sceneView;
  private ImageView carImg;
  private TextView carNameTv;
  private TextView carDetailsTv;
  private TextView tripKmTv;
  private TextView tripTimeTv;
  private TextView tripMaxTv;
  private TextView totalKmTv;
  private TextView tripSinceTv;
  private TextView canChipTv;

  private int weatherMode = CarSceneView.FX_NONE;
  private boolean headlightGlow = false;
  private boolean frostyRoad = false;
  private float speedMps = 0f;

  public CarController(Home home) {
    this.home = home;
  }

  public View buildCarView(View.OnClickListener onMenuClick) {
    FrameLayout box = new FrameLayout(home);
    carRoot = box;
    box.setClickable(true);

    GradientDrawable bg = new GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        new int[]{0xFF0A0F1C, 0xFF111827, 0xFF070B14});
    bg.setStroke(home.dp(1), Home.LINE);
    box.setBackground(bg);

    View spot = home.glow(0x3838BDF8, 620);
    FrameLayout.LayoutParams spotLp = new FrameLayout.LayoutParams(
        home.dp(620), home.dp(620), Gravity.CENTER);
    spotLp.topMargin = -home.dp(28);
    box.addView(spot, spotLp);

    sceneView = new CarSceneView(home);
    sceneView.setHeadlightGlow(home.isNight());
    box.addView(sceneView, new FrameLayout.LayoutParams(-1, -1));

    LinearLayout col = new LinearLayout(home);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(home.dp(26), home.dp(42), home.dp(26), home.dp(20));
    col.setElevation(home.dp(12));
    box.addView(col, new FrameLayout.LayoutParams(-1, -1));

    LinearLayout head = new LinearLayout(home);
    head.setGravity(Gravity.TOP);

    LinearLayout names = new LinearLayout(home);
    names.setOrientation(LinearLayout.VERTICAL);

    TextView brand = home.text(13, Home.MUTED, "sans-serif-medium");
    brand.setLetterSpacing(0.3f);
    brand.setText(R.string.car_label);
    names.addView(brand);

    carNameTv = home.text(32, Home.TXT, "sans-serif-black");
    carNameTv.setIncludeFontPadding(false);
    carNameTv.setSingleLine(true);
    carNameTv.setEllipsize(TextUtils.TruncateAt.END);
    names.addView(carNameTv);

    carDetailsTv = home.text(15, Home.MUTED, "sans-serif");
    carDetailsTv.setSingleLine(true);
    carDetailsTv.setEllipsize(TextUtils.TruncateAt.END);
    names.addView(carDetailsTv);

    head.addView(names, new LinearLayout.LayoutParams(0, -2, 1f));

    LinearLayout topActions = new LinearLayout(home);
    topActions.setOrientation(LinearLayout.HORIZONTAL);
    topActions.setGravity(Gravity.CENTER_VERTICAL);

    TextView editBtn = home.chip(home.getString(R.string.car_edit));
    editBtn.setOnClickListener(v -> editCar());
    topActions.addView(editBtn);

    TextView testBtn = new TextView(home);
    testBtn.setText("🧪 Test Menüsü");
    testBtn.setTextColor(0xFFFFFFFF);
    testBtn.setTextSize(15);
    testBtn.setTypeface(testBtn.getTypeface(), Typeface.BOLD);
    testBtn.setGravity(Gravity.CENTER);
    testBtn.setPadding(home.dp(16), home.dp(10), home.dp(16), home.dp(10));
    GradientDrawable testBg = new GradientDrawable();
    testBg.setColor(0xCC0369A1);
    testBg.setStroke(1, 0x5538BDF8);
    testBg.setCornerRadius(home.dp(14));
    testBtn.setBackground(testBg);
    home.press(testBtn);
    testBtn.setOnClickListener(v -> home.openSimulationTestMenu());
    LinearLayout.LayoutParams tbl = new LinearLayout.LayoutParams(-2, -2);
    tbl.leftMargin = home.dp(8);
    topActions.addView(testBtn, tbl);

    TextView resetBtn = new TextView(home);
    resetBtn.setText("Sıfırla");
    resetBtn.setTextColor(0xFFFFFFFF);
    resetBtn.setTextSize(15);
    resetBtn.setTypeface(resetBtn.getTypeface(), Typeface.BOLD);
    resetBtn.setGravity(Gravity.CENTER);
    resetBtn.setPadding(home.dp(16), home.dp(10), home.dp(16), home.dp(10));
    GradientDrawable resetBg = new GradientDrawable();
    resetBg.setColor(0xCC7F1D1D);
    resetBg.setStroke(1, 0x55FCA5A5);
    resetBg.setCornerRadius(home.dp(14));
    resetBtn.setBackground(resetBg);
    home.press(resetBtn);
    resetBtn.setOnClickListener(v -> confirmResetTripData());
    LinearLayout.LayoutParams rbl = new LinearLayout.LayoutParams(-2, -2);
    rbl.leftMargin = home.dp(8);
    topActions.addView(resetBtn, rbl);

    if (onMenuClick != null) {
      box.setOnLongClickListener(v -> {
        onMenuClick.onClick(v);
        return true;
      });
    }

    head.addView(topActions);
    col.addView(head);

    FrameLayout stage = new FrameLayout(home);
    View floor = new View(home) {
      final Paint sh = new Paint(Paint.ANTI_ALIAS_FLAG);

      @Override
      protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight();
        sh.setShader(new RadialGradient(
            w / 2f, h / 2f, w / 2f, 0xCC000000, 0x00000000, Shader.TileMode.CLAMP));
        cv.save();
        cv.scale(1f, h / w, w / 2f, h / 2f);
        cv.drawCircle(w / 2f, h / 2f, w / 2f, sh);
        cv.restore();
      }
    };
    FrameLayout.LayoutParams fl = new FrameLayout.LayoutParams(-1, home.dp(52), Gravity.BOTTOM);
    fl.leftMargin = fl.rightMargin = home.dp(18);
    stage.addView(floor, fl);

    carImg = new ImageView(home);
    carImg.setAdjustViewBounds(true);
    carImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
    carImg.setAlpha(1f);
    carImg.setScaleX(1.15f);
    carImg.setScaleY(1.15f);
    carImg.setTranslationY(home.dp(24f));
    carImg.setElevation(home.dp(8));
    ColorMatrix crisp = new ColorMatrix(new float[]{
        1.06f, 0f, 0f, 0f, 4f,
        0f, 1.06f, 0f, 0f, 4f,
        0f, 0f, 1.06f, 0f, 4f,
        0f, 0f, 0f, 1f, 0f
    });
    carImg.setColorFilter(new ColorMatrixColorFilter(crisp));
    carImg.setOnLongClickListener(v -> {
      editCar();
      return true;
    });
    FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
    cl.bottomMargin = home.dp(16);
    stage.addView(carImg, cl);

    col.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1f));

    LinearLayout stats = new LinearLayout(home);
    stats.setPadding(0, home.dp(6), 0, 0);
    tripKmTv = createStatCard(stats, home.getString(R.string.trip));
    tripTimeTv = createStatCard(stats, home.getString(R.string.driving));
    tripMaxTv = createStatCard(stats, home.getString(R.string.top_speed));
    totalKmTv = createStatCard(stats, home.getString(R.string.total));
    col.addView(stats, new LinearLayout.LayoutParams(-1, home.dp(92)));

    LinearLayout foot = new LinearLayout(home);
    foot.setGravity(Gravity.CENTER_VERTICAL);
    foot.setPadding(0, home.dp(12), 0, 0);
    tripSinceTv = home.text(12, Home.MUTED, "sans-serif");
    foot.addView(tripSinceTv, new LinearLayout.LayoutParams(0, -2, 1f));

    canChipTv = home.chip(home.getString(R.string.vehicle_data));
    canChipTv.setOnClickListener(v -> home.open("com.can.activity", "com.can.ui.CanActivity"));
    foot.addView(canChipTv);
    col.addView(foot);

    showCarInfo();
    loadCarImage();
    updateCanChip();
    updateTrip();
    applyCarTheme();
    return box;
  }

  private TextView createStatCard(LinearLayout row, String label) {
    LinearLayout b = new LinearLayout(home);
    b.setOrientation(LinearLayout.VERTICAL);
    b.setGravity(Gravity.CENTER);
    GradientDrawable g = new GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xE6141C2E, 0xF20A0F1C});
    g.setStroke(1, 0x3894A3B8);
    g.setCornerRadius(home.dp(18));
    b.setBackground(g);

    TextView v = home.text(24, Home.TXT, "sans-serif-medium");
    v.setGravity(Gravity.CENTER);
    v.setSingleLine(true);
    b.addView(v);

    TextView l = home.text(11, Home.MUTED, "sans-serif-medium");
    l.setLetterSpacing(0.12f);
    l.setText(label);
    l.setGravity(Gravity.CENTER);
    l.setPadding(0, home.dp(2), 0, 0);
    b.addView(l);

    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1f);
    if (row.getChildCount() > 0) lp.leftMargin = home.dp(10);
    row.addView(b, lp);
    return v;
  }

  public ImageView getCarImageView() {
    return carImg;
  }

  public void setSpeedMps(float mps) {
    speedMps = Math.max(0f, Math.min(61.1f, mps));
    if (sceneView != null) {
      sceneView.setSpeedMps(speedMps);
    }
    loadCarImage();
  }

  public void setHeadlightGlow(boolean active) {
    headlightGlow = active;
    if (sceneView != null) {
      sceneView.setHeadlightGlow(active);
    }
  }

  public void setFrostyRoad(boolean icy) {
    frostyRoad = icy;
    if (sceneView != null) {
      sceneView.setFrostyRoad(icy);
    }
  }

  public void setWeatherMode(int mode) {
    weatherMode = mode;
    if (sceneView != null) {
      sceneView.setWeatherMode(mode);
    }
  }

  public void applyCarTheme() {
    float activeMps = home.simMotionActive ? home.simSpeedMps : Math.max(0f, home.lastMps);
    setSpeedMps(activeMps);
    setHeadlightGlow(home.isNight());
    if (sceneView != null && carRoot != null) {
      boolean visible = carRoot.getVisibility() == View.VISIBLE && home.page == 1;
      sceneView.setVisibility(visible ? View.VISIBLE : View.INVISIBLE);
      if (visible) sceneView.invalidate();
    }
    if (carImg != null) {
      carImg.bringToFront();
      carImg.setAlpha(1f);
      carImg.setElevation(home.dp(8));
    }
  }

  public void showCarInfo() {
    if (carNameTv == null || carDetailsTv == null) return;
    SharedPreferences sp = home.getSharedPreferences("home", Context.MODE_PRIVATE);
    String n = sp.getString("car_name", "");
    String d = sp.getString("car_details", "");
    carNameTv.setText(n.isEmpty() ? home.getString(R.string.car_default_name) : n);
    carDetailsTv.setText(n.isEmpty() && d.isEmpty() ? home.getString(R.string.car_default_details) : d);
  }

  public void loadCarImage() {
    if (carImg == null) return;
    float activeMps = home.simMotionActive ? home.simSpeedMps : Math.max(0f, home.lastMps);
    boolean moving = activeMps >= 0.65f;
    File stateFile = new File(home.getFilesDir(), moving ? Home.CAR_ON_PHOTO : Home.CAR_OFF_PHOTO);
    if (stateFile.isFile()) {
      new Thread(() -> {
        final Bitmap b = BitmapFactory.decodeFile(stateFile.getPath());
        home.ui.post(() -> {
          if (b != null) carImg.setImageBitmap(b);
          else carImg.setImageResource(moving ? R.drawable.car_on : R.drawable.car_off);
        });
      }).start();
      return;
    }
    final File f = new File(home.getFilesDir(), Home.CAR_PHOTO);
    if (!f.isFile()) {
      carImg.setImageResource(moving ? R.drawable.car_on : R.drawable.car_off);
      return;
    }
    new Thread(() -> {
      final Bitmap b = BitmapFactory.decodeFile(f.getPath());
      home.ui.post(() -> {
        if (b != null) carImg.setImageBitmap(b);
        else carImg.setImageResource(moving ? R.drawable.car_on : R.drawable.car_off);
      });
    }).start();
  }

  public void editCar() {
    final SharedPreferences sp = home.getSharedPreferences("home", Context.MODE_PRIVATE);
    LinearLayout form = new LinearLayout(home);
    form.setOrientation(LinearLayout.VERTICAL);
    form.setPadding(home.dp(24), home.dp(8), home.dp(24), 0);

    final EditText name = new EditText(home);
    final EditText details = new EditText(home);
    name.setHint(R.string.car_name_hint);
    name.setText(sp.getString("car_name", ""));
    details.setHint(R.string.car_details_hint);
    details.setText(sp.getString("car_details", ""));

    for (EditText e : new EditText[]{name, details}) {
      e.setSingleLine(true);
      e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
      form.addView(e, new LinearLayout.LayoutParams(-1, -2));
    }

    LinearLayout stateRow = new LinearLayout(home);
    stateRow.setOrientation(LinearLayout.HORIZONTAL);
    LinearLayout.LayoutParams srl = new LinearLayout.LayoutParams(-1, -2);
    srl.topMargin = home.dp(12);

    TextView pickOnBtn = home.chip("🟢 car_on Seç");
    pickOnBtn.setOnClickListener(v -> {
      Intent get = new Intent(Intent.ACTION_GET_CONTENT)
          .setType("image/*")
          .addCategory(Intent.CATEGORY_OPENABLE);
      try {
        home.startActivityForResult(get, Home.PICK_CAR_ON);
      } catch (Exception e) {
        Toast.makeText(home, R.string.car_no_gallery, Toast.LENGTH_LONG).show();
      }
    });
    stateRow.addView(pickOnBtn, new LinearLayout.LayoutParams(0, -2, 1f));

    TextView pickOffBtn = home.chip("⚪ car_off Seç");
    pickOffBtn.setOnClickListener(v -> {
      Intent get = new Intent(Intent.ACTION_GET_CONTENT)
          .setType("image/*")
          .addCategory(Intent.CATEGORY_OPENABLE);
      try {
        home.startActivityForResult(get, Home.PICK_CAR_OFF);
      } catch (Exception e) {
        Toast.makeText(home, R.string.car_no_gallery, Toast.LENGTH_LONG).show();
      }
    });
    LinearLayout.LayoutParams offLp = new LinearLayout.LayoutParams(0, -2, 1f);
    offLp.leftMargin = home.dp(8);
    stateRow.addView(pickOffBtn, offLp);
    form.addView(stateRow, srl);

    TextView resetStatesBtn = home.chip("↩ Varsayılana Dön");
    LinearLayout.LayoutParams rsl = new LinearLayout.LayoutParams(-2, -2);
    rsl.topMargin = home.dp(10);
    form.addView(resetStatesBtn, rsl);
    resetStatesBtn.setOnClickListener(v -> {
      File fOn = new File(home.getFilesDir(), Home.CAR_ON_PHOTO);
      File fOff = new File(home.getFilesDir(), Home.CAR_OFF_PHOTO);
      if (fOn.isFile()) fOn.delete();
      if (fOff.isFile()) fOff.delete();
      loadCarImage();
      Toast.makeText(home, "Varsayılan car_on / car_off görsellerine dönüldü", Toast.LENGTH_SHORT).show();
    });

    final Runnable save = () -> {
      sp.edit()
          .putString("car_name", name.getText().toString().trim())
          .putString("car_details", details.getText().toString().trim())
          .apply();
      showCarInfo();
    };

    final File photo = new File(home.getFilesDir(), Home.CAR_PHOTO);
    AlertDialog.Builder b = new AlertDialog.Builder(home, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle(R.string.car_edit_title)
        .setView(form)
        .setPositiveButton(R.string.save, (d, w) -> save.run())
        .setNegativeButton(R.string.cancel, null)
        .setNeutralButton(R.string.car_choose_photo, (d, w) -> {
          save.run();
          pickPhoto();
        });

    if (photo.isFile()) {
      TextView rm = home.text(15, 0xFFFDA4AF, "sans-serif-medium");
      rm.setText(R.string.car_remove_photo);
      rm.setPadding(0, home.dp(14), 0, home.dp(6));
      form.addView(rm);
      final AlertDialog[] dlg = new AlertDialog[1];
      rm.setOnClickListener(v -> {
        save.run();
        photo.delete();
        loadCarImage();
        if (dlg[0] != null) dlg[0].dismiss();
      });
      dlg[0] = b.create();
      dlg[0].setOnDismissListener(d -> home.immersive());
      dlg[0].show();
      return;
    }

    AlertDialog d = b.create();
    d.setOnDismissListener(x -> home.immersive());
    d.show();
  }

  public void pickPhoto() {
    Intent get = new Intent(Intent.ACTION_GET_CONTENT)
        .setType("image/*")
        .addCategory(Intent.CATEGORY_OPENABLE);
    try {
      home.startActivityForResult(get, Home.PICK_PHOTO);
      return;
    } catch (Exception ignored) {}
    try {
      home.startActivityForResult(
          new Intent(Intent.ACTION_PICK, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI),
          Home.PICK_PHOTO);
      return;
    } catch (Exception ignored) {}
    Toast.makeText(home, R.string.car_no_gallery, Toast.LENGTH_LONG).show();
  }

  public boolean handleActivityResult(int req, int res, Intent data) {
    if (res != Activity.RESULT_OK || data == null || data.getData() == null) return false;
    if (req == Home.PICK_CAR_ON || req == Home.PICK_CAR_OFF) {
      final String targetName = (req == Home.PICK_CAR_ON) ? Home.CAR_ON_PHOTO : Home.CAR_OFF_PHOTO;
      final String label = (req == Home.PICK_CAR_ON) ? "car_on" : "car_off";
      final Uri uri = data.getData();
      new Thread(() -> {
        final boolean ok = saveNamedCarPhoto(uri, targetName);
        home.ui.post(() -> {
          if (ok) {
            loadCarImage();
            Toast.makeText(home, label + " resmi güncellendi", Toast.LENGTH_SHORT).show();
          } else {
            Toast.makeText(home, R.string.car_photo_error, Toast.LENGTH_LONG).show();
          }
        });
      }).start();
      return true;
    }
    if (req == Home.PICK_PHOTO) {
      final Uri uri = data.getData();
      new Thread(() -> {
        final boolean ok = saveNamedCarPhoto(uri, Home.CAR_PHOTO);
        home.ui.post(() -> {
          if (ok) loadCarImage();
          else Toast.makeText(home, R.string.car_photo_error, Toast.LENGTH_LONG).show();
        });
      }).start();
      return true;
    }
    return false;
  }

  private boolean saveNamedCarPhoto(Uri uri, String targetName) {
    try {
      BitmapFactory.Options o = new BitmapFactory.Options();
      o.inJustDecodeBounds = true;
      try (InputStream in = home.getContentResolver().openInputStream(uri)) {
        BitmapFactory.decodeStream(in, new Rect(), o);
      }
      if (o.outWidth <= 0 || o.outHeight <= 0) return false;

      int sample = 1;
      while (Math.max(o.outWidth, o.outHeight) / (sample * 2) >= 1200) sample *= 2;

      BitmapFactory.Options o2 = new BitmapFactory.Options();
      o2.inSampleSize = sample;
      Bitmap b;
      try (InputStream in = home.getContentResolver().openInputStream(uri)) {
        b = BitmapFactory.decodeStream(in, new Rect(), o2);
      }
      if (b == null) return false;

      int rot = 0;
      try (InputStream in = home.getContentResolver().openInputStream(uri)) {
        int or = new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1);
        rot = or == 6 ? 90 : or == 3 ? 180 : or == 8 ? 270 : 0;
      } catch (Exception ignored) {}

      float sc = Math.min(1f, 1200f / Math.max(b.getWidth(), b.getHeight()));
      if (rot != 0 || sc < 1f) {
        Matrix m = new Matrix();
        m.postScale(sc, sc);
        m.postRotate(rot);
        b = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
      }

      File tmp = new File(home.getFilesDir(), targetName + ".tmp");
      try (FileOutputStream out = new FileOutputStream(tmp)) {
        if (b.hasAlpha()) b.compress(Bitmap.CompressFormat.PNG, 100, out);
        else b.compress(Bitmap.CompressFormat.JPEG, 90, out);
      }
      return tmp.renameTo(new File(home.getFilesDir(), targetName));
    } catch (Exception | OutOfMemoryError e) {
      return false;
    }
  }

  public void loadTrip() {
    home.loadTrip();
  }

  public void saveTrip() {
    home.saveTrip();
  }

  public void addTrip(float deltaMeters, float deltaSec, int speedKmh) {
    home.addTrip(deltaMeters, deltaSec, speedKmh);
    updateTrip();
  }

  public void confirmResetTripData() {
    new AlertDialog.Builder(home, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle("Kilometre Verilerini Sıfırla")
        .setMessage("Mevcut sürüş mesafesi, süre, maksimum hız ve toplam kilometre kayıtları sıfırlansın mı?")
        .setPositiveButton("Sıfırla", (d, w) -> {
          home.resetAllTripData();
          updateTrip();
        })
        .setNegativeButton("İptal", null)
        .setOnDismissListener(x -> home.immersive())
        .show();
  }

  public void updateTrip() {
    if (tripKmTv == null) return;
    home.loadTrip();
    boolean hasData = home.tripM > 0f || home.totalM > 0f || home.tripMs > 0L || home.tripMaxKmh > 0f;
    Home.setIfChanged(tripKmTv, home.distance(home.tripM, false));
    long min = home.tripMs / 60_000L;
    Home.setIfChanged(
        tripTimeTv,
        min >= 60 ? (min / 60) + "h" + String.format(Locale.US, "%02d", min % 60) : min + " min");
    Home.setIfChanged(
        tripMaxTv,
        Math.round(home.mph ? home.tripMaxKmh / Home.KM_PER_MI : home.tripMaxKmh) + " " + home.speedUnitLabel());
    Home.setIfChanged(totalKmTv, home.distance(home.totalM, true));
    Home.setIfChanged(
        tripSinceTv,
        !hasData || home.tripStart <= 0
            ? home.getString(R.string.trip_none)
            : home.getString(R.string.trip_since, DateFormat.getTimeFormat(home).format(new Date(home.tripStart))));
  }

  public void updateCanChip() {
    if (canChipTv != null) {
      canChipTv.setVisibility(
          home.launchIntent("com.can.activity", "com.can.ui.CanActivity") != null
              ? View.VISIBLE : View.GONE);
    }
  }

  private class CarSceneView extends View {
    static final int FX_NONE = 0;
    static final int FX_RAIN = 1;
    static final int FX_SNOW = 2;
    static final int FX_FOG = 3;
    static final int PARTICLE_COUNT = 36;

    final Paint roadFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint roadSheen = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint horizonLine = new Paint(Paint.ANTI_ALIAS_FLAG);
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
    final Paint fogPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint skyBadgeBg = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint skyBadgeBorder = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint mountainFarPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint mountainNearPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint snowPeakPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint skyAccentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint.FontMetrics speedFm = new Paint.FontMetrics();

    final Path roadPath = new Path();
    final Path topFacePath = new Path();
    final Path riserFacePath = new Path();
    final Path outerWallPath = new Path();
    final Path mountainFarPath = new Path();
    final Path mountainNearPath = new Path();
    final Path snowPeakPath = new Path();

    final Random rng = new Random(42L);
    final float[] rx = new float[PARTICLE_COUNT];
    final float[] ry = new float[PARTICLE_COUNT];
    final float[] rspeed = new float[PARTICLE_COUNT];
    final float[] rsize = new float[PARTICLE_COUNT];
    final float[] rphase = new float[PARTICLE_COUNT];

    float phase = 0f;
    float currentSpeedMps = 0f;
    float cachedW = -1f, cachedH = -1f;
    int cachedShaderWeather = -99;
    boolean cachedShaderNight = false;
    LinearGradient cachedAsphalt, cachedSheen, cachedFog, cachedNightGlow;
    int currentWeatherMode = FX_NONE;
    boolean isNightGlow = false;
    boolean isFrosty = false;
    long lastFrame = 0L;

    CarSceneView(Context c) {
      super(c);
      setClickable(false);
      setFocusable(false);
      roadFill.setStyle(Paint.Style.FILL);
      roadSheen.setStyle(Paint.Style.FILL);
      horizonLine.setStyle(Paint.Style.STROKE);
      horizonLine.setStrokeCap(Paint.Cap.ROUND);
      horizonLine.setColor(0xA694A3B8);
      horizonBadgeBg.setStyle(Paint.Style.FILL);
      horizonBadgeBg.setColor(0xF50B1120);
      horizonBadgeBorder.setStyle(Paint.Style.STROKE);
      horizonBadgeBorder.setColor(0xE638BDF8);
      horizonBadgeBorder.setStrokeWidth(home.dp(1.8f));
      skyBadgeBg.setStyle(Paint.Style.FILL);
      skyBadgeBg.setColor(0xE60B1120);
      skyBadgeBorder.setStyle(Paint.Style.STROKE);
      skyBadgeBorder.setColor(0x9938BDF8);
      skyBadgeBorder.setStrokeWidth(home.dp(1.4f));
      horizonSpeedPaint.setColor(0xFFF8FAFC);
      horizonSpeedPaint.setTextSize(home.dp(24f));
      horizonSpeedPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
      horizonSpeedPaint.setTextAlign(Paint.Align.CENTER);
      centerDash.setStyle(Paint.Style.STROKE);
      centerDash.setStrokeCap(Paint.Cap.ROUND);
      sideLine.setStyle(Paint.Style.STROKE);
      sideLine.setStrokeCap(Paint.Cap.ROUND);
      sideLine.setColor(0xE6E2E8F0);
      rainPaint.setColor(0xA893C5FD);
      rainPaint.setStyle(Paint.Style.STROKE);
      rainPaint.setStrokeCap(Paint.Cap.ROUND);
      snowPaint.setColor(0xEBF8FAFC);
      snowPaint.setStyle(Paint.Style.FILL);
      fogPaint.setStyle(Paint.Style.FILL);
      for (int i = 0; i < PARTICLE_COUNT; i++) {
        rx[i] = rng.nextFloat();
        ry[i] = rng.nextFloat();
        rspeed[i] = 0.72f + rng.nextFloat() * 0.72f;
        rsize[i] = 0.75f + rng.nextFloat() * 0.75f;
        rphase[i] = rng.nextFloat() * 6.2831853f;
      }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
      return false;
    }

    float roadPerspective(float t) {
      float c = Math.max(0f, Math.min(1f, t));
      return c * c * 0.64f + c * 0.36f;
    }

    void setSpeedMps(float mps) {
      currentSpeedMps = Math.max(0f, Math.min(61.1f, mps));
      lastFrame = SystemClock.uptimeMillis();
      if (getVisibility() == View.VISIBLE && home.page == 1) invalidate();
    }

    void setHeadlightGlow(boolean active) {
      if (isNightGlow != active) {
        isNightGlow = active;
        cachedAsphalt = null;
        if (getVisibility() == View.VISIBLE && home.page == 1) invalidate();
      }
    }

    void setFrostyRoad(boolean icy) {
      if (isFrosty != icy) {
        isFrosty = icy;
        if (getVisibility() == View.VISIBLE && home.page == 1) invalidate();
      }
    }

    void setWeatherMode(int mode) {
      currentWeatherMode = mode;
      cachedAsphalt = null;
      lastFrame = SystemClock.uptimeMillis();
      if (getVisibility() == View.VISIBLE && home.page == 1) invalidate();
    }

    void ensureShaders(float w, float h, float cx, float topY, float botY) {
      if (w == cachedW && h == cachedH && cachedAsphalt != null
          && cachedShaderWeather == currentWeatherMode && cachedShaderNight == isNightGlow) {
        return;
      }
      cachedW = w;
      cachedH = h;
      cachedShaderWeather = currentWeatherMode;
      cachedShaderNight = isNightGlow;

      int asphaltTop = isNightGlow ? 0xFF1B2939 : 0xFFB7C2C8;
      int asphaltMid = isNightGlow ? 0xFF111C2B : 0xFF929FA6;
      int asphaltBottom = isNightGlow ? 0xFF080F1A : 0xFF6D7A82;

      if (currentWeatherMode == FX_RAIN) {
        asphaltTop = isNightGlow ? 0xFF172638 : 0xFF91AAB5;
        asphaltMid = isNightGlow ? 0xFF101B2A : 0xFF718C98;
        asphaltBottom = isNightGlow ? 0xFF080F19 : 0xFF526B77;
      } else if (currentWeatherMode == FX_SNOW) {
        asphaltTop = isNightGlow ? 0xFF263747 : 0xFFD0DADF;
        asphaltMid = isNightGlow ? 0xFF172535 : 0xFFABB8C0;
        asphaltBottom = isNightGlow ? 0xFF0A1420 : 0xFF8998A1;
      } else if (currentWeatherMode == FX_FOG) {
        asphaltTop = isNightGlow ? 0xFF263747 : 0xFFB8C2C8;
        asphaltMid = isNightGlow ? 0xFF172535 : 0xFF9EABB2;
        asphaltBottom = isNightGlow ? 0xFF0A1420 : 0xFF7E8C94;
      }

      cachedAsphalt = new LinearGradient(
          cx, topY, cx, botY,
          new int[]{asphaltTop, asphaltMid, asphaltBottom},
          new float[]{0f, 0.54f, 1f}, Shader.TileMode.CLAMP);
      cachedSheen = new LinearGradient(
          cx - w * 0.22f, topY, cx + w * 0.22f, botY,
          new int[]{0x0038BDF8, 0x267DD3FC, 0x0038BDF8},
          new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
      cachedFog = new LinearGradient(
          0f, 0f, 0f, h,
          new int[]{0x73CBD5E1, 0x4D94A3B8, 0x80E2E8F0},
          new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP);
      cachedNightGlow = new LinearGradient(
          0f, 0f, 0f, h,
          new int[]{0x1238BDF8, 0x00000000, 0x1838BDF8},
          new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
    }

    @Override
    protected void onDraw(Canvas cv) {
      if (getVisibility() != View.VISIBLE || home.page != 1) return;
      float w = getWidth(), h = getHeight();
      if (w <= 0 || h <= 0) return;

      float cx = w * 0.5f;
      float topY = h * 0.225f;
      float roadTopY = topY + home.dp(4f);
      float botY = h * 0.90f;
      float topHalf = w * 0.085f;
      float botHalf = w * 0.43f;
      ensureShaders(w, h, cx, topY, botY);

      long now = SystemClock.uptimeMillis();
      float dt = lastFrame > 0L ? Math.min(0.05f, (now - lastFrame) / 1000f) : 0.016f;
      lastFrame = now;

      float effSpeed = currentSpeedMps > 0.05f ? currentSpeedMps : 0f;
      boolean drivingFast = effSpeed > 0.05f;
      boolean weatherAnim = currentWeatherMode == FX_RAIN || currentWeatherMode == FX_SNOW;

      mountainFarPaint.setStyle(Paint.Style.FILL);
      mountainNearPaint.setStyle(Paint.Style.FILL);
      if (currentWeatherMode == FX_FOG) {
        mountainFarPaint.setColor(isNightGlow ? 0xFF344354 : 0xFF9AA9B7);
        mountainNearPaint.setColor(isNightGlow ? 0xFF26384A : 0xFF718394);
      } else if (currentWeatherMode == FX_RAIN) {
        mountainFarPaint.setColor(isNightGlow ? 0xFF172638 : 0xFF536879);
        mountainNearPaint.setColor(isNightGlow ? 0xFF101B29 : 0xFF344B5C);
      } else if (currentWeatherMode == FX_SNOW) {
        mountainFarPaint.setColor(isNightGlow ? 0xFF293C50 : 0xFF8196A8);
        mountainNearPaint.setColor(isNightGlow ? 0xFF1B2B3D : 0xFF5C7184);
      } else {
        mountainFarPaint.setColor(isNightGlow ? 0xFF18283B : 0xFF60758A);
        mountainNearPaint.setColor(isNightGlow ? 0xFF101D2D : 0xFF405A70);
      }

      snowPeakPaint.setStyle(Paint.Style.FILL);
      snowPeakPaint.setColor(isNightGlow ? 0xFF9EADBD : 0xFFE7F0F7);

      mountainFarPath.reset();
      mountainFarPath.moveTo(0f, roadTopY);
      mountainFarPath.lineTo(w * .07f, topY - home.dp(12f));
      mountainFarPath.lineTo(w * .16f, topY - home.dp(3f));
      mountainFarPath.lineTo(w * .27f, topY - home.dp(58f));
      mountainFarPath.lineTo(w * .34f, topY - home.dp(28f));
      mountainFarPath.lineTo(w * .43f, topY - home.dp(44f));
      mountainFarPath.lineTo(w * .51f, topY - home.dp(8f));
      mountainFarPath.lineTo(w * .63f, topY - home.dp(52f));
      mountainFarPath.lineTo(w * .72f, topY - home.dp(16f));
      mountainFarPath.lineTo(w * .83f, topY - home.dp(64f));
      mountainFarPath.lineTo(w * .91f, topY - home.dp(22f));
      mountainFarPath.lineTo(w, topY - home.dp(8f));
      mountainFarPath.lineTo(w, roadTopY);
      mountainFarPath.close();
      cv.drawPath(mountainFarPath, mountainFarPaint);

      mountainNearPath.reset();
      mountainNearPath.moveTo(0f, roadTopY);
      mountainNearPath.lineTo(w * .10f, topY + home.dp(1f));
      mountainNearPath.lineTo(w * .21f, topY - home.dp(22f));
      mountainNearPath.lineTo(w * .30f, topY + home.dp(1f));
      mountainNearPath.lineTo(w * .42f, topY - home.dp(18f));
      mountainNearPath.lineTo(w * .53f, topY + home.dp(1f));
      mountainNearPath.lineTo(w * .66f, topY - home.dp(26f));
      mountainNearPath.lineTo(w * .77f, topY + home.dp(1f));
      mountainNearPath.lineTo(w * .89f, topY - home.dp(19f));
      mountainNearPath.lineTo(w, topY + home.dp(1f));
      mountainNearPath.lineTo(w, roadTopY);
      mountainNearPath.close();
      cv.drawPath(mountainNearPath, mountainNearPaint);

      snowPeakPath.reset();
      snowPeakPath.moveTo(w * .27f, topY - home.dp(58f));
      snowPeakPath.lineTo(w * .238f, topY - home.dp(37f));
      snowPeakPath.lineTo(w * .265f, topY - home.dp(44f));
      snowPeakPath.lineTo(w * .29f, topY - home.dp(40f));
      snowPeakPath.close();
      cv.drawPath(snowPeakPath, snowPeakPaint);

      snowPeakPath.reset();
      snowPeakPath.moveTo(w * .63f, topY - home.dp(52f));
      snowPeakPath.lineTo(w * .602f, topY - home.dp(34f));
      snowPeakPath.lineTo(w * .63f, topY - home.dp(40f));
      snowPeakPath.lineTo(w * .658f, topY - home.dp(36f));
      snowPeakPath.close();
      cv.drawPath(snowPeakPath, snowPeakPaint);

      snowPeakPath.reset();
      snowPeakPath.moveTo(w * .83f, topY - home.dp(64f));
      snowPeakPath.lineTo(w * .802f, topY - home.dp(44f));
      snowPeakPath.lineTo(w * .83f, topY - home.dp(50f));
      snowPeakPath.lineTo(w * .858f, topY - home.dp(45f));
      snowPeakPath.close();
      cv.drawPath(snowPeakPath, snowPeakPaint);

      float skyBadgeX = Math.max(home.dp(34f), w * 0.11f);
      float skyBadgeY = Math.max(home.dp(26f), topY - home.dp(54f));
      float skyBadgeR = home.dp(16f);
      cv.drawCircle(skyBadgeX, skyBadgeY, skyBadgeR, skyBadgeBg);
      cv.drawCircle(skyBadgeX, skyBadgeY, skyBadgeR, skyBadgeBorder);

      skyAccentPaint.setStyle(Paint.Style.FILL);
      if (isNightGlow) {
        skyAccentPaint.setColor(0xFFF1F5F9);
        cv.drawCircle(skyBadgeX - home.dp(1f), skyBadgeY, home.dp(7.5f), skyAccentPaint);
        skyAccentPaint.setColor(0xFF0B1120);
        cv.drawCircle(skyBadgeX + home.dp(3.2f), skyBadgeY - home.dp(2.2f), home.dp(6.2f), skyAccentPaint);
      } else {
        skyAccentPaint.setColor(0xFFFDE047);
        cv.drawCircle(skyBadgeX, skyBadgeY, home.dp(6.5f), skyAccentPaint);
        skyAccentPaint.setStyle(Paint.Style.STROKE);
        skyAccentPaint.setStrokeWidth(home.dp(1.6f));
        skyAccentPaint.setColor(0xFFFEF08A);
        for (int ray = 0; ray < 8; ray++) {
          double a = Math.PI * ray / 4.0;
          float x1 = skyBadgeX + (float) Math.cos(a) * home.dp(9.0f);
          float y1 = skyBadgeY + (float) Math.sin(a) * home.dp(9.0f);
          float x2 = skyBadgeX + (float) Math.cos(a) * home.dp(11.8f);
          float y2 = skyBadgeY + (float) Math.sin(a) * home.dp(11.8f);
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

      if (currentWeatherMode == FX_RAIN || isFrosty) {
        roadSheen.setShader(cachedSheen);
        cv.drawPath(roadPath, roadSheen);
      }

      float span = botY - roadTopY;
      curbOuterWall.setStyle(Paint.Style.FILL);
      curbOuterWall.setColor(
          currentWeatherMode == FX_SNOW ? 0xFFD7E1E8 : (currentWeatherMode == FX_RAIN ? 0xFF27343A : 0xFF343C40));
      for (int side = -1; side <= 1; side += 2) {
        topFacePath.reset();
        topFacePath.moveTo(cx + side * topHalf, roadTopY);
        topFacePath.lineTo(cx + side * (topHalf + w * 0.075f), roadTopY);
        topFacePath.lineTo(cx + side * (botHalf + w * 0.16f), botY);
        topFacePath.lineTo(cx + side * botHalf, botY);
        topFacePath.close();
        cv.drawPath(topFacePath, curbOuterWall);
      }

      curbRiserFace.setStyle(Paint.Style.FILL);
      curbRiserFace.setColor(0xFF59636D);
      curbTopFace.setStyle(Paint.Style.FILL);
      curbTopFace.setColor(0xFFADB5BC);
      for (int side = -1; side <= 1; side += 2) {
        float innerTop = cx + side * topHalf;
        float innerBot = cx + side * botHalf;
        float outerTop = innerTop + side * home.dp(5f);
        float outerBot = innerBot + side * home.dp(11f);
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
      for (int side = -1; side <= 1; side += 2) {
        float railTopX = cx + side * (topHalf + w * 0.052f);
        float railBotX = cx + side * (botHalf + w * 0.105f);
        curbContactShadow.setColor(0xFF87939B);
        curbContactShadow.setStrokeWidth(home.dp(1.7f));
        cv.drawLine(railTopX, roadTopY + home.dp(3f), railBotX, botY, curbContactShadow);

        curbContactShadow.setColor(0xFF52616B);
        curbContactShadow.setStrokeWidth(home.dp(1.1f));
        cv.drawLine(
            railTopX + side * home.dp(1f), roadTopY + home.dp(4.5f),
            railBotX + side * home.dp(2.2f), botY, curbContactShadow);

        curbContactShadow.setColor(0xFF9EA6AD);
        for (int i = 0; i < 6; i++) {
          float t = (i * 0.167f + phase * 0.45f) % 1f;
          float q = roadPerspective(t);
          float py = roadTopY + span * q;
          float px = railTopX + (railBotX - railTopX) * q;
          float postH = home.dp(4f + 7f * q);
          curbContactShadow.setStrokeWidth(home.dp(1.2f + 1.3f * q));
          cv.drawLine(px, py - postH * 0.4f, px, py + postH, curbContactShadow);
        }
      }

      horizonLine.setStrokeWidth(home.dp(1.2f));
      cv.drawLine(0f, topY, w, topY, horizonLine);

      float badgeW = home.dp(112f), badgeH = home.dp(42f);
      float badgeLeft = cx - badgeW * 0.5f;
      float badgeTop = topY - badgeH * 0.5f;
      cv.drawRoundRect(badgeLeft, badgeTop, badgeLeft + badgeW, badgeTop + badgeH,
          home.dp(12f), home.dp(12f), horizonBadgeBg);
      cv.drawRoundRect(badgeLeft, badgeTop, badgeLeft + badgeW, badgeTop + badgeH,
          home.dp(12f), home.dp(12f), horizonBadgeBorder);
      horizonSpeedPaint.getFontMetrics(speedFm);
      float textBaseline = badgeTop + badgeH * 0.5f - (speedFm.ascent + speedFm.descent) * 0.5f;
      cv.drawText(home.horizonSpeedText(), cx, textBaseline, horizonSpeedPaint);

      sideLine.setStrokeWidth(home.dp(2.4f));
      cv.drawLine(cx - topHalf, roadTopY, cx - botHalf, botY, sideLine);
      cv.drawLine(cx + topHalf, roadTopY, cx + botHalf, botY, sideLine);

      centerDash.setColor(0xF0FFFFFF);
      int dashCount = 6;
      for (int i = 0; i < dashCount; i++) {
        float t0 = (i + phase) / dashCount;
        if (t0 >= 1f) continue;
        float t1 = Math.min(1f, t0 + 0.088f);
        float q0 = roadPerspective(t0);
        float q1 = roadPerspective(t1);
        float y0 = roadTopY + span * q0;
        float y1 = roadTopY + span * q1;
        if (y1 <= y0) continue;
        centerDash.setStrokeWidth(home.dp(1.8f + 5.2f * ((q0 + q1) * 0.5f)));
        cv.drawLine(cx, y0, cx, y1, centerDash);
      }

      if (currentWeatherMode == FX_FOG) {
        fogPaint.setShader(cachedFog);
        cv.drawRect(0f, 0f, w, h, fogPaint);
      }
      if (isNightGlow) {
        fogPaint.setShader(cachedNightGlow);
        cv.drawRect(0f, 0f, w, h, fogPaint);
      }

      if (weatherAnim) {
        for (int i = 0; i < PARTICLE_COUNT; i++) {
          float px = rx[i] * w;
          float py = ry[i] * h;
          if (currentWeatherMode == FX_RAIN) {
            float len = home.dp(11f + 10f * rsize[i]);
            float dx = -home.dp(2.6f * rsize[i]);
            rainPaint.setStrokeWidth(home.dp(1.1f * rsize[i]));
            cv.drawLine(px, py, px + dx, py + len, rainPaint);
            ry[i] += dt * (1.20f + 0.65f * rspeed[i]);
            rx[i] -= dt * 0.10f;
            if (ry[i] > 1.04f) {
              ry[i] = -0.04f;
              rx[i] = rng.nextFloat();
            }
            if (rx[i] < -0.04f) rx[i] += 1.04f;
          } else {
            float sway = (float) Math.sin(ry[i] * 8.5f + rphase[i]) * home.dp(6f);
            float rad = home.dp(1.7f + 1.8f * rsize[i]);
            cv.drawCircle(px + sway, py, rad, snowPaint);
            ry[i] += dt * (0.20f + 0.16f * rspeed[i]);
            if (ry[i] > 1.03f) {
              ry[i] = -0.03f;
              rx[i] = rng.nextFloat();
            }
          }
        }
      }

      if (drivingFast) {
        float step = Math.min(0.11f, (effSpeed / 12.5f) * dt * 1.15f);
        phase = (phase + step) % 1f;
      }
      if (drivingFast || weatherAnim) {
        postInvalidateOnAnimation();
      }
    }
  }
}
