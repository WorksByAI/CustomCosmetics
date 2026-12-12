package com.customcosmetics.features.hud;

import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.waypoint.SkyblockIslands;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.*;

import static com.customcosmetics.features.hud.ProfitLedger.Source.INVENTORY;
import static com.customcosmetics.features.hud.ProfitLedger.Source.SACK;
import static org.junit.jupiter.api.Assertions.*;

class ProfitTrackerTest {
    @Test void retriesCanProceedAfterAMarketResponseStallsMidBody() throws Exception {
        var bodyStarted = new CountDownLatch(1);
        var releaseBody = new CountDownLatch(1);
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/stalled",exchange -> {
            try (exchange) {
                exchange.sendResponseHeaders(200,2);
                exchange.getResponseBody().write('1');
                exchange.getResponseBody().flush();
                bodyStarted.countDown();
                try { releaseBody.await(); }
                catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
            }
        });
        server.createContext("/ready",exchange -> {
            try (exchange) {
                exchange.sendResponseHeaders(200,1);
                exchange.getResponseBody().write('2');
            }
        });
        server.createContext("/error",exchange -> {
            try (exchange) { exchange.sendResponseHeaders(503,-1); }
        });
        server.start();
        try {
            var root = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
            var request = ProfitMarket.download(root.resolve("/stalled"),Duration.ofSeconds(2));
            assertTrue(bodyStarted.await(2,TimeUnit.SECONDS));
            var error = assertThrows(ExecutionException.class,() -> request.get(5,TimeUnit.SECONDS));
            assertInstanceOf(TimeoutException.class,error.getCause());
            assertEquals("connection timed out",ProfitMarket.failureDescription(error.getCause()));
            releaseBody.countDown();
            assertEquals("2",ProfitMarket.download(root.resolve("/ready")).get(5,TimeUnit.SECONDS));
            var unavailable = assertThrows(ExecutionException.class,
                () -> ProfitMarket.download(root.resolve("/error")).get(5,TimeUnit.SECONDS));
            assertEquals("HTTP 503",ProfitMarket.failureDescription(unavailable.getCause()));
        } finally {
            releaseBody.countDown();
            server.stop(0);
        }
    }

    @Test void refreshesItemMetadataFromTheLiveFeedsWithoutLosingCompactionRecipes() {
        var items=JsonParser.parseString("""
            {"success":true,"items":[
              {"id":"COBBLESTONE","name":"Cobblestone","npc_sell_price":2,"tier":"COMMON"},
              {"id":"ENCHANTED_COBBLESTONE","name":"Enchanted Cobblestone","npc_sell_price":320},
              {"id":"G_TEST_FISH","name":"Golemforge Test Fish","npc_sell_price":12.5,"tier":"RARE"}
            ]}""").getAsJsonObject();
        var sacks=JsonParser.parseString("""
            {"sacks":{"Fishing Sack":{"contents":["G_TEST_FISH"]}}}""").getAsJsonObject();
        var refreshed=ProfitCatalog.merge(ProfitCatalogSync.parse(items,true),ProfitCatalogSync.parse(sacks,false));
        var fish=refreshed.items().get("G_TEST_FISH");
        assertEquals(12.5,fish.npc());
        assertTrue(fish.sack());
        assertEquals(Set.of(ProfitCatalog.Category.FISHING),fish.categories());
        assertEquals(0x5555FF,refreshed.colors().get("G_TEST_FISH"));
        assertEquals(fish,refreshed.names().get("golemforge test fish").getFirst());
        var compressed=refreshed.items().get("ENCHANTED_COBBLESTONE");
        assertEquals("COBBLESTONE",compressed.ingredient());
        assertEquals(160,compressed.units());
        assertThrows(IllegalArgumentException.class,()->ProfitCatalogSync.parse(new com.google.gson.JsonObject(),true));
    }

    @Test void bundledUpdatesAndExistingIslandScopeWorkOffline() {
        assertNotNull(ProfitCatalog.item("SALMON_GENERATOR_1"));
        assertNotNull(ProfitCatalog.item("ENDLESS_BUSHEL"));
        assertEquals("Golemforge",SkyblockIslands.name("hypixel:mining_1"));
        assertEquals("mining_1",SkyblockIslands.normalize("mining_1"));
    }

    private static ProfitChatDrops.Drop rare(String line) {
        return ProfitChatDrops.read(Component.literal(line),line);
    }

    @Test void aHelmetOutcomeCanOnlyChangeAnAdjacentRareDropAnnouncement() {
        var chat=new ProfitChatDrops();
        var accepted=new ArrayList<ProfitChatDrops.Drop>();
        String deleted="WOMP WOMP! You just DELETED a Hamster Wheel x4!";
        String doubled="JACKPOT! You just DOUBLED a Packmaster Shard!";
        chat.accept(Component.literal(deleted),deleted,1_000,accepted::add);
        chat.accept(Component.literal(doubled),doubled,1_010,accepted::add);
        chat.flush(3_000,accepted::add);
        assertTrue(accepted.isEmpty());

        String hamster="VERY RARE DROP! (4x Hamster Wheel) (+133✯ Magic Find)";
        String shard="VERY RARE DROP! (Packmaster Shard) (+133✯ Magic Find)";
        chat.accept(Component.literal(hamster),hamster,4_000,accepted::add);
        chat.accept(Component.literal(deleted),deleted,4_030,accepted::add);
        chat.accept(Component.literal(shard),shard,4_060,accepted::add);
        chat.accept(Component.literal(doubled),doubled,4_090,accepted::add);
        chat.flush(6_000,accepted::add);
        assertEquals(List.of(new ProfitChatDrops.Drop("SHARD_PACKMASTER",2)),accepted);

        var ledger=new ProfitLedger();
        ledger.record(INVENTORY,Map.of("HAMSTER_WHEEL",4L),6_050,true);
        assertEquals(4,ledger.quantity("HAMSTER_WHEEL",true,true));
    }

    @Test void readsRareDropTiersAndHuntingMessagesWithoutCountingBroadcastsOrTransfers() {
        assertEquals(new ProfitChatDrops.Drop("SHARD_PACKMASTER",1),
            rare("§5VERY RARE DROP! §6(Packmaster Shard) §b(+133✯ Magic Find)"));
        assertEquals(new ProfitChatDrops.Drop("WILSON_ENGINEERING_PLANS",1),
            rare("CRAZY RARE DROP! (Wilson's Engineering Plans) (+133✯ Magic Find)"));
        assertEquals(new ProfitChatDrops.Drop("ENCHANTED_BLAZE_POWDER",16),
            rare("PRAY TO RNGESUS DROP! (16x Enchanted Blaze Powder) (+133✯ Magic Find)"));
        assertEquals(new ProfitChatDrops.Drop("MUTANT_NETHER_STALK",9),
            rare("RARE DROP! Mutant Nether Wart x9 (+134☘)"));
        assertEquals(new ProfitChatDrops.Drop("GRIFFIN_FEATHER",1),rare("RARE DROP! You dug out a Griffin Feather!"));
        assertEquals(new ProfitChatDrops.Drop("SHARD_HIVETHIEF",2),rare("You caught x2 Hivethief Shards!"));
        assertEquals(new ProfitChatDrops.Drop("SHARD_HONEYBUZZ",1),rare("You caught a Honeybuzz Shard!"));
        assertEquals(new ProfitChatDrops.Drop("LVL_1_BABY_YETI_EPIC",1),rare("§6§lPET DROP! §r§5Baby Yeti §b(+168✯ Magic Find)"));
        assertNull(rare("RNG DROP! [MVP+] SomePlayer just found a Wither Shield!"));
        assertNull(rare("You sent 2 Scarf Shards to your Hunting Box!"));
        assertNull(rare("RARE DROP! Enchanted Book (+133✯ Magic Find)"));
        assertNull(rare("JACKPOT! You just DOUBLED a Wolf Tooth x118!"));
    }

    @Test void deduplicatesAnnouncementsWithInventoryOrDelayedSackDeliveriesInEitherOrder() {
        for (var source : List.of(INVENTORY,SACK)) {
            long delivery=source==SACK ? 25_000 : 2_500;
            for (boolean chatFirst : List.of(false,true)) {
                var ledger=new ProfitLedger();
                var drop=new ProfitChatDrops.Drop("WOLF_TOOTH",8);
                if (chatFirst) ledger.announce(drop,1_000);
                ledger.record(source,Map.of("WOLF_TOOTH",10L),delivery,true);
                if (!chatFirst) ledger.announce(drop,delivery+500);
                assertEquals(10,ledger.quantity("WOLF_TOOTH",true,true));
                assertEquals(8,ledger.quantity("WOLF_TOOTH",false,false));
                ledger.remove("WOLF_TOOTH");
                assertTrue(ledger.isEmpty());
            }
        }
    }

    @Test void carriesUnmatchedHuntingDropsAndMatchesOnlyTheAnnouncedAmount() {
        var ledger=new ProfitLedger();
        ledger.announce(new ProfitChatDrops.Drop("SHARD_PACKMASTER",1),1_000);
        ledger.announce(new ProfitChatDrops.Drop("WOLF_TOOTH",8),2_000);
        ledger.record(INVENTORY,Map.of("WOLF_TOOTH",2L),2_100,true);
        ledger.record(SACK,Map.of("WOLF_TOOTH",3L),3_000,true);
        assertEquals(1,ledger.quantity("SHARD_PACKMASTER",true,true));
        assertEquals(8,ledger.quantity("WOLF_TOOTH",true,true));
        ledger.record(INVENTORY,Map.of("WOLF_TOOTH",4L),3_100,true);
        assertEquals(9,ledger.quantity("WOLF_TOOTH",true,true));
        ledger.record(INVENTORY,Map.of("WOLF_TOOTH",4L),8_000,true);
        assertEquals(13,ledger.quantity("WOLF_TOOTH",true,true));
    }

    @Test void highlightsRealGainsForTenSecondsWithoutRestartingOnDuplicateReports() {
        var ledger=new ProfitLedger();
        ledger.announce(new ProfitChatDrops.Drop("HAMSTER_WHEEL",4),1_000);
        assertTrue(ledger.recentlyGained("HAMSTER_WHEEL",10_999));
        ledger.record(INVENTORY,Map.of("HAMSTER_WHEEL",4L),2_000,true);
        assertEquals(4,ledger.quantity("HAMSTER_WHEEL",true,true));
        assertFalse(ledger.recentlyGained("HAMSTER_WHEEL",11_000));

        ledger.record(INVENTORY,Map.of("DARK_CLAYMORE",1L),11_100,false);
        assertFalse(ledger.recentlyGained("DARK_CLAYMORE",11_100));
        ledger.record(SACK,Map.of("HAMSTER_WHEEL",2L),12_000,true);
        assertTrue(ledger.recentlyGained("HAMSTER_WHEEL",12_000));
        assertEquals(6,ledger.quantity("HAMSTER_WHEEL",true,true));
        ledger.remove("HAMSTER_WHEEL");
        assertFalse(ledger.recentlyGained("HAMSTER_WHEEL",12_001));
    }

    @Test void observesExactRawPurseAndPiggyBalances() {
        assertEquals(new BigDecimal("83123576.5"),PurseDisplay.balance("§6Purse: §e83,123,576.5 §7(+4)"));
        assertEquals(new BigDecimal("2500"),PurseDisplay.balance("Piggy: 2,500"));
        assertNull(PurseDisplay.balance("Purse: 1,00"));
        assertNull(PurseDisplay.balance("Bits: 3,000"));
    }

    @Test void tracksNetPurseChangesWithoutTreatingANewBaselineAsProfit() {
        var purse=new ProfitPurse();
        assertFalse(purse.observe(new BigDecimal("200"),1_000));
        assertFalse(purse.observe(new BigDecimal("350.5"),2_000));
        assertFalse(purse.observe(new BigDecimal("340.25"),2_500));
        assertTrue(purse.observe(new BigDecimal("340.25"),3_500));
        assertEquals(140.25,purse.total());
        purse.rebase();
        assertFalse(purse.observe(new BigDecimal("1000000"),5_000));
        assertFalse(purse.observe(null,5_100));
        assertFalse(purse.observe(new BigDecimal("9000000"),6_000));
        assertEquals(140.25,purse.total());
        purse.reset();
        assertEquals(0,purse.total());
        assertEquals("-1.50M",ProfitTracker.compact(-1_500_000));
    }

    @Test void excludesTransfersWhenThePurseOrTransactionMessageArrivesFirst() {
        for (String text : List.of(
                "Withdrew 10M coins! There's now 20M coins left in the account!",
                "You have withdrawn 10M coins! You now have 20M coins in your account!",
                "Deposited 10M coins! There's now 20M coins in the account!",
                "[Bazaar] Claimed 10,000,000 coins from selling 10 items at 1,000,000 each!",
                "[Bazaar] Claiming orders...",
                "You claimed Greater Backpack from [VIP] Seller's auction!")) {
            assertNotEquals(ProfitPurse.Transfer.NONE,ProfitPurse.message(text),text);
            for (boolean messageFirst : List.of(false,true)) {
                var purse=new ProfitPurse();
                purse.observe(BigDecimal.ZERO,1_000);
                if (messageFirst) purse.excludeTransfer(1_950);
                purse.observe(new BigDecimal("10000000"),2_000);
                if (!messageFirst) purse.excludeTransfer(2_050);
                assertFalse(purse.observe(new BigDecimal("10000000"),4_000),text);
                assertEquals(0,purse.total(),text);
                purse.observe(new BigDecimal("10000002"),4_100);
                assertTrue(purse.observe(new BigDecimal("10000002"),5_600),text);
                assertEquals(2,purse.total(),text);
            }
        }
        assertEquals(ProfitPurse.Transfer.NONE,ProfitPurse.message("[Bazaar] Your order was filled!"));
        assertEquals(ProfitPurse.Transfer.NONE,ProfitPurse.message("You claimed the Chronomatron rewards!"));
        assertEquals(ProfitPurse.Transfer.MARKET,ProfitPurse.menu("bin auction view"));
        assertEquals(ProfitPurse.Transfer.MARKET,ProfitPurse.menu("manage orders"));
        assertEquals(ProfitPurse.Transfer.BANK,ProfitPurse.menu("withdraw coins"));
        assertEquals(ProfitPurse.Transfer.NONE,ProfitPurse.menu("obsidian chest rewards"));
    }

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

    @Test void firstSackGainSeedsUptimeAndMakesTheHourlyRateAvailableImmediately() {
        long window=ProfitTracker.sackWindowMillis("§a[Sacks] +15,303 items, -15,392 items. §7(Last 14s.)");
        assertEquals(14_000,window);
        assertEquals(0,ProfitTracker.sackWindowMillis("[Sacks] +1 item."));
        assertEquals(0,ProfitTracker.sackWindowMillis("[Sacks] +1 item. (Last 0s.)"));

        var time=new ProfitUptime();
        long idleLimit=60_000;
        time.gain(20_000,idleLimit,window);
        assertEquals(14_000,time.elapsed(20_000,idleLimit));
        assertTrue(time.elapsed(20_000,idleLimit)>=time.minimumRateMillis(idleLimit));
        time.gain(34_000,idleLimit,window);
        assertEquals(28_000,time.elapsed(34_000,idleLimit));
        assertFalse(time.idle(93_999,idleLimit));
        assertTrue(time.idle(94_000,idleLimit));

        time.reset();
        time.gain(100_000,idleLimit);
        time.gain(105_000,idleLimit,window);
        assertEquals(5_000,time.elapsed(105_000,idleLimit));
        assertEquals(30_000,time.minimumRateMillis(idleLimit));
    }

    @Test void firstSackGainUsesTheFullReportedWindowEvenIfItExceedsTheIdleLimit() {
        var time=new ProfitUptime();
        time.gain(50_000,15_000,30_000);
        assertEquals(30_000,time.elapsed(50_000,15_000));
        assertFalse(time.idle(50_000,15_000));
        assertEquals(31_000,time.elapsed(51_000,15_000));
    }

    @Test void aSackGainAfterIdleCreditsItsWindowUpToTheIdleLimit() {
        long idleLimit=15_000;
        for (long sackWindow : new long[]{11_000,30_000}) {
            var time=new ProfitUptime();
            for (long now=0; now<=585_000; now+=5_000) time.gain(now,idleLimit);
            assertTrue(time.idle(900_000,idleLimit));
            assertEquals(600_000,time.elapsed(900_000,idleLimit));

            time.gain(900_000,idleLimit,sackWindow);
            long resumed=600_000+Math.min(sackWindow,idleLimit);
            assertEquals(resumed,time.elapsed(900_000,idleLimit));
            assertFalse(time.idle(900_000,idleLimit));
            time.gain(905_000,idleLimit,sackWindow);
            assertEquals(resumed+5_000,time.elapsed(905_000,idleLimit));
        }
    }

    @Test void manualPauseFreezesTimeUntilResumeEvenIfSackGainsKeepArriving() {
        var time=new ProfitUptime();
        long idleLimit=15_000;
        time.gain(10_000,idleLimit,11_000);
        time.togglePause(14_000,idleLimit);
        time.gain(40_000,idleLimit,30_000);
        assertTrue(time.manuallyPaused());
        assertFalse(time.idle(60_000,idleLimit));
        assertEquals(15_000,time.elapsed(60_000,idleLimit));
        time.togglePause(60_000,idleLimit);
        assertFalse(time.manuallyPaused());
        assertEquals(15_000,time.elapsed(60_000,idleLimit));
        time.gain(62_000,idleLimit,30_000);
        assertEquals(17_000,time.elapsed(62_000,idleLimit));
        time.reset();
        assertEquals(0,time.elapsed(80_000,idleLimit));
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

    @Test void separatesDocumentedDropsFromCraftingSmeltingAndForgeRecipes() {
        for (String id : List.of("COBBLESTONE","WHEAT","HAMSTER_WHEEL","ENCHANTED_COBBLESTONE")) {
            var drop = ProfitCatalog.item(id);
            assertNotNull(drop,id);
            assertTrue(ProfitItemSources.includes(drop,false,true,false),id);
            assertFalse(ProfitItemSources.includes(drop,false,false,true),id);
        }
        for (String id : List.of("HYPERION","ASPECT_OF_THE_VOID","GLASS","TITANIUM_DRILL_1")) {
            var craft = ProfitCatalog.item(id);
            assertNotNull(craft,id);
            assertFalse(ProfitItemSources.includes(craft,false,true,false),id);
            assertTrue(ProfitItemSources.includes(craft,false,false,true),id);
        }
    }

    @Test void anExplicitDungeonRewardStillCountsWhenUnverifiedPickupsDoNot() {
        var ledger = new ProfitLedger();
        ledger.record(INVENTORY,Map.of("DARK_CLAYMORE",2L),1_100,true);
        var reward = new ProfitDungeonRewards.Reward("Dark Claymore",null);
        assertEquals(1,ledger.confirmDungeonReward(reward,1,1_000,1_200).matched());
        assertEquals(1d,ledger.quantity("DARK_CLAYMORE",false,false,true,true));
        assertEquals(0d,ledger.quantity("DARK_CLAYMORE",false,false,false,false));
        assertEquals(2d,ledger.quantity("DARK_CLAYMORE",false,true,true,true));
    }

    @Test void ignoresARejectedThrowAndCountsAnyAdditionalPickup() {
        var inventory = new ProfitInventory();
        inventory.expectDrop("WOLF_TOOTH",2,100);
        var removed = new java.util.HashMap<>(Map.of("WOLF_TOOTH",-2L));
        inventory.reconcileDrops(removed,200);
        assertTrue(removed.isEmpty());

        var bouncedBack = new java.util.HashMap<>(Map.of("WOLF_TOOTH",3L,"HAMSTER_WHEEL",1L));
        inventory.reconcileDrops(bouncedBack,400);
        assertEquals(Map.of("WOLF_TOOTH",1L,"HAMSTER_WHEEL",1L),bouncedBack);
    }

    @Test void tracksPickupsWhenTheDropWasBlockedBeforeRemovalOrHasExpired() {
        var inventory = new ProfitInventory();
        inventory.expectDrop("WOLF_TOOTH",1,100);
        var pickup = new java.util.HashMap<>(Map.of("WOLF_TOOTH",1L));
        inventory.reconcileDrops(pickup,200);
        assertEquals(Map.of("WOLF_TOOTH",1L),pickup);

        inventory.reconcileDrops(new java.util.HashMap<>(Map.of("WOLF_TOOTH",-1L)),300);
        inventory.reconcileDrops(pickup,2_101);
        assertEquals(Map.of("WOLF_TOOTH",1L),pickup);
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
        var receipts=new ProfitDungeonRewards();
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
        var receipts=new ProfitDungeonRewards();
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

    @Test void countsDeliveredLootWithoutInterpretingHelmetMessages() {
        var receipts=new ProfitDungeonRewards();
        var ledger=new ProfitLedger();
        assertFalse(receipts.read("JACKPOT! You just DOUBLED a Wolf Tooth x118!",1_000));
        assertFalse(receipts.read("WOMP WOMP! You just DELETED a Jungle Log x8!",1_050));
        assertTrue(ledger.isEmpty());

        ledger.record(SACK,Map.of("WOLF_TOOTH",118L),1_100,true);
        ledger.record(INVENTORY,Map.of("WOLF_TOOTH",72L),1_200,true);
        assertFalse(receipts.reconcile(ledger,1_200));
        assertEquals(118,ledger.count(SACK,"WOLF_TOOTH"));
        assertEquals(72,ledger.count(INVENTORY,"WOLF_TOOTH"));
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
            assertEquals("8.3m",ProfitTracker.displayItemValue(8_300_000));
            assertEquals("8,584,923",ProfitTracker.displayTotalValue(8_584_923));

            ConfigManager.profitTrackerCompactQuantities=true;
            ConfigManager.miningProfitFullValues=true;
            ConfigManager.profitTrackerFullTotals=false;
            assertEquals("2.36K",ProfitTracker.displayQuantity(2364));
            assertEquals("0.125",ProfitTracker.displayQuantity(.125));
            assertEquals("8,300,000",ProfitTracker.displayItemValue(8_300_000));
            assertEquals("8.6m",ProfitTracker.displayTotalValue(8_584_923));
        } finally {
            ConfigManager.profitTrackerCompactQuantities=quantities;
            ConfigManager.miningProfitFullValues=itemValues;
            ConfigManager.profitTrackerFullTotals=totals;
        }
    }

    @Test void coinAbbreviationsUseLowercaseUnitsAndTheirOwnPrecision() {
        assertEquals("12k",ProfitTracker.compactCoins(12_348));
        assertEquals("1.0m",ProfitTracker.compactCoins(999_500));
        assertEquals("4.1m",ProfitTracker.compactCoins(4_149_000));
        assertEquals("-1.25b",ProfitTracker.compactCoins(-1_250_000_000));
        assertEquals("1.00b",ProfitTracker.compactCoins(999_950_000));
    }

    @Test void clearingPurseProfitKeepsTheObservedBalance() {
        var purse=new ProfitPurse();
        purse.observe(BigDecimal.valueOf(1_000),1_000);
        purse.observe(BigDecimal.valueOf(1_100),2_000);
        purse.observe(BigDecimal.valueOf(1_100),3_500);
        assertEquals(100,purse.total());
        purse.clearTotal();
        assertEquals(0,purse.total());
        purse.observe(BigDecimal.valueOf(1_120),4_000);
        assertTrue(purse.observe(BigDecimal.valueOf(1_120),5_500));
        assertEquals(20,purse.total());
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

    @Test void compactionPreservesRawRemaindersUntilWholeSackOutputsAreReported() {
        var ledger=new ProfitLedger();
        ledger.record(INVENTORY,Map.of("COBBLESTONE",2643L),1_000,true);
        ledger.record(INVENTORY,Map.of("COBBLESTONE",-2720L),2_000,false);
        assertEquals(2643,ledger.quantity("COBBLESTONE",true,true));
        assertEquals(0,ledger.quantity("ENCHANTED_COBBLESTONE",true,true));

        ledger.record(SACK,Map.of("ENCHANTED_COBBLESTONE",17L),3_000,false);
        assertEquals(16,ledger.quantity("ENCHANTED_COBBLESTONE",true,true));
        assertEquals(83,ledger.quantity("COBBLESTONE",true,true));
    }

    @Test void compactionWaitsForEnoughInputChangesToMatchAWholeRecipe() {
        var ledger=new ProfitLedger();
        ledger.record(INVENTORY,Map.of("COBBLESTONE",161L),1_000,true);
        ledger.record(INVENTORY,Map.of("COBBLESTONE",-70L),1_100,false);
        ledger.record(SACK,Map.of("ENCHANTED_COBBLESTONE",1L),1_200,false);
        assertEquals(161,ledger.quantity("COBBLESTONE",true,true));
        assertEquals(0,ledger.quantity("ENCHANTED_COBBLESTONE",true,true));
        ledger.record(INVENTORY,Map.of("COBBLESTONE",-90L),1_300,false);
        assertEquals(1,ledger.quantity("ENCHANTED_COBBLESTONE",true,true));
        assertEquals(1,ledger.quantity("COBBLESTONE",true,true));
    }

    @Test void usesTheSelectedBazaarSideThenAuctionLowestBinAndSupportsLegacyIds() {
        var bazaar=ProfitMarket.parse("""
            {"success":true,"lastUpdated":42,"products":{
            "INK_SACK:4":{"sell_summary":[{"pricePerUnit":9}],"buy_summary":[{"pricePerUnit":11}]},
            "FLAWLESS_JADE_GEM":{"sell_summary":[{"pricePerUnit":4096000}],"buy_summary":[{"pricePerUnit":5120000}]},
            "CARROT_ITEM":{"sell_summary":[],"buy_summary":[{"pricePerUnit":15}]}}}
            """);
        var auction=ProfitMarket.parseAuction("""
            {"INK_SACK:4":12,"HYPERION":500000000,"INVALID":-4,"NOTE":"example"}
            """,45);
        assertEquals(42,bazaar.updatedAt());
        assertEquals(45,auction.updatedAt());
        assertEquals(2,auction.prices().size());
        String previous=ConfigManager.profitTrackerBazaarPrice;
        try {
            ConfigManager.profitTrackerBazaarPrice="instant_sell";
            var sell=ProfitTracker.bazaarValuation(bazaar);
            assertEquals(9,ProfitTracker.marketPrice(ProfitCatalog.item("INK_SACK-4"),sell,auction.prices(),"DEFAULT"));
            assertEquals(8,ProfitTracker.marketPrice(ProfitCatalog.item("ROUGH_JADE_GEM"),sell,auction.prices(),"FLAWLESS"));
            assertFalse(sell.containsKey("CARROT_ITEM"));

            ConfigManager.profitTrackerBazaarPrice="instant_buy";
            var buy=ProfitTracker.bazaarValuation(bazaar);
            assertEquals(11,ProfitTracker.marketPrice(ProfitCatalog.item("INK_SACK-4"),buy,auction.prices(),"DEFAULT"));
            assertEquals(10,ProfitTracker.marketPrice(ProfitCatalog.item("ROUGH_JADE_GEM"),buy,auction.prices(),"FLAWLESS"));
            assertEquals(15,ProfitTracker.marketPrice(ProfitCatalog.item("CARROT_ITEM"),buy,auction.prices(),"DEFAULT"));
            assertEquals(500_000_000,ProfitTracker.marketPrice(ProfitCatalog.item("HYPERION"),buy,auction.prices(),"DEFAULT"));
        } finally {
            ConfigManager.profitTrackerBazaarPrice=previous;
        }
    }
}
