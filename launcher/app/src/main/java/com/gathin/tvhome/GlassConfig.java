package com.gathin.tvhome;

/**
 * Every glass parameter in one place, with the values measured on a Xiaomi Mi Box 3 (Mali-450, Android 9). The
 * constants are fixed; the colours are set by {@link ThemeManager} from config.json's glass_theme (dark by default).
 * Change a value here, rebuild, and dock, pills and highlight follow; nothing else needs touching.
 */
final class GlassConfig {
    private GlassConfig() { }

    // Frosted copy of the wallpaper (WallpaperPlayer.makeFrost): small, saturated, blurred once per picture.
    /** Width of the blurred copy in px; 160 at 1080p is about 56 KB and well under a millisecond of blur. */
    static final int FROST_WIDTH = 160;
    /** Box radius and passes of FrostBlur: 3 passes of radius 3 at 1/12 scale read as a ~36 px Gaussian at 1080p. */
    static final int FROST_RADIUS = 3, FROST_PASSES = 3;
    /** Saturation of the copy: blur greys colours, the glass keeps them vivid. */
    static final float FROST_SATURATION = 1.35f;

    // glass_jelly (Jelly): the focus highlight's stretch along its move.
    /** The largest stretch, as a fraction of the highlight's size. */
    static final float JELLY_MAX = 0.30f;
    /** The speed, in dp per second, that gives the largest stretch. */
    static final float JELLY_FULL_SPEED_DP = 1600f;

    // glass_lens (LiquidLensView, LensBend): the clear lens around the focused app.
    /** Width of the lens's clear copy of the wallpaper in px (software, made once per picture). */
    static final int LENS_SOURCE_WIDTH = 640;
    /** Mesh cells across and down the screen; 48 x 27 is a 40 px cell at 1080p. */
    static final int LENS_MESH_W = 48, LENS_MESH_H = 27;
    /** How far the lens reaches past the focus highlight, and its corner radius, in dp. */
    static final float LENS_MARGIN_DP = 24f, LENS_CORNER_DP = 36f;
    /** Magnification at the centre (0.10 = 10 %), width of the bent rim (fraction of the lens) and its extra bend. */
    static final float LENS_MAGNIFY = 0.12f, LENS_BEVEL = 0.32f, LENS_RIM_BEND = 0.12f;
    /**
     * Red bends this much more and blue this much less than green, in three mesh passes. 0.012 cost 25-28 % janky
     * frames on the Mali-450 (one pass: 3-8 %), so it is off and the rim carries a drawn fringe instead.
     */
    static final float LENS_DISPERSION = 0f;
    /** The drawn dispersion: a red line just outside the rim and a blue one just inside, this far apart in dp. */
    static final int LENS_FRINGE_RED = 0x59FF5A4A, LENS_FRINGE_BLUE = 0x594A8CFF;
    static final float LENS_FRINGE_DP = 1.25f;
    /** A faint white over the lens, and its rim, lit at the top. */
    static final int LENS_VEIL = 0x14FFFFFF, LENS_RIM_TOP = 0xB3FFFFFF, LENS_RIM_BOTTOM = 0x2EFFFFFF;
    static final float LENS_RIM_DP = 1.5f;
    /** The lens fades out as a new picture starts to slide in and back in with it, in ms. */
    static final long LENS_FADE_OUT_MS = 150, LENS_FADE_IN_MS = 260;

    // Colours, from ThemeManager (ARGB). Dock band: veil top and bottom, lit edge top and bottom, tint over the blur.
    static int bandVeilTop = 0x2EFFFFFF, bandVeilBottom = 0x0AFFFFFF;
    static int bandEdgeTop = 0x8CFFFFFF, bandEdgeBottom = 0x1AFFFFFF;
    static int bandTint = 0;
    // Top bar pills at rest.
    static int pillVeilTop = 0x38FFFFFF, pillVeilBottom = 0x14FFFFFF;
    static int pillEdgeTop = 0x99FFFFFF, pillEdgeBottom = 0x26FFFFFF;
    static int pillTint = 0;
}
