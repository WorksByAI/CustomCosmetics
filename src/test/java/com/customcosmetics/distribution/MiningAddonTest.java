// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.distribution;

import com.google.gson.JsonParser;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.*;

class MiningAddonTest {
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
            assertNotNull(addon.getEntry(minerPath));
            var entrypoints = mod.getAsJsonObject("entrypoints").getAsJsonArray("csb-cheating-addon");
            assertEquals(1,entrypoints.size());
            assertEquals("com.customskyblock.addons.mining.gameplay.SkyBlockAddon",entrypoints.get(0).getAsString());
            assertFalse(mod.getAsJsonObject("depends").has("cloth-config"));
            assertNotNull(addon.getEntry("csb-gameplay-addon.mixins.json"));
            assertNotNull(addon.getEntry("assets/csb_nearby_mining/skyblock-swords.txt"));
            for (String type : new String[]{"SkyBlockAddon", "PowderAutoWalk", "CrystalMiner", "AutoFish", "Xray"}) {
                assertNotNull(addon.getEntry(gameplayPath + type + ".class"));
            }
            for (String removed : new String[]{"ProfitTracker", "StructureScan", "PlayerNametag", "CorpseEsp", "AutoReel",
                    "RandomMeow", "AutoClicker", "AutoRightClicker", "HoldLeftClick", "PlotMenu"}) {
                assertNull(addon.getEntry(gameplayPath + removed + ".class"));
            }
            assertNull(addon.getEntry(interfacePath));
        }
    }

    @Test void distinguishesOreBlocksAndGemstonesWithIndependentFilters() throws Exception {
        if (System.getProperty("customcosmetics.miningAddonJar") == null) return;
        var type = Class.forName("com.customskyblock.addons.mining.MiningTargets");
        var matches = type.getDeclaredMethod("mineable",Identifier.class,boolean.class,boolean.class,
            boolean.class,boolean.class,boolean.class);
        matches.setAccessible(true);
        var ruby = Identifier.fromNamespaceAndPath("minecraft","red_stained_glass_pane");
        var diamond = Identifier.fromNamespaceAndPath("minecraft","deepslate_diamond_ore");
        assertEquals(true,matches.invoke(null,ruby,false,true,false,true,false));
        assertEquals(false,matches.invoke(null,ruby,true,true,false,false,false));
        assertEquals(false,matches.invoke(null,diamond,false,true,false,true,false));
        assertEquals(true,matches.invoke(null,diamond,true,false,false,false,false));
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
}
