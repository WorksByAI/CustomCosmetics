// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import org.junit.jupiter.api.Test;
import static com.customcosmetics.features.hud.TickRateEstimate.SECOND;
import static org.junit.jupiter.api.Assertions.*;

class TickRateEstimateTest {
    private final TickRateEstimate estimate = new TickRateEstimate(40 * SECOND, 10 * SECOND);

    @Test void startsUnknownAndMeasuresActualTickDeltas() {
        assertTrue(Double.isNaN(estimate.rate(0, 20)));
        estimate.add(1245, 0);
        assertTrue(Double.isNaN(estimate.rate(0, 20)));
        estimate.add(1265, 2 * SECOND);
        assertEquals(10, estimate.rate(2 * SECOND, 20));
        estimate.add(1305, 4 * SECOND);
        assertEquals(15, estimate.rate(4 * SECOND, 20));
    }

    @Test void configuredTickRateIsOnlyACeilingAndCanExceedTwenty() {
        estimate.add(300, 2 * SECOND);
        estimate.add(360, 3 * SECOND);
        assertEquals(20, estimate.rate(3 * SECOND, 20));
        assertEquals(60, estimate.rate(3 * SECOND, 90));
        assertTrue(Double.isNaN(estimate.rate(3 * SECOND, 0)));
    }

    @Test void bunchedAndDuplicatePacketsDoNotInventOrRefreshTps() {
        estimate.add(100, 0);
        assertFalse(estimate.add(120, SECOND / 8));
        assertFalse(estimate.add(100, SECOND));
        estimate.add(140, 2 * SECOND);
        assertEquals(20, estimate.rate(2 * SECOND, 20));
        assertFalse(estimate.add(140, 11 * SECOND));
        assertTrue(Double.isNaN(estimate.rate(12 * SECOND, 20)));
    }

    @Test void resetAndBackwardServerClockRequireNewData() {
        estimate.add(100, 0);
        estimate.add(120, SECOND);
        assertEquals(20, estimate.rate(SECOND, 20));
        estimate.add(5, 2 * SECOND);
        assertTrue(Double.isNaN(estimate.rate(2 * SECOND, 20)));
        estimate.add(15, 3 * SECOND);
        assertEquals(10, estimate.rate(3 * SECOND, 20));
        estimate.reset();
        assertTrue(Double.isNaN(estimate.rate(3 * SECOND, 20)));
    }

    @Test void disconnectAndRejoinDontIncludeTheUnavailableGap() {
        estimate.add(100, -20 * SECOND);
        estimate.add(120, -19 * SECOND);
        assertEquals(20, estimate.rate(-19 * SECOND, 20));
        estimate.add(140, 25 * SECOND);
        assertTrue(Double.isNaN(estimate.rate(25 * SECOND, 20)));
        estimate.add(145, 26 * SECOND);
        assertEquals(5, estimate.rate(26 * SECOND, 20));
    }

    @Test void remoteWindowStopsOldLagFromDraggingDownRecoveredTps() {
        var remote = new TickRateEstimate(15 * SECOND, 6 * SECOND, 5 * SECOND);
        remote.add(100, 0);
        remote.add(120, 5 * SECOND);
        remote.add(160, 7 * SECOND);
        remote.add(220, 10 * SECOND);
        assertEquals(20, remote.rate(10 * SECOND, 20));
    }

    @Test void skippedClockUpdateUsesTheActualTickDelta() {
        var remote = new TickRateEstimate(15 * SECOND, 6 * SECOND, 5 * SECOND);
        remote.add(100, 0);
        remote.add(140, 2 * SECOND);
        assertEquals(20, remote.rate(2 * SECOND, 20));
    }

    @Test void unevenIntervalTpsIsTimeWeighted() {
        var remote = new TickRateEstimate(15 * SECOND, 6 * SECOND, 5 * SECOND);
        remote.add(100, 0);
        remote.add(120, SECOND);
        remote.add(140, 3 * SECOND);
        assertEquals(40.0 / 3.0, remote.rate(3 * SECOND, 20), 0.00001);
    }

    @Test void remoteWindowRetainsASparseIntervalAndExpiresWithoutPackets() {
        var remote = new TickRateEstimate(15 * SECOND, 6 * SECOND, 5 * SECOND);
        remote.add(100, 0);
        remote.add(120, 8 * SECOND);
        assertEquals(2.5, remote.rate(8 * SECOND, 20));
        assertTrue(Double.isNaN(remote.rate(14 * SECOND, 20)));
    }

    @Test void boundedHistoryDropsOldLagAfterRecovery() {
        for (int i=0; i<=20; i++) estimate.add(i, i * SECOND);
        for (int i=21; i<=40; i++) estimate.add(20 + (i - 20) * 20, i * SECOND);
        assertEquals(20, estimate.rate(40 * SECOND, 20));
    }
}
