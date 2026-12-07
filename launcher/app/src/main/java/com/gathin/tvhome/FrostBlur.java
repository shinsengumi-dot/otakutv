package com.gathin.tvhome;

/**
 * dock_frost: a separable box blur on ARGB pixels, run a few times so it approaches a Gaussian. It works on the
 * 160 px wide copy of the wallpaper, so three passes take well under a millisecond; scaled back up behind the dock
 * it reads as frosted glass. No Android types, so it is tested on the JVM.
 */
final class FrostBlur {
    private FrostBlur() { }

    /** Blurs {@code px} (w by h, ARGB) in place: {@code passes} times a box of {@code radius} each way. */
    static void blur(int[] px, int w, int h, int radius, int passes) {
        if (radius < 1 || passes < 1 || w < 1 || h < 1 || px.length < w * h) return;
        int[] tmp = new int[px.length];
        for (int p = 0; p < passes; p++) {
            box(px, tmp, w, h, radius, true);
            box(tmp, px, w, h, radius, false);
        }
    }

    /** One box pass along rows (horizontal) or columns, from {@code in} to {@code out}; edges repeat. */
    private static void box(int[] in, int[] out, int w, int h, int r, boolean horizontal) {
        int lines = horizontal ? h : w, len = horizontal ? w : h;
        int span = 2 * r + 1;
        for (int line = 0; line < lines; line++) {
            int a = 0, rd = 0, g = 0, b = 0;
            for (int i = -r; i <= r; i++) {
                int c = in[index(line, clamp(i, len), w, horizontal)];
                a += c >>> 24; rd += (c >> 16) & 0xFF; g += (c >> 8) & 0xFF; b += c & 0xFF;
            }
            for (int i = 0; i < len; i++) {
                out[index(line, i, w, horizontal)] = (a / span) << 24 | (rd / span) << 16 | (g / span) << 8 | (b / span);
                int add = in[index(line, clamp(i + r + 1, len), w, horizontal)];
                int sub = in[index(line, clamp(i - r, len), w, horizontal)];
                a += (add >>> 24) - (sub >>> 24);
                rd += ((add >> 16) & 0xFF) - ((sub >> 16) & 0xFF);
                g += ((add >> 8) & 0xFF) - ((sub >> 8) & 0xFF);
                b += (add & 0xFF) - (sub & 0xFF);
            }
        }
    }

    private static int index(int line, int i, int w, boolean horizontal) {
        return horizontal ? line * w + i : i * w + line;
    }

    private static int clamp(int i, int len) {
        return i < 0 ? 0 : i >= len ? len - 1 : i;
    }
}
