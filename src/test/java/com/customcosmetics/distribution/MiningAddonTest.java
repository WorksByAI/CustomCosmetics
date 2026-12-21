// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.distribution;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.*;

class MiningAddonTest {
    @Test void landingDelayUsesContinuousGroundTimeAndIndependentThresholds() throws Exception {
        if (System.getProperty("customcosmetics.miningAddonJar") == null) return;
        var type = Class.forName("com.customskyblock.addons.mining.gameplay.MiningLanding");
        var constructor = type.getDeclaredConstructor();
        var sample = type.getDeclaredMethod("sample", Object.class, Object.class, boolean.class, long.class);
        var waiting = type.getDeclaredMethod("waiting", int.class);
        constructor.setAccessible(true);
        sample.setAccessible(true);
        waiting.setAccessible(true);
        var timer = constructor.newInstance();
        var player = new Object();
        var level = new Object();
        sample.invoke(timer, player, level, false, 0L);
        assertEquals(false, waiting.invoke(timer, 50));
        sample.invoke(timer, player, level, true, 1L);
        assertEquals(true, waiting.invoke(timer, 0));
        sample.invoke(timer, player, level, false, 10L);
        assertEquals(false, waiting.invoke(timer, 0));
        sample.invoke(timer, player, level, false, 1_000_000_009L);
        assertEquals(true, waiting.invoke(timer, 10));
        sample.invoke(timer, player, level, false, 1_000_000_010L);
        assertEquals(false, waiting.invoke(timer, 10));
        assertEquals(true, waiting.invoke(timer, 50));
        sample.invoke(timer, player, level, true, 2_000_000_000L);
        sample.invoke(timer, player, level, false, 3_000_000_000L);
        sample.invoke(timer, player, level, false, 7_999_999_999L);
        assertEquals(true, waiting.invoke(timer, 50));
        sample.invoke(timer, player, level, false, 8_000_000_000L);
        assertEquals(false, waiting.invoke(timer, 50));
        sample.invoke(timer, player, level, true, 9_000_000_000L);
        sample.invoke(timer, player, new Object(), false, 9_000_000_001L);
        assertEquals(false, waiting.invoke(timer, 50));
    }

    @Test void dangerousMiningWaitsForSlowBlocksAndRetriesAfterUnconfirmedCompletion() throws Exception {
        if (System.getProperty("customcosmetics.miningAddonJar") == null) return;
        var type = Class.forName("com.customskyblock.addons.mining.gameplay.DangerousMiningAttempt");
        var constructor = type.getDeclaredConstructor(int.class, int.class, boolean.class, net.minecraft.core.Direction.class);
        var miningTicks = type.getDeclaredMethod("miningTicks", int.class, int.class, int.class);
        var next = type.getDeclaredMethod("next", int.class, int.class, int.class);
        constructor.setAccessible(true);
        miningTicks.setAccessible(true);
        next.setAccessible(true);

        assertEquals(1, miningTicks.invoke(null, 3000, 180001, 180001));
        int ticks = (int) miningTicks.invoke(null, 3000, 180001, 2400);
        assertEquals(38, ticks);
        assertEquals(90, miningTicks.invoke(null, 3000, 180001, 1000));
        var mining = constructor.newInstance(100, 0, false, net.minecraft.core.Direction.NORTH);
        assertEquals("WAIT", next.invoke(mining, 137, ticks, 5).toString());
        assertEquals("STOP", next.invoke(mining, 138, ticks, 5).toString());
        var finishing = constructor.newInstance(138, 0, true, net.minecraft.core.Direction.NORTH);
        assertEquals("WAIT", next.invoke(finishing, 142, ticks, 5).toString());
        assertEquals("START", next.invoke(finishing, 143, ticks, 5).toString());
    }

    @Test void dangerousMinersShareARollingBudgetIncludingSwingAndAbortPackets() throws Exception {
        if (System.getProperty("customcosmetics.miningAddonJar") == null) return;
        var type = Class.forName("com.customskyblock.addons.mining.gameplay.MiningPacketBudget");
        var constructor = type.getDeclaredConstructor(LongSupplier.class);
        constructor.setAccessible(true);
        var now = new AtomicLong();
        var budget = constructor.newInstance((LongSupplier) now::get);
        var send = type.getDeclaredMethod("trySend", int.class, Runnable.class);
        send.setAccessible(true);
        var packets = new AtomicInteger();

        assertEquals(true, send.invoke(budget, 1, (Runnable) () -> {
            packets.incrementAndGet();
            now.set(100); // Finishing the abort send establishes the expiry.
        }));
        now.set(250_000_000L);
        assertEquals(true, send.invoke(budget, 2, (Runnable) () -> packets.addAndGet(2)));
        for (int i = 0; i < 17; i++) {
            assertEquals(true, send.invoke(budget, 1, (Runnable) packets::incrementAndGet));
        }
        assertEquals(20, packets.get());

        now.set(1_000_000_099L);
        assertEquals(false, send.invoke(budget, 1, (Runnable) packets::incrementAndGet));
        now.incrementAndGet();
        assertEquals(false, send.invoke(budget, 2, (Runnable) () -> packets.addAndGet(2)));
        assertEquals(true, send.invoke(budget, 1, (Runnable) packets::incrementAndGet));
        assertEquals(false, send.invoke(budget, 1, (Runnable) packets::incrementAndGet));
        now.set(1_250_000_000L);
        assertEquals(true, send.invoke(budget, 2, (Runnable) () -> packets.addAndGet(2)));
        assertEquals(23, packets.get());
    }

