// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import org.junit.jupiter.api.Test;
import static com.customcosmetics.features.hud.PerformanceChroma.*;
import static org.junit.jupiter.api.Assertions.*;

class PerformanceChromaTest {
    @Test void everyColorCyclesWithoutOverridingOpacity() {
        for (var role : PerformanceChroma.values()) {
            int rgb = role.rainbow(0);
            assertNotEquals(rgb, role.rainbow(300));
            assertEquals(rgb, role.rainbow(6000));
            assertEquals(0, rgb >>> 24);
            assertEquals(0, PerformanceHudText.argb(rgb, 0, 1) >>> 24);
            assertEquals(64, PerformanceHudText.argb(rgb, .5f, .5f) >>> 24);
        }
    }

    @Test void animatedTextAndBackgroundAreNeverTheSameColor() {
        for (int ms = 0; ms < 6000; ms += 50) {
            assertNotEquals(VALUE.rainbow(ms), BACKGROUND.rainbow(ms));
            assertNotEquals(LABEL.rainbow(ms), BACKGROUND.rainbow(ms));
            assertNotEquals(TEXT.rainbow(ms), BACKGROUND.rainbow(ms));
            assertNotEquals(PRESSED_TEXT.rainbow(ms), PRESSED_BACKGROUND.rainbow(ms));
            assertNotEquals(BORDER.rainbow(ms), BACKGROUND.rainbow(ms));
        }
    }
}
