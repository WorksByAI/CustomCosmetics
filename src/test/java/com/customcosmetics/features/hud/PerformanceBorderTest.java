// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PerformanceBorderTest {
    @Test void disabledBordersKeepTheirPreferencesWithoutReservingSpace() {
        assertEquals(new PerformanceBorder(false, 1, 0xFFFFFF), PerformanceBorder.DEFAULT);
        var border = new PerformanceBorder(false, 3, 0x88BBEE);
        assertEquals(3, border.width());
        assertEquals(0, border.inset());
        assertEquals(9, KeystrokesHud.textHeight(22, 7, 9, border.inset()));
        assertEquals(7, KeystrokesHud.textHeight(22, 16, 7, border.inset()));
        assertEquals(10, KeystrokesHud.textHeight(13, 6, 10, border.inset()));
    }

    @Test void thickBordersFitBothMouseRowsAndReboundJumpWithinTheOriginalTiles() {
        var border = new PerformanceBorder(true, 3, 0xFFFFFF);
        assertEquals(3, border.inset());
        assertEquals(7, KeystrokesHud.textHeight(22, 7, 9, border.inset()));
        assertEquals(5, KeystrokesHud.textHeight(22, 16, 7, border.inset()));
        assertEquals(5, KeystrokesHud.textHeight(13, 6, 10, border.inset()));
        assertEquals(70, KeystrokesHud.WIDTH);
        assertEquals(85, KeystrokesHud.height(true, true, true));
    }
}
