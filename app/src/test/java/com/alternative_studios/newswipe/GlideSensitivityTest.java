package com.alternative_studios.newswipe;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 긋기 민감도: 높을수록 짧게 그어도 긋기로 본다. */
public class GlideSensitivityTest {
    @Test
    public void higherSensitivityNeedsShorterStroke() {
        assertEquals(300, Prefs.glideDistancePct(50));
        assertEquals(200, Prefs.glideDistancePct(Prefs.GLIDE_SENSITIVITY_DEFAULT));
        assertEquals(100, Prefs.glideDistancePct(150));
        assertEquals(50, Prefs.glideDistancePct(Prefs.GLIDE_SENSITIVITY_MAX));
        for (int s = Prefs.GLIDE_SENSITIVITY_MIN; s < Prefs.GLIDE_SENSITIVITY_MAX; s += 10)
            assertEquals(true, Prefs.glideDistancePct(s + 10) < Prefs.glideDistancePct(s));
    }
}
