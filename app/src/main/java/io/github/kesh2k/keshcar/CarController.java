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
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.text.TextUtils;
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
import java.util.Locale;

public class CarController {
  static final int REQ_PICK_CAR_IMAGE = 91;

  private final Home home;

  private FrameLayout carRoot;
  private RoadSceneView roadScene;
  private ImageView carImageView;
  private TextView carTitleTv;
  private TextView carSubTv;
  private TextView carSpeedOverlayTv;
  private TextView canObdChip;

  private TextView tripDistTv;
  private TextView tripTimeTv;
  private TextView tripMaxSpeedTv;
  private TextView tripTotalTv;
  private TextView tripStatusTv;

  boolean tripLoaded = false;
  private float tripMeters = 0f;
  private float totalMeters = 0f;
  private long tripSeconds = 0L;
  private int maxSpeedKmh = 0;
  private long tripStartMs = 0L;

  public CarController(Home home) {
    this.home = home;
  }

  public View buildCarView(View.OnClickListener onMenuClick) {
    FrameLayout box = new FrameLayout(home);
    carRoot = box;

    roadScene = new RoadSceneView(home);
    box.addView(roadScene, new FrameLayout.LayoutParams(-1, -1));

    carImageView = new ImageView(home);
    carImageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
    FrameLayout.LayoutParams carLp = new FrameLayout.LayoutParams(
        home.dp(250), home.dp(250), Gravity.CENTER);
    carLp.topMargin = home.dp(18);
    box.addView(carImageView, carLp);
    loadCarImage();

    carSpeedOverlayTv = home.text(28, Home.TXT, "sans-serif-medium");
    carSpeedOverlayTv.setGravity(Gravity.CENTER);
    carSpeedOverlayTv.setShadowLayer(8f, 0f, 2f, 0xCC000000);
    FrameLayout.LayoutParams spLp = new FrameLayout.LayoutParams(
        -2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
    spLp.topMargin = home.dp(68);
    box.addView(carSpeedOverlayTv, spLp);

    LinearLayout topBar = new LinearLayout(home);
    topBar.setOrientation(LinearLayout.HORIZONTAL);
    topBar.setGravity(Gravity.CENTER_VERTICAL);
    topBar.setPadding(home.dp(16), home.dp(14), home.dp(16), home.dp(8));

    LinearLayout titleCol = new LinearLayout(home);
    titleCol.setOrientation(LinearLayout.VERTICAL);

    TextView eye = home.text(10, Home.MUTED, "sans-serif-medium");
    eye.setLetterSpacing(0.14f);
    eye.setText("ARABAM");
    titleCol.addView(eye);

    carTitleTv = home.text(20, Home.TXT, "sans-serif-medium");
    carTitleTv.setSingleLine(true);
    carTitleTv.setEllipsize(TextUtils.TruncateAt.END);
    titleCol.addView(carTitleTv);

    carSubTv = home.text(12, Home.MUTED, "sans-serif");
    carSubTv.setSingleLine(true);
    carSubTv.setEllipsize(TextUtils.TruncateAt.END);
    titleCol.addView(carSubTv);

    topBar.addView(titleCol, new LinearLayout.LayoutParams(0, -2, 1f));

    canObdChip = home.chip("CAN / OBD");
    canObdChip.setTextSize(11);
    canObdChip.setPadding(home.dp(10), home.dp(6), home.dp(10), home.dp(6));
    canObdChip.setOnClickListener(v ->
        Toast.makeText(home, "CAN / OBD bağlantısı beklemede", Toast.LENGTH_SHORT).show());
    topBar.addView(canObdChip);

    TextView editBtn = home.chip("Düzenle");
    editBtn.setTextSize(12);
    editBtn.setPadding(home.dp(12), home.dp(6), home.dp(12), home.dp(6));
    editBtn.setOnClickListener(v -> editCar());
    LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(-2, -2);
    elp.leftMargin = home.dp(8);
    topBar.addView(editBtn, elp);

    TextView testBtn = home.chip("Test Menüsü");
    testBtn.setTextSize(12);
    testBtn.setPadding(home.dp(12), home.dp(6), home.dp(12), home.dp(6));
    testBtn.setOnClickListener(v -> home.openSimulationTestMenu());
    LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-2, -2);
    tlp.leftMargin = home.dp(8);
    topBar.addView(testBtn, tlp);

    TextView resetBtn = home.chip("Sıfırla");
    resetBtn.setTextSize(12);
    resetBtn.setPadding(home.dp(12), home.dp(6), home.dp(12), home.dp(6));
    resetBtn.setOnClickListener(v -> confirmResetTripData());
    LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-2, -2);
    rlp.leftMargin = home.dp(8);
    topBar.addView(resetBtn, rlp);

