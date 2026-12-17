package io.github.kesh2k.keshcar;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Matrix;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.media.ExifInterface;
import android.net.Uri;
import android.provider.MediaStore;
import android.text.InputType;
import android.text.TextUtils;
import android.text.format.DateFormat;
import android.view.Gravity;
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

public class CarController {
  public static final int PICK_PHOTO = 41;
  public static final int PICK_CAR_ON = 43;
  public static final int PICK_CAR_OFF = 44;

  public static final String CAR_PHOTO = "car_photo";
  public static final String CAR_ON_PHOTO = "car_on_photo";
  public static final String CAR_OFF_PHOTO = "car_off_photo";

  private final Home home;
  private TextView carName;
  private TextView carDetails;
  private ImageView carImg;
  private TextView canChip;
  private TextView tripKm;
  private TextView tripTime;
  private TextView tripMax;
  private TextView totalKm;
  private TextView tripSince;

  public float tripM;
  public float totalM;
  public float tripMaxKmh;
  public long tripMs;
  public long tripStart;
  public long tripLastAt;
  public boolean tripLoaded;

  public CarController(Home home) {
    this.home = home;
  }

  public View buildCarView(View.OnClickListener onOpenMenu) {
    FrameLayout c = new FrameLayout(home);
    GradientDrawable cockpitBg = new GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        new int[]{0xFF0A0F1C, 0xFF111827, 0xFF070B14});
    cockpitBg.setStroke(home.dp(1), 0x3394A3B8);
    c.setBackground(cockpitBg);
    c.setClickable(true);

    View spot = home.glow(0x3838BDF8, 620);
    c.addView(spot, new FrameLayout.LayoutParams(home.dp(620), home.dp(620), Gravity.CENTER));
    spot.setTranslationY(-home.dp(28));

    LinearLayout col = new LinearLayout(home);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(home.dp(18), home.dp(26), home.dp(18), home.dp(12));
    col.setElevation(home.dp(12));
    c.addView(col, new FrameLayout.LayoutParams(-1, -1));

    LinearLayout head = new LinearLayout(home);
    head.setGravity(Gravity.TOP);

    LinearLayout names = new LinearLayout(home);
    names.setOrientation(LinearLayout.VERTICAL);
    TextView brand = home.text(10, Home.MUTED, "sans-serif-medium");
    brand.setLetterSpacing(0.22f);
    brand.setText(R.string.car_label);
    names.addView(brand);

    carName = home.text(22, Home.TXT, "sans-serif-black");
    carName.setIncludeFontPadding(false);
    carName.setSingleLine(true);
    carName.setEllipsize(TextUtils.TruncateAt.END);
    names.addView(carName);

    carDetails = home.text(12, Home.MUTED, "sans-serif");
    carDetails.setSingleLine(true);
    carDetails.setEllipsize(TextUtils.TruncateAt.END);
    names.addView(carDetails);

    head.addView(names, new LinearLayout.LayoutParams(0, -2, 1));

    ImageView gearBtnCar = new ImageView(home);
    gearBtnCar.setImageDrawable(new Home.Gear());
    gearBtnCar.setPadding(home.dp(10), home.dp(10), home.dp(10), home.dp(10));
    GradientDrawable gbg = new GradientDrawable();
    gbg.setShape(GradientDrawable.OVAL);
    gbg.setColor(0xE6FFFFFF);
    gearBtnCar.setBackground(gbg);
    gearBtnCar.setElevation(home.dp(6));
    gearBtnCar.setContentDescription("Araç Menüsü");
    gearBtnCar.setOnClickListener(onOpenMenu);
    home.press(gearBtnCar);
    head.addView(gearBtnCar, new LinearLayout.LayoutParams(home.dp(40), home.dp(40)));
    col.addView(head);

