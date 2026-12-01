// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import org.junit.jupiter.api.Test;
import java.util.List;

import static com.customcosmetics.features.hud.CooldownAbility.ICE_SPRAY_WAND;
import static org.junit.jupiter.api.Assertions.*;

class ItemCooldownTest {
    @Test void gravityStormRecognizesBothSuccessCuesWithoutUsingGenericTeleportSounds() {
        assertEquals(CooldownAbility.GYROKINETIC_WAND_LEFT, ItemCooldown.manaAbility("Gravity Storm"));
        assertTrue(ItemCooldown.gravityStormSound("entity.enderman.teleport", .61904764f, 1));
        assertFalse(ItemCooldown.gravityStormSound("entity.enderman.teleport", 1, 1));
        assertFalse(ItemCooldown.gravityStormSound("block.note_block.harp", .61904764f, 1));
    }

    @Test void backgroundLosesHeightInProportionToTheRemainingCooldown() {
        assertEquals(16, ItemCooldown.backgroundHeight(10_000, 10_000));
        assertEquals(8, ItemCooldown.backgroundHeight(5_000, 10_000));
        assertEquals(4, ItemCooldown.backgroundHeight(2_500, 10_000));
        assertEquals(1, ItemCooldown.backgroundHeight(1, 10_000));
        assertEquals(0, ItemCooldown.backgroundHeight(0, 10_000));
    }

    @Test void assignsEachGyroAbilityAndEnderWarpToItsOwnClickType() {
        var gyro = CooldownAbility.BY_ITEM.get("GYROKINETIC_WAND");
        assertEquals(List.of(CooldownAbility.GYROKINETIC_WAND_LEFT, CooldownAbility.GYROKINETIC_WAND_RIGHT), gyro);
        assertTrue(gyro.getFirst().leftClick);
        assertFalse(gyro.getLast().leftClick);
        assertTrue(CooldownAbility.BY_MANA.get("Ender Warp").leftClick);
        assertFalse(ICE_SPRAY_WAND.leftClick);
    }

    @Test void recognizesBothIceSprayIdsAndOnlyTheMatchingFeedback() {
        assertEquals(List.of(ICE_SPRAY_WAND), CooldownAbility.BY_ITEM.get("ICE_SPRAY_WAND"));
        assertEquals(List.of(ICE_SPRAY_WAND), CooldownAbility.BY_ITEM.get("STARRED_ICE_SPRAY_WAND"));
        assertEquals(ICE_SPRAY_WAND, ItemCooldown.manaAbility("Ice Spray"));
        assertNull(ItemCooldown.manaAbility("Not enough mana!"));
        assertTrue(ItemCooldown.iceSpraySound(1, 1));
        assertFalse(ItemCooldown.iceSpraySound(.4920635f, 2));
        assertFalse(ItemCooldown.insideConfirmationWindow(0, 400));
        assertTrue(ItemCooldown.insideConfirmationWindow(100, 900));
        assertFalse(ItemCooldown.insideConfirmationWindow(100, 901));
    }

    @Test void rendersDecimalsOnlyInTheSelectedModeAndRoundsUpUntilReady() {
        assertEquals("", ItemCooldown.format(0, "always"));
        assertEquals("1", ItemCooldown.format(1, "off"));
        assertEquals("0.1", ItemCooldown.format(1, "always"));
        assertEquals("2", ItemCooldown.format(1_600, "final"));
        assertEquals("1.3", ItemCooldown.format(1_270, "final"));
        assertEquals("5.0", ItemCooldown.format(5_000, "always"));
        assertEquals("final", ItemCooldown.normalizeDecimals(null));
    }

    @Test void appliesTheMageReductionWithoutChangingFixedDurationAbilities() {
        assertEquals(34, ItemCooldown.level("XXXIV"));
        assertEquals(34, ItemCooldown.level("34"));
        assertEquals(5_000, ICE_SPRAY_WAND.duration(ItemCooldown.mageMultiplier(-1, 1)));
        assertEquals(1_650, ICE_SPRAY_WAND.duration(ItemCooldown.mageMultiplier(34, 1)));
        assertEquals(2_900, ICE_SPRAY_WAND.duration(ItemCooldown.mageMultiplier(34, 2)));
        assertEquals(5_000, CooldownAbility.WITHER_IMPACT.duration(.33));
    }
}