    box.addView(topBar, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

    LinearLayout bottomArea = new LinearLayout(home);
    bottomArea.setOrientation(LinearLayout.VERTICAL);
    bottomArea.setPadding(home.dp(16), 0, home.dp(16), home.dp(14));

    LinearLayout statsRow = new LinearLayout(home);
    statsRow.setOrientation(LinearLayout.HORIZONTAL);
    statsRow.setWeightSum(4f);

    tripDistTv = home.text(17, Home.TXT, "sans-serif-medium");
    tripTimeTv = home.text(17, Home.TXT, "sans-serif-medium");
    tripMaxSpeedTv = home.text(17, Home.TXT, "sans-serif-medium");
    tripTotalTv = home.text(17, Home.TXT, "sans-serif-medium");

    statsRow.addView(statCard("YOLCULUK", tripDistTv),
        new LinearLayout.LayoutParams(0, -2, 1f));
    statsRow.addView(statCard("SÜRÜŞ", tripTimeTv),
        new LinearLayout.LayoutParams(0, -2, 1f));
    statsRow.addView(statCard("EN YÜKSEK HIZ", tripMaxSpeedTv),
        new LinearLayout.LayoutParams(0, -2, 1f));
    statsRow.addView(statCard("TOPLAM", tripTotalTv),
        new LinearLayout.LayoutParams(0, -2, 1f));

    for (int i = 1; i < statsRow.getChildCount(); i++) {
      ((LinearLayout.LayoutParams) statsRow.getChildAt(i).getLayoutParams()).leftMargin = home.dp(8);
    }

    bottomArea.addView(statsRow);

    tripStatusTv = home.text(11, Home.MUTED, "sans-serif");
    tripStatusTv.setPadding(home.dp(4), home.dp(6), home.dp(4), 0);
    bottomArea.addView(tripStatusTv);

    box.addView(bottomArea, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));

    if (onMenuClick != null) {
      box.setOnLongClickListener(v -> {
        onMenuClick.onClick(v);
        return true;
      });
    }

