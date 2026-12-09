package com.gathin.tvhome;

/**
 * glass_theme: light or dark glass. Light lays more white over the blur, for dark pictures and a brighter look; dark
 * (the default) keeps the white veil faint and adds a smoked tint, so bright pictures do not wash the dock out and the
 * tiles stand forward. It only sets GlassConfig's colours, read when the glass is next rendered.
 */
final class ThemeManager {
    static final String LIGHT = "light", DARK = "dark";

    private ThemeManager() { }

    /** A known theme name, or dark. */
    static String normalize(String name) {
        return LIGHT.equals(name) ? LIGHT : DARK;
    }

    static void apply(String theme) {
        if (LIGHT.equals(theme)) {
            GlassConfig.bandVeilTop = 0x52FFFFFF;
            GlassConfig.bandVeilBottom = 0x24FFFFFF;
            GlassConfig.bandEdgeTop = 0xB3FFFFFF;
            GlassConfig.bandEdgeBottom = 0x33FFFFFF;
            GlassConfig.bandTint = 0;
            GlassConfig.pillVeilTop = 0x5CFFFFFF;
            GlassConfig.pillVeilBottom = 0x2EFFFFFF;
            GlassConfig.pillEdgeTop = 0xCCFFFFFF;
            GlassConfig.pillEdgeBottom = 0x40FFFFFF;
            GlassConfig.pillTint = 0;
        } else {
            GlassConfig.bandVeilTop = 0x2EFFFFFF;
            GlassConfig.bandVeilBottom = 0x0AFFFFFF;
            GlassConfig.bandEdgeTop = 0x8CFFFFFF;
            GlassConfig.bandEdgeBottom = 0x1AFFFFFF;
            GlassConfig.bandTint = 0x2E000000;
            GlassConfig.pillVeilTop = 0x38FFFFFF;
            GlassConfig.pillVeilBottom = 0x14FFFFFF;
            GlassConfig.pillEdgeTop = 0x99FFFFFF;
            GlassConfig.pillEdgeBottom = 0x26FFFFFF;
            GlassConfig.pillTint = 0x26000000;
        }
    }
}
