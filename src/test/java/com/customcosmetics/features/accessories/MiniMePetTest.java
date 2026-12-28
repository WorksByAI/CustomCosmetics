// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.accessories;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MiniMePetTest {
    @Test void companionSelectionPersistsAndUsesExistingOnlineOfflineRules(){
        var style=AccessoryCatalog.style("pet","mini_me");assertEquals("Mini-Me",style.label());assertTrue(MiniMePet.selected(style));
        var value=AccessoriesSettings.NONE.with("pet",AccessoriesSettings.NONE.part("pet").enabled(true).style(style.id()).scale(1.5).side("left"));
        assertEquals(value,AccessoriesSettings.parse(value.json()));
        var self=java.util.UUID.randomUUID();var other=java.util.UUID.randomUUID();
        assertEquals(value,AccessoriesSettings.choose(self,self,true,value,null));
        assertEquals(value,AccessoriesSettings.choose(self,other,false,null,value));
        assertEquals(AccessoriesSettings.NONE,AccessoriesSettings.choose(self,other,true,null,value));
        assertFalse(value.json().toString().contains("skin"));
    }
    @Test void compactPoseKeepsTheHeadSizeAndSeatHeight() {
        for (double size : new double[]{.5, 1, 2}) {
            double base = MiniMePet.scale(size);
            double body = base * MiniMePet.BODY_SCALE;
            double neck = MiniMePet.HIPS * (base - body);
            assertEquals(11.25 * base, MiniMePet.HIPS * 16 * body, 1e-6);
            assertEquals(size, body * MiniMePet.HEAD_SCALE, 1e-6);
            assertEquals(2 * base / 16, MiniMePet.SEAT * base - (neck + MiniMePet.HIPS * body), 1e-6);
        }
    }

    @Test void theTrayClearsBothShouldersAndStaysUnderTheSeatedHips() {
        for (String side : new String[]{"left", "right"}) for (double size : new double[]{.5, 1, 2})
            for (double clearance : new double[]{.5, .85, 1.2}) for (int tick = 0; tick < 300; tick++) {
                var motion = new AccessoryMotion(tick, .9, tick * .3, 0, 0);
                var p = MiniMePet.mount(size, side, clearance, motion);
                assertTrue(Math.abs(p.x()) - p.scale() * .79 >= clearance);
                assertEquals(side.equals("left"), p.x() > 0);
                double seat = p.y() + MiniMePet.SEAT * p.scale();
                assertEquals(motion.shoulderBob(), seat, 1e-6);
                assertEquals(2 * p.scale() / 16, seat - (p.y() + .75 * p.scale()), 1e-6);
                assertTrue(p.z() < 0);
            }
        assertEquals(.50, MiniMePet.scale(1), 1e-6);
        assertEquals(1, MiniMePet.scale(1) * MiniMePet.BODY_SCALE * MiniMePet.HEAD_SCALE, 1e-6);
        assertEquals(1, MiniMePet.scale(2), 1e-6);
    }
    @Test void oldAndMalformedSideValuesUseRightWithoutChangingOtherSlots(){
        var old=com.google.gson.JsonParser.parseString("{\"pet\":{\"enabled\":true,\"style\":\"cat\"},\"ears\":{\"enabled\":true,\"side\":\"left\"}}");
        assertEquals("right",AccessoriesSettings.parse(old).part("pet").side());
        assertEquals("right",AccessoriesSettings.parse(old).part("ears").side());
        assertEquals("right",AccessoriesSettings.NONE.part("pet").side("../../unsafe").side());
    }
}
