package com.customcosmetics.features.hud;

import com.customcosmetics.config.ConfigManager;
import org.junit.jupiter.api.Test;
import java.util.*;

import static com.customcosmetics.features.hud.ProfitLedger.Source.INVENTORY;
import static com.customcosmetics.features.hud.ProfitLedger.Source.SACK;
import static org.junit.jupiter.api.Assertions.*;

class ProfitTrackerTest {
    @Test void activeTimePausesAtTheConfiguredLimitAndResumesOnNewLoot() {
        var time=new ProfitUptime();
        time.gain(1000,15_000);
        assertEquals(15_000,time.elapsed(90_000,15_000));
        assertTrue(time.idle(16_000,15_000));
        time.gain(90_000,15_000);
        assertFalse(time.idle(90_000,15_000));
        assertEquals(16_000,time.elapsed(91_000,15_000));
        time.gain(91_000,120_000);
        assertEquals(44_000,time.elapsed(119_000,120_000));
        assertFalse(time.idle(119_000,120_000));
    }
    @Test void parsesAnySackAndKeepsCategoryInformationForNewItems() {
        String added="§aAdded items:\n+2,500 Mithril (Mining Sack)\n+3 Pufferfish (Fishing Sack)\n+2 Carrot (Agronomy Sack)"
            +"\n+1 Uncatalogued Spring Leaf (Foraging Sack)";
        String removed="Removed items:\n-160 Mithril (Mining Sack)";
        var changes=ProfitCatalog.changes(List.of(added,added,removed));
        assertEquals(Map.of("MITHRIL_ORE",2340L,"RAW_FISH-3",3L,"CARROT_ITEM",2L,"SACK/uncatalogued spring leaf",1L),changes);
        assertTrue(ProfitCatalog.item("RAW_FISH-3").categories().contains(ProfitCatalog.Category.FISHING));
        assertEquals(Set.of(ProfitCatalog.Category.FORAGING),ProfitCatalog.item("SACK/uncatalogued spring leaf").categories());
    }

    @Test void inventoryDiffOnlyReportsChangesToCombinedCounts() {
        assertEquals(Map.of("HYPERION",1L,"CARROT_ITEM",-1L),ProfitInventory.difference(Map.of("CARROT_ITEM",3L,"DIAMOND",2L),
            Map.of("CARROT_ITEM",2L,"DIAMOND",2L,"HYPERION",1L)));
    }

    @Test void fastContainerTransfersCannotAddProfitOrKeepTrackingPaused() {
        var inventory=new ProfitInventory();
        var ledger=new ProfitLedger();
        inventory.start(0);
        assertTrue(inventory.acceptsPickups(2_000));
        inventory.guardContainer(2_050);
        inventory.guardContainer(2_120);
        assertFalse(ledger.record(INVENTORY,Map.of("DARK_CLAYMORE",1L),2_200,inventory.acceptsPickups(2_200)));
        assertTrue(ledger.isEmpty());
        assertTrue(ledger.record(INVENTORY,Map.of("WOLF_TOOTH",1L),3_370,inventory.acceptsPickups(3_370)));
        assertEquals(1,ledger.count(INVENTORY,"WOLF_TOOTH"));
    }

    @Test void confirmsOnlyListedRewardsWithActualInventoryGainsInEitherOrder() {
        var receipts=new ProfitDropReceipts();
        var ledger=new ProfitLedger();
        ledger.record(INVENTORY,Map.of("FUMING_POTATO_BOOK",2L,"DARK_CLAYMORE",1L),1_900,false);
        assertFalse(receipts.read("    Fuming Potato Book",1_910));
        assertTrue(receipts.read("  OBSIDIAN CHEST REWARDS\n    RARE REWARD! Fuming Potato Book",2_000));
        assertTrue(receipts.reconcile(ledger,2_000));
        assertEquals(1,ledger.count(INVENTORY,"FUMING_POTATO_BOOK"));
        assertEquals(0,ledger.count(INVENTORY,"DARK_CLAYMORE"));
        assertTrue(receipts.read("    Enchanted Book (Last Stand I)",2_020));
        assertFalse(receipts.reconcile(ledger,2_025));
        ledger.record(INVENTORY,Map.of("ENCHANTMENT_ULTIMATE_LAST_STAND_1",1L),2_100,false);
        assertTrue(receipts.reconcile(ledger,2_100));
        assertEquals(1,ledger.count(INVENTORY,"ENCHANTMENT_ULTIMATE_LAST_STAND_1"));
        assertFalse(receipts.reconcile(ledger,2_150));
    }

