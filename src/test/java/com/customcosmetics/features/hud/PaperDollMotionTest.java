// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PaperDollMotionTest {
    @Test void wrapsCameraRotationAndClampsTheNeck() {
        var model = new PaperDollMotion();
        assertEquals(0, model.observe(179, 0, 30, 1));
        assertEquals(1, model.observe(-179, 10_000_000, 30, 1));
        assertEquals(30, model.observe(-49, 20_000_000, 30, 1));
    }

    @Test void returnsToCenterOnlyAfterIdleAndResetsBetweenPlayers() {
        var model = new PaperDollMotion();
        model.observe(0, 0, 30, 1);
        assertEquals(20, model.observe(40, 10_000_000, 30, 1));
        assertEquals(20, model.observe(40, 90_000_000, 30, 1));
        assertEquals(9.2f, model.observe(40, 200_000_000, 30, 1), .01f);
        assertEquals(0, model.observe(40, 400_000_000, 30, 1));
        model.reset();
        assertEquals(0, model.observe(180, 410_000_000, 30, 1));
    }

    @Test void limitsAnchorAndRejectsInvalidRotation() {
        assertEquals(20, PaperDollMotion.anchor(200, 54, .1f));
        assertEquals(0, PaperDollMotion.anchor(40, 54, .1f));
        assertEquals(50, PaperDollMotion.headAngle(120, Float.NaN, 50));
        assertEquals(20, PaperDollMotion.facing(Float.NaN));
    }
}
