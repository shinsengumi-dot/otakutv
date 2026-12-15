package com.gathin.tvhome;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.view.View;

/**
 * glass_lens: the dock's frosted band as a still view under the grid, so the liquid lens can sit between the glass and
 * the tiles. DockDecoration renders the glass once per picture and size (as it does for dock_frost) and hands the
 * bitmap here with its place on screen; this view redraws only when one of them changes, never per focus frame.
 */
final class GlassBandView extends View {
    private Bitmap band;
    private int screenX, screenY;
    private float radius;
    private final int[] location = new int[2];
    private final RectF screenRect = new RectF();
    /** Told when the band moves or changes, so the lens can clip itself to it. */
    private Runnable onChange;

    GlassBandView(Context context) {
        super(context);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setWillNotDraw(false);
    }

    void setOnChange(Runnable listener) {
        onChange = listener;
    }

    /** The rendered glass and where its top left sits on screen; null hides the band. */
    void show(Bitmap glass, int x, int y, float cornerRadius) {
        if (glass == band && x == screenX && y == screenY) return;
        band = glass;
        screenX = x;
        screenY = y;
        radius = cornerRadius;
        if (glass == null) screenRect.setEmpty();
        else screenRect.set(x, y, x + glass.getWidth(), y + glass.getHeight());
        invalidate();
        if (onChange != null) onChange.run();
    }

    /** The band on screen (empty when there is none) and its corner radius. */
    RectF screenRect() {
        return screenRect;
    }

    float radius() {
        return radius;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (band == null) return;
        getLocationOnScreen(location);
        c.drawBitmap(band, screenX - location[0], screenY - location[1], null);
    }
}
