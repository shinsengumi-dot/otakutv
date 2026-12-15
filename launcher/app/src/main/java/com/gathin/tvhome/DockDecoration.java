package com.gathin.tvhome;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

/** Draws the tvOS style lighter band behind the first (dock) row and adds a gap below it. */
public class DockDecoration extends RecyclerView.ItemDecoration {

    private final int dockSize;
    private final float density;
    private final Paint band = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    /** Extra band below the tiles for their names (always_show_names), in px. */
    private final float namesRoom;
    /** Light glass like the top bar's pills (config.xml dock_glass): a white tint that fades downwards. */
    private final boolean lightGlass;
    /** Padding all round the tiles equal to the gap between them (config.xml dock_even_padding). */
    private final boolean evenPadding;
    /** The band's top and bottom the glass gradient was made for; it is remade when they move. */
    private float shaderTop = Float.NaN, shaderBottom = Float.NaN;
    /** Draw the band and its edge (config.xml dock_band); false leaves the tiles floating on the wallpaper. */
    private final boolean bandVisible;
    /** single_row: the tiles after the dock share its row, so they take the same offsets to stay level with it. */
    private final boolean singleRow;
    /** dock_band_all: in a single row, the band runs behind every app instead of the dock apps only. */
    private final boolean bandAll;
    /** dock_frost: the blurred wallpaper behind the band, its veil and its lit top edge; null draws the plain band. */
    private Bitmap frost;
    private final Paint frostPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint veil = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint litEdge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix frostMatrix = new Matrix();
    private final int[] location = new int[2];
    /** The finished glass (blur, veil and lit edge) for one band size and one frost, drawn as a single bitmap per frame. */
    private Bitmap composed;
    private Bitmap composedFrom;
    private final RectF composedRect = new RectF();
    private int composedX = Integer.MIN_VALUE, composedY = Integer.MIN_VALUE;
    /** The band's place in the last frame, and when it last moved: a moving band reuses the glass it has. */
    private final RectF lastSeen = new RectF();
    private int lastSeenX, lastSeenY;
    private long lastMoveAt;
    private static final long SETTLE_MS = 200;

    /**
     * @param translucent the cinematic shelf's band: the artwork and the glow show through it.
     * @param names       the dock tiles show their names, so the band reaches down over them.
     * @param opacity     the plain band's opacity in percent (dock_opacity), so a wallpaper can show through it.
     * @param lightGlass  a light frosted band like the pills, for a sky or wallpaper behind it.
     * @param evenPadding the band's padding is the gap between the tiles on all four sides (dock_even_padding).
     * @param bandVisible false skips the band and its edge, so the tiles float on the wallpaper (dock_band).
     * @param singleRow   every app sits in the dock's row (single_row); the band covers the dock apps only, unless bandAll.
     * @param bandAll     with singleRow, the band runs behind every app in the row (dock_band_all).
     */
    DockDecoration(int dockSize, float density, boolean translucent, boolean names, int opacity, boolean lightGlass,
                   boolean evenPadding, boolean bandVisible, boolean singleRow, boolean bandAll) {
        this.dockSize = dockSize;
        this.singleRow = singleRow;
        this.bandAll = singleRow && bandAll;
        this.density = density;
        this.namesRoom = names ? 22 * density : 0;
        this.lightGlass = lightGlass;
        this.evenPadding = evenPadding;
        this.bandVisible = bandVisible;
        band.setColor(translucent ? 0x8C121014 : (Math.round(opacity * 2.55f) << 24) | 0x141416);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(density);
        edge.setColor(lightGlass ? 0x38FFFFFF : translucent ? 0x26FFFFFF : 0x1FFFFFFF);
    }

    /** dock_frost: the wallpaper's blurred copy (WallpaperPlayer), or null when there is no picture. */
    /** glass_lens: where the rendered glass goes instead of the grid's canvas; null draws it here. */
    private GlassBandView sink;

    void setSink(GlassBandView band) {
        sink = band;
    }

