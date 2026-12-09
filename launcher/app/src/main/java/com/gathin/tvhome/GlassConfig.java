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

    // Colours, from ThemeManager (ARGB). Dock band: veil top and bottom, lit edge top and bottom, tint over the blur.
    static int bandVeilTop = 0x2EFFFFFF, bandVeilBottom = 0x0AFFFFFF;
    static int bandEdgeTop = 0x8CFFFFFF, bandEdgeBottom = 0x1AFFFFFF;
    static int bandTint = 0;
    // Top bar pills at rest.
    static int pillVeilTop = 0x38FFFFFF, pillVeilBottom = 0x14FFFFFF;
    static int pillEdgeTop = 0x99FFFFFF, pillEdgeBottom = 0x26FFFFFF;
    static int pillTint = 0;
}