    FrameLayout stage = new FrameLayout(home);
    View floor = new View(home) {
      final android.graphics.Paint sh = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

      @Override
      protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight();
        sh.setShader(new RadialGradient(w / 2, h / 2, w / 2, 0xCC000000, 0x00000000, Shader.TileMode.CLAMP));
        cv.save();
        cv.scale(1f, h / w, w / 2, h / 2);
        cv.drawCircle(w / 2, h / 2, w / 2, sh);
        cv.restore();
      }
    };
    FrameLayout.LayoutParams fl = new FrameLayout.LayoutParams(-1, home.dp(42), Gravity.BOTTOM);
    fl.leftMargin = fl.rightMargin = home.dp(18);
    stage.addView(floor, fl);

    carImg = new ImageView(home);
    carImg.setAdjustViewBounds(true);
    carImg.setScaleType(ImageView.ScaleType.FIT_CENTER);
    carImg.setAlpha(1f);
    carImg.setScaleX(1.12f);
    carImg.setScaleY(1.12f);
    carImg.setTranslationY(home.dp(20f));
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
    cl.bottomMargin = home.dp(12);
    stage.addView(carImg, cl);
    col.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1));

    showCarInfo();
    loadCarImage();

    LinearLayout stats = new LinearLayout(home);
    stats.setPadding(0, home.dp(4), 0, 0);
    tripKm = stat(stats, home.getString(R.string.trip));
    tripTime = stat(stats, home.getString(R.string.driving));
    tripMax = stat(stats, home.getString(R.string.top_speed));
    totalKm = stat(stats, home.getString(R.string.total));
    col.addView(stats, new LinearLayout.LayoutParams(-1, home.dp(64)));

    LinearLayout foot = new LinearLayout(home);
    foot.setGravity(Gravity.CENTER_VERTICAL);
    foot.setPadding(0, home.dp(6), 0, 0);
    tripSince = home.text(10, Home.MUTED, "sans-serif");
    foot.addView(tripSince, new LinearLayout.LayoutParams(0, -2, 1));

    canChip = home.chip(home.getString(R.string.vehicle_data));
    canChip.setTextSize(12);
    canChip.setPadding(home.dp(12), home.dp(6), home.dp(12), home.dp(6));
    canChip.setOnClickListener(v -> home.open("com.can.activity", "com.can.ui.CanActivity"));
    foot.addView(canChip);
    updateCanChip();
    col.addView(foot);

    updateTrip();
    return c;
  }

  public ImageView getCarImageView() {
    return carImg;
  }

  public void updateCanChip() {
    if (canChip != null) {
      canChip.setVisibility(home.launchIntent("com.can.activity", "com.can.ui.CanActivity") != null ? View.VISIBLE : View.GONE);
    }
  }

  public void showCarInfo() {
    if (carName == null || carDetails == null) return;
    SharedPreferences sp = home.getSharedPreferences("home", Context.MODE_PRIVATE);
    String n = sp.getString("car_name", "");
    String d = sp.getString("car_details", "");
    carName.setText(n.isEmpty() ? home.getString(R.string.car_default_name) : n);
    carDetails.setText(n.isEmpty() && d.isEmpty() ? home.getString(R.string.car_default_details) : d);
  }

  public void loadCarImage() {
    if (carImg == null) return;
    boolean moving = (home.simMotionActive ? home.simSpeedMps : Math.max(0f, home.lastMps)) >= 0.65f;
    File stateFile = new File(home.getFilesDir(), moving ? CAR_ON_PHOTO : CAR_OFF_PHOTO);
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
    final File f = new File(home.getFilesDir(), CAR_PHOTO);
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

    TextView pickOnBtn = home.chip("car_on Seç");
    pickOnBtn.setOnClickListener(v -> {
      Intent get = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
      try { home.startActivityForResult(get, PICK_CAR_ON); }
      catch (Exception e) { Toast.makeText(home, R.string.car_no_gallery, Toast.LENGTH_LONG).show(); }
    });
    stateRow.addView(pickOnBtn, new LinearLayout.LayoutParams(0, -2, 1f));

    TextView pickOffBtn = home.chip("car_off Seç");
    pickOffBtn.setOnClickListener(v -> {
      Intent get = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
      try { home.startActivityForResult(get, PICK_CAR_OFF); }
      catch (Exception e) { Toast.makeText(home, R.string.car_no_gallery, Toast.LENGTH_LONG).show(); }
    });
    LinearLayout.LayoutParams offLp = new LinearLayout.LayoutParams(0, -2, 1f);
    offLp.leftMargin = home.dp(8);
    stateRow.addView(pickOffBtn, offLp);
    form.addView(stateRow, srl);

    TextView resetStatesBtn = home.chip("Varsayılana Dön");
    LinearLayout.LayoutParams rsl = new LinearLayout.LayoutParams(-2, -2);
    rsl.topMargin = home.dp(10);
    form.addView(resetStatesBtn, rsl);
    resetStatesBtn.setOnClickListener(v -> {
      File fOn = new File(home.getFilesDir(), CAR_ON_PHOTO);
      File fOff = new File(home.getFilesDir(), CAR_OFF_PHOTO);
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

    final File photo = new File(home.getFilesDir(), CAR_PHOTO);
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
    Intent get = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
    try { home.startActivityForResult(get, PICK_PHOTO); return; } catch (Exception ignored) {}
    try { home.startActivityForResult(new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI), PICK_PHOTO); return; }
    catch (Exception ignored) {}
    Toast.makeText(home, R.string.car_no_gallery, Toast.LENGTH_LONG).show();
  }

  public boolean handleActivityResult(int req, int res, Intent data) {
    if (res != android.app.Activity.RESULT_OK || data == null || data.getData() == null) return false;
    if (req == PICK_CAR_ON || req == PICK_CAR_OFF) {
      final String targetName = (req == PICK_CAR_ON) ? CAR_ON_PHOTO : CAR_OFF_PHOTO;
      final String label = (req == PICK_CAR_ON) ? "car_on" : "car_off";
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
    if (req == PICK_PHOTO) {
      final Uri uri = data.getData();
      new Thread(() -> {
        final boolean ok = saveNamedCarPhoto(uri, CAR_PHOTO);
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
        BitmapFactory.decodeStream(in, new android.graphics.Rect(), o);
      }
      if (o.outWidth <= 0 || o.outHeight <= 0) return false;
      int sample = 1;
      while (Math.max(o.outWidth, o.outHeight) / (sample * 2) >= 1200) sample *= 2;
      BitmapFactory.Options o2 = new BitmapFactory.Options();
      o2.inSampleSize = sample;
      Bitmap b;
      try (InputStream in = home.getContentResolver().openInputStream(uri)) {
        b = BitmapFactory.decodeStream(in, new android.graphics.Rect(), o2);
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

  private TextView stat(LinearLayout row, String label) {
    LinearLayout b = new LinearLayout(home);
    b.setOrientation(LinearLayout.VERTICAL);
    b.setGravity(Gravity.CENTER);
    GradientDrawable g = new GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        new int[]{0xE6141C2E, 0xF20A0F1C});
    g.setStroke(1, 0x3894A3B8);
    g.setCornerRadius(home.dp(12));
    b.setBackground(g);

    TextView v = home.text(15, Home.TXT, "sans-serif-medium");
    v.setGravity(Gravity.CENTER);
    v.setSingleLine(true);
    b.addView(v);

    TextView l = home.text(9, Home.MUTED, "sans-serif-medium");
    l.setLetterSpacing(0.06f);
    l.setText(label);
    l.setGravity(Gravity.CENTER);
    l.setPadding(0, home.dp(1), 0, 0);
    b.addView(l);

    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
    if (row.getChildCount() > 0) lp.leftMargin = home.dp(6);
    row.addView(b, lp);
    return v;
  }

  public void loadTrip() {
    if (tripLoaded) return;
    tripLoaded = true;
    SharedPreferences sp = home.getSharedPreferences("home", Context.MODE_PRIVATE);
    tripM = sp.getFloat("trip_m", 0);
    totalM = sp.getFloat("total_m", 0);
    tripMaxKmh = sp.getFloat("trip_max", 0);
    tripMs = sp.getLong("trip_ms", 0);
    tripStart = sp.getLong("trip_start", 0);
    tripLastAt = sp.getLong("trip_last", 0);
  }

  public void saveTrip() {
    home.getSharedPreferences("home", Context.MODE_PRIVATE).edit()
        .putFloat("trip_m", tripM)
        .putFloat("total_m", totalM)
        .putFloat("trip_max", tripMaxKmh)
        .putLong("trip_ms", tripMs)
        .putLong("trip_start", tripStart)
        .putLong("trip_last", tripLastAt)
        .apply();
  }

  public void confirmResetTripData() {
    new AlertDialog.Builder(home, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle("Kilometre Verilerini Sıfırla")
        .setMessage("Mevcut sürüş mesafesi, süre, maksimum hız ve toplam kilometre kayıtları sıfırlansın mı?")
        .setPositiveButton("Sıfırla", (d, w) -> resetAllTripData())
        .setNegativeButton("İptal", null)
        .show();
  }

  public void resetAllTripData() {
    loadTrip();
    tripM = 0f;
    totalM = 0f;
    tripMaxKmh = 0f;
    tripMs = 0L;
    tripStart = 0L;
    tripLastAt = 0L;
    saveTrip();
    updateTrip();
    Toast.makeText(home, "Kilometre verileri sıfırlandı", Toast.LENGTH_SHORT).show();
  }

  public void addTrip(float meters, float secs, int kmh) {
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
    if (home.page == 1) updateTrip();
  }

  public void updateTrip() {
    if (tripKm == null) return;
    loadTrip();
    boolean hasData = tripM > 0f || totalM > 0f || tripMs > 0L || tripMaxKmh > 0f;
    home.setIfChanged(tripKm, home.distance(tripM, false));
    long min = tripMs / 60_000;
    home.setIfChanged(tripTime, min >= 60 ? (min / 60) + "h" + String.format(Locale.US, "%02d", min % 60) : min + " min");
    home.setIfChanged(tripMax, Math.round(home.mph ? tripMaxKmh / Home.KM_PER_MI : tripMaxKmh) + " " + home.speedUnitLabel());
    home.setIfChanged(totalKm, home.distance(totalM, true));
    home.setIfChanged(tripSince, !hasData || tripStart <= 0
        ? home.getString(R.string.trip_none)
        : home.getString(R.string.trip_since, DateFormat.getTimeFormat(home).format(new Date(tripStart))));
  }
}