    applyCarLabels();
    updateTrip();
    applyCarTheme();
    return box;
  }

  private View statCard(String label, TextView valTv) {
    LinearLayout card = home.glassBg(home.dp(14));
    card.setOrientation(LinearLayout.VERTICAL);
    card.setPadding(home.dp(10), home.dp(8), home.dp(10), home.dp(8));

    valTv.setSingleLine(true);
    card.addView(valTv);

    TextView lbl = home.text(10, Home.MUTED, "sans-serif-medium");
    lbl.setLetterSpacing(0.06f);
    lbl.setText(label);
    lbl.setPadding(0, home.dp(2), 0, 0);
    card.addView(lbl);

    return card;
  }

  public ImageView getCarImageView() {
    return carImageView;
  }

  public void applyCarTheme() {
    if (roadScene != null) roadScene.invalidate();
    if (carSpeedOverlayTv != null) {
      float mps = home.simMotionActive ? home.simSpeedMps : Math.max(0f, home.lastMps);
      int v = Math.round(mps * (home.mph ? 2.2369363f : 3.6f));
      if (v < 2) v = 0;
      carSpeedOverlayTv.setText(v + " " + home.speedUnitLabel());
    }
  }

  public void loadCarImage() {
    if (carImageView == null) return;
    File f = new File(home.getFilesDir(), "custom_car.png");
    if (f.exists()) {
      Bitmap bm = BitmapFactory.decodeFile(f.getAbsolutePath());
      if (bm != null) {
        carImageView.setImageBitmap(bm);
        return;
      }
    }
    carImageView.setImageDrawable(null);
  }

  public void editCar() {
    SharedPreferences sp = home.getSharedPreferences("home", Context.MODE_PRIVATE);
    LinearLayout col = new LinearLayout(home);
    col.setOrientation(LinearLayout.VERTICAL);
    col.setPadding(home.dp(22), home.dp(12), home.dp(22), home.dp(8));

    final EditText nameInput = new EditText(home);
    nameInput.setHint("Araç adı (ör. Fiat Linea)");
    nameInput.setText(sp.getString("car_name", "Fiat Linea"));
    nameInput.setTextColor(Color.WHITE);
    nameInput.setHintTextColor(0x88CBD5E1);
    col.addView(nameInput);

    final EditText plateInput = new EditText(home);
    plateInput.setHint("Plaka (ör. 16 ALJ 169)");
    plateInput.setText(sp.getString("car_plate", "16 ALJ 169"));
    plateInput.setTextColor(Color.WHITE);
    plateInput.setHintTextColor(0x88CBD5E1);
    col.addView(plateInput);

    final EditText colorInput = new EditText(home);
    colorInput.setHint("Renk (ör. Beyaz)");
    colorInput.setText(sp.getString("car_color", "Beyaz"));
    colorInput.setTextColor(Color.WHITE);
    colorInput.setHintTextColor(0x88CBD5E1);
    col.addView(colorInput);

    TextView pickImgBtn = home.chip("🖼️ Araç Fotoğrafı Seç");
    pickImgBtn.setOnClickListener(v -> {
      Intent intent = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*");
      try {
        home.startActivityForResult(intent, REQ_PICK_CAR_IMAGE);
      } catch (Exception e) {
        Toast.makeText(home, "Galeri açılamadı", Toast.LENGTH_SHORT).show();
      }
    });
    LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-2, -2);
    plp.topMargin = home.dp(12);
    col.addView(pickImgBtn, plp);

    new AlertDialog.Builder(home, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle("Araç Bilgileri")
        .setView(col)
        .setPositiveButton("Kaydet", (d, w) -> {
          sp.edit()
              .putString("car_name", nameInput.getText().toString().trim())
              .putString("car_plate", plateInput.getText().toString().trim())
              .putString("car_color", colorInput.getText().toString().trim())
              .apply();
          applyCarLabels();
        })
        .setNegativeButton("İptal", null)
        .setOnDismissListener(x -> home.immersive())
        .show();
  }

  private void applyCarLabels() {
    SharedPreferences sp = home.getSharedPreferences("home", Context.MODE_PRIVATE);
    String name = sp.getString("car_name", "Fiat Linea");
    String plate = sp.getString("car_plate", "16 ALJ 169");
    String color = sp.getString("car_color", "Beyaz");
    if (TextUtils.isEmpty(name)) name = "Araç";
    if (carTitleTv != null) carTitleTv.setText(name);
    StringBuilder sb = new StringBuilder();
    if (!TextUtils.isEmpty(plate)) sb.append(plate);
    if (!TextUtils.isEmpty(color)) {
      if (sb.length() > 0) sb.append(" · ");
      sb.append(color);
    }
    if (carSubTv != null) carSubTv.setText(sb.toString());
  }

  public boolean handleActivityResult(int req, int res, Intent data) {
    if (req != REQ_PICK_CAR_IMAGE) return false;
    if (res == Activity.RESULT_OK && data != null && data.getData() != null) {
      Uri uri = data.getData();
      new Thread(() -> {
        File outFile = new File(home.getFilesDir(), "custom_car.png");
        try (InputStream in = home.getContentResolver().openInputStream(uri);
             FileOutputStream out = new FileOutputStream(outFile)) {
          byte[] buf = new byte[8192];
          int r;
          while ((r = in.read(buf)) != -1) out.write(buf, 0, r);
          home.ui.post(() -> {
            loadCarImage();
            Toast.makeText(home, "Araç görseli güncellendi", Toast.LENGTH_SHORT).show();
          });
        } catch (Exception ignored) {}
      }).start();
    }
    return true;
  }

  public void loadTrip() {
    SharedPreferences sp = home.getSharedPreferences("home", Context.MODE_PRIVATE);
    tripMeters = sp.getFloat("trip_meters", 0f);
    totalMeters = sp.getFloat("total_meters", 0f);
    tripSeconds = sp.getLong("trip_seconds", 0L);
    maxSpeedKmh = sp.getInt("max_speed_kmh", 0);
    tripStartMs = sp.getLong("trip_start_ms", 0L);
    tripLoaded = true;
  }

  public void saveTrip() {
    SharedPreferences sp = home.getSharedPreferences("home", Context.MODE_PRIVATE);
    sp.edit()
        .putFloat("trip_meters", tripMeters)
        .putFloat("total_meters", totalMeters)
        .putLong("trip_seconds", tripSeconds)
        .putInt("max_speed_kmh", maxSpeedKmh)
        .putLong("trip_start_ms", tripStartMs)
        .apply();
  }

  public void addTrip(float deltaMeters, float deltaSec, int speedKmh) {
    if (!tripLoaded) loadTrip();
    if (tripStartMs <= 0L) tripStartMs = System.currentTimeMillis();
    tripMeters += Math.max(0f, deltaMeters);
    totalMeters += Math.max(0f, deltaMeters);
    tripSeconds += Math.max(0L, Math.round(deltaSec));
    if (speedKmh > maxSpeedKmh) maxSpeedKmh = speedKmh;
    updateTrip();
  }

  public void confirmResetTripData() {
    new AlertDialog.Builder(home, android.R.style.Theme_DeviceDefault_Dialog_Alert)
        .setTitle("Yolculuk Verilerini Sıfırla")
        .setMessage("Mevcut yolculuk mesafesi, süre ve en yüksek hız sıfırlansın mı?")
        .setPositiveButton("Sıfırla", (d, w) -> {
          tripMeters = 0f;
          tripSeconds = 0L;
          maxSpeedKmh = 0;
          tripStartMs = 0L;
          saveTrip();
          updateTrip();
          Toast.makeText(home, "Yolculuk verileri sıfırlandı", Toast.LENGTH_SHORT).show();
        })
        .setNegativeButton("İptal", null)
        .setOnDismissListener(x -> home.immersive())
        .show();
  }

  public void updateTrip() {
    if (!tripLoaded) loadTrip();
    if (tripDistTv != null) home.setIfChanged(tripDistTv, home.distance(tripMeters, false));
    if (tripTotalTv != null) home.setIfChanged(tripTotalTv, home.distance(totalMeters, true));
    long mins = tripSeconds / 60L;
    if (tripTimeTv != null) home.setIfChanged(tripTimeTv, mins + " min");
    int dispMax = home.mph ? Math.round(maxSpeedKmh / Home.KM_PER_MI) : maxSpeedKmh;
    if (tripMaxSpeedTv != null) {
      home.setIfChanged(tripMaxSpeedTv, dispMax + " " + home.speedUnitLabel());
    }
    if (tripStatusTv != null) {
      if (tripMeters <= 0.1f && tripSeconds <= 0L) {
        home.setIfChanged(tripStatusTv, "Aktif yolculuk yok");
      } else {
        home.setIfChanged(tripStatusTv, "Yolculuk kaydı aktif");
      }
    }
    applyCarTheme();
  }

  public void updateCanChip() {
    if (canObdChip == null) return;
    boolean hasObd = home.launchIntent("org.prowl.torque", null) != null
        || home.launchIntent("com.jancar.canbus", null) != null;
    canObdChip.setText(hasObd ? "CAN / OBD Hazır" : "CAN / OBD");
  }

  private class RoadSceneView extends View {
    private final Paint roadPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lanePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edgePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float dashPhase = 0f;

    RoadSceneView(Context c) {
      super(c);
      roadPaint.setStyle(Paint.Style.FILL);
      lanePaint.setColor(0xB8E2E8F0);
      lanePaint.setStyle(Paint.Style.STROKE);
      lanePaint.setStrokeWidth(home.dp(3f));
      edgePaint.setColor(0x66CBD5E1);
      edgePaint.setStyle(Paint.Style.STROKE);
      edgePaint.setStrokeWidth(home.dp(2f));
    }

    @Override
    protected void onDraw(Canvas c) {
      super.onDraw(c);
      int w = getWidth(), h = getHeight();
      if (w == 0 || h == 0) return;

      roadPaint.setColor(home.dark ? 0xFF111827 : 0xFF1E293B);
      c.drawRect(0, 0, w, h, roadPaint);

      float topY = h * 0.24f;
      float botY = h;
      float topHalf = w * 0.08f;
      float botHalf = w * 0.34f;
      float cx = w * 0.5f;

      Path roadPoly = new Path();
      roadPoly.moveTo(cx - topHalf, topY);
      roadPoly.lineTo(cx + topHalf, topY);
      roadPoly.lineTo(cx + botHalf, botY);
      roadPoly.lineTo(cx - botHalf, botY);
      roadPoly.close();

      Paint asphalt = new Paint(Paint.ANTI_ALIAS_FLAG);
      asphalt.setColor(home.dark ? 0xFF1F2937 : 0xFF334155);
      c.drawPath(roadPoly, asphalt);

      c.drawLine(cx - topHalf, topY, cx - botHalf, botY, edgePaint);
      c.drawLine(cx + topHalf, topY, cx + botHalf, botY, edgePaint);

      float speedMps = home.simMotionActive ? home.simSpeedMps : Math.max(0f, home.lastMps);
      if (speedMps > 0.5f) {
        dashPhase = (dashPhase + Math.max(2f, speedMps * 0.6f)) % home.dp(48f);
        postInvalidateOnAnimation();
      }

      lanePaint.setPathEffect(new DashPathEffect(
          new float[]{home.dp(18f), home.dp(22f)}, dashPhase));
      c.drawLine(cx, topY, cx, botY, lanePaint);
    }
  }
}
