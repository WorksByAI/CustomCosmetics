// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.accessories;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AccessoryMotionTest {
    private static final AccessoryGeometry.Bounds WING = new AccessoryGeometry.Bounds(0, -14, -1, 24, 4, 3);
    private static final AccessoryGeometry.Bounds TAIL = new AccessoryGeometry.Bounds(-5, 8, 2, 5, 14, 14);

    private static AccessoryMotion moving(double age) {
        return new AccessoryMotion(age, .8, age * .28, .3, 0);
    }

    private static AccessoryFlex wing(double age, double speed, int side) {
        return AccessoryFlex.forStyle("wings", AccessoryCatalog.style("wings", "ender_dragon"),
            WING, moving(age), speed, side);
    }

    @Test void pinnedRootsAndDelayedTipsRemainContinuousOnBothWings() {
        assertNull(wing(15, 0, 1));
        var rest = wing(0, 1, 1);
        assertNotNull(rest);
        assertEquals(0, rest.weight(0, 1, 2));
        assertEquals(.5, rest.weight(12, 8, 0));
        assertEquals(1, rest.weight(24, 0, -1));
        assertNotEquals(0, rest.y2() + rest.y3(), .1, "Tip should trail at the root's zero crossing");
        for (int tick = 0; tick < 300; tick++) {
            var left = wing(tick, 1, -1);
            var right = wing(tick, 1, 1);
            assertEquals(left, right, "Mirroring is applied once by the bone, not again at the tip");
            var next = wing(tick + .01, 1, 1);
            assertEquals(left.y2() + left.y3(), next.y2() + next.y3(), .01);
        }
    }

    @Test void tailsBendAroundTheirRootsAndBeesFlapSymmetrically() {
        var tail = AccessoryFlex.forStyle("tail", AccessoryCatalog.style("tail", "fox"), TAIL, moving(51), 0, 1);
        assertEquals(0, tail.weight(3, 10, 2));
        assertEquals(1, tail.weight(0, 10, 14));
        assertNotEquals(0, tail.x2() + tail.x3(), .1);
        var bee = AccessoryFlex.forStyle("pet", AccessoryCatalog.style("pet", "bee"),
            new AccessoryGeometry.Bounds(-3.85f, -4, -2, 3.85f, 2, 2), moving(10), 0, 1);
        assertEquals(0, bee.weight(2, -1, 1));
        assertEquals(bee.weight(3, 0, 0), bee.weight(-3, 0, 0));
        assertTrue(bee.weight(3.6f, 0, 0) > .8);
    }

    @Test void earTipsFlexWhileTheRootsAndHardHornsStayFixed() {
        var b = new AccessoryGeometry.Bounds(-2, -9, -1, 2, .5f, 1);
        for (int side : new int[]{-1, 1}) {
            var ears = AccessoryFlex.forStyle("ears", AccessoryCatalog.style("ears", "rabbit"), b, moving(31), 0, side);
            assertEquals(0, ears.weight(2, 0, -1));
            assertEquals(1, ears.weight(0, -9, .7f));
            assertTrue(ears.z2() + ears.z3() > 0);
            assertNull(AccessoryFlex.forStyle("ears", AccessoryCatalog.style("ears", "horns"), b, moving(31), 0, side));
        }
    }

    @Test void movementSettlesAndEachEarHasItsOwnRestInterval() {
        boolean different = false, quiet = false;
        for (int t = 0; t < 300; t++) {
            var m = new AccessoryMotion(t, 0, t, 0, 0);
            assertEquals(0, m.sway(), 1e-6);
            assertEquals(0, m.bounce(), 1e-6);
            assertTrue(Math.abs(m.shoulderBob()) < .04);
            different |= Math.abs(m.earTwitch(1) - m.earTwitch(-1)) > .2;
            quiet |= m.earTwitch(1) == 0 && m.earTwitch(-1) == 0;
        }
        assertTrue(different && quiet);
    }
}