    void setFrost(Bitmap blurred) {
        frost = blurred;
        frostPaint.setShader(blurred == null ? null
                : new BitmapShader(blurred, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        if (blurred == null) composed = null;   // dropped, not recycled: a display list may still draw it
    }

    /** Concentric corners: the band's radius is the tiles' radius plus the band's padding around them. */
    static float radiusPx(float tileRadiusPx, float paddingPx) {
        return tileRadiusPx + paddingPx;
    }

    /**
     * The band's padding on every side for dock_even_padding: the gap between two dock tiles (a cell minus its tile, as
     * AppAdapter.tileWidthPx lays them out), capped by the room the grid leaves at its edges.
     */
    static float evenPaddingPx(int innerWidthPx, int columns, int tileWidthPx, float roomPx) {
        float gap = columns > 0 ? innerWidthPx / (float) columns - tileWidthPx : 0f;
        return Math.max(0f, Math.min(gap, roomPx));
    }

    @Override
    public void getItemOffsets(@NonNull Rect outRect, @NonNull View view, @NonNull RecyclerView parent,
                               @NonNull RecyclerView.State state) {
        int pos = parent.getChildAdapterPosition(view);
        if (pos >= 0 && (singleRow || pos < dockSize)) {
            outRect.top = (int) (6 * density);
            outRect.bottom = (int) (12 * density);
        }
    }

    @Override
    public void onDraw(@NonNull Canvas c, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
        if (!bandVisible) return;
        boolean any = false;
        int cardWidth = 0;
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            int pos = parent.getChildAdapterPosition(child);
            if (pos < 0 || (!bandAll && pos >= dockSize)) continue;
            RecyclerView.ViewHolder vh = parent.getChildViewHolder(child);
            View card = vh instanceof AppAdapter.Holder ? ((AppAdapter.Holder) vh).card : child.findViewById(R.id.card);
            // single_row: the App library is a tile of the row (AppAdapter.libraryTile), inside the band like an app.
            if (card == null && singleRow) card = child.findViewById(R.id.btnLibrary);
            if (card == null) continue;
            float l = child.getLeft() + card.getLeft();
            float t = child.getTop() + card.getTop() + child.getTranslationY();
            float r = l + card.getWidth();
            float b = t + card.getHeight();
            cardWidth = card.getWidth();
            if (!any) {
                rect.set(l, t, r, b);
                any = true;
            } else {
                rect.union(l, t, r, b);
            }
        }
        if (!any) return;
        float pad = 14 * density;
        // The band can only draw inside the grid, and the first and last dock tiles sit 12dp in from its
        // edges: a full 14dp at the sides sliced the rounded ends flat (#454). Keep the sides, with the
        // 1dp edge line, inside the grid; the top and bottom have room.
        // 22dp at the sides (the grid's 10dp padding makes room): a focused first or last tile grows about 7dp
        // outwards and still keeps about the band's top margin from its rounded end.
        float sidePad = 22 * density;
        float side = Math.max(0f, Math.min(sidePad, Math.min(rect.left, parent.getWidth() - rect.right) - density));
        float radius = AppAdapter.cornerRadius(cardWidth, density);
        if (evenPadding) {
            // The same padding on all four sides, so the band's corners are concentric with the tiles' everywhere.
            int inner = parent.getWidth() - parent.getPaddingLeft() - parent.getPaddingRight();
            // A single row's tiles can run off the screen, so only its top limits the padding; its ends are clamped below.
            float room = (singleRow ? rect.top : Math.min(rect.top, Math.min(rect.left, parent.getWidth() - rect.right))) - density;
            float even = evenPaddingPx(inner, dockSize, cardWidth, room);
            rect.inset(-even, -even);
            radius = radiusPx(radius, even);
        } else {
            // dock_even_padding off: the band as before, with its fixed 26 dp corners.
            rect.inset(singleRow ? -sidePad : -side, -pad);
            radius = 26 * density;
        }
        if (singleRow) {
            // Tiles past the screen's edge: the band stops at the grid's edge with its rounded end instead of being
            // sliced square there.
            rect.left = Math.max(rect.left, density);
            rect.right = Math.min(rect.right, parent.getWidth() - density);
        }
        rect.bottom += namesRoom;
        if (lightGlass && (rect.top != shaderTop || rect.bottom != shaderBottom)) {
            // The pills' glass (pill_bg: white, 18% fading to 8%), a little fainter over this much larger area.
            band.setShader(new LinearGradient(0, rect.top, 0, rect.bottom, 0x24FFFFFF, 0x0DFFFFFF,
                    Shader.TileMode.CLAMP));
            shaderTop = rect.top;
            shaderBottom = rect.bottom;
        }
        if (frost == null && sink != null) sink.show(null, 0, 0, 0f);   // no picture: no glass, no lens
        if (frost != null) {
            drawFrost(c, parent, radius);
            return;
        }
        c.drawRoundRect(rect, radius, radius, band);
        c.drawRoundRect(rect, radius, radius, edge);
    }

    /**
     * Frosted glass: the blurred wallpaper under the band, mapped so each pixel sits over the spot of the picture it
     * came from, then a white veil that fades downwards and a rim lit from the top. One shader on one round rect: no
     * clip path and no per-frame blur, which a Mali-450 could not afford.
     */
    private void drawFrost(Canvas c, RecyclerView parent, float radius) {
        parent.getLocationOnScreen(location);
        boolean sameGlass = composed != null && composedFrom == frost
                && composed.getWidth() == Math.max(1, Math.round(rect.width()))
                && composed.getHeight() == Math.max(1, Math.round(rect.height()));
        boolean samePlace = composedRect.equals(rect) && composedX == location[0] && composedY == location[1];
        if (!sameGlass) {
            compose(parent, radius);
        } else if (!samePlace) {
            // The band is moving (the grid scrolls): rendering the glass every frame cost 80 % of the frames on a
            // Mali-450. Slide the glass it has along, and render it once for the new place after it has settled.
            long now = android.os.SystemClock.uptimeMillis();
            if (!lastSeen.equals(rect) || lastSeenX != location[0] || lastSeenY != location[1]) {
                lastMoveAt = now;
                lastSeen.set(rect);
                lastSeenX = location[0];
                lastSeenY = location[1];
            }
            if (now - lastMoveAt >= SETTLE_MS) compose(parent, radius);
            else parent.postInvalidateDelayed(SETTLE_MS + 20);
        }
        if (sink != null) {
            // glass_lens: the band lives in its own still view under the grid, with the lens between it and the tiles.
            sink.show(composed, location[0] + Math.round(rect.left), location[1] + Math.round(rect.top), radius);
            return;
        }
        if (composed != null) c.drawBitmap(composed, rect.left, rect.top, null);
    }

    /**
     * Renders the glass once into a bitmap the size of the band: the blurred picture mapped to its place on screen,
     * the veil and the lit edge. Focus moves redraw the grid every frame, and three antialiased shader layers over
     * the whole band cost a Mali-450 a third of its frames; one bitmap costs what the plain band did.
     */
    private void compose(RecyclerView parent, float radius) {
        int w = Math.max(1, Math.round(rect.width())), h = Math.max(1, Math.round(rect.height()));
        Bitmap out;
        try {
            out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        } catch (OutOfMemoryError e) {
            composed = null;
            return;
        }
        Canvas g = new Canvas(out);
        View screen = parent.getRootView();
        RectF local = new RectF(0, 0, w, h);
        frostMatrix.setScale(screen.getWidth() / (float) frost.getWidth(), screen.getHeight() / (float) frost.getHeight());
        frostMatrix.postTranslate(-location[0] - rect.left, -location[1] - rect.top);
        frostPaint.getShader().setLocalMatrix(frostMatrix);
        g.drawRoundRect(local, radius, radius, frostPaint);
        if (GlassConfig.bandTint != 0) {
            veil.setShader(null);
            veil.setColor(GlassConfig.bandTint);
            g.drawRoundRect(local, radius, radius, veil);
        }
        veil.setShader(new LinearGradient(0, 0, 0, h, GlassConfig.bandVeilTop, GlassConfig.bandVeilBottom,
                Shader.TileMode.CLAMP));
        g.drawRoundRect(local, radius, radius, veil);
        float inset = 0.75f * density;
        RectF edgeRect = new RectF(inset, inset, w - inset, h - inset);
        litEdge.setShader(new LinearGradient(0, 0, 0, h, GlassConfig.bandEdgeTop, GlassConfig.bandEdgeBottom,
                Shader.TileMode.CLAMP));
        litEdge.setStyle(Paint.Style.STROKE);
        litEdge.setStrokeWidth(1.25f * density);
        g.drawRoundRect(edgeRect, radius - inset, radius - inset, litEdge);
        composed = out;
        composedFrom = frost;
        composedRect.set(rect);
        composedX = location[0];
        composedY = location[1];
    }
}
