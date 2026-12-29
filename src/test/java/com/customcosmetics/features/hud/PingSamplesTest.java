// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PingSamplesTest {
    private final PingSamples samples = new PingSamples();

    @Test void changingTheIntervalPacesRequestsWithoutAddingRoundTripTime() {
        assertTrue(samples.sampleThisTick(false, 0, 250));
        samples.accept(161, 161);
        assertFalse(samples.sampleThisTick(false, 249, 250));
        assertTrue(samples.sampleThisTick(false, 250, 250));
        assertTrue(samples.sampleThisTick(false, 300, 50));
        assertFalse(samples.sampleThisTick(false, 301, 50));
        samples.accept(161, 461);
        assertFalse(samples.sampleThisTick(false, 5_299, 5_000));
        assertTrue(samples.sampleThisTick(false, 5_300, 5_000));
        assertEquals(161, samples.latestMillis(5_461, 5_000));
        assertEquals(-1, samples.latestMillis(6_461, 5_000));
    }

    @Test void anotherProbeCanSupplyTheReadingWhenTheChartIsClosed() {
        samples.accept(150, 1_150);
        assertFalse(samples.sampleThisTick(false, 1_249, 250));
        assertTrue(samples.sampleThisTick(false, 1_250, 250));
    }

    @Test void usesTheLatestChartBarEvenWhenValuesRepeatOrTheChartIsFull() {
        assertEquals(-1, samples.latestMillis(0, 250));
        for (int i = 0; i < 300; i++) {
            long now = 50L * i;
            int millis = i < 260 ? 182 : 47;
            samples.accept(millis, now);
            assertEquals(millis, samples.latestMillis(now, 250));
        }
        samples.accept(1, 15_000);
        assertEquals(1, samples.latestMillis(15_000, 250));
        samples.accept(0, 15_050);
        assertEquals(0, samples.latestMillis(15_050, 250));
    }

    @Test void aSilentServerCannotLeaveAnOldReadingOrCauseAPacketBurst() {
        assertTrue(samples.sampleThisTick(false, 0, 1_000));
        for (int tick = 1; tick <= 120; tick++)
            assertEquals(tick % 20 == 0, samples.sampleThisTick(false, 50L * tick, 1_000));
        assertEquals(-1, samples.latestMillis(6_000, 250));
        samples.accept(150, 6_150);
        assertFalse(samples.sampleThisTick(false, 6_999, 1_000));
        assertTrue(samples.sampleThisTick(false, 7_000, 1_000));
        assertEquals(150, samples.latestMillis(11_149, 250));
        assertEquals(-1, samples.latestMillis(11_150, 250));
    }

    @Test void chartAndOtherBackgroundMeasurementsKeepTheirOwnCadence() {
        for (int tick = 0; tick < 100; tick++) assertTrue(samples.sampleThisTick(true, tick * 50L, 1_000));
        assertFalse(samples.sampleThisTick(false, 5_000, 1_000));
        samples.accept(104, 5_054);
        assertFalse(samples.sampleThisTick(false, 5_949, 1_000));
        assertTrue(samples.sampleThisTick(false, 5_950, 1_000));
        assertTrue(samples.sampleThisTick(true, 6_055, 1_000));
    }

    @Test void invalidTimestampsAndOldConnectionsDoNotRefreshTheCurrentReading() {
        samples.accept(88, 1_000);
        samples.accept(-1, 3_000);
        samples.accept(Long.MAX_VALUE, 4_000);
        assertEquals(88, samples.latestMillis(5_999, 250));
        assertEquals(-1, samples.latestMillis(6_000, 250));
        var next = new PingSamples();
        samples.accept(109, 6_100);
        assertEquals(-1, next.latestMillis(6_100, 250));
        assertTrue(next.sampleThisTick(false, 6_100, 1_000));
    }
}
