package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class LensBendTest {

    @Test
    public void outsideAndOnTheEdgeThePictureIsUntouched() {
        assertEquals(1f, LensBend.factor(1.2f, 0f, 1f), 0f);
        assertEquals(1f, LensBend.factor(0f, -1f, 1f), 1e-4f);
        assertEquals(1f, LensBend.factor(0.95f, 0.95f, 1f), 0f);   // beyond the squircle's corner
    }

    @Test
    public void theCentreIsMagnified() {
        assertEquals(1f + GlassConfig.LENS_MAGNIFY, LensBend.factor(0f, 0f, 1f), 1e-5f);
    }

    @Test
    public void theRimBendsHarderThanTheMagnificationAlone() {
        float r = 1f - GlassConfig.LENS_BEVEL / 2f;   // middle of the rim band, on the u axis
        float magnifyOnly = 1f + GlassConfig.LENS_MAGNIFY * (1f - r * r);
        assertTrue(LensBend.factor(r, 0f, 1f) > magnifyOnly);
    }

    @Test
    public void strengthScalesTheBend() {
        float full = LensBend.factor(0.3f, 0.2f, 1f) - 1f, half = LensBend.factor(0.3f, 0.2f, 0.5f) - 1f;
        assertEquals(full / 2f, half, 1e-5f);
    }
}
