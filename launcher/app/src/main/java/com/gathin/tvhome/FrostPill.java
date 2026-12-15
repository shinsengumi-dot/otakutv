package com.gathin.tvhome;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;

/**
 * dock_frost on the top bar's pills: at rest a pill is frosted glass over the picture behind it (the same blurred
 * copy the dock uses), with a veil and an edge lit from the top. Focused or activated it hands over to its original
 * background (pill_bg), so the solid white focus stays as visible as before. A pill only redraws when its state or
 * the picture changes, so the shader costs nothing per frame.
 */
final class FrostPill extends Drawable {
    private final Drawable original;
    private final View host;
    private final float density;
    private Bitmap frost;
    private final Paint frostPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint veil = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix matrix = new Matrix();
    private final RectF rect = new RectF();
    private final int[] location = new int[2];

    FrostPill(Drawable original, View host, float density) {
        this.original = original;
        this.host = host;
        this.density = density;
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(1.25f * density);
    }

    /** Puts the frost on {@code view}'s background, keeping that background for the focused state. */
    static FrostPill wrap(View view, float density) {
        Drawable bg = view == null ? null : view.getBackground();
        if (bg == null || bg instanceof FrostPill) return bg instanceof FrostPill ? (FrostPill) bg : null;
        FrostPill pill = new FrostPill(bg, view, density);
        view.setBackground(pill);
        return pill;
    }

    void setFrost(Bitmap blurred) {
        frost = blurred;
        frostPaint.setShader(blurred == null ? null
                : new BitmapShader(blurred, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        invalidateSelf();
    }

    private boolean highlighted() {
        for (int s : getState()) {
            if (s == android.R.attr.state_focused || s == android.R.attr.state_activated) return true;
        }
        return false;
    }

    @Override
    public void draw(Canvas canvas) {
        if (frost == null || highlighted()) {
            original.draw(canvas);
            return;
        }
        Rect b = getBounds();
        rect.set(b);
        float radius = Math.min(21f * density, rect.height() / 2f);
        View screen = host.getRootView();
        host.getLocationOnScreen(location);
        matrix.setScale(screen.getWidth() / (float) frost.getWidth(), screen.getHeight() / (float) frost.getHeight());
        matrix.postTranslate(-location[0] + b.left, -location[1] + b.top);
        frostPaint.getShader().setLocalMatrix(matrix);
        canvas.drawRoundRect(rect, radius, radius, frostPaint);
        if (GlassConfig.pillTint != 0) {
            veil.setShader(null);
            veil.setColor(GlassConfig.pillTint);
            canvas.drawRoundRect(rect, radius, radius, veil);
        }
        veil.setShader(new LinearGradient(0, rect.top, 0, rect.bottom, GlassConfig.pillVeilTop, GlassConfig.pillVeilBottom,
                Shader.TileMode.CLAMP));
        canvas.drawRoundRect(rect, radius, radius, veil);
        float inset = 0.75f * density;
        rect.inset(inset, inset);
        edge.setShader(new LinearGradient(0, rect.top, 0, rect.bottom, GlassConfig.pillEdgeTop, GlassConfig.pillEdgeBottom,
                Shader.TileMode.CLAMP));
        canvas.drawRoundRect(rect, radius - inset, radius - inset, edge);
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        original.setBounds(bounds);
    }

    @Override
    public boolean isStateful() {
        return true;
    }

    @Override
    protected boolean onStateChange(int[] state) {
        original.setState(state);
        invalidateSelf();
        return true;
    }

    @Override
    public void setAlpha(int alpha) {
        original.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        original.setColorFilter(colorFilter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    @Override
    public boolean getPadding(Rect padding) {
        return original.getPadding(padding);
    }
}
