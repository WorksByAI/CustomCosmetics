// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import com.customcosmetics.config.ConfigManager;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static com.customcosmetics.features.hud.ProfitCatalog.Category.*;
import static com.customcosmetics.features.hud.ProfitLedger.Source.*;
import static org.junit.jupiter.api.Assertions.*;

class ProfitActivitiesTest {
    @BeforeEach @AfterEach void resetFilters() {
        ConfigManager.resetSettings("miningProfit*", "profitTracker*");
    }

    @Test void fishingUsesDropListsAndFiltersSharedLootOnlyWhenRequested() {
        ConfigManager.profitTrackerCategories = Set.of(FISHING);
        assertFalse(ProfitTracker.trackingPurse());
        assertTrue(ProfitTracker.selected("RAW_FISH"));
        assertTrue(ProfitTracker.selected("GREAT_WHITE_SHARK_TOOTH"));
        assertTrue(ProfitTracker.selected("RADIOACTIVE_VIAL"));
        assertTrue(ProfitTracker.selected("DEEP_SEA_ORB"));
        assertTrue(ProfitTracker.selected("BLAZE_ROD"));
        assertTrue(ProfitTracker.selected("MAGMA_CREAM"));
        assertFalse(ProfitTracker.selected("AUGER_ROD"));
        assertFalse(ProfitTracker.selected("COBBLESTONE"));
        assertFalse(ProfitTracker.selected("NO_SUCH_DROP"));

        ConfigManager.profitTrackerExclusiveDrops = true;
        assertFalse(ProfitTracker.selected("MAGMA_CREAM"));
        assertFalse(ProfitTracker.selected("BLAZE_ROD"));
        assertTrue(ProfitTracker.selected("SHARK_FIN"));
        assertTrue(ProfitTracker.selected("RADIOACTIVE_VIAL"));
        assertTrue(ProfitTracker.selected("DEEP_SEA_ORB"));
        ConfigManager.profitTrackerCategories = Set.of(COMBAT, FISHING);
        assertFalse(ProfitTracker.selected("MAGMA_CREAM"));
    }

    @Test void selectingMultipleActivitiesPreservesManualExceptionsAndAllRestoresTheSession() {
        ConfigManager.profitTrackerCategories = Set.of(FISHING, MINING);
        ConfigManager.miningProfitItems = Set.of("RAW_FISH");
        assertFalse(ProfitTracker.selected("RAW_FISH"));
        assertTrue(ProfitTracker.selected("ENCHANTED_RAW_FISH"));
        assertTrue(ProfitTracker.selected("COBBLESTONE"));
        assertTrue(ProfitTracker.selected("CARROT_ITEM"));
        assertFalse(ProfitTracker.selected("WHEAT"));
        ConfigManager.profitTrackerExclusiveDrops = true;
        for (var all : java.util.List.of(Set.<ProfitCatalog.Category>of(), EnumSet.allOf(ProfitCatalog.Category.class))) {
            ConfigManager.profitTrackerCategories = all;
            assertTrue(ProfitTracker.trackingPurse());
            assertTrue(ProfitTracker.selected("WHEAT"));
            assertTrue(ProfitTracker.selected("MAGMA_CREAM"));
            assertFalse(ProfitTracker.selected("RAW_FISH"));
        }
    }

    @Test void excludedDropsAndTransfersDoNotKeepFishingActiveOrLoseHistory() {
        ConfigManager.profitTrackerCategories = Set.of(FISHING);
        var ledger = new ProfitLedger(ProfitTracker::selected);
        assertFalse(ledger.record(INVENTORY, Map.of("RAW_FISH", -3L), 100, true));
        assertFalse(ledger.record(SACK, Map.of("RAW_FISH", 3L, "COBBLESTONE", 60L), 200, true));
        assertTrue(ledger.record(SACK, Map.of("RAW_FISH", 4L), 300, true));
        assertFalse(ledger.record(SACK, Map.of("COBBLESTONE", 4L), 400, true));
        assertEquals(4, ledger.quantity("RAW_FISH",true,true));
        assertEquals(64, ledger.quantity("COBBLESTONE",true,true));
        ConfigManager.profitTrackerCategories = Set.of(MINING);
        assertTrue(ledger.record(SACK, Map.of("COBBLESTONE", 1L), 500, true));
        assertFalse(ledger.record(SACK, Map.of("COBBLESTONE", 1L), 600, true, id -> false));
    }

    @Test void fishingPetsUseOneInventoryChatAndAuctionId() {
        ConfigManager.profitTrackerCategories = Set.of(FISHING);
        String id = ProfitInventory.petId("{\"type\":\"BABY_YETI\",\"tier\":\"EPIC\"}", "[Lvl 1] Baby Yeti");
        assertEquals("LVL_1_EPIC_BABY_YETI", id);
        assertEquals(id, ProfitCatalog.rareItem("Baby Yeti","EPIC"));
        assertTrue(ProfitTracker.selected(id));
        assertTrue(ProfitItemSources.includes(ProfitCatalog.item(id),false,true,false));
        var ledger = new ProfitLedger(ProfitTracker::selected);
        ledger.announce(new ProfitChatDrops.Drop(id,1),100);
        ledger.record(INVENTORY,Map.of(id,1L),150,true);
        assertEquals(1,ledger.quantity(id,true,true));
        assertEquals(42d, ProfitMarket.parseAuction("{\"LVL_1_EPIC_BABY_YETI\":42}",0).prices().get(id));
    }
}
