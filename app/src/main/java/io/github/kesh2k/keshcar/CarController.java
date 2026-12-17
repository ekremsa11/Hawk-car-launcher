package io.github.kesh2k.keshcar;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Locale;

public class CarController {
  static final int PICK_CAR_ON = 11;
  static final int PICK_CAR_OFF = 12;
  static final int PICK_CAR_PHOTO = 13;

  private final Home home;

  private FrameLayout carRoot;
  private View carBackdropGlow;
  private ImageView carImageView;
  private TextView carTitleTv;
  private TextView carSubtitleTv;
  private TextView tripDistTv;
  private TextView tripAvgTv;
  private TextView tripTimeTv;
  private TextView canChipTv;
  private ImageView gearBtnCar;

  boolean tripLoaded = false;
  float tripMeters = 0f;
  float tripSeconds = 0f;
  float totalMeters = 0f;
  long lastTripTickMs = 0L;

  public CarController(Home home) {
    this.home = home;
  }

  public View buildCarView(View.OnClickListener onMenuClick) {
    FrameLayout box = new FrameLayout(home);
    carRoot = box;
    applyCarTheme();

    View glow = new View(home);
    GradientDrawable gd = new GradientDrawable();
    gd.setShape(GradientDrawable.OVAL);
    gd.setColor(0x2E38BDF8);
    glow.setBackground(gd);
    carBackdropGlow = glow;
    FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(home.dp(520), home.dp(520), Gravity.CENTER);
    glp.topMargin = -home.dp(36);
    box.addView(glow, glp);

    LinearLayout col = new LinearLayout(home);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(home.dp(20), home.dp(16), home.dp(20), home.dp(16));
    box.addView(col, new FrameLayout.LayoutParams(-1, -1));

    LinearLayout topBar = new LinearLayout(home);
    topBar.setOrientation(LinearLayout.HORIZONTAL);
    topBar.setGravity(Gravity.CENTER_VERTICAL);

    LinearLayout titleCol = new LinearLayout(home);
    titleCol.setOrientation(LinearLayout.VERTICAL);
    carTitleTv = home.text(20, Home.TXT, "sans-serif-medium");
    carTitleTv.setSingleLine(true);
    carTitleTv.setEllipsize(TextUtils.TruncateAt.END);
    titleCol.addView(carTitleTv);

    carSubtitleTv = home.text(12, Home.MUTED, "sans-serif");
    carSubtitleTv.setSingleLine(true);
    carSubtitleTv.setEllipsize(TextUtils.TruncateAt.END);
    titleCol.addView(carSubtitleTv);
    topBar.addView(titleCol, new LinearLayout.LayoutParams(0, -2, 1f));

    canChipTv = home.chip("CAN / OBD");
    canChipTv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
    canChipTv.setOnClickListener(v -> showCarStatusToast());
    LinearLayout.LayoutParams canLp = new LinearLayout.LayoutParams(-2, -2);
    canLp.rightMargin = home.dp(8);
    topBar.addView(canChipTv, canLp);

    ImageView gear = new ImageView(home);
    gear.setImageDrawable(home.new Gear());
    gear.setPadding(home.dp(10), home.dp(10), home.dp(10), home.dp(10));
    GradientDrawable gBg = new GradientDrawable();
    gBg.setColor(0xE6E2E8F0);
    gBg.setCornerRadius(home.dp(14));
    gear.setBackground(gBg);
    home.press(gear);
    gear.setOnClickListener(onMenuClick);
    gearBtnCar = gear;
    topBar.addView(gear, new LinearLayout.LayoutParams(home.dp(42), home.dp(42)));

    col.addView(topBar, new LinearLayout.LayoutParams(-1, -2));

    FrameLayout stage = new FrameLayout(home);
    LinearLayout.LayoutParams stageLp = new LinearLayout.LayoutParams(-1, 0, 1f);
    stageLp.topMargin = home.dp(10);
    stageLp.bottomMargin = home.dp(10);
    col.addView(stage, stageLp);

    ImageView img = new ImageView(home);
    img.setScaleType(ImageView.ScaleType.FIT_CENTER);
    home.clip(img, home.dp(20));
    carImageView = img;
    stage.addView(img, new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER));

    LinearLayout statsRow = new LinearLayout(home);
    statsRow.setOrientation(LinearLayout.HORIZONTAL);
    statsRow.setGravity(Gravity.CENTER_VERTICAL);

