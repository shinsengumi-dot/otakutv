package com.gathin.tvhome;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import org.junit.Test;

public class FrostBlurTest {

    @Test
    public void aFlatColourStaysTheSame() {
        int[] px = new int[16 * 9];
        Arrays.fill(px, 0xFF336699);
        FrostBlur.blur(px, 16, 9, 3, 3);
        for (int c : px) assertEquals(0xFF336699, c);
    }

    @Test
    public void aHardEdgeBecomesAGradient() {
        int w = 20, h = 4;
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) px[y * w + x] = x < w / 2 ? 0xFF000000 : 0xFFFFFFFF;
        FrostBlur.blur(px, w, h, 2, 2);
        int left = px[w / 2 - 1] & 0xFF, right = px[w / 2] & 0xFF;
        assertTrue("the dark side of the edge lightens", left > 0 && left < 255);
        assertTrue("the light side of the edge darkens", right > 0 && right < 255);
        assertTrue("it still rises from left to right", (px[0] & 0xFF) <= left && left <= right && right <= (px[w - 1] & 0xFF));
    }

    @Test
    public void nothingHappensWithoutARadiusOrPasses() {
        int[] px = {0xFF000000, 0xFFFFFFFF, 0xFF000000, 0xFFFFFFFF};
        int[] before = px.clone();
        FrostBlur.blur(px, 2, 2, 0, 3);
        FrostBlur.blur(px, 2, 2, 3, 0);
        assertArrayEquals(before, px);
    }

    @Test
    public void alphaIsAveragedToo() {
        int[] px = {0x00FFFFFF, 0xFFFFFFFF};
        FrostBlur.blur(px, 2, 1, 1, 1);
        int a = px[0] >>> 24;
        assertTrue(a > 0 && a < 255);
    }
}
