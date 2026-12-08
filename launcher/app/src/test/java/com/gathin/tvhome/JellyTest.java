package com.gathin.tvhome;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class JellyTest {

    @Test
    public void atRestNothingStretches() {
        assertEquals(0f, Jelly.stretch(0f, 2f), 0f);
    }

    @Test
    public void bothDirectionsStretchTheSame() {
        assertEquals(Jelly.stretch(1500f, 2f), Jelly.stretch(-1500f, 2f), 0f);
    }

    @Test
    public void fasterStretchesMoreUpToTheCap() {
        assertTrue(Jelly.stretch(2000f, 2f) > Jelly.stretch(1000f, 2f));
        assertEquals(Jelly.MAX, Jelly.stretch(1_000_000f, 2f), 0f);
    }

    @Test
    public void aBadDensityOrSpeedGivesNoStretch() {
        assertEquals(0f, Jelly.stretch(1000f, 0f), 0f);
        assertEquals(0f, Jelly.stretch(Float.NaN, 2f), 0f);
    }
}
