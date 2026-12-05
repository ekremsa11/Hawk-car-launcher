
package io.github.kesh2k.keshcar;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

public class RoadTestActivity extends Activity {

    private RoadSceneView scene;
    private TextView status;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        immersive();

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        scene = new RoadSceneView();
        root.addView(scene, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setGravity(Gravity.CENTER);
        panel.setPadding(dp(10), dp(8), dp(10), dp(8));
        panel.setBackgroundColor(0xCC101827);

        status = new TextView(this);
        status.setText("FOTOĞRAFLI YOL TESTİ  |  0 km/h");
        status.setTextColor(Color.WHITE);
        status.setTextSize(15);
        status.setGravity(Gravity.CENTER);
        status.setPadding(dp(8), dp(5), dp(8), dp(8));
        panel.addView(status, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout speeds = new LinearLayout(this);
        speeds.setGravity(Gravity.CENTER);
        speeds.setOrientation(LinearLayout.HORIZONTAL);

        addButton(speeds, "DUR", 0, 0xFF475569);
        addButton(speeds, "30 km/h", 30, 0xFF0369A1);
        addButton(speeds, "60 km/h", 60, 0xFF1D4ED8);
        addButton(speeds, "100 km/h", 100, 0xFF7C3AED);

        panel.addView(speeds, new LinearLayout.LayoutParams(-1, dp(52)));

        LinearLayout bottom = new LinearLayout(this);
        bottom.setGravity(Gravity.CENTER);
        bottom.setOrientation(LinearLayout.HORIZONTAL);

        TextView day = makeButton("GÜNDÜZ", 0xFFB45309);
        day.setOnClickListener(v -> scene.setNight(false));
        bottom.addView(day, new LinearLayout.LayoutParams(0, dp(46), 1));

        TextView night = makeButton("GECE", 0xFF334155);
        night.setOnClickListener(v -> scene.setNight(true));
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(0, dp(46), 1);
        nl.leftMargin = dp(8);
        bottom.addView(night, nl);

        TextView close = makeButton("KAPAT", 0xFF991B1B);
        close.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, dp(46), 1);
        cl.leftMargin = dp(8);
        bottom.addView(close, cl);

        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, -2);
        bl.topMargin = dp(7);
        panel.addView(bottom, bl);

        FrameLayout.LayoutParams panelLp =
                new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        panelLp.setMargins(dp(12), 0, dp(12), dp(10));
        root.addView(panel, panelLp);

        setContentView(root);
    }

    private void addButton(LinearLayout row, String label,
                           int kmh, int color) {
        TextView button = makeButton(label, color);
        button.setOnClickListener(v -> {
            scene.setSpeed(kmh);
            status.setText("FOTOĞRAFLI YOL TESTİ  |  " + kmh + " km/h");
        });

        LinearLayout.LayoutParams lp =
                new LinearLayout.LayoutParams(0, dp(48), 1);
        lp.setMargins(dp(3), 0, dp(3), 0);
        row.addView(button, lp);
    }

    private TextView makeButton(String label, int color) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(14);
        tv.setGravity(Gravity.CENTER);
        tv.setTypeface(null, android.graphics.Typeface.BOLD);
        tv.setBackgroundColor(color);
        tv.setClickable(true);
        return tv;
    }

    private int dp(float value) {
        return (int) (value * getResources()
                .getDisplayMetrics().density + 0.5f);
    }

    private void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN
                | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        );
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) immersive();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (scene != null) scene.setSpeed(0);
    }

    @Override
    protected void onDestroy() {
        if (scene != null) scene.release();
        super.onDestroy();
    }

    class RoadSceneView extends View {

        private Bitmap background;
        private final Paint imagePaint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final Paint dashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF imageRect = new RectF();

        private int speedKmh = 0;
        private float phase = 0f;
        private long lastFrame = 0L;
        private boolean night = false;

        private static final int SEGMENTS = 9;

        /*
         * FOTOĞRAFIN PERSPEKTİF AYARLARI
         * İlk testte gerekirse bu değerleri fotoğrafa göre ayarlarız.
         */
        private static final float HORIZON_Y = 0.54f;
        private static final float ROAD_BOTTOM_Y = 0.96f;

        RoadSceneView() {
            super(RoadTestActivity.this);
            dashPaint.setColor(0xDDF8FAFC);
            dashPaint.setStrokeCap(Paint.Cap.ROUND);
            dashPaint.setStyle(Paint.Style.STROKE);
            loadBackground();
        }

        private void loadBackground() {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inScaled = false;

            background = BitmapFactory.decodeResource(
                    getResources(),
                    night ? R.drawable.night : R.drawable.day,
                    options
            );

            invalidate();
        }

        void setNight(boolean value) {
            if (night == value) return;
            night = value;

            if (background != null) {
                background.recycle();
                background = null;
            }

            loadBackground();
        }

        void setSpeed(int kmh) {
            speedKmh = Math.max(0, Math.min(160, kmh));
            lastFrame = android.os.SystemClock.uptimeMillis();
            invalidate();
        }

        private float perspective(float t) {
            return t * t * 0.68f + t * 0.32f;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);

            float w = getWidth();
            float h = getHeight();

            if (w <= 0 || h <= 0) return;

            canvas.drawColor(Color.BLACK);

            // Fotoğrafı oranını bozmadan ekrana yerleştir.
            if (background != null) {
                float scale = Math.min(
                        w / background.getWidth(),
                        h / background.getHeight()
                );

                float imageW = background.getWidth() * scale;
                float imageH = background.getHeight() * scale;

                float left = (w - imageW) / 2f;
                float top = (h - imageH) / 2f;

                imageRect.set(left, top, left + imageW, top + imageH);
                canvas.drawBitmap(background, null, imageRect, imagePaint);
            } else {
                return;
            }

            // Hareket çizgileri fotoğrafın görüntü alanına göre çizilir.
            float cx = imageRect.centerX();
            float topY = imageRect.top + imageRect.height() * HORIZON_Y;
            float bottomY = imageRect.top
                    + imageRect.height() * ROAD_BOTTOM_Y;

            long now = android.os.SystemClock.uptimeMillis();

            float dt = lastFrame > 0
                    ? Math.min(0.05f, (now - lastFrame) / 1000f)
                    : 0.016f;

            lastFrame = now;

            if (speedKmh > 0) {
                float rate = 0.12f + (speedKmh / 100f) * 0.95f;
                phase = (phase + dt * rate) % 1f;
            }

            float roadHeight = bottomY - topY;

            // Ortadaki kesikli yol çizgileri
            for (int i = 0; i < SEGMENTS; i++) {

                float t0 = (i / (float) SEGMENTS + phase) % 1f;
                float t1 = t0 + 0.38f / SEGMENTS;

                if (t1 > 1f) continue;

                float p0 = perspective(t0);
                float p1 = perspective(t1);

                float y0 = topY + roadHeight * p0;
                float y1 = topY + roadHeight * p1;

                float thickness = Math.max(
                        dp(1.5f),
                        dp(1.5f + 3.2f * p1)
                );

                dashPaint.setStrokeWidth(thickness);
                canvas.drawLine(cx, y0, cx, y1, dashPaint);
            }

            // Araç durduğunda animasyon da durur.
            if (speedKmh > 0) {
                postInvalidateOnAnimation();
            }
        }

        void release() {
            speedKmh = 0;

            if (background != null) {
                background.recycle();
                background = null;
            }
        }
    }
}
