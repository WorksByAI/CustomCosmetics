// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProfitUptimeTest {
    private static final long IDLE = 15_000;

    @Test void firstSackWindowIsCreditedInFullButTheSameWindowIsNotAddedTwice() {
        var time = new ProfitUptime();
        time.gain(50_000, IDLE, 30_000);
        assertEquals(30_000, time.elapsed(50_000, IDLE));
        assertEquals(1, time.minimumRateMillis(IDLE));
        time.gain(50_000, IDLE, 30_000);
        assertEquals(30_000, time.elapsed(50_000, IDLE));
        time.gain(55_000, IDLE, 30_000);
        assertEquals(35_000, time.elapsed(55_000, IDLE));
    }

    @Test void longIdleAllowsMoreBackfillThanTheIdleLimit() {
        var time = new ProfitUptime();
        time.gain(10_000, IDLE);
        assertEquals(15_000, time.elapsed(90_000, IDLE));
        time.gain(90_000, IDLE, 30_000);
        assertEquals(45_000, time.elapsed(90_000, IDLE));
        assertFalse(time.idle(90_000, IDLE));
        time.gain(120_000, IDLE, 30_000);
        assertEquals(75_000, time.elapsed(120_000, IDLE));
    }

    @Test void sackWindowBackfillsOnlyTheUncountedPartEvenWhenWindowsOverlap() {
        var time = new ProfitUptime();
        time.gain(100_000, IDLE);
        time.gain(120_000, IDLE, 30_000);
        assertEquals(20_000, time.elapsed(120_000, IDLE));
        time.gain(145_000, IDLE, 5_000);
        assertEquals(40_000, time.elapsed(145_000, IDLE));
        time.gain(145_000, IDLE, 5_000);
        time.gain(150_000, IDLE, 5_000);
        assertEquals(45_000, time.elapsed(150_000, IDLE));
    }

    @Test void normalGainStartsTheClockEvenWithNoElapsedTimeAndHasNoBackfill() {
        var time = new ProfitUptime();
        time.gain(10_000, IDLE);
        time.gain(10_000, IDLE, 60_000);
        assertEquals(0, time.elapsed(10_000, IDLE));
        time.gain(25_000, IDLE, 60_000);
        assertEquals(15_000, time.elapsed(25_000, IDLE));
        assertEquals(IDLE, time.minimumRateMillis(IDLE));
        time.gain(100_000, IDLE);
        assertEquals(30_000, time.elapsed(100_000, IDLE));
    }

    @Test void sackWindowsCannotBackfillManuallyPausedTimeEvenAfterAnotherAutoIdle() {
        var time = new ProfitUptime();
        time.gain(10_000, IDLE, 11_000);
        time.togglePause(14_000, IDLE);
        time.gain(40_000, IDLE, 100_000);
        assertTrue(time.manuallyPaused());
        assertEquals(15_000, time.elapsed(60_000, IDLE));
        time.togglePause(60_000, IDLE);
        time.gain(85_000, IDLE, 100_000);
        assertFalse(time.manuallyPaused());
        assertEquals(40_000, time.elapsed(85_000, IDLE));
    }

    @Test void manualResumeAtZeroIsNotAFirstSackWindowButResetIs() {
        var time = new ProfitUptime();
        time.togglePause(10_000, IDLE);
        time.togglePause(50_000, IDLE);
        time.gain(50_000, IDLE, 60_000);
        assertEquals(0, time.elapsed(50_000, IDLE));
        time.reset();
        time.gain(50_000, IDLE, 60_000);
        assertEquals(60_000, time.elapsed(50_000, IDLE));
    }
}
