package com.alternative_studios.newswipe;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DailyUpdateCheckTest {
    @Test
    public void offNeverDue() {
        assertFalse(DailyUpdateCheck.due(false, DailyUpdateCheck.NEVER, 20000));
        assertFalse(DailyUpdateCheck.due(false, 19999, 20000));
    }

    @Test
    public void onceADay() {
        assertTrue(DailyUpdateCheck.due(true, DailyUpdateCheck.NEVER, 20000));
        assertTrue(DailyUpdateCheck.due(true, 19999, 20000));
        assertFalse(DailyUpdateCheck.due(true, 20000, 20000));
    }

    @Test
    public void clockMovedBackChecksAgain() {
        assertTrue(DailyUpdateCheck.due(true, 20001, 20000));
    }
}
