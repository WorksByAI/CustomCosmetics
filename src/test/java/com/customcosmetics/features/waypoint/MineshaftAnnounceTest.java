// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.waypoint;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MineshaftAnnounceTest {
    @Test void summarizesTheSidebarAndCountsEachCorpseRegardlessOfLootStatus() {
        assertEquals("Mineshaft TUNG_1 | Corpses: 2x Lapis, 1x Tungsten, 1x Vanguard",
            MineshaftAnnounce.summary(List.of(" §bMineshaft §eTUNG_1", "Lobby m123A"), List.of(
                "Lapis Corpse: §aLOOTED", "  Lapis Corpse: §cNOT LOOTED ",
                "Tungsten: NOT LOOTED", "Vanguard Frozen Corpse: LOOTED", "A party member: LOOTED")));
    }

    @Test void reportsMissingIdsAndEmptyCorpseLists() {
        assertEquals("Mineshaft unknown | Corpses: None",
            MineshaftAnnounce.summary(List.of("Glacite Mineshaft", "m123A"), List.of("Area: Mineshaft")));
    }

    @Test void armsOnlyForATransferAndWaitsForTheShaftData() {
        var arrival = new MineshaftAnnounce.Arrival();
        assertFalse(arrival.ready(true));
        arrival.arm();
        assertFalse(arrival.ready(false));
        for (int i = 0; i < 119; i++) assertFalse(arrival.ready(true));
        assertTrue(arrival.ready(true));
        assertFalse(arrival.ready(true));
        arrival.clear();
        assertFalse(arrival.ready(true));
    }

    @Test void expiresMissedTransfersAndCancelsWhenLeavingTheShaftEarly() {
        var arrival = new MineshaftAnnounce.Arrival();
        arrival.arm();
        for (int i = 0; i < 400; i++) assertFalse(arrival.ready(false));
        assertFalse(arrival.ready(true));
        arrival.arm();
        assertFalse(arrival.ready(true));
        assertFalse(arrival.ready(false));
        assertFalse(arrival.pending());
    }
}
