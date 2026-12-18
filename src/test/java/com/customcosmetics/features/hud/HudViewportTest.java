// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HudViewportTest {
    @Test void letsHalfOfPaperDollPassEitherEdge() {
        assertEquals(-38, HudViewport.clamp(-200, 240, 76));
        assertEquals(202, HudViewport.clamp(600, 240, 76));
        assertEquals(-27, HudViewport.clamp(-100, 320, 54));
        assertEquals(293, HudViewport.clamp(600, 320, 54));
    }

    @Test void keepsTheExtraPixelVisibleForOddSizes() {
        assertEquals(-4, HudViewport.min(30, 9));
        assertEquals(25, HudViewport.max(30, 9));
        assertEquals(0, HudViewport.min(30, 1));
        assertEquals(29, HudViewport.max(30, 1));
    }

    @Test void neverLosesTheVisiblePartWhenHudExceedsTheWindow() {
        assertEquals(-12, HudViewport.clamp(-100, 8, 20));
        assertEquals(0, HudViewport.clamp(100, 8, 20));
        assertEquals(-5, HudViewport.clamp(-5, 8, 20));
        assertEquals(0, HudViewport.max(8, 16));
    }

    @Test void groupDragStopsAtTheFirstHudLimitAndCannotPushAResizedHudFurtherOut() {
        int drag = Math.min(HudViewport.maxDelta(100, 240, 76), HudViewport.maxDelta(180, 240, 30));
        assertEquals(45, drag);
        assertEquals(145, 100 + drag);
        assertEquals(225, 180 + drag);
        assertEquals(0, HudViewport.maxDelta(205, 240, 76));
        assertEquals(0, HudViewport.minDelta(-42, 240, 76));
    }

    @Test void preservesNormalAndExplicitlyOffsetCoordinates() {
        assertEquals(26, HudViewport.position(10, 6, 2, 100, 20));
        assertEquals(90, HudViewport.position(10, 600, 2, 100, 20));
        assertEquals(-10, HudViewport.position(10, -600, 2, 100, 20));
        assertEquals(181, HudViewport.position(60, 121, 1, 240, 76));
    }
}
