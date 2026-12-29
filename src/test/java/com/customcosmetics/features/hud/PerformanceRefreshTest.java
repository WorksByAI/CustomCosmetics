// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PerformanceRefreshTest {
    @Test void eachMetricKeepsItsOwnSchedule() {
        var fps = new PerformanceRefresh();
        var tps = new PerformanceRefresh();
        var ping = new PerformanceRefresh();
        for (long ms = 0; ms <= 10_000; ms += 10) {
            long now = ms * 1_000_000;
            assertEquals(ms % 50 == 0, fps.due(now, 50, false));
            assertEquals(ms % 5_000 == 0, tps.due(now, 5_000, false));
            assertEquals(ms % 250 == 0, ping.due(now, 250, false));
        }
    }

    @Test void switchingSpeedAndRebuildingTheLayoutRefreshImmediatelyWithoutCatchUp() {
        var timer = new PerformanceRefresh();
        assertTrue(timer.due(0, 5_000, false));
        assertFalse(timer.due(1_000_000, 5_000, false));
        assertTrue(timer.due(2_000_000, 100, false));
        assertTrue(timer.due(3_000_000, 100, true));
        assertFalse(timer.due(102_999_999, 100, false));
        assertTrue(timer.due(2_000_000_000L, 100, false));
        assertFalse(timer.due(2_000_000_001L, 100, false));
    }
}
