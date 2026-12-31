package com.winterfarmer.mysofalizer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

public class HeaderWaveformView extends View {

    // Setelan utama sesuai preferensi
    private static final float SPEED = 0.5f;
    private static final float AMPLITUDE = 0.6f;

    // Palet warna My SofaLizeR
    private static final int COLOR_BG_MAIN = 0xFF0D1117;
    private static final int COLOR_GLOW_CENTER = 0x26D96A3B;

    private static class WaveConfig {
        final int color;
        final float strokeDp;
        final int alpha;
        final double freq;
        final double speedMult;
        final double phaseOffset;
        final float ampScale;

        WaveConfig(int color, float strokeDp, int alpha, double freq,
                   double speedMult, double phaseOffset, float ampScale) {
            this.color = color;
            this.strokeDp = strokeDp;
            this.alpha = alpha;
            this.freq = freq;
            this.speedMult = speedMult;
            this.phaseOffset = phaseOffset;
            this.ampScale = ampScale;
        }
    }

    // 3 lapisan gelombang halus dengan palet oranye hangat My SofaLizeR
    private final WaveConfig[] waves = new WaveConfig[]{
            new WaveConfig(0xFFFF6B2B, 1.8f, 185, 2.0, 1.00, 0.0, 1.00f), // Primary warm orange
            new WaveConfig(0xFFD96A3B, 1.5f, 135, 2.7, -0.75, 1.8, 0.78f), // Terracotta mid
            new WaveConfig(0xFFC2562B, 1.2f, 90, 1.5, 0.55, 3.6, 0.60f)   // Deep burnt orange
    };

    private final Paint wavePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ambientPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fadeBottomPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path wavePath = new Path();

    private Shader[] waveShaders;
    private float density;
    private float phase = 0f;
    private long lastFrameMs = 0L;
    private boolean isRunning = false;

    public HeaderWaveformView(Context context) {
        super(context);
        init();
    }

    public HeaderWaveformView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public HeaderWaveformView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        density = getResources().getDisplayMetrics().density;

        wavePaint.setStyle(Paint.Style.STROKE);
        wavePaint.setStrokeCap(Paint.Cap.ROUND);
        wavePaint.setStrokeJoin(Paint.Join.ROUND);

        glowStrokePaint.setStyle(Paint.Style.STROKE);
        glowStrokePaint.setStrokeCap(Paint.Cap.ROUND);
        glowStrokePaint.setStrokeJoin(Paint.Join.ROUND);

        waveShaders = new Shader[waves.length];
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w <= 0 || h <= 0) return;

        // Ambient glow halus di area belakang gelombang
        ambientPaint.setShader(new LinearGradient(
                0, 0, 0, h,
                new int[]{COLOR_GLOW_CENTER, 0x000D1117},
                new float[]{0.0f, 1.0f},
                Shader.TileMode.CLAMP
        ));

        // Gradasi horizontal tiap garis (agak lembut di belakang judul kiri, lebih hidup di tengah-kanan)
        for (int i = 0; i < waves.length; i++) {
            int c = waves[i].color;
            int r = Color.red(c);
            int g = Color.green(c);
            int b = Color.blue(c);
            int a = waves[i].alpha;

            int leftEdge = Color.argb((int) (a * 0.22f), r, g, b);
            int midPeak = Color.argb(a, r, g, b);
            int rightEnd = Color.argb((int) (a * 0.28f), r, g, b);

            waveShaders[i] = new LinearGradient(
                    0, 0, w, 0,
                    new int[]{leftEdge, midPeak, midPeak, rightEnd},
                    new float[]{0.0f, 0.35f, 0.78f, 1.0f},
                    Shader.TileMode.CLAMP
            );
        }

        // Gradasi penutup bawah agar menyatu mulus ke background #0D1117
        fadeBottomPaint.setShader(new LinearGradient(
                0, h * 0.45f, 0, h,
                new int[]{0x000D1117, COLOR_BG_MAIN},
                null,
                Shader.TileMode.CLAMP
        ));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        // Update waktu animasi secara konsisten
        long now = SystemClock.uptimeMillis();
        if (lastFrameMs > 0L) {
            float dt = Math.min((now - lastFrameMs) / 1000f, 0.05f);
            phase += dt * SPEED * 2.2f;
        }
        lastFrameMs = now;

        // 1. Latar ambient glow halus
        canvas.drawRect(0, 0, w, h, ambientPaint);

        // 2. Gambar 3 lapisan gelombang halus
        float centerY = h * 0.48f;
        float maxAmp = h * 0.42f * AMPLITUDE;
        float step = 14f * density;

        for (int i = waves.length - 1; i >= 0; i--) {
            WaveConfig cfg = waves[i];
            buildWavePath(w, centerY, maxAmp, step, cfg);

            // Efek pendar halus di belakang garis (GPU-friendly)
            glowStrokePaint.setShader(waveShaders[i]);
            glowStrokePaint.setStrokeWidth(cfg.strokeDp * density * 3.2f);
            glowStrokePaint.setAlpha((int) (cfg.alpha * 0.22f));
            canvas.drawPath(wavePath, glowStrokePaint);

            // Garis gelombang utama
            wavePaint.setShader(waveShaders[i]);
            wavePaint.setStrokeWidth(cfg.strokeDp * density);
            wavePaint.setAlpha(cfg.alpha);
            canvas.drawPath(wavePath, wavePaint);
        }

        // 3. Fade lembut ke bawah menyatu dengan background utama
        canvas.drawRect(0, h * 0.45f, w, h, fadeBottomPaint);

        if (isRunning) {
            postInvalidateOnAnimation();
        }
    }

    private void buildWavePath(int width, float centerY, float maxAmp,
                               float step, WaveConfig cfg) {
        wavePath.reset();
        float prevX = 0f;
        float prevY = calcWaveY(0f, width, centerY, maxAmp, cfg);
        wavePath.moveTo(prevX, prevY);

        for (float x = step; x <= width + step; x += step) {
            float clampedX = Math.min(x, width);
            float y = calcWaveY(clampedX, width, centerY, maxAmp, cfg);
            float midX = (prevX + clampedX) * 0.5f;
            float midY = (prevY + y) * 0.5f;
            wavePath.quadTo(prevX, prevY, midX, midY);
            prevX = clampedX;
            prevY = y;
        }
        wavePath.lineTo(prevX, prevY);
    }

    private float calcWaveY(float x, int width, float centerY, float maxAmp,
                            WaveConfig cfg) {
        double nx = x / (double) width;
        // Amplop gelombang agar tepi lembut dan tengah lebih hidup
        double env = 0.25 + 0.75 * Math.pow(Math.sin(nx * Math.PI), 1.2);
        double w1 = Math.sin(nx * Math.PI * 2.0 * cfg.freq + phase * cfg.speedMult + cfg.phaseOffset);
        double w2 = 0.45 * Math.sin(nx * Math.PI * 2.0 * (cfg.freq * 1.65)
                - phase * cfg.speedMult * 0.7 + cfg.phaseOffset * 1.3);
        return (float) (centerY + (w1 + w2) * 0.68 * maxAmp * cfg.ampScale * env);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startAnimationLoop();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopAnimationLoop();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) {
            startAnimationLoop();
        } else {
            stopAnimationLoop();
        }
    }

    private void startAnimationLoop() {
        if (!isRunning) {
            isRunning = true;
            lastFrameMs = 0L;
            postInvalidateOnAnimation();
        }
    }

    private void stopAnimationLoop() {
        isRunning = false;
        lastFrameMs = 0L;
    }
}
