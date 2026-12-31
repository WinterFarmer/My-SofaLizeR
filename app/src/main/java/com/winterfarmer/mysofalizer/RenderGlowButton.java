package com.winterfarmer.mysofalizer;

import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Build;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

public class RenderGlowButton extends View {

    // Setelan terkunci sesuai hasil tuner: Organic Breathing | 4.0s | Intensity 0.65
    private static final float CYCLE_DURATION_MS = 4000f;
    private static final float GLOW_INTENSITY = 0.65f;

    // Dimensi tombol & area napas pendar luar
    private static final float BUTTON_HEIGHT_DP = 52f;
    private static final float CORNER_RADIUS_DP = 14f;
    private static final float GLOW_PAD_DP = 14f;

    // Palet warna My SofaLizeR (Opsi 2 - Dark Hardware + Orange Glow)
    private static final int COLOR_BG_IDLE = 0xFF161B22;
    private static final int COLOR_BG_READY = 0xFF221714;
    private static final int COLOR_BORDER_IDLE = 0xFF262C36;
    private static final int COLOR_ORANGE = 0xFFFF6B2B;
    private static final int COLOR_TEXT_IDLE = 0xFF545D68;
    private static final int COLOR_TEXT_READY = 0xFFF0F6FC;

    private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF buttonRect = new RectF();
    private final RectF glowRect = new RectF();

    private float density;
    private float scaledDensity;
    private float glowPadPx;
    private float cornerRadiusPx;

    private String labelText = "Start Render";
    private boolean isReady = false;
    private boolean isTouchDown = false;
    private boolean isAttached = false;

    private float readyFactor = 0f;
    private float pressFactor = 0f;
    private double animElapsedMs = 0.0;
    private long lastFrameMs = 0L;

    public RenderGlowButton(Context context) {
        super(context);
        init(context, null);
    }

    public RenderGlowButton(Context context, AttributeSet attrs) {
        super(context, attrs);
        init(context, attrs);
    }