    tripDistTv = createStatCard(statsRow, "YOLCULUK", "0.0 km", true);
    tripAvgTv = createStatCard(statsRow, "ORT. HIZ", "0 km/h", false);
    tripTimeTv = createStatCard(statsRow, "SÜRE", "00:00", false);
    col.addView(statsRow, new LinearLayout.LayoutParams(-1, -2));

    refreshCarLabels();
    updateCanChip();
    loadCarImage();
    updateTrip();
    return box;
  }

  public void applyCarTheme() {
    if (carRoot == null) return;
    int[] colors = home.dark
        ? new int[]{0xFF060A14, 0xFF0E172A, 0xFF17132B, 0xFF070B14}
        : new int[]{0xFF0B1324, 0xFF13203A, 0xFF1D2946, 0xFF0A101D};
    GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
    carRoot.setBackground(bg);
    if (carBackdropGlow != null) {
      GradientDrawable gd = new GradientDrawable();
      gd.setShape(GradientDrawable.OVAL);
      gd.setColor(home.dark ? 0x2638BDF8 : 0x3838BDF8);
      carBackdropGlow.setBackground(gd);
    }
    if (carRoot != null) carRoot.invalidate();
  }

  private TextView createStatCard(LinearLayout parent, String label, String initialVal, boolean first) {
    LinearLayout card = home.glassBg(home.dp(16));
    card.setOrientation(LinearLayout.VERTICAL);
    card.setPadding(home.dp(14), home.dp(10), home.dp(14), home.dp(10));

    TextView lbl = home.text(10, Home.MUTED, "sans-serif-medium");
    lbl.setLetterSpacing(0.10f);
    lbl.setText(label);
    card.addView(lbl);

    TextView val = home.text(16, Home.TXT, "sans-serif-medium");
    val.setSingleLine(true);
    val.setText(initialVal);
    LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(-1, -2);
    vlp.topMargin = home.dp(2);
    card.addView(val, vlp);

    LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, -2, 1f);
    if (!first) clp.leftMargin = home.dp(10);
    parent.addView(card, clp);
    return val;
  }

  public ImageView getCarImageView() {
    return carImageView;
  }

  public void refreshCarLabels() {
    SharedPreferences sp = home.getSharedPreferences("home", android.content.Context.MODE_PRIVATE);
    String name = sp.getString("car_name", "Araç");
    String sub = sp.getString("car_sub", "Sürüş Görünümü");
    if (carTitleTv != null) home.setIfChanged(carTitleTv, TextUtils.isEmpty(name) ? "Araç" : name.trim());
    if (carSubtitleTv != null) home.setIfChanged(carSubtitleTv, TextUtils.isEmpty(sub) ? "" : sub.trim());
  }

  public void updateCanChip() {
    if (canChipTv == null) return;
    SharedPreferences sp = home.getSharedPreferences("home", android.content.Context.MODE_PRIVATE);
    String pkg = sp.getString("can_pkg", "");
    boolean hasPkg = !TextUtils.isEmpty(pkg);
    canChipTv.setText(hasPkg ? "CAN: Bağlı" : "CAN / OBD");
  }

  private void showCarStatusToast() {
    SharedPreferences sp = home.getSharedPreferences("home", android.content.Context.MODE_PRIVATE);
    String pkg = sp.getString("can_pkg", "");
    if (!TextUtils.isEmpty(pkg)) {
      if (!home.open(pkg, null)) {
        Toast.makeText(home, "CAN uygulaması açılamadı: " + pkg, Toast.LENGTH_SHORT).show();
      }
    } else {
      Toast.makeText(home, "Toplam mesafe: " + home.distance(totalMeters, true), Toast.LENGTH_SHORT).show();
    }
  }

  public void loadCarImage() {
    if (carImageView == null) return;
    boolean moving = home.simMotionActive ? (home.simSpeedMps >= 1.0f) : (home.lastMps >= 1.0f);
    File custom = new File(home.getFilesDir(), moving ? "car_on.png" : "car_off.png");
    if (!custom.exists()) {
      custom = new File(home.getFilesDir(), moving ? "car_off.png" : "car_on.png");
    }
    if (!custom.exists()) {
      custom = new File(home.getFilesDir(), "car_photo.png");
    }
    if (custom.exists()) {
      Bitmap bm = BitmapFactory.decodeFile(custom.getAbsolutePath());
      if (bm != null) {
        carImageView.setImageBitmap(bm);
        return;
      }
    }
    carImageView.setImageBitmap(createDefaultCarBitmap(moving));
  }

  private Bitmap createDefaultCarBitmap(boolean moving) {
    int w = home.dp(320);
    int h = home.dp(150);
    Bitmap bm = Bitmap.createBitmap(Math.max(1, w), Math.max(1, h), Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(bm);
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    p.setColor(0x26FFFFFF);
    c.drawRoundRect(home.dp(40), home.dp(45), w - home.dp(40), h - home.dp(24), home.dp(24), home.dp(24), p);
    p.setColor(moving ? Home.ACCENT : Home.MUTED);
    p.setTextSize(home.dp(14));
    p.setTextAlign(Paint.Align.CENTER);
    c.drawText(moving ? "HAREKET HALİNDE" : "BEKLEMEDE", w / 2f, h / 2f + home.dp(5), p);
    return bm;
  }

  public void loadTrip() {
    SharedPreferences sp = home.getSharedPreferences("home", android.content.Context.MODE_PRIVATE);
    tripMeters = sp.getFloat("trip_meters", 0f);
    tripSeconds = sp.getFloat("trip_seconds", 0f);
    totalMeters = sp.getFloat("total_meters", 0f);
    lastTripTickMs = SystemClock.elapsedRealtime();
    tripLoaded = true;
  }

  public void saveTrip() {
    SharedPreferences sp = home.getSharedPreferences("home", android.content.Context.MODE_PRIVATE);
    sp.edit()
        .putFloat("trip_meters", tripMeters)
        .putFloat("trip_seconds", tripSeconds)
        .putFloat("total_meters", totalMeters)
        .apply();
  }

  public void addTrip(float deltaMeters, float deltaSeconds, int kmh) {
    if (!tripLoaded) loadTrip();
    if (deltaMeters > 0f) {
      tripMeters += deltaMeters;
      totalMeters += deltaMeters;
    }
    if (deltaSeconds > 0f && kmh >= 1) {
      tripSeconds += deltaSeconds;
    }
    long now = SystemClock.elapsedRealtime();
    if (now - lastTripTickMs > 4000L) {
      lastTripTickMs = now;
      saveTrip();
    }
    updateTrip();
  }

  public void updateTrip() {
    if (tripDistTv == null || tripAvgTv == null || tripTimeTv == null) return;
    home.setIfChanged(tripDistTv, home.distance(tripMeters, false));
    float avgMps = tripSeconds > 1f ? (tripMeters / tripSeconds) : 0f;
    int avgSpeed = Math.round(avgMps * (home.mph ? 2.2369363f : 3.6f));
    home.setIfChanged(tripAvgTv, avgSpeed + " " + home.speedUnitLabel());
    int totalSec = Math.max(0, Math.round(tripSeconds));
    int hrs = totalSec / 3600;
    int mins = (totalSec % 3600) / 60;
    int secs = totalSec % 60;
    String timeStr = hrs > 0
        ? String.format(Locale.getDefault(), "%d:%02d:%02d", hrs, mins, secs)
        : String.format(Locale.getDefault(), "%02d:%02d", mins, secs);
    home.setIfChanged(tripTimeTv, timeStr);
  }

  public void confirmResetTripData() {
    new AlertDialog.Builder(home, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle("Sürüş Verilerini Sıfırla")
        .setMessage("Mevcut yolculuk mesafesi, süresi ve ortalama hız sıfırlansın mı?")
        .setPositiveButton("Sıfırla", (d, w) -> {
          tripMeters = 0f;
          tripSeconds = 0f;
          saveTrip();
          updateTrip();
          Toast.makeText(home, "Sürüş verileri sıfırlandı", Toast.LENGTH_SHORT).show();
        })
        .setNegativeButton("İptal", null)
        .setOnDismissListener(x -> home.immersive())
        .show();
  }

  public void editCar() {
    SharedPreferences sp = home.getSharedPreferences("home", android.content.Context.MODE_PRIVATE);
    ScrollView sv = new ScrollView(home);
    LinearLayout col = new LinearLayout(home);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(home.dp(22), home.dp(12), home.dp(22), home.dp(12));
    sv.addView(col);

    TextView lName = home.text(12, Home.MUTED, "sans-serif-medium");
    lName.setText("Araç Adı");
    col.addView(lName);
    final EditText etName = new EditText(home);
    etName.setText(sp.getString("car_name", "Araç"));
    etName.setTextColor(Color.WHITE);
    col.addView(etName);

    TextView lSub = home.text(12, Home.MUTED, "sans-serif-medium");
    lSub.setText("Alt Bilgi");
    lSub.setPadding(0, home.dp(10), 0, 0);
    col.addView(lSub);
    final EditText etSub = new EditText(home);
    etSub.setText(sp.getString("car_sub", "Sürüş Görünümü"));
    etSub.setTextColor(Color.WHITE);
    col.addView(etSub);

    LinearLayout imgRow = new LinearLayout(home);
    imgRow.setOrientation(LinearLayout.HORIZONTAL);
    imgRow.setPadding(0, home.dp(14), 0, 0);

    TextView bOn = home.chip("Hareket Resmi");
    bOn.setOnClickListener(v -> pickImage(PICK_CAR_ON));
    imgRow.addView(bOn);

    TextView bOff = home.chip("Durma Resmi");
    bOff.setOnClickListener(v -> pickImage(PICK_CAR_OFF));
    LinearLayout.LayoutParams lpOff = new LinearLayout.LayoutParams(-2, -2);
    lpOff.leftMargin = home.dp(8);
    imgRow.addView(bOff, lpOff);

    TextView bClr = home.chip("Resmi Sıfırla");
    bClr.setOnClickListener(v -> {
      new File(home.getFilesDir(), "car_on.png").delete();
      new File(home.getFilesDir(), "car_off.png").delete();
      new File(home.getFilesDir(), "car_photo.png").delete();
      loadCarImage();
      Toast.makeText(home, "Özel araç resimleri temizlendi", Toast.LENGTH_SHORT).show();
    });
    LinearLayout.LayoutParams lpClr = new LinearLayout.LayoutParams(-2, -2);
    lpClr.leftMargin = home.dp(8);
    imgRow.addView(bClr, lpClr);

    col.addView(imgRow);

    new AlertDialog.Builder(home, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle("Araç Bilgileri ve Görsel")
        .setView(sv)
        .setPositiveButton("Kaydet", (d, w) -> {
          sp.edit()
              .putString("car_name", etName.getText().toString().trim())
              .putString("car_sub", etSub.getText().toString().trim())
              .apply();
          refreshCarLabels();
          loadCarImage();
        })
        .setNegativeButton("İptal", null)
        .setOnDismissListener(x -> home.immersive())
        .show();
  }

  private void pickImage(int reqCode) {
    Intent i = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
    try {
      home.startActivityForResult(i, reqCode);
    } catch (Exception e) {
      Toast.makeText(home, R.string.car_no_gallery, Toast.LENGTH_LONG).show();
    }
  }

  public boolean handleActivityResult(int req, int res, Intent data) {
    if (res != android.app.Activity.RESULT_OK || data == null || data.getData() == null) return false;
    String targetName = null;
    if (req == PICK_CAR_ON) targetName = "car_on.png";
    else if (req == PICK_CAR_OFF) targetName = "car_off.png";
    else if (req == PICK_CAR_PHOTO) targetName = "car_photo.png";
    if (targetName == null) return false;
    savePickedImage(data.getData(), targetName);
    return true;
  }

  private void savePickedImage(final Uri uri, final String fileName) {
    new Thread(() -> {
      boolean ok = false;
      try (InputStream in = home.getContentResolver().openInputStream(uri)) {
        Bitmap bm = BitmapFactory.decodeStream(in);
        if (bm != null) {
          File outFile = new File(home.getFilesDir(), fileName);
          try (FileOutputStream fos = new FileOutputStream(outFile)) {
            ok = bm.compress(Bitmap.CompressFormat.PNG, 95, fos);
          }
          bm.recycle();
        }
      } catch (Exception ignored) {}
      final boolean saved = ok;
      home.ui.post(() -> {
        if (saved) {
          loadCarImage();
          Toast.makeText(home, "Araç görseli güncellendi", Toast.LENGTH_SHORT).show();
        } else {
          Toast.makeText(home, "Görsel kaydedilemedi", Toast.LENGTH_SHORT).show();
        }
      });
    }).start();
  }
}
