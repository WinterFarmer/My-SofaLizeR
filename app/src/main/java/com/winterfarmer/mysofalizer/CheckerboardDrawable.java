package com.winterfarmer.mysofalizer;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * Lightweight custom Drawable rendering a subtle, low-opacity 45-degree diagonal
 * dark checkerboard pattern inside a rounded card so the floating pill button stands out.
 */
public class CheckerboardDrawable extends Drawable {

    private final Paint basePaint;
    private final Paint patternPaint;
    private final Paint vignettePaint;
    private final Paint borderPaint;
    private final float cornerRadiusPx;
    private final RectF rectF = new RectF();

    public CheckerboardDrawable(Context context) {
        float density = context.getResources().getDisplayMetrics().density;
        this.cornerRadiusPx = 14f * density;

        basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        basePaint.setColor(0xFF141920);

        int tilePx = Math.max(12, Math.round(14f * density));
        Bitmap tile = Bitmap.createBitmap(tilePx * 2, tilePx * 2, Bitmap.Config.ARGB_8888);
        Canvas tc = new Canvas(tile);
        tc.drawColor(Color.TRANSPARENT);

        Paint sqPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        // Subtle lowered opacity (~4.3%) so the + Add Your Movie pill floats more prominently
        sqPaint.setColor(0x0BFFFFFF);
        sqPaint.setMaskFilter(new BlurMaskFilter(2.0f * density, BlurMaskFilter.Blur.NORMAL));

        float pad = 1.2f * density;
        tc.drawRect(pad, pad, tilePx - pad, tilePx - pad, sqPaint);
        tc.drawRect(tilePx + pad, tilePx + pad, tilePx * 2 - pad, tilePx * 2 - pad, sqPaint);

        BitmapShader shader = new BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        Matrix matrix = new Matrix();
        matrix.setRotate(45f);
        shader.setLocalMatrix(matrix);

        patternPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        patternPaint.setShader(shader);

        vignettePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(1f * density);
        borderPaint.setColor(0xFF262C36);
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        super.onBoundsChange(bounds);
        rectF.set(bounds);
        float cx = bounds.exactCenterX();
        float cy = bounds.exactCenterY();
        float radius = Math.max(bounds.width(), bounds.height()) * 0.72f;
        if (radius > 0f) {
            vignettePaint.setShader(new RadialGradient(
                    cx, cy, radius,
                    new int[]{0x00141920, 0x88141920, 0xEB141920},
                    new float[]{0.2f, 0.7f, 1.0f},
                    Shader.TileMode.CLAMP
            ));
        }
    }

    @Override
    public void draw(Canvas canvas) {
        if (rectF.isEmpty()) return;
        float halfStroke = borderPaint.getStrokeWidth() / 2f;
        RectF inset = new RectF(
                rectF.left + halfStroke,
                rectF.top + halfStroke,
                rectF.right - halfStroke,
                rectF.bottom - halfStroke
        );
        canvas.drawRoundRect(inset, cornerRadiusPx, cornerRadiusPx, basePaint);
        canvas.drawRoundRect(inset, cornerRadiusPx, cornerRadiusPx, patternPaint);
        canvas.drawRoundRect(inset, cornerRadiusPx, cornerRadiusPx, vignettePaint);
        canvas.drawRoundRect(inset, cornerRadiusPx, cornerRadiusPx, borderPaint);
    }

    @Override
    public void setAlpha(int alpha) {
        basePaint.setAlpha(alpha);
        patternPaint.setAlpha(alpha);
        borderPaint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        patternPaint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    @SuppressWarnings("deprecation")
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