    @Test void keepsTheAddonSeparateAndTheHostHookOutOfLegit() throws Exception {
        String addonPath = System.getProperty("customcosmetics.miningAddonJar");
        String interfacePath = "com/customcosmetics/features/gameplay/CheatingAddon.class";
        String minerPath = "com/customskyblock/addons/mining/NearbyMining.class";
        String gameplayPath = "com/customskyblock/addons/mining/gameplay/";
        try (var client = new ZipFile(System.getProperty("customcosmetics.binaryJar"))) {
            assertNull(client.getEntry(minerPath));
            assertTrue(client.stream().noneMatch(entry -> entry.getName().startsWith(gameplayPath)));
            try (var metadata = new InputStreamReader(client.getInputStream(client.getEntry("fabric.mod.json")),StandardCharsets.UTF_8)) {
                String edition = JsonParser.parseReader(metadata).getAsJsonObject().getAsJsonObject("custom")
                    .get("customcosmetics:edition").getAsString();
                boolean cheating = "cheating".equals(edition);
                assertEquals(cheating,client.getEntry(interfacePath) != null);
                assertEquals(cheating,client.getEntry("com/customcosmetics/features/gameplay/PlayerNametags.class") != null);
                assertEquals(cheating,client.getEntry("com/customcosmetics/gui/AddonSettingsScreen.class") != null);
                assertEquals(cheating,client.getEntry("com/customcosmetics/features/gameplay/NoGemstoneDesync.class") != null);
                assertEquals(cheating,client.getEntry("com/customcosmetics/mixin/NoGemstoneDesyncMixin$PaneShape.class") != null);
            }
        }
        if (addonPath == null) return;
        try (var addon = new ZipFile(addonPath);
             var metadata = new InputStreamReader(addon.getInputStream(addon.getEntry("fabric.mod.json")),StandardCharsets.UTF_8)) {
            var mod = JsonParser.parseReader(metadata).getAsJsonObject();
            assertEquals("csb_nearby_mining",mod.get("id").getAsString());
            assertTrue(mod.getAsJsonObject("entrypoints").has("csb-cheating-addon"));
            assertFalse(mod.getAsJsonObject("entrypoints").has("client"));
            assertEquals("csb-nearby-mining.mixins.json",mod.getAsJsonArray("mixins").get(0).getAsString());
            assertNotNull(addon.getEntry("com/customskyblock/addons/mining/mixin/MiningMixinPlugin.class"));
            assertNull(addon.getEntry(minerPath));
            var entrypoints = mod.getAsJsonObject("entrypoints").getAsJsonArray("csb-cheating-addon");
            assertEquals(1,entrypoints.size());
            assertEquals("com.customskyblock.addons.mining.gameplay.SkyBlockAddon",entrypoints.get(0).getAsString());
            assertFalse(mod.getAsJsonObject("depends").has("cloth-config"));
            assertNotNull(addon.getEntry("csb-gameplay-addon.mixins.json"));
            assertNotNull(addon.getEntry("assets/csb_nearby_mining/skyblock-swords.txt"));
            for (String type : new String[]{"SkyBlockAddon", "PowderAutoWalk", "CrystalMiner", "AutoFish", "Xray", "AddonHud"}) {
                assertNotNull(addon.getEntry(gameplayPath + type + ".class"));
            }
            for (String removed : new String[]{"ProfitTracker", "StructureScan", "PlayerNametag", "CorpseEsp", "AutoReel",
                    "RandomMeow", "AutoClicker", "AutoRightClicker", "HoldLeftClick", "PlotMenu", "HudLayoutScreen", "NotifyHud"}) {
                assertNull(addon.getEntry(gameplayPath + removed + ".class"));
            }
            assertNull(addon.getEntry(interfacePath));
        }
    }

    @Test void interpolatesTheCameraBetweenTicksAlongTheShorterYawArc() throws Exception {
        if (System.getProperty("customcosmetics.miningAddonJar") == null) return;
        var type = Class.forName("com.customskyblock.addons.mining.MiningCamera");
        var sample = type.getDeclaredMethod("interpolate",float.class,float.class,float.class);
        sample.setAccessible(true);
        assertEquals(179f,sample.invoke(null,179f,-179f,0f));
        assertEquals(180f,sample.invoke(null,179f,-179f,.5f));
        assertEquals(181f,sample.invoke(null,179f,-179f,1f));
        assertEquals(-6f,sample.invoke(null,0f,-12f,.5f));
    }

    @Test void miningRotationCoversMostOfTheAngleEarlyAndSettlesWithoutOvershooting() throws Exception {
        if (System.getProperty("customcosmetics.miningAddonJar") == null) return;
        var type = Class.forName("com.customskyblock.addons.mining.MiningRotation");
        var approach = type.getDeclaredMethod("approach", float.class, double.class);
        approach.setAccessible(true);
        assertEquals(0f, approach.invoke(null, 0f, 7.5));
        assertEquals(1f, approach.invoke(null, 1f, 7.5));
        float midpoint = (float) approach.invoke(null, .5f, 7.5);
        assertTrue(midpoint > .85f && midpoint < .95f);
        assertTrue((float) approach.invoke(null, .5f, 6.25) < midpoint);
        float previous = 0;
        for (int i = 1; i <= 100; i++) {
            float next = (float) approach.invoke(null, i / 100f, 7.5);
            assertTrue(next >= previous && next <= 1);
            previous = next;
        }
    }
}
