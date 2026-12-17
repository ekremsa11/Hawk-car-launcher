package io.github.kesh2k.keshcar;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

public class RoadMotionView extends View {

    // Renk ve Tema Ayarları
    private boolean isNightMode = false;
    private float speedKmh = 0f; // Araç hızı (km/h)
    private float temperatureC = 22f;
    private String weatherText = "22°C";

    // Animasyon Değişkenleri
    private float laneOffset = 0f;
    private long lastFrameTime = 0L;

    // Çizim Araçları (onDraw içinde nesne üretmemek için önceden tanımlandı)
    private final Paint skyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sunPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sunGlowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mountainFarPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mountainNearPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint groundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shoulderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint roadPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edgeLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dashLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint vignettePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Path pathFarMountain = new Path();
    private final Path pathNearMountain = new Path();
    private final Path pathLeftGround = new Path();
    private final Path pathRightGround = new Path();
    private final Path pathRoad = new Path();
    private final Path pathLeftShoulder = new Path();
    private final Path pathRightShoulder = new Path();
    private final Path pathDash = new Path();

    private int viewW = 0;
    private int viewH = 0;
    private float horizonY = 0f;

    public RoadMotionView(Context context) {
        super(context);
        init();
    }

    public RoadMotionView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public RoadMotionView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        edgeLinePaint.setStyle(Paint.Style.STROKE);
        edgeLinePaint.setStrokeCap(Paint.Cap.ROUND);