    @Test void aReceiptDoesNotDuplicateAnAlreadyCountedOrExpiredItem() {
        var receipts=new ProfitDropReceipts();
        var ledger=new ProfitLedger();
        receipts.read("WOOD CHEST REWARDS\n    Fuming Potato Book",1_000);
        ledger.record(INVENTORY,Map.of("FUMING_POTATO_BOOK",1L),1_100,true);
        assertFalse(receipts.reconcile(ledger,1_140));
        ledger.record(INVENTORY,Map.of("FUMING_POTATO_BOOK",1L),1_300,false);
        assertFalse(receipts.reconcile(ledger,1_300));
        receipts.read("WOOD CHEST REWARDS\n    Dark Claymore",2_000);
        ledger.record(INVENTORY,Map.of("DARK_CLAYMORE",1L),5_001,false);
        assertFalse(receipts.reconcile(ledger,5_001));
        assertEquals(1,ledger.count(INVENTORY,"FUMING_POTATO_BOOK"));
        assertEquals(0,ledger.count(INVENTORY,"DARK_CLAYMORE"));
    }

    @Test void jackpotCountsTheDeliveredQuantityOnceAcrossInventoryAndSackPaths() {
        var receipts=new ProfitDropReceipts();
        var ledger=new ProfitLedger();
        assertTrue(receipts.read("§aJACKPOT! §eYou just §aDOUBLED §ea Wolf Tooth x118!",1_000));
        ledger.record(INVENTORY,Map.of("WOLF_TOOTH",120L),1_100,false);
        assertTrue(receipts.reconcile(ledger,1_100));
        assertEquals(118,ledger.count(INVENTORY,"WOLF_TOOTH"));
        assertFalse(receipts.reconcile(ledger,1_200));

        assertTrue(receipts.read("JACKPOT! You just DOUBLED a Wolf Tooth x72!",5_000));
        ledger.record(SACK,Map.of("WOLF_TOOTH",72L),5_100,true);
        assertFalse(receipts.reconcile(ledger,5_100));
        assertEquals(72,ledger.count(SACK,"WOLF_TOOTH"));
    }

    @Test void jackpotAndChestReceiptCanArriveInEitherOrder() {
        String chest="OBSIDIAN CHEST REWARDS\n    Fuming Potato Book";
        String jackpot="JACKPOT! You just DOUBLED a Fuming Potato Book!";
        for (boolean chestFirst : List.of(false,true)) {
            var receipts=new ProfitDropReceipts();
            var ledger=new ProfitLedger();
            receipts.read(chestFirst ? chest : jackpot,1_000);
            ledger.record(INVENTORY,Map.of("FUMING_POTATO_BOOK",2L),1_050,false);
            assertTrue(receipts.reconcile(ledger,1_050));
            receipts.read(chestFirst ? jackpot : chest,1_100);
            receipts.reconcile(ledger,1_100);
            ledger.record(INVENTORY,Map.of("FUMING_POTATO_BOOK",1L),1_150,false);
            assertFalse(receipts.reconcile(ledger,1_150));
            assertEquals(2,ledger.count(INVENTORY,"FUMING_POTATO_BOOK"));
        }
    }

    @Test void deletedLootAddsNothingAndDoesNotDeductPreviousDrops() {
        String chest="OBSIDIAN CHEST REWARDS\n    Dark Claymore";
        String deletion="WOMP WOMP! You just DELETED a Dark Claymore!";
        for (boolean chestFirst : List.of(false,true)) {
            var receipts=new ProfitDropReceipts();
            var ledger=new ProfitLedger();
            ledger.record(INVENTORY,Map.of("DARK_CLAYMORE",1L),1_000,true);
            receipts.read(chestFirst ? chest : deletion,5_000);
            assertFalse(receipts.reconcile(ledger,5_000));
            receipts.read(chestFirst ? deletion : chest,5_050);
            ledger.record(INVENTORY,Map.of("DARK_CLAYMORE",1L),5_100,false);
            assertFalse(receipts.reconcile(ledger,5_100));
            assertEquals(1,ledger.count(INVENTORY,"DARK_CLAYMORE"));
        }
    }

    @Test void fullItemQuantitiesPreserveGroupingAndFractionalUnits() {
        assertEquals("2,364",ProfitTracker.quantity(2364));
        assertEquals("2,364.125",ProfitTracker.quantity(2364.125));
    }

    @Test void quantityItemProfitAndTotalProfitFormatsAreIndependent() {
        boolean quantities=ConfigManager.profitTrackerCompactQuantities;
        boolean itemValues=ConfigManager.miningProfitFullValues;
        boolean totals=ConfigManager.profitTrackerFullTotals;
        try {
            ConfigManager.profitTrackerCompactQuantities=false;
            ConfigManager.miningProfitFullValues=false;
            ConfigManager.profitTrackerFullTotals=true;
            assertEquals("2,364",ProfitTracker.displayQuantity(2364));
            assertEquals("8.30M",ProfitTracker.displayItemValue(8_300_000));
            assertEquals("8,584,923",ProfitTracker.displayTotalValue(8_584_923));

            ConfigManager.profitTrackerCompactQuantities=true;
            ConfigManager.miningProfitFullValues=true;
            ConfigManager.profitTrackerFullTotals=false;
            assertEquals("2.36K",ProfitTracker.displayQuantity(2364));
            assertEquals("0.125",ProfitTracker.displayQuantity(.125));
            assertEquals("8,300,000",ProfitTracker.displayItemValue(8_300_000));
            assertEquals("8.58M",ProfitTracker.displayTotalValue(8_584_923));
        } finally {
            ConfigManager.profitTrackerCompactQuantities=quantities;
            ConfigManager.miningProfitFullValues=itemValues;
            ConfigManager.profitTrackerFullTotals=totals;
        }
    }

