package com.winterfarmer.mysofalizer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;

public class SplashWaveformView extends View {

    // Setelan terkunci sesuai preferensi
    private static final float SPEED = 0.4f;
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

    // 3 lapisan gelombang frekuensi rendah agar lengkungan lebar dan lembut
    private final WaveConfig[] waves = new WaveConfig[]{
            new WaveConfig(0xFFFF6B2B, 2.0f, 195, 1.15, 1.00, 0.0, 1.00f), // Primary warm orange
            new WaveConfig(0xFFD96A3B, 1.6f, 140, 1.55, -0.70, 2.1, 0.78f), // Terracotta mid
            new WaveConfig(0xFFC2562B, 1.2f, 95, 0.85, 0.50, 4.2, 0.62f)   // Deep burnt orange
    };

    private final Paint wavePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glowStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ambientPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path wavePath = new Path();

    private Shader[] waveShaders;
    private float density;
    private float phase = 0f;
    private float introAlpha = 0f;
    private long lastFrameMs = 0L;
    private boolean isRunning = false;

    public SplashWaveformView(Context context) {
        super(context);
        init();
    }

    public SplashWaveformView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public SplashWaveformView(Context context, AttributeSet attrs, int defStyleAttr) {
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

        // Ambient radial glow hangat di tengah layar
        float glowRadius = Math.max(w * 0.72f, 220f * density);
        ambientPaint.setShader(new RadialGradient(
                w * 0.5f, h * 0.5f, glowRadius,
                new int[]{COLOR_GLOW_CENTER, 0x10D96A3B, 0x000D1117},
                new float[]{0.0f, 0.45f, 1.0f},
                Shader.TileMode.CLAMP
        ));

        // Gradasi horizontal agar ujung kiri dan kanan memudar halus
        for (int i = 0; i < waves.length; i++) {
            int c = waves[i].color;
            int r = Color.red(c);
            int g = Color.green(c);
            int b = Color.blue(c);
            int a = waves[i].alpha;

            int edge = Color.argb((int) (a * 0.12f), r, g, b);
            int mid = Color.argb(a, r, g, b);

            waveShaders[i] = new LinearGradient(
                    0, 0, w, 0,
                    new int[]{edge, mid, mid, edge},
                    new float[]{0.0f, 0.25f, 0.75f, 1.0f},
                    Shader.TileMode.CLAMP
            );
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        canvas.drawColor(COLOR_BG_MAIN);

        long now = SystemClock.uptimeMillis();
        if (lastFrameMs > 0L) {
            float dt = Math.min((now - lastFrameMs) / 1000f, 0.05f);
            phase += dt * SPEED * 2.0f;
            if (introAlpha < 1f) {
                introAlpha = Math.min(1f, introAlpha + dt * 1.8f);
            }
        }
        lastFrameMs = now;

        // 1. Pendar ambient halus di belakang judul
        ambientPaint.setAlpha(Math.round(255f * introAlpha));
        canvas.drawRect(0, 0, w, h, ambientPaint);

        // 2. Gambar 3 gelombang halus melengkung lebar
        float centerY = h * 0.5f;
        float maxAmp = Math.min(h * 0.14f, 105f * density) * AMPLITUDE;
        float step = 12f * density;

        for (int i = waves.length - 1; i >= 0; i--) {
            WaveConfig cfg = waves[i];
            buildWavePath(w, centerY, maxAmp, step, cfg);

            glowStrokePaint.setShader(waveShaders[i]);
            glowStrokePaint.setStrokeWidth(cfg.strokeDp * density * 3.6f);
            glowStrokePaint.setAlpha(Math.round(cfg.alpha * 0.20f * introAlpha));
            canvas.drawPath(wavePath, glowStrokePaint);

            wavePaint.setShader(waveShaders[i]);
            wavePaint.setStrokeWidth(cfg.strokeDp * density);
            wavePaint.setAlpha(Math.round(cfg.alpha * introAlpha));
            canvas.drawPath(wavePath, wavePaint);
        }

        if (isRunning) {
            postInvalidateOnAnimation();
        }
    }

    private void buildWavePath(int width, float centerY, float maxAmp, float step, WaveConfig cfg) {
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

    private float calcWaveY(float x, int width, float centerY, float maxAmp, WaveConfig cfg) {
        double nx = x / (double) width;
        // Amplop lembut: tenang di tepi, mengembang halus di tengah
        double env = 0.18 + 0.82 * Math.pow(Math.sin(nx * Math.PI), 1.4);

        double w1 = Math.sin(nx * Math.PI * 2.0 * cfg.freq + phase * cfg.speedMult + cfg.phaseOffset);
        double w2 = 0.26 * Math.sin(nx * Math.PI * 2.0 * (cfg.freq * 1.35)
                - phase * cfg.speedMult * 0.55 + cfg.phaseOffset * 1.2);

        return (float) (centerY + (w1 + w2) * 0.78 * maxAmp * cfg.ampScale * env);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startLoop();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopLoop();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) {
            startLoop();
        } else {
            stopLoop();
        }
    }

    private void startLoop() {
        if (!isRunning) {
            isRunning = true;
            lastFrameMs = 0L;
            postInvalidateOnAnimation();
        }
    }

    private void stopLoop() {
        isRunning = false;
        lastFrameMs = 0L;
    }
}
