package com.gathin.tvhome;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/**
 * glass_lens: Liquid Glass's lens around the focused app, between the frosted band and the tiles. Inside a rounded lens
 * that follows the focus highlight, the wallpaper is clear instead of frosted, magnified at the centre and bent at the
 * rim, with the red and blue channels pulled slightly apart (dispersion). The Mali-450 has no fragment highp, so the
 * bend is computed per vertex on a mesh (drawBitmapMesh), not per pixel in a shader. Only this view redraws per frame.
 */
@SuppressLint("ViewConstructor")   // built in code only (MainActivity), never inflated
final class LiquidLensView extends View {
    private static final int MW = GlassConfig.LENS_MESH_W, MH = GlassConfig.LENS_MESH_H;
    private Bitmap src;
    private final GlassBandView band;
    private final RectF lens = new RectF(), local = new RectF(), clip = new RectF();
    private final float[] verts = new float[(MW + 1) * (MH + 1) * 2];
    private final Path shape = new Path();
    private final Paint mesh = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint red = channel(1, 0, 0), green = channel(0, 1, 0), blue = channel(0, 0, 1);
    private final Paint veil = new Paint(Paint.ANTI_ALIAS_FLAG), rim = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fringe = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF fringeRect = new RectF();
    private final int[] location = new int[2];
    private final float density;

    LiquidLensView(Context context, GlassBandView band) {
        super(context);
        this.band = band;
        density = context.getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        veil.setColor(GlassConfig.LENS_VEIL);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(GlassConfig.LENS_RIM_DP * density);
        fringe.setStyle(Paint.Style.STROKE);
        fringe.setStrokeWidth(density);
        PorterDuffXfermode add = new PorterDuffXfermode(PorterDuff.Mode.ADD);
        green.setXfermode(add);
        blue.setXfermode(add);
    }

    private float rimTop = Float.NaN, rimBottom = Float.NaN;

    private static Paint channel(float r, float g, float b) {
        Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
        p.setColorFilter(new ColorMatrixColorFilter(new ColorMatrix(new float[]{
                r, 0, 0, 0, 0, 0, g, 0, 0, 0, 0, 0, b, 0, 0, 0, 0, 0, 1, 0})));
        return p;
    }

    /** Fades the lens out and in around a picture change; multiplied with the highlight's own alpha. */
    private float fade = 1f;
    private float followAlpha = 1f;
    private android.animation.ValueAnimator fader;

    /**
     * The clear, sharp picture the lens shows (a software copy of the wallpaper). Null fades the lens out and keeps the
     * old picture until it is gone; a picture fades it back in.
     */
    void setSource(Bitmap picture) {
        if (picture != null) src = picture;
        fadeTo(picture == null ? 0f : 1f, picture == null ? GlassConfig.LENS_FADE_OUT_MS : GlassConfig.LENS_FADE_IN_MS);
    }

    private void fadeTo(float target, long ms) {
        if (fader != null) fader.cancel();
        if (src == null || ms <= 0) {
            fade = target;
            applyAlpha();
            return;
        }
        fader = android.animation.ValueAnimator.ofFloat(fade, target).setDuration(ms);
        fader.addUpdateListener(a -> {
            fade = (float) a.getAnimatedValue();
            applyAlpha();
        });
        fader.start();
    }

    /** The highlight's alpha; the lens shows as much of itself as the highlight does, times the picture fade. */
    void follow(float highlightAlpha) {
        followAlpha = highlightAlpha;
        applyAlpha();
    }

    private void applyAlpha() {
        setAlpha(followAlpha * fade);
    }

    /** Alpha is applied to each draw (mesh, veil, rim) instead of through an offscreen layer the size of the screen. */
    @Override
    public boolean hasOverlappingRendering() {
        return false;
    }

    /** The focus highlight's rectangle on screen; the lens is that plus GlassConfig.LENS_MARGIN_DP all round. */
    void setLens(float left, float top, float right, float bottom) {
        float m = GlassConfig.LENS_MARGIN_DP * density;
        lens.set(left - m, top - m, right + m, bottom + m);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        RectF bandRect = band.screenRect();
        if (src == null || lens.isEmpty() || bandRect.isEmpty() || getWidth() == 0) return;
        getLocationOnScreen(location);
        local.set(lens);
        local.offset(-location[0], -location[1]);
        clip.set(bandRect);
        clip.offset(-location[0], -location[1]);
        if (!clip.intersect(local)) return;
        float radius = Math.min(local.height() / 2f, GlassConfig.LENS_CORNER_DP * density);
        shape.rewind();
        shape.addRoundRect(local, radius, radius, Path.Direction.CW);
        c.save();
        c.clipRect(clip);
        c.clipPath(shape);
        float w = getWidth(), h = getHeight();
        if (GlassConfig.LENS_DISPERSION > 0f) {
            // Red bent a little more, blue a little less: three channel passes added together.
            bend(w, h, 1f + GlassConfig.LENS_DISPERSION);
            c.drawBitmapMesh(src, MW, MH, verts, 0, null, 0, red);
            bend(w, h, 1f);
            c.drawBitmapMesh(src, MW, MH, verts, 0, null, 0, green);
            bend(w, h, 1f - GlassConfig.LENS_DISPERSION);
            c.drawBitmapMesh(src, MW, MH, verts, 0, null, 0, blue);
        } else {
            bend(w, h, 1f);
            c.drawBitmapMesh(src, MW, MH, verts, 0, null, 0, mesh);
        }
        c.drawRect(local, veil);
        c.restore();
        if (local.top != rimTop || local.bottom != rimBottom) {
            rim.setShader(new LinearGradient(0, local.top, 0, local.bottom, GlassConfig.LENS_RIM_TOP,
                    GlassConfig.LENS_RIM_BOTTOM, Shader.TileMode.CLAMP));
            rimTop = local.top;
            rimBottom = local.bottom;
        }
        c.drawRoundRect(local, radius, radius, rim);
        if (GlassConfig.LENS_DISPERSION == 0f) {
            // Dispersion drawn instead of computed: red just outside the rim, blue just inside.
            float d = GlassConfig.LENS_FRINGE_DP * density;
            fringe.setColor(GlassConfig.LENS_FRINGE_RED);
            fringeRect.set(local);
            fringeRect.inset(-d, -d);
            c.drawRoundRect(fringeRect, radius + d, radius + d, fringe);
            fringe.setColor(GlassConfig.LENS_FRINGE_BLUE);
            fringeRect.set(local);
            fringeRect.inset(d, d);
            c.drawRoundRect(fringeRect, radius - d, radius - d, fringe);
        }
    }

    /**
     * Destination of every mesh vertex: outside the lens, where the picture is; inside, pushed away from the centre by
     * LensBend, which magnifies the middle and bends the rim like a thick drop. {@code strength} scales the bend.
     */
    private void bend(float w, float h, float strength) {
        float cx = local.centerX(), cy = local.centerY(), hw = local.width() / 2f, hh = local.height() / 2f;
        int i = 0;
        for (int y = 0; y <= MH; y++) {
            for (int x = 0; x <= MW; x++) {
                float px = w * x / MW, py = h * y / MH;
                float f = LensBend.factor((px - cx) / hw, (py - cy) / hh, strength);
                verts[i++] = cx + (px - cx) * f;
                verts[i++] = cy + (py - cy) * f;
            }
        }
    }
}
