package com.gathin.tvhome;

/**
 * glass_lens: how far the lens pushes a point away from its centre. u and v are the point's position in the lens,
 * -1 to 1 on each axis; the lens edge is a squircle (|u|^4 + |v|^4 = 1), like a rounded rectangle. Inside, the centre
 * is magnified by GlassConfig.LENS_MAGNIFY, and a band GlassConfig.LENS_BEVEL wide inside the edge bends harder, as
 * the thick rim of a drop does; at the edge and outside the factor is exactly 1, so the picture joins up.
 * No Android types, so it is tested on the JVM.
 */
final class LensBend {
    private LensBend() { }

    static float factor(float u, float v, float strength) {
        float u2 = u * u, v2 = v * v;
        float r4 = u2 * u2 + v2 * v2;
        if (!(r4 < 1f)) return 1f;
        float r = (float) Math.sqrt(Math.sqrt(r4));
        float magnify = GlassConfig.LENS_MAGNIFY * (1f - r * r);
        float bevel = GlassConfig.LENS_BEVEL;
        float rim = 0f;
        if (bevel > 0f && r > 1f - bevel) {
            float t = (r - (1f - bevel)) / bevel;            // 0 where the rim starts, 1 at the edge
            rim = GlassConfig.LENS_RIM_BEND * (float) Math.sin(Math.PI * t);
        }
        return 1f + strength * (magnify + rim);
    }
}
