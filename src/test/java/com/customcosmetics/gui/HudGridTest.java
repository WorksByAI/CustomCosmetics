// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import com.customcosmetics.features.hud.HudEditTarget.Bounds;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class HudGridTest {
    private static final Bounds KEYS = new Bounds(32, 50, 70, 85);
    private static final Bounds CPS = new Bounds(86, 6, 70, 17);

    @Test void stacksInEitherDirectionEvenWhenThePartnerIsOffGrid() {
        assertEquals(32, HudGrid.snapX(37, 140, CPS, KEYS));
        assertEquals(32, HudGrid.snapX(27, 28, CPS, KEYS));
        assertEquals(86, HudGrid.snapX(90, 28, KEYS, CPS));
    }

    @Test void centersDifferentScalesAndLongerCustomLabels() {
        assertEquals(35, HudGrid.snapX(37, 140, new Bounds(0, 0, 64, 17), KEYS));
        assertEquals(18, HudGrid.snapX(20, 140, new Bounds(0, 0, 98, 24), KEYS));
        assertEquals(29, HudGrid.snapX(30, 140, new Bounds(0, 0, 77, 19), KEYS));
    }

    @Test void normalGridAppliesOutsideTheStackOrWithoutAPartner() {
        assertEquals(40, HudGrid.snapX(38, 140, CPS, KEYS));
        assertEquals(35, HudGrid.snapX(37, 151, CPS, KEYS));
        assertEquals(35, HudGrid.snapX(37, 75, CPS, KEYS));
        assertEquals(35, HudGrid.snapX(37, 140, CPS, null));
        assertEquals(35, HudGrid.snapX(37, 55, CPS, new Bounds(32, 50, 70, 0)));
    }
}
