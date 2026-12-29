// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class ClickTrackerTest {
    private final ClickTracker clicks = new ClickTracker();

    @Test void independentButtonsExpireExactlyOneSecondAfterEachPress() {
        clicks.update(false, true, false, 0);
        clicks.update(true, true, false, 300_000_000L);
        clicks.update(false, false, false, 500_000_000L);
        clicks.update(false, true, false, 600_000_000L);
        assertEquals(2, clicks.left(999_999_999L));
        assertEquals(1, clicks.left(1_000_000_000L));
        assertEquals(1, clicks.right(1_000_000_000L));
        assertEquals(0, clicks.right(1_300_000_000L));
        assertEquals(0, clicks.left(1_600_000_000L));
        assertTrue(clicks.leftDown(1_600_000_000L));
        assertTrue(clicks.rightDown(1_600_000_000L));
    }

    @Test void heldButtonsDoNotRepeatAndClearingReleasesBothButtons() {
        clicks.update(true, false, false, 0);
        clicks.update(false, true, false, 1);
        clicks.update(false, true, false, 2);
        assertEquals(1, clicks.left(3));
        assertEquals(0, clicks.right(3));
        clicks.update(true, true, false, 4);
        clicks.clear();
        assertFalse(clicks.leftDown(5));
        assertFalse(clicks.rightDown(5));
        assertEquals(0, clicks.left(5));
        assertEquals(0, clicks.right(5));
        clicks.update(false, true, false, 6);
        assertEquals(1, clicks.left(7));
    }

    @Test void capturedTriggerIsHighlightedButOnlyItsGeneratedClicksCount() {
        clicks.update(false, true, true, 0);
        assertTrue(clicks.leftDown(1));
        assertEquals(0, clicks.left(1));
        clicks.automaticClick(false, 10_000_000L);
        clicks.automaticClick(false, 90_000_000L);
        assertEquals(2, clicks.left(100_000_000L));
        assertTrue(clicks.leftDown(150_000_000L));
        clicks.update(false, false, false, 160_000_000L);
        assertFalse(clicks.leftDown(160_000_000L));
        assertEquals(1, clicks.left(1_010_000_000L));
        assertEquals(0, clicks.left(1_090_000_000L));
    }

    @Test void automaticPulsesExpireIndependentlyAndNeverReleaseAHeldButton() {
        clicks.update(true, true, false, 0);
        clicks.automaticClick(true, 1);
        clicks.automaticClick(false, 2);
        assertEquals(1, clicks.left(3));
        assertEquals(2, clicks.right(3));
        assertTrue(clicks.leftDown(50_000_001L));
        assertFalse(clicks.leftDown(50_000_002L));
        assertTrue(clicks.rightDown(50_000_002L));
        clicks.update(true, false, false, 60_000_000L);
        clicks.automaticClick(true, 70_000_000L);
        assertTrue(clicks.rightDown(70_000_001L));
        clicks.clear();
        assertFalse(clicks.rightDown(70_000_002L));
        assertEquals(0, clicks.right(70_000_002L));
        assertEquals(0, clicks.left(70_000_002L));
    }

    @Test void burstsSurviveBufferWrapAndGrowth() {
        // Begin with a partially expired window, then grow the wrapped buffer.
        for (int i = 0; i < 48; i++) {
            long now = i < 16 ? i * 50_000_000L : 1_200_000_000L + i;
            clicks.update(false, true, false, now);
            clicks.update(false, false, false, now);
        }
        assertEquals(43, clicks.left(1_200_000_048L));
        assertEquals(32, clicks.left(1_750_000_000L));
        assertEquals(0, clicks.left(2_200_000_048L));
    }

    @Test void hiddenRowsDoNotLeaveGapsInTheKeystrokesPreview() {
        assertEquals(85, KeystrokesHud.height(true, true, true));
        assertEquals(61, KeystrokesHud.height(true, false, true));
        assertEquals(37, KeystrokesHud.height(false, true, true));
        assertEquals(22, KeystrokesHud.height(false, true, false));
        assertEquals(13, KeystrokesHud.height(false, false, true));
        assertEquals(0, KeystrokesHud.height(false, false, false));
    }
}