    public RenderGlowButton(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context, attrs);
    }

    private void init(Context context, AttributeSet attrs) {
        density = getResources().getDisplayMetrics().density;
        scaledDensity = getResources().getDisplayMetrics().scaledDensity;
        glowPadPx = GLOW_PAD_DP * density;
        cornerRadiusPx = CORNER_RADIUS_DP * density;

        // Baca android:text langsung dari XML (mendukung @string/... EN/ID)
        if (attrs != null) {
            TypedArray a = context.obtainStyledAttributes(attrs, new int[]{android.R.attr.text});
            CharSequence xmlText = a.getText(0);
            if (xmlText != null && xmlText.length() > 0) {
                labelText = xmlText.toString();
            }
            a.recycle();
        }

        setClickable(true);
        setFocusable(true);

        glowPaint.setStyle(Paint.Style.STROKE);
        fillPaint.setStyle(Paint.Style.FILL);
        tintPaint.setStyle(Paint.Style.FILL);
        borderPaint.setStyle(Paint.Style.STROKE);

        textPaint.setTextSize(15f * scaledDensity);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            textPaint.setLetterSpacing(0.02f);
        }
    }

    public void setReady(boolean ready) {
        if (this.isReady != ready) {
            this.isReady = ready;
            if (ready && readyFactor < 0.01f) {
                animElapsedMs = 0.0; // Mulai napas mulus dari titik tenang
            }
            lastFrameMs = 0L;
            postInvalidateOnAnimation();
        }
    }

    public boolean isReady() {
        return isReady;
    }

    public void setText(CharSequence text) {
        this.labelText = (text != null) ? text.toString() : "";
        invalidate();
    }

    public void setText(int resId) {
        setText(getContext().getText(resId));
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int desiredHeight = Math.round((BUTTON_HEIGHT_DP + GLOW_PAD_DP * 2f) * density);
        int width = MeasureSpec.getSize(widthMeasureSpec);
        int height = resolveSize(desiredHeight, heightMeasureSpec);
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        buttonRect.set(glowPadPx, glowPadPx, w - glowPadPx, h - glowPadPx);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (buttonRect.width() <= 0 || buttonRect.height() <= 0) return;

        long now = SystemClock.uptimeMillis();
        float dt = 0f;
        if (lastFrameMs > 0L) {
            dt = Math.min((now - lastFrameMs) / 1000f, 0.05f);
        }
        lastFrameMs = now;

        // Interpolasi mulus untuk status ready & sentuhan
        float targetReady = isReady ? 1f : 0f;
        readyFactor = moveTowards(readyFactor, targetReady, dt * 3.8f);

        float targetPress = isTouchDown ? 1f : 0f;
        pressFactor = moveTowards(pressFactor, targetPress, dt * 11f);

        // Kurva napas organik (siklus penuh 4.0 detik tanpa patah)
        if (readyFactor > 0.001f) {
            animElapsedMs = (animElapsedMs + dt * 1000.0) % CYCLE_DURATION_MS;
        }

        double norm = animElapsedMs / CYCLE_DURATION_MS;
        double cosineWave = 0.5 - 0.5 * Math.cos(norm * Math.PI * 2.0);
        float breath = (float) Math.pow(cosineWave, 1.35);

        canvas.save();

        // Efek tekan fisik ringan (scale 0.985)
        if (pressFactor > 0.001f) {
            float scale = 1f - 0.015f * pressFactor;
            canvas.scale(scale, scale, buttonRect.centerX(), buttonRect.centerY());
        }

        // 1. Lapisan outer ambient glow lembut (GPU-friendly, bebas flicker)
        if (readyFactor > 0.01f) {
            float glowStrength = (0.20f + 0.80f * breath) * GLOW_INTENSITY * readyFactor;
            int r = Color.red(COLOR_ORANGE);
            int g = Color.green(COLOR_ORANGE);
            int b = Color.blue(COLOR_ORANGE);

            final int layers = 7;
            for (int i = layers; i >= 1; i--) {
                float frac = i / (float) layers;
                float expand = frac * (glowPadPx * 0.86f);
                float falloff = (1f - frac) * (1f - frac);
                int alpha = Math.round(falloff * 68f * glowStrength);
                if (alpha <= 0) continue;

                glowRect.set(
                        buttonRect.left - expand * 0.5f,
                        buttonRect.top - expand * 0.5f,
                        buttonRect.right + expand * 0.5f,
                        buttonRect.bottom + expand * 0.5f
                );
                glowPaint.setColor(Color.argb(alpha, r, g, b));
                glowPaint.setStrokeWidth(expand * 1.15f);
                canvas.drawRoundRect(
                        glowRect,
                        cornerRadiusPx + expand * 0.45f,
                        cornerRadiusPx + expand * 0.45f,
                        glowPaint
                );
            }
        }

        // 2. Latar dasar tombol + napas tint hangat tipis di dalam tombol
        fillPaint.setColor(lerpColor(COLOR_BG_IDLE, COLOR_BG_READY, readyFactor));
        canvas.drawRoundRect(buttonRect, cornerRadiusPx, cornerRadiusPx, fillPaint);

        if (readyFactor > 0.01f) {
            int innerAlpha = Math.round((8f + 16f * breath) * GLOW_INTENSITY * readyFactor);
            tintPaint.setColor(Color.argb(innerAlpha, 255, 107, 43));
            canvas.drawRoundRect(buttonRect, cornerRadiusPx, cornerRadiusPx, tintPaint);
        }

        if (pressFactor > 0.01f) {
            tintPaint.setColor(Color.argb(Math.round(22f * pressFactor), 255, 255, 255));
            canvas.drawRoundRect(buttonRect, cornerRadiusPx, cornerRadiusPx, tintPaint);
        }

        // 3. Border tajam yang ikut bernapas lembut saat Ready
        float strokeDp = 1.0f + 0.5f * readyFactor;
        borderPaint.setStrokeWidth(strokeDp * density);

        int readyBorderAlpha = Math.round((155f + 100f * breath * GLOW_INTENSITY));
        int readyBorderColor = Color.argb(
                Math.min(255, readyBorderAlpha),
                Color.red(COLOR_ORANGE),
                Color.green(COLOR_ORANGE),
                Color.blue(COLOR_ORANGE)
        );
        borderPaint.setColor(lerpColor(COLOR_BORDER_IDLE, readyBorderColor, readyFactor));
        canvas.drawRoundRect(buttonRect, cornerRadiusPx, cornerRadiusPx, borderPaint);

        // 4. Teks "Start Render" rata tengah
        textPaint.setColor(lerpColor(COLOR_TEXT_IDLE, COLOR_TEXT_READY, readyFactor));
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        float textY = buttonRect.centerY() - (fm.ascent + fm.descent) * 0.5f;
        canvas.drawText(labelText, buttonRect.centerX(), textY, textPaint);

        canvas.restore();

        // Lanjutkan loop hanya bila sedang aktif atau masih dalam transisi
        boolean needsNextFrame = isAttached && getWindowVisibility() == VISIBLE
                && (isReady || readyFactor > 0.001f || pressFactor > 0.001f);
        if (needsNextFrame) {
            postInvalidateOnAnimation();
        } else {
            lastFrameMs = 0L;
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return false;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (buttonRect.contains(event.getX(), event.getY())) {
                    isTouchDown = true;
                    lastFrameMs = 0L;
                    postInvalidateOnAnimation();
                    return true;
                }
                return false;

            case MotionEvent.ACTION_MOVE:
                boolean inside = buttonRect.contains(event.getX(), event.getY());
                if (isTouchDown != inside) {
                    isTouchDown = inside;
                    postInvalidateOnAnimation();
                }
                return true;

            case MotionEvent.ACTION_UP:
                boolean fireClick = isTouchDown && buttonRect.contains(event.getX(), event.getY());
                isTouchDown = false;
                postInvalidateOnAnimation();
                if (fireClick) {
                    performClick();
                }
                return true;

            case MotionEvent.ACTION_CANCEL:
                isTouchDown = false;
                postInvalidateOnAnimation();
                return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        isAttached = true;
        lastFrameMs = 0L;
        postInvalidateOnAnimation();
    }

    @Override
    protected void onDetachedFromWindow() {
        isAttached = false;
        lastFrameMs = 0L;
        super.onDetachedFromWindow();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        lastFrameMs = 0L;
        if (visibility == VISIBLE) {
            postInvalidateOnAnimation();
        }
    }

    private static float moveTowards(float current, float target, float maxDelta) {
        if (Math.abs(target - current) <= maxDelta) return target;
        return current + Math.signum(target - current) * maxDelta;
    }

    private static int lerpColor(int startColor, int endColor, float t) {
        float c = Math.max(0f, Math.min(1f, t));
        int a = Math.round(Color.alpha(startColor) + (Color.alpha(endColor) - Color.alpha(startColor)) * c);
        int r = Math.round(Color.red(startColor) + (Color.red(endColor) - Color.red(startColor)) * c);
        int g = Math.round(Color.green(startColor) + (Color.green(endColor) - Color.green(startColor)) * c);
        int b = Math.round(Color.blue(startColor) + (Color.blue(endColor) - Color.blue(startColor)) * c);
        return Color.argb(a, r, g, b);
    }
}
