package com.gathin.tvhome;

/** glass_jelly: how much the focus highlight stretches for a spring speed. No Android types, so it is tested on the JVM. */
final class Jelly {
    /** The largest stretch, as a fraction of the highlight's size. */
    static final float MAX = GlassConfig.JELLY_MAX;
    /** The speed, in dp per second, that gives the largest stretch. */
    static final float FULL_SPEED_DP = GlassConfig.JELLY_FULL_SPEED_DP;

    private Jelly() { }

    /** 0 at rest, rising with the speed in either direction, capped at {@link #MAX}. */
    static float stretch(float velocityPx, float density) {
        if (density <= 0f || Float.isNaN(velocityPx)) return 0f;
        float speedDp = Math.abs(velocityPx) / density;
        return Math.min(MAX, MAX * speedDp / FULL_SPEED_DP);
    }
}