    @Test void carriesInventoryCreditAcrossDepositsWithoutAddingASackCredit() {
        var ledger=new ProfitLedger();
        ledger.record(INVENTORY,Map.of("CARROT_ITEM",160L),1000,true);
        ledger.record(SACK,Map.of("CARROT_ITEM",160L),2000,true);
        ledger.record(INVENTORY,Map.of("CARROT_ITEM",-160L),3000,true);
        assertEquals(160,ledger.count(INVENTORY,"CARROT_ITEM"));
        assertEquals(0,ledger.count(SACK,"CARROT_ITEM"));
    }

    @Test void sackWithdrawalDoesNotCountInInventoryEvenWhenPacketArrivesFirst() {
        var ledger=new ProfitLedger();
        ledger.record(INVENTORY,Map.of("CARROT_ITEM",8L),1000,true);
        ledger.record(SACK,Map.of("CARROT_ITEM",-8L),30_000,true);
        assertTrue(ledger.isEmpty());
    }

    @Test void quickCraftReplacesTrackedInventoryInputAndIgnoresPreexistingStock() {
        var ledger=new ProfitLedger();
        ledger.record(INVENTORY,Map.of("CARROT_ITEM",160L),1000,true);
        ledger.record(INVENTORY,Map.of("CARROT_ITEM",-320L),2000,false);
        ledger.record(SACK,Map.of("ENCHANTED_CARROT",2L),30_000,false);
        assertEquals(1,ledger.count(SACK,"ENCHANTED_CARROT"));
        assertEquals(0,ledger.count(INVENTORY,"CARROT_ITEM"));
    }

    @Test void quickCraftReconcilesWhenTheOutputNotificationArrivesFirst() {
        var ledger=new ProfitLedger();
        ledger.record(INVENTORY,Map.of("CARROT_ITEM",160L),1000,true);
        ledger.record(SACK,Map.of("ENCHANTED_CARROT",1L),2000,false);
        assertEquals(0,ledger.count(SACK,"ENCHANTED_CARROT"));
        ledger.record(INVENTORY,Map.of("CARROT_ITEM",-160L),3000,false);
        assertEquals(1,ledger.count(SACK,"ENCHANTED_CARROT"));
        assertEquals(0,ledger.count(INVENTORY,"CARROT_ITEM"));
    }

    @Test void oldUntrackedIngredientsDoNotBecomeProfitWhenCompactedInSack() {
        var ledger=new ProfitLedger();
        ledger.record(SACK,Map.of("MITHRIL_ORE",160L),1000,true);
        ledger.record(SACK,Map.of("MITHRIL_ORE",-160L,"ENCHANTED_MITHRIL",1L),2000,true);
        ledger.record(SACK,Map.of("MITHRIL_ORE",-160L,"ENCHANTED_MITHRIL",1L),3000,true);
        assertEquals(1,ledger.count(SACK,"ENCHANTED_MITHRIL"));
        assertEquals(0,ledger.count(SACK,"MITHRIL_ORE"));
    }

    @Test void prefersInstantSellThenAuctionLowestBinAndSupportsLegacyIds() {
        var bazaar=ProfitMarket.parse("""
            {"success":true,"lastUpdated":42,"products":{
            "INK_SACK:4":{"sell_summary":[{"pricePerUnit":9}],"buy_summary":[{"pricePerUnit":11}]},
            "FLAWLESS_JADE_GEM":{"sell_summary":[{"pricePerUnit":4096000}]}}}
            """);
        var auction=ProfitMarket.parseAuction("""
            {"INK_SACK:4":12,"HYPERION":500000000,"INVALID":-4,"NOTE":"example"}
            """,45);
        assertEquals(42,bazaar.updatedAt());
        assertEquals(45,auction.updatedAt());
        assertEquals(2,auction.prices().size());
        assertEquals(9,ProfitTracker.marketPrice(ProfitCatalog.item("INK_SACK-4"),bazaar.prices(),auction.prices(),"DEFAULT"));
        assertEquals(500_000_000,ProfitTracker.marketPrice(ProfitCatalog.item("HYPERION"),bazaar.prices(),auction.prices(),"DEFAULT"));
        assertEquals(8,ProfitTracker.marketPrice(ProfitCatalog.item("ROUGH_JADE_GEM"),bazaar.prices(),auction.prices(),"FLAWLESS"));
    }
}
