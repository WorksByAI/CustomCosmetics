// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import com.customcosmetics.features.accessories.AccessoriesSettings;
import com.customcosmetics.features.accessories.AccessoryOffset;
import org.junit.jupiter.api.Test;

import static com.customcosmetics.features.accessories.AccessoriesSettings.NONE;
import static org.junit.jupiter.api.Assertions.*;

class EquipmentFrameTest {
    private static EquipmentFrame frame(AccessoriesSettings gear, boolean smol, double x, double y, double z,
                                        WardrobeCamera camera) {
        return EquipmentFrame.fit(gear, smol, false, x, y, z, camera, 220, 300);
    }

    @Test void uniformPlayerScaleIsAppliedOnlyOnce() {
        var pet = NONE.part("pet").style("mini_me").enabled(true);
        for (var gear : new AccessoriesSettings[]{NONE, NONE.with("pet", pet)}) {
            for (boolean smol : new boolean[]{false, true}) {
                var camera = WardrobeCamera.DEFAULT;
                var base = frame(gear, smol, 1, 1, 1, camera);
                for (double size : new double[]{.25, .5, 1.5, 2, 3}) {
                    var scaled = frame(gear, smol, size, size, size, camera);
                    assertEquals(base.scale(), scaled.scale() * size, 1e-5);
                    assertEquals(base.center() * size, scaled.center(), 1e-5);
                }
            }
        }
    }

    @Test void aLargeOrOffsetCompanionGetsExtraRoomOnEitherSide() {
        var camera = new WardrobeCamera(0, 0, 1);
        var mini = NONE.part("pet").style("mini_me").enabled(true);
        var base = frame(NONE, false, 1, 1, 1, camera);
        var large = frame(NONE.with("pet", mini.scale(2)), false, 1, 1, 1, camera);
        assertTrue(large.scale() < base.scale());
        assertTrue(large.center() > base.center());
        for (int side : new int[]{-1, 1}) {
            var moved = mini.scale(2).side(side == 1 ? "right" : "left")
                .offset(new AccessoryOffset(side * .8, .8, 0));
            var adjusted = frame(NONE.with("pet", moved), false, 1, 1, 1, camera);
            assertTrue(adjusted.scale() < large.scale());
            assertTrue(adjusted.center() > large.center());
            assertEquals(base, frame(NONE.with("pet", moved.enabled(false)), false, 1, 1, 1, camera));
        }
    }

    @Test void theFrameTracksTheProjectedAxisWithoutUndoingManualZoom() {
        var front = new WardrobeCamera(0, 0, 1);
        var side = new WardrobeCamera(90, 0, 1);
        var base = frame(NONE, false, 1, 1, 1, front);
        assertTrue(frame(NONE, true, 1, 1, 1, front).center() < base.center());
        assertTrue(frame(NONE, false, 3, 1, 1, front).scale() < base.scale());
        assertTrue(frame(NONE, false, 1, 3, 1, front).scale() < base.scale());
        assertTrue(frame(NONE, false, 1, 1, 4, side).scale() < base.scale());
        assertEquals(base, frame(NONE, false, 1, 1, 4, front));
        assertEquals(base.scale() * 1.5, frame(NONE, false, 1, 1, 1, new WardrobeCamera(0, 0, 1.5f)).scale(), 1e-5);
    }
}