        dashLinePaint.setStyle(Paint.Style.FILL);
        sunPaint.setStyle(Paint.Style.FILL);
        sunGlowPaint.setStyle(Paint.Style.FILL);
        mountainFarPaint.setStyle(Paint.Style.FILL);
        mountainNearPaint.setStyle(Paint.Style.FILL);
        groundPaint.setStyle(Paint.Style.FILL);
        shoulderPaint.setStyle(Paint.Style.FILL);
        roadPaint.setStyle(Paint.Style.FILL);
    }

    // Dışarıdan (Home.java'dan) çağrılacak kontrol metotları
    public void setSpeedKmh(float speedKmh) {
        this.speedKmh = Math.max(0f, speedKmh);
    }

    public void setNightMode(boolean nightMode) {
        if (this.isNightMode != nightMode) {
            this.isNightMode = nightMode;
            rebuildShaders();
            invalidate();
        }
    }

    public boolean isNightMode() {
        return isNightMode;
    }

    public void setTemperature(float tempC) {
        this.temperatureC = tempC;
        this.weatherText = Math.round(tempC) + "°C";
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        this.viewW = w;
        this.viewH = h;
        // Ufuk çizgisi ekranın üstten ~%34'ü (Fiat Linea başlığı altında, araç üstünde)
        this.horizonY = h * 0.34f;
        rebuildShaders();
        rebuildPaths();
    }

    private void rebuildShaders() {
        if (viewW <= 0 || viewH <= 0) return;

        // 1. Gökyüzü Degradesi
        if (isNightMode) {
            skyPaint.setShader(new LinearGradient(
                    0, 0, 0, horizonY,
                    new int[]{Color.parseColor("#0B1020"), Color.parseColor("#16213E"), Color.parseColor("#24344D")},
                    new float[]{0f, 0.6f, 1f},
                    Shader.TileMode.CLAMP
            ));
            mountainFarPaint.setColor(Color.parseColor("#1B263B"));
            mountainNearPaint.setColor(Color.parseColor("#141E30"));
            groundPaint.setShader(new LinearGradient(
                    0, horizonY, 0, viewH,
                    Color.parseColor("#121A24"), Color.parseColor("#0B0F17"), Shader.TileMode.CLAMP
            ));
            shoulderPaint.setColor(Color.parseColor("#1E2530"));
            roadPaint.setShader(new LinearGradient(
                    0, horizonY, 0, viewH,
                    Color.parseColor("#252B36"), Color.parseColor("#171B22"), Shader.TileMode.CLAMP
            ));
            edgeLinePaint.setColor(Color.parseColor("#6E7D94"));
            dashLinePaint.setColor(Color.parseColor("#9FB0C7"));
            sunPaint.setColor(Color.parseColor("#DCE6F5")); // Ay
            sunGlowPaint.setShader(new RadialGradient(
                    viewW * 0.36f, horizonY * 0.78f, viewH * 0.16f,
                    Color.argb(70, 200, 220, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP
            ));
        } else {
            skyPaint.setShader(new LinearGradient(
                    0, 0, 0, horizonY,
                    new int[]{Color.parseColor("#2E4A6B"), Color.parseColor("#54789E"), Color.parseColor("#A7B8C9")},
                    new float[]{0f, 0.62f, 1f},
                    Shader.TileMode.CLAMP
            ));
            mountainFarPaint.setColor(Color.parseColor("#475E75"));
            mountainNearPaint.setColor(Color.parseColor("#35485C"));
            groundPaint.setShader(new LinearGradient(
                    0, horizonY, 0, viewH,
                    Color.parseColor("#2F3B36"), Color.parseColor("#1C2421"), Shader.TileMode.CLAMP
            ));
            shoulderPaint.setColor(Color.parseColor("#3A424D"));
            roadPaint.setShader(new LinearGradient(
                    0, horizonY, 0, viewH,
                    Color.parseColor("#4B5563"), Color.parseColor("#2B313B"), Shader.TileMode.CLAMP
            ));
            edgeLinePaint.setColor(Color.parseColor("#CBD5E1"));
            dashLinePaint.setColor(Color.parseColor("#E2E8F0"));
            sunPaint.setColor(Color.parseColor("#FDE68A")); // Güneş
            sunGlowPaint.setShader(new RadialGradient(
                    viewW * 0.36f, horizonY * 0.78f, viewH * 0.22f,
                    Color.argb(115, 253, 210, 120), Color.TRANSPARENT, Shader.TileMode.CLAMP
            ));
        }

        // 2. Yan Kenarlarda Hafif Kararma (Vignette - ekstra ikon koymadan derinlik)
        vignettePaint.setShader(new LinearGradient(
                0, 0, viewW, 0,
                new int[]{
                        Color.argb(150, 0, 0, 0),
                        Color.argb(0, 0, 0, 0),
                        Color.argb(0, 0, 0, 0),
                        Color.argb(150, 0, 0, 0)
                },
                new float[]{0f, 0.14f, 0.86f, 1f},
                Shader.TileMode.CLAMP
        ));
    }

    private void rebuildPaths() {
        float w = viewW;
        float h = viewH;
        float hy = horizonY;

        // Uzak Dağ Silüeti
        pathFarMountain.reset();
        pathFarMountain.moveTo(0, hy + 2);
        pathFarMountain.lineTo(0, hy - h * 0.08f);
        pathFarMountain.lineTo(w * 0.15f, hy - h * 0.15f);
        pathFarMountain.lineTo(w * 0.32f, hy - h * 0.09f);
        pathFarMountain.lineTo(w * 0.50f, hy - h * 0.13f);
        pathFarMountain.lineTo(w * 0.68f, hy - h * 0.07f);
        pathFarMountain.lineTo(w * 0.86f, hy - h * 0.14f);
        pathFarMountain.lineTo(w, hy - h * 0.06f);
        pathFarMountain.lineTo(w, hy + 2);
        pathFarMountain.close();

        // Yakın Dağ Silüeti
        pathNearMountain.reset();
        pathNearMountain.moveTo(0, hy + 2);
        pathNearMountain.lineTo(0, hy - h * 0.04f);
        pathNearMountain.lineTo(w * 0.22f, hy - h * 0.10f);
        pathNearMountain.lineTo(w * 0.42f, hy - h * 0.03f);
        pathNearMountain.lineTo(w * 0.60f, hy - h * 0.08f);
        pathNearMountain.lineTo(w * 0.78f, hy - h * 0.02f);
        pathNearMountain.lineTo(w, hy - h * 0.09f);
        pathNearMountain.lineTo(w, hy + 2);
        pathNearMountain.close();

        // Perspektif Yol Koordinatları
        float topRoadHalf = w * 0.055f;
        float botRoadHalf = w * 0.40f;
        float topShoulderExtra = w * 0.022f;
        float botShoulderExtra = w * 0.085f;
        float cx = w * 0.5f;

        // Yol
        pathRoad.reset();
        pathRoad.moveTo(cx - topRoadHalf, hy);
        pathRoad.lineTo(cx + topRoadHalf, hy);
        pathRoad.lineTo(cx + botRoadHalf, h);
        pathRoad.lineTo(cx - botRoadHalf, h);
        pathRoad.close();

        // Sol Banket (Emniyet Şeridi)
        pathLeftShoulder.reset();
        pathLeftShoulder.moveTo(cx - topRoadHalf - topShoulderExtra, hy);
        pathLeftShoulder.lineTo(cx - topRoadHalf, hy);
        pathLeftShoulder.lineTo(cx - botRoadHalf, h);
        pathLeftShoulder.lineTo(cx - botRoadHalf - botShoulderExtra, h);
        pathLeftShoulder.close();

        // Sağ Banket (Emniyet Şeridi)
        pathRightShoulder.reset();
        pathRightShoulder.moveTo(cx + topRoadHalf, hy);
        pathRightShoulder.lineTo(cx + topRoadHalf + topShoulderExtra, hy);
        pathRightShoulder.lineTo(cx + botRoadHalf + botShoulderExtra, h);
        pathRightShoulder.lineTo(cx + botRoadHalf, h);
        pathRightShoulder.close();

        // Sol & Sağ Yumuşak Arazi
        pathLeftGround.reset();
        pathLeftGround.moveTo(0, hy);
        pathLeftGround.lineTo(cx - topRoadHalf - topShoulderExtra, hy);
        pathLeftGround.lineTo(cx - botRoadHalf - botShoulderExtra, h);
        pathLeftGround.lineTo(0, h);
        pathLeftGround.close();

        pathRightGround.reset();
        pathRightGround.moveTo(cx + topRoadHalf + topShoulderExtra, hy);
        pathRightGround.lineTo(w, hy);
        pathRightGround.lineTo(w, h);
        pathRightGround.lineTo(cx + botRoadHalf + botShoulderExtra, h);
        pathRightGround.close();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (viewW <= 0 || viewH <= 0) return;

        long now = System.currentTimeMillis();
        if (lastFrameTime == 0L) lastFrameTime = now;
        float dt = (now - lastFrameTime) / 1000f;
        lastFrameTime = now;

        // 1. Gökyüzü
        canvas.drawRect(0, 0, viewW, horizonY, skyPaint);

        // 2. Güneş / Ay (Dağın arkasında/üstünde doğal konum)
        float sunX = viewW * 0.36f;
        float sunY = horizonY * 0.78f;
        float sunRadius = viewH * 0.036f;
        canvas.drawCircle(sunX, sunY, viewH * 0.18f, sunGlowPaint);
        canvas.drawCircle(sunX, sunY, sunRadius, sunPaint);

        // 3. Dağ Silüetleri
        canvas.drawPath(pathFarMountain, mountainFarPaint);
        canvas.drawPath(pathNearMountain, mountainNearPaint);

        // 4. Arazi, Banket ve Yol
        canvas.drawPath(pathLeftGround, groundPaint);
        canvas.drawPath(pathRightGround, groundPaint);
        canvas.drawPath(pathLeftShoulder, shoulderPaint);
        canvas.drawPath(pathRightShoulder, shoulderPaint);
        canvas.drawPath(pathRoad, roadPaint);

        // 5. Yol Dış Kenar Çizgileri
        float cx = viewW * 0.5f;
        float topRoadHalf = viewW * 0.055f;
        float botRoadHalf = viewW * 0.40f;
        edgeLinePaint.setStrokeWidth(Math.max(2f, viewW * 0.0045f));
        canvas.drawLine(cx - topRoadHalf, horizonY, cx - botRoadHalf, viewH, edgeLinePaint);
        canvas.drawLine(cx + topRoadHalf, horizonY, cx + botRoadHalf, viewH, edgeLinePaint);

        // 6. Hıza Bağlı Akan Kesikli Orta Şerit
        if (speedKmh > 0.5f) {
            float speedFactor = 0.25f + (speedKmh / 100f) * 1.9f;
            laneOffset += dt * speedFactor;
            if (laneOffset >= 1f) laneOffset -= 1f;
        }

        int dashCount = 7;
        float roadHeight = viewH - horizonY;
        for (int i = 0; i < dashCount; i++) {
            float tStart = ((i + laneOffset) / dashCount);
            float tEnd = tStart + (0.48f / dashCount);

            // Perspektif derinlik eğrisi (uzakta sık, yakında geniş)
            float p1 = tStart * tStart;
            float p2 = Math.min(1f, tEnd * tEnd);
            if (p2 <= p1) continue;

            float y1 = horizonY + p1 * roadHeight;
            float y2 = horizonY + p2 * roadHeight;

            float halfW1 = Math.max(1.2f, p1 * viewW * 0.014f);
            float halfW2 = Math.max(1.8f, p2 * viewW * 0.016f);

            pathDash.reset();
            pathDash.moveTo(cx - halfW1, y1);
            pathDash.lineTo(cx + halfW1, y1);
            pathDash.lineTo(cx + halfW2, y2);
            pathDash.lineTo(cx - halfW2, y2);
            pathDash.close();

            canvas.drawPath(pathDash, dashLinePaint);
        }

        // 7. Sağ ve Sol Kenar Kararması (Vignette)
        canvas.drawRect(0, 0, viewW, viewH, vignettePaint);

        // Hız varsa akıcı animasyon için tekrar çiz
        if (speedKmh > 0.5f) {
            postInvalidateOnAnimation();
        }
    }
}
