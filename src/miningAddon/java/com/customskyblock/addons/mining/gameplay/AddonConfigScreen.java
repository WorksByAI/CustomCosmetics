// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.features.gameplay.AddonSettings;
import com.customcosmetics.features.gameplay.AddonSettings.Category;
import com.customcosmetics.features.gameplay.AddonSettings.Entry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

final class AddonConfigScreen {
   private AddonConfigScreen() {}

   static net.minecraft.client.gui.screens.Screen create(net.minecraft.client.gui.screens.Screen parent) {
      return com.customcosmetics.features.gameplay.CheatingAddons.settings(parent, SkyBlockAddon.DISPLAY_NAME);
   }

   static List<Category> categories() {
      var cfg = AddonConfig.INSTANCE;
      var eb = new AddonSettings();
      Category general = eb.category(Component.literal("General"));
      general.addEntry(eb.startBooleanToggle(Component.literal("Ungrab Mouse"), cfg.ungrabMouse)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.ungrabMouse = value));
      general.addEntry(keybind(eb, SkyBlockAddon.ungrabMouseKey));
      general.addEntry(keybind(eb, SkyBlockAddon.openConfigKey));
      general.addEntry(eb.action(Component.literal("Edit addon HUD positions"),() -> {
         var client = Minecraft.getInstance();
         ClientUiAccess.setScreen(client,new com.customcosmetics.gui.HudLayoutEditor(ClientUiAccess.screen(client),true));
      }));
      Category mining = eb.category(Component.literal("Mining"));
      List<Entry<?>> powder = new ArrayList<>();
      powder.add(eb.startBooleanToggle(Component.literal("Enable " + SkyBlockAddon.GEMSTONE_POWDER_MACRO), cfg.powderNuker)
         .setDefaultValue(false)
         .setTooltip(Component.literal("Insta mining hardstones and ores while in Crystal Hollows. (Without Rotation!)"))
         .setSaveConsumer(value -> cfg.powderNuker = value));
      powder.add(keybind(eb, SkyBlockAddon.toggleNukerKey));
      powder.add(eb.startBooleanToggle(Component.literal("Rotate Camera"), cfg.powderTurnCamera)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.powderTurnCamera = value));
      powder.add(eb.startBooleanToggle(Component.literal("Through Walls"), cfg.powderMineThroughWalls)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.powderMineThroughWalls = value));
      powder.add(swingHand(eb, cfg.powderSwingHand, value -> cfg.powderSwingHand = value));
      powder.add(stopMiningMidAir(eb, cfg.powderStopMiningMidAir, true, value -> cfg.powderStopMiningMidAir = value));
      powder.add(landingDelay(eb, cfg.powderLandingDelayTenths, value -> cfg.powderLandingDelayTenths = value));

      powder.add(eb.startBooleanToggle(Component.literal("PathFinder"), cfg.powderAutoWalk)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.powderAutoWalk = value));
      powder.add(eb.startEnumSelector(Component.literal("PathFinder Area"), PowderWalkRegion.class,
            cfg.powderWalkRegion == null ? PowderWalkRegion.ANY : cfg.powderWalkRegion)
         .setDefaultValue(PowderWalkRegion.ANY)
         .setEnumNameProvider(value -> Component.literal(value.displayName()))
         .setSaveConsumer(value -> cfg.powderWalkRegion = value));
      powder.add(eb.startBooleanToggle(Component.literal("Rejoin when stuck"), cfg.powderAutoRecover)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.powderAutoRecover = value));
      powder.add(eb.startBooleanToggle(Component.literal("Auto Refuel Empty Drill"), cfg.powderAutoRefuel)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.powderAutoRefuel = value));
      powder.add(eb.startBooleanToggle(Component.literal("Avoid Nearby Players"), cfg.powderAvoidPlayers)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.powderAvoidPlayers = value));
      powder.add(eb.startBooleanToggle(Component.literal("Hit Mobs"), cfg.powderAutoDefend)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.powderAutoDefend = value));
      powder.add(eb.startBooleanToggle(Component.literal("Ungrab Mouse"), cfg.powderUngrabMouse)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.powderUngrabMouse = value));
      powder.add(eb.startBooleanToggle(Component.literal("Pause while a screen is open"), cfg.chestRequireNoScreen)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.chestRequireNoScreen = value));

      powder.add(eb.startBooleanToggle(Component.literal("Mining tool required"), cfg.nukeRequireTool)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.nukeRequireTool = value));
      powder.add(miningRange(eb, cfg.nukerRadius, value -> cfg.nukerRadius = value));
      powder.add(eb.startIntSlider(Component.literal("Packets per tick"), cfg.nukesPerTick, 1, 5)
         .setDefaultValue(1).setSaveConsumer(value -> cfg.nukesPerTick = value));
      powder.add(eb.startIntSlider(Component.literal("Hold ticks per target"), cfg.holdTargetTicks, 1, 20)
         .setDefaultValue(1)
         .setTooltip(Component.literal("Keep mining the same block for up to this many ticks. At 1, the target is not held."))
         .setSaveConsumer(value -> cfg.holdTargetTicks = value));
      powder.add(eb.startBooleanToggle(Component.literal("Face toward player"), cfg.playerFacingFace)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.playerFacingFace = value));
      powder.add(eb.startBooleanToggle(Component.literal("Open Chests"), cfg.powderOpenChest)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.powderOpenChest = value));
      powder.add(keybind(eb, SkyBlockAddon.toggleChestKey));
      powder.add(eb.startIntSlider(Component.literal("Maximum chest angle"), cfg.chestMaxAngle, 30, 360)
         .setDefaultValue(360).setTextGetter(value -> Component.literal(value + "°"))
         .setSaveConsumer(value -> cfg.chestMaxAngle = value));
      powder.add(eb.startBooleanToggle(Component.literal("Open chests only while mining or walking"), cfg.chestRequireMining)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.chestRequireMining = value));
      powder.add(miningDistance(eb, "Chest Reach", cfg.chestRadius, 6, value -> cfg.chestRadius = value));
      mining.addEntry(eb.startSubCategory(Component.literal(SkyBlockAddon.GEMSTONE_POWDER_MACRO), powder));
      List<Entry<?>> soft = new ArrayList<>();
      soft.add(keybind(eb, SkyBlockAddon.toggleSoftNukerKey));
      soft.add(eb.startBooleanToggle(Component.literal("Enable " + SkyBlockAddon.BLOCK_MINER), cfg.softBlockNuker)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.softBlockNuker = value));
      soft.add(eb.startBooleanToggle(Component.literal("Rotate Camera"), cfg.softTurnCamera)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.softTurnCamera = value));
      soft.add(nuker(eb, cfg.softNuker, value -> cfg.softNuker = value));
      soft.add(eb.startBooleanToggle(Component.literal("Through Walls"), cfg.softMineThroughWalls)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.softMineThroughWalls = value));
      soft.add(swingHand(eb, cfg.softSwingHand, value -> cfg.softSwingHand = value));
      soft.add(stopMiningMidAir(eb, !cfg.softNukerAllowMidAir, false, value -> cfg.softNukerAllowMidAir = !value));
      soft.add(landingDelay(eb, cfg.softLandingDelayTenths, value -> cfg.softLandingDelayTenths = value));
      soft.add(miningRange(eb, cfg.softNukerRadius,
         value -> cfg.softNukerRadius = value));
      soft.add(eb.startBooleanToggle(Component.literal("Sand"), cfg.nukeSand)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.nukeSand = value));
      soft.add(eb.startBooleanToggle(Component.literal("Red Sand"), cfg.nukeRedSand)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.nukeRedSand = value));
      soft.add(eb.startBooleanToggle(Component.literal("Gravel"), cfg.nukeGravel)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.nukeGravel = value));
      soft.add(eb.startBooleanToggle(Component.literal("Mycelium"), cfg.nukeMycelium)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.nukeMycelium = value));
      soft.add(eb.startBooleanToggle(Component.literal("Netherrack"), cfg.nukeNetherrack)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.nukeNetherrack = value));
      mining.addEntry(eb.startSubCategory(Component.literal(SkyBlockAddon.BLOCK_MINER), soft));

      List<Entry<?>> mithril = new ArrayList<>();
      mithril.add(keybind(eb, SkyBlockAddon.dwarvenMinerKey));
      mithril.add(eb.startBooleanToggle(Component.literal("Enable " + SkyBlockAddon.MITHRIL_MINER), cfg.dwarvenMiner)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.dwarvenMiner = value));
      mithril.add(eb.startBooleanToggle(Component.literal("Rotate Camera"), cfg.dwarvenTurnCamera)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.dwarvenTurnCamera = value));
      mithril.add(nuker(eb, cfg.dwarvenNuker, value -> cfg.dwarvenNuker = value));
      mithril.add(eb.startBooleanToggle(Component.literal("Through Walls"), cfg.dwarvenMineThroughWalls)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.dwarvenMineThroughWalls = value));
      mithril.add(swingHand(eb, cfg.dwarvenSwingHand, value -> cfg.dwarvenSwingHand = value));
      mithril.add(stopMiningMidAir(eb, cfg.dwarvenStopMiningMidAir, false, value -> cfg.dwarvenStopMiningMidAir = value));
      mithril.add(landingDelay(eb, cfg.dwarvenLandingDelayTenths, value -> cfg.dwarvenLandingDelayTenths = value));
      mithril.add(miningRange(eb, cfg.dwarvenMinerRadius,
         value -> cfg.dwarvenMinerRadius = value));
      mining.addEntry(eb.startSubCategory(Component.literal(SkyBlockAddon.MITHRIL_MINER), mithril));

      List<Entry<?>> gems = new ArrayList<>();
      gems.add(keybind(eb, SkyBlockAddon.gemMinerKey));
      gems.add(eb.startBooleanToggle(Component.literal("Enable " + SkyBlockAddon.GEMSTONE_MINER), cfg.gemMiner)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.gemMiner = value));
      gems.add(eb.startBooleanToggle(Component.literal("Rotate Camera"), cfg.gemTurnCamera)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.gemTurnCamera = value));
      gems.add(nuker(eb, cfg.gemNuker, value -> cfg.gemNuker = value));
      gems.add(dangerousMode(eb, cfg.gemDangerousMode, value -> cfg.gemDangerousMode = value));
      gems.add(eb.startBooleanToggle(Component.literal("Through Walls"), cfg.gemMineThroughWalls)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.gemMineThroughWalls = value));
      gems.add(swingHand(eb, cfg.gemSwingHand, value -> cfg.gemSwingHand = value));
      gems.add(stopMiningMidAir(eb, cfg.gemStopMiningMidAir, false, value -> cfg.gemStopMiningMidAir = value));
      gems.add(landingDelay(eb, cfg.gemLandingDelayTenths, value -> cfg.gemLandingDelayTenths = value));
      gems.add(miningRange(eb, cfg.gemMinerRadius,
         value -> cfg.gemMinerRadius = value));
      mining.addEntry(eb.startSubCategory(Component.literal(SkyBlockAddon.GEMSTONE_MINER), gems));

      List<Entry<?>> ores = new ArrayList<>();
      ores.add(keybind(eb, SkyBlockAddon.oreMinerKey));
      ores.add(eb.startBooleanToggle(Component.literal("Enable " + SkyBlockAddon.ORE_MINER), cfg.oreMiner)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.oreMiner = value));
      ores.add(eb.startBooleanToggle(Component.literal("Rotate Camera"), cfg.oreTurnCamera)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.oreTurnCamera = value));
      ores.add(nuker(eb, cfg.oreNuker, value -> cfg.oreNuker = value));
      ores.add(dangerousMode(eb, cfg.oreDangerousMode, value -> cfg.oreDangerousMode = value));
      ores.add(eb.startBooleanToggle(Component.literal("Through Walls"), cfg.oreMineThroughWalls)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.oreMineThroughWalls = value));
      ores.add(swingHand(eb, cfg.oreSwingHand, value -> cfg.oreSwingHand = value));
      ores.add(stopMiningMidAir(eb, cfg.oreStopMiningMidAir, false, value -> cfg.oreStopMiningMidAir = value));
      ores.add(landingDelay(eb, cfg.oreLandingDelayTenths, value -> cfg.oreLandingDelayTenths = value));
      ores.add(miningRange(eb, cfg.oreMinerRadius,
         value -> cfg.oreMinerRadius = value));
      ores.add(eb.startEnumSelector(Component.literal("Ore type"), AddonConfig.PureOre.class, cfg.crystalPureOre)
         .setDefaultValue(AddonConfig.PureOre.ALL)
         .setEnumNameProvider(value -> switch (value) {
            case OFF -> Component.literal("Off");
            case ALL -> Component.literal("All ore blocks");
            case DIAMOND -> Component.literal("Diamond");
            case GOLD -> Component.literal("Gold");
            case EMERALD -> Component.literal("Emerald");
            case IRON -> Component.literal("Iron");
            case COAL -> Component.literal("Coal");
            case LAPIS -> Component.literal("Lapis");
            case REDSTONE -> Component.literal("Redstone");
            case QUARTZ -> Component.literal("Quartz");
            case COPPER -> Component.literal("Copper");
            case NETHERITE -> Component.literal("Netherite");
         })
         .setSaveConsumer(value -> cfg.crystalPureOre = value));
      ores.add(eb.startBooleanToggle(Component.literal("Obsidian"), cfg.crystalObsidian)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.crystalObsidian = value));
      mining.addEntry(eb.startSubCategory(Component.literal(SkyBlockAddon.ORE_MINER), ores));

      List<Entry<?>> metal = new ArrayList<>();
      metal.add(keybind(eb, SkyBlockAddon.metalMinerKey));
      metal.add(eb.startBooleanToggle(Component.literal("Enable " + SkyBlockAddon.METAL_MINER), cfg.metalMiner)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.metalMiner = value));
      metal.add(eb.startBooleanToggle(Component.literal("Rotate Camera"), cfg.metalTurnCamera)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.metalTurnCamera = value));
      metal.add(nuker(eb, cfg.metalNuker, value -> cfg.metalNuker = value));
      metal.add(dangerousMode(eb, cfg.metalDangerousMode, value -> cfg.metalDangerousMode = value));
      metal.add(eb.startBooleanToggle(Component.literal("Through Walls"), cfg.metalMineThroughWalls)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.metalMineThroughWalls = value));
      metal.add(swingHand(eb, cfg.metalSwingHand, value -> cfg.metalSwingHand = value));
      metal.add(stopMiningMidAir(eb, cfg.metalStopMiningMidAir, false, value -> cfg.metalStopMiningMidAir = value));
      metal.add(landingDelay(eb, cfg.metalLandingDelayTenths, value -> cfg.metalLandingDelayTenths = value));
      metal.add(miningRange(eb, cfg.metalMinerRadius,
         value -> cfg.metalMinerRadius = value));
      metal.add(eb.startBooleanToggle(Component.literal("Umber"), cfg.metalUmber)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.metalUmber = value));
      metal.add(eb.startBooleanToggle(Component.literal("Tungsten"), cfg.metalTungsten)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.metalTungsten = value));
      metal.add(eb.startBooleanToggle(Component.literal("Tungsten's cobblestone form"), cfg.metalTungstenCobble)
         .setDefaultValue(false)
         .setTooltip(Component.literal("Mineshaft tungsten can appear as cobblestone stairs or slabs. This option can also target ordinary cobblestone."))
         .setSaveConsumer(value -> cfg.metalTungstenCobble = value));
      metal.add(eb.startBooleanToggle(Component.literal("Glacite"), cfg.metalGlacite)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.metalGlacite = value));
      metal.add(eb.startIntSlider(Component.literal("Minimum Vein Size"), Math.clamp(cfg.metalMinVeinBlocks, 1, 12), 1, 12)
         .setDefaultValue(4).setSaveConsumer(value -> cfg.metalMinVeinBlocks = value)
         .setTooltip(Component.literal("Count nearby connected blocks of the same metal, including the target.")));
      mining.addEntry(eb.startSubCategory(Component.literal(SkyBlockAddon.METAL_MINER), metal));

      List<Entry<?>> sharedMining = new ArrayList<>();
      var defaults = new AddonConfig();
      sharedMining.add(eb.startBooleanToggle(Component.literal("Vanilla Mining"), cfg.vanillaMining)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.vanillaMining = value)
         .setTooltip(Component.literal("Hold vanilla attack with or without Rotate Camera. Without rotation, aim at a target manually. Nuker still uses packets.")));
      sharedMining.add(eb.startIntSlider(Component.literal("Dangerous Mode Batch Size"), cfg.dangerousMiningBatchSize(),
            1, MiningPacketBudget.MAX_PACKETS)
         .setDefaultValue(defaults.dangerousMiningBatchSize)
         .setSaveConsumer(value -> cfg.dangerousMiningBatchSize = value)
         .setTooltip(Component.literal("Maximum blocks started in the same tick. All Dangerous Mode packets share the 20-packet-per-second limit.")));
      sharedMining.add(eb.startBooleanToggle(Component.literal("Dangerous Mode Debug"), cfg.dangerousMiningDebug)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.dangerousMiningDebug = value)
         .setTooltip(Component.literal("Show Dangerous Mode packets and server crack stages in local chat and logs/latest.log.")));
      sharedMining.add(eb.startBooleanToggle(Component.literal("Target Outline"), cfg.miningTargetOutline)
         .setDefaultValue(defaults.miningTargetOutline).setSaveConsumer(value -> cfg.miningTargetOutline = value));
      sharedMining.add(eb.startColorField(Component.literal("Target Outline Color"), cfg.miningTargetOutlineColor)
         .setDefaultValue(defaults.miningTargetOutlineColor)
         .setSaveConsumer(value -> cfg.miningTargetOutlineColor = value));
      sharedMining.add(eb.startDecimalSlider(Component.literal("Target Outline Thickness"), cfg.miningOutlineWidth(),
            AddonConfig.MIN_MINING_OUTLINE_WIDTH_TENTHS, AddonConfig.MAX_MINING_OUTLINE_WIDTH_TENTHS)
         .setDefaultValue(defaults.miningTargetOutlineWidth)
         .setTextGetter(value -> Component.literal(String.format(Locale.ROOT, "%.1f px", value)))
         .setSaveConsumer(value -> cfg.miningTargetOutlineWidth = value));
      sharedMining.add(eb.startEnumSelector(Component.literal("Target Shape"), AddonConfig.MiningTargetShape.class,
            cfg.miningTargetShape == null ? defaults.miningTargetShape : cfg.miningTargetShape)
         .setDefaultValue(defaults.miningTargetShape)
         .setEnumNameProvider(value -> Component.literal(value.label))
         .setTooltip(Component.literal("Use the full block or its collision shape for aiming and the target outline."))
         .setSaveConsumer(value -> cfg.miningTargetShape = value));
      sharedMining.add(eb.startIntSlider(Component.literal("Min Head Rotation Time"), cfg.headRotationTimeMin,
            AddonConfig.MIN_HEAD_ROTATION_TIME_MS, AddonConfig.MAX_HEAD_ROTATION_TIME_MS)
         .setDefaultValue(defaults.headRotationTimeMin)
         .setTextGetter(value -> Component.literal(value + " ms"))
         .setTooltip(Component.literal("A duration between these limits is chosen when each turn begins."))
         .setSaveConsumer(value -> cfg.headRotationTimeMin = value));
      sharedMining.add(eb.startIntSlider(Component.literal("Max Head Rotation Time"), cfg.headRotationTimeMax,
            AddonConfig.MIN_HEAD_ROTATION_TIME_MS, AddonConfig.MAX_HEAD_ROTATION_TIME_MS)
         .setDefaultValue(defaults.headRotationTimeMax)
         .setTextGetter(value -> Component.literal(value + " ms"))
         .setSaveConsumer(value -> cfg.headRotationTimeMax = value));
      sharedMining.add(eb.startIntSlider(Component.literal("Max Head Rotation Angle"),
            cfg.maximumHeadRotationAngle(), 0, 360)
         .setDefaultValue(defaults.maxHeadRotationAngle)
         .setTextGetter(value -> Component.literal(value + "°"))
         .setTooltip(Component.literal("Skip targets beyond this angle from your view. 0° only mines where you already aim."))
         .setSaveConsumer(value -> cfg.maxHeadRotationAngle = value));
      sharedMining.add(eb.startBooleanToggle(Component.literal("Tools only"), cfg.crystalRequireTool)
         .setDefaultValue(defaults.crystalRequireTool).setSaveConsumer(value -> cfg.crystalRequireTool = value));
      sharedMining.add(eb.startBooleanToggle(Component.literal("Auto-Detect Mining Speed"), cfg.autoMiningSpeed)
         .setDefaultValue(defaults.autoMiningSpeed).setSaveConsumer(value -> cfg.autoMiningSpeed = value)
         .setTooltip(Component.literal("Read Mining Speed from Tab or open Heart of the Mountain and Your Equipment to estimate it.")));
      sharedMining.add(eb.startBooleanToggle(Component.literal("Auto Pickaxe Ability"), cfg.autoMiningAbility)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.autoMiningAbility = value)
         .setTooltip(Component.literal("Use the selected pickaxe ability when it is ready and a miner is breaking blocks.")));
      sharedMining.add(eb.startIntField(Component.literal("Fallback Mining Speed"), cfg.crystalMiningSpeed)
         .setMin(100).setMax(60000).setDefaultValue(defaults.crystalMiningSpeed).setSaveConsumer(value -> cfg.crystalMiningSpeed = value));
      sharedMining.add(eb.startIntSlider(Component.literal("Max lead"), cfg.crystalLeadTicks, 0, 15)
         .setDefaultValue(defaults.crystalLeadTicks).setTextGetter(value -> Component.literal(value + " ticks"))
         .setSaveConsumer(value -> cfg.crystalLeadTicks = value));
      mining.addEntry(eb.startSubCategory(Component.literal("Mining Settings"), sharedMining));
      Category fishing = eb.category(Component.literal("Fishing"));
      List<Entry<?>> fish = new ArrayList<>();
      fish.add(
         eb.startBooleanToggle(Component.literal("Enable Auto Fish"), cfg.autoFish)
            .setDefaultValue(false)
            .setSaveConsumer(value -> cfg.autoFish = value)
      );
      fish.add(keybind(eb, SkyBlockAddon.autoFishKey));
      var autoCast = eb.startBooleanToggle(Component.literal("Auto Cast"), cfg.autoFishCast)
         .setDefaultValue(false)
         .setSaveConsumer(value -> cfg.autoFishCast = value);
      fish.add(autoCast);
      try {
         autoCast.setFullWidth();
      } catch (NoSuchMethodError olderHost) {
         fish.add(eb.startTextDescription(Component.empty()));
      }
      fish.add(fishDelay(eb, "Min Reel Delay", cfg.autoFishReelDelayMinMs, defaults.autoFishReelDelayMinMs,
         AddonConfig.MAX_FISH_REEL_DELAY_MS, value -> cfg.autoFishReelDelayMinMs = value));
      fish.add(fishDelay(eb, "Max Reel Delay", cfg.autoFishReelDelayMaxMs, defaults.autoFishReelDelayMaxMs,
         AddonConfig.MAX_FISH_REEL_DELAY_MS, value -> cfg.autoFishReelDelayMaxMs = value));
      fish.add(fishDelay(eb, "Min Cast Delay", cfg.autoFishCastDelayMinMs, defaults.autoFishCastDelayMinMs,
         AddonConfig.MAX_FISH_CAST_DELAY_MS, value -> cfg.autoFishCastDelayMinMs = value));
      fish.add(fishDelay(eb, "Max Cast Delay", cfg.autoFishCastDelayMaxMs, defaults.autoFishCastDelayMaxMs,
         AddonConfig.MAX_FISH_CAST_DELAY_MS, value -> cfg.autoFishCastDelayMaxMs = value));
      var autoKill = eb.startBooleanToggle(Component.literal("Auto Kill"), cfg.autoFishAutoKill)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.autoFishAutoKill = value);
      fish.add(autoKill);
      fish.add(eb.startBooleanToggle(Component.literal("Cast Weapon After Every Reel"), cfg.autoFishCastOnReel)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.autoFishCastOnReel = value)
         .setTooltip(Component.literal("After each reel, apply Weapon Tilt and right-click Weapon Slot once, even without a sea creature. Overrides Auto Kill and Batch Kill.")));
      fish.add(eb.startIntSlider(Component.literal("Weapon Slot"), Math.clamp(cfg.autoFishWeaponSlot, 1, 9), 1, 9)
         .setDefaultValue(defaults.autoFishWeaponSlot).setSaveConsumer(value -> cfg.autoFishWeaponSlot = value)
         .setTooltip(Component.literal("Hotbar slot used for the weapon cast or for Hyperion, Flaming Flay, and Soul Whip in Auto Kill.")));
      fish.add(eb.startEnumSelector(Component.literal("Attack"), AutoFishCombat.Attack.class, AutoFishCombat.attack(cfg))
         .setDefaultValue(defaults.autoFishAttack).setEnumNameProvider(attack -> Component.literal(attack.label))
         .setSaveConsumer(value -> cfg.autoFishAttack = value));
      var weaponTiltTooltip = Component.literal("Tilt from your current view. -100% looks straight down, 0% holds your view, and +100% looks straight up.");
      int tiltLimit = AddonConfig.MAX_FISH_WEAPON_TILT;
      fish.add(eb.startIntSlider(Component.literal("Min Weapon Tilt"), cfg.minimumFishWeaponTilt(), -tiltLimit, tiltLimit)
         .setDefaultValue(defaults.autoFishWeaponTiltMin).setTextGetter(value -> Component.literal(value + "%"))
         .setTooltip(weaponTiltTooltip)
         .setSaveConsumer(value -> cfg.autoFishWeaponTiltMin = value));
      fish.add(eb.startIntSlider(Component.literal("Max Weapon Tilt"), cfg.maximumFishWeaponTilt(), -tiltLimit, tiltLimit)
         .setDefaultValue(defaults.autoFishWeaponTiltMax).setTextGetter(value -> Component.literal(value + "%"))
         .setTooltip(weaponTiltTooltip)
         .setSaveConsumer(value -> cfg.autoFishWeaponTiltMax = value));
      fish.add(eb.startBooleanToggle(Component.literal("Batch Kill"), cfg.autoFishBatchKill)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.autoFishBatchKill = value));
      fish.add(eb.startIntSlider(Component.literal("Sea Creatures per Batch"), AutoFishCombat.batchSize(cfg), 2, 10)
         .setDefaultValue(defaults.autoFishBatchSize).setSaveConsumer(value -> cfg.autoFishBatchSize = value));
      fish.add(eb.startBooleanToggle(Component.literal("Auto-select Melee"), cfg.autoFishSelectMelee)
         .setDefaultValue(defaults.autoFishSelectMelee).setSaveConsumer(value -> cfg.autoFishSelectMelee = value)
         .setTooltip(Component.literal("Use the melee slot for Shielded sea creatures and when Hyperion meets high magic resistance.")));
      fish.add(eb.startIntSlider(Component.literal("Melee Slot"), Math.clamp(cfg.autoFishMeleeSlot, 0, 9), 0, 9)
         .setDefaultValue(defaults.autoFishMeleeSlot).setSaveConsumer(value -> cfg.autoFishMeleeSlot = value)
         .setTooltip(Component.literal("0 uses Weapon Slot. Select an empty slot to punch.")));
      fishing.addEntry(eb.startSubCategory(Component.literal("Auto Fish"), fish));
      Category visual = eb.category(Component.literal("Visual"));
      List<Entry<?>> radar = new ArrayList<>();
      radar.add(keybind(eb, SkyBlockAddon.toggleRadarKey));
      radar.add(backgroundOpacity(eb, cfg.radarBackgroundOpacity, value -> cfg.radarBackgroundOpacity = value));
      radar.add(
         eb.startTextDescription(
               Component.literal("Move and resize in the HUD Editor.")
            )

      );
      radar.add(
         eb.startBooleanToggle(Component.literal("Enable Player Radar"), cfg.playerRadar)
            .setDefaultValue(false)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     "Lists nearby players on screen: name / distance / height difference, sorted by distance."
                  )
               }
            )
            .setSaveConsumer(value -> cfg.playerRadar = value)

      );
      radar.add(
         eb.startIntSlider(Component.literal("Search radius"), cfg.radarRadius, 8, 256)
            .setDefaultValue(50)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     "Search radius (blocks, 3D distance). WARNING also limited by server tracking distance;"
                        + "most servers only send 48~96 blocks - a bigger number cannot list players you were never sent"
                  )
               }
            )
            .setTextGetter(value -> Component.literal(value + " blocks"))
            .setSaveConsumer(value -> cfg.radarRadius = value)

      );
      radar.add(
         eb.startIntSlider(Component.literal("Max rows"), cfg.radarMaxEntries, 1, 30)
            .setDefaultValue(10)
            .setTooltip(new Component[]{Component.literal("How many rows to list; the rest collapse into +N more")})
            .setTextGetter(value -> Component.literal(value + " rows"))
            .setSaveConsumer(value -> cfg.radarMaxEntries = value)

      );
      radar.add(
         eb.startIntSlider(Component.literal("Scale"), cfg.radarScalePercent, 50, 200)
            .setDefaultValue(AddonConfig.DEFAULT_RADAR_SCALE_PERCENT)
            .setTextGetter(value -> Component.literal(value + "%"))
            .setSaveConsumer(value -> cfg.radarScalePercent = value)

      );
      radar.add(
         eb.startBooleanToggle(Component.literal("Backdrop"), cfg.radarBackground)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     "A translucent black backdrop keeps it readable over snow or white builds. Off leaves text only"
                  )
               }
            )
            .setSaveConsumer(value -> cfg.radarBackground = value)

      );
      radar.add(
         eb.startBooleanToggle(Component.literal("Hide NPCs"), cfg.radarHideNpc)
            .setDefaultValue(true)
            .setTooltip(new Component[]{Component.literal("Do not list NPCs (same detection as Nametag)")})
            .setSaveConsumer(value -> cfg.radarHideNpc = value)

      );
      radar.add(
         eb.startBooleanToggle(Component.literal("Show height difference"), cfg.radarShowHeight)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     "Height difference: +5m green (above you) / -12m red (below you). Hidden within 1 block. Off leaves name and distance only"
                  )
               }
            )
            .setSaveConsumer(value -> cfg.radarShowHeight = value)

      );
      addGroup(
         visual,
         eb,
         "Player Radar",
         "Nearby player list: one per row, name/distance/height, sorted by distance.",
         radar
      );
      List<Entry<?>> esp = new ArrayList<>();
      esp.add(keybind(eb, SkyBlockAddon.toggleChestEspKey));
      esp.add(
         eb.startBooleanToggle(Component.literal("Enable Chest ESP"), cfg.chestEsp)
            .setDefaultValue(false)
            .setTooltip(new Component[]{Component.literal("Outlines nearby chests.")})
            .setSaveConsumer(value -> cfg.chestEsp = value)

      );
      esp.add(
         eb.startIntSlider(Component.literal("ESP range"), cfg.chestEspRadius, 8, 64)
            .setDefaultValue(32)
            .setTooltip(
               new Component[]{
                  Component.literal("ESP range (blocks). Default 32 covers basically everything in view")
               }
            )
            .setTextGetter(value -> Component.literal(value + " blocks"))
            .setSaveConsumer(value -> cfg.chestEspRadius = value)

      );
      esp.add(
         eb.startBooleanToggle(Component.literal("Through walls"), cfg.chestEspThroughWall)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal("Boxes ignore occlusion and always draw on top. Off means walls hide them")
               }
            )
            .setSaveConsumer(value -> cfg.chestEspThroughWall = value)

      );
      esp.add(
         eb.startBooleanToggle(Component.literal("Filled boxes"), cfg.chestEspFill)
            .setDefaultValue(false)
            .setTooltip(
               new Component[]{
                  Component.literal("Add a translucent fill inside the box. Off leaves outlines only, for a cleaner view")
               }
            )
            .setSaveConsumer(value -> cfg.chestEspFill = value)

      );
      addGroup(
         visual,
         eb,
         "Chest ESP",
         "Chest ESP: outlines nearby chests, visible through walls by default.",
         esp
      );
      List<Entry<?>> xray = new ArrayList<>();
      xray.add(keybind(eb, SkyBlockAddon.xrayKey));
      xray.add(
         eb.startBooleanToggle(Component.literal("Enable Xray"), cfg.xray)
            .setDefaultValue(false)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     "Real xray: non-target blocks are not rendered at all (not made transparent - they are never compiled), so ores show every face."
                        + "★ The world genuinely disappears - navigate by memory or a minimap, or turn xray off while walking."
                        + "★ Toggling rebuilds chunks once (a short hitch)."
                  )
               }
            )
            .setSaveConsumer(value -> cfg.xray = value)

      );
      xray.add(
         eb.startIntSlider(Component.literal("Render style"), cfg.xrayMode, 0, 2)
            .setDefaultValue(1)
            .setTextGetter(v -> {
               return Component.literal(switch (v) {
                  case 0 -> "Cull (dots)";
                  case 1 -> "Translucent glass";
                  default -> "Glass outline";
               });
            })
            .setTooltip(
               new Component[]{
                  Component.literal(
                     "Translucent glass: terrain becomes stained glass and the engine blends it back-to-front - real translucency, with shapes, layers and ores all still readable."
                        + "\nGlass outline: plain glass, grid lines only - a blueprint look that keeps the structure readable."
                        + "\nCull (dots): turns a share of the terrain into air. Cheapest, but looks like swiss cheese up close."
                        + "\n★ Glass mode puts the whole terrain in the translucent layer, so it costs a bit more; switch back to culling if it stutters."
                  )
               }
            )
            .setSaveConsumer(value -> cfg.xrayMode = value)

      );
      xray.add(
         eb.startIntSlider(Component.literal("Terrain see-through (%)"), cfg.xrayOpacity, 0, 100)
            .setDefaultValue(65)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     "100% = only ores, terrain gone (the old behaviour); 65% = you still see the terrain outline and the ores at a glance; 0% = nothing removed."
                        + "\n★ This culls blocks by coordinate hash - it reads as translucency from a distance and as a dot pattern up close. Minecraft bakes blend state into pipeline objects; real alpha would mean replacing both the vanilla and the Sodium terrain pipelines, and getting it wrong means a black screen."
                        + "\n★ Changes apply after about half a second (chunks are not rebuilt while you drag, or it would stutter)."
                  )
               }
            )
            .setSaveConsumer(value -> cfg.xrayOpacity = value)

      );
      xray.add(
         eb.startBooleanToggle(Component.literal("Full bright"), cfg.xrayFullBright)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     "Blocks are hidden but lighting is unchanged, so deep areas stay black - this maxes out brightness while xray is on."
                        + "Your original brightness is restored when xray is turned off."
                  )
               }
            )
            .setSaveConsumer(value -> cfg.xrayFullBright = value)

      );
      xray.add(
         eb.startBooleanToggle(
               Component.literal("Show gems / ores / Mithril / Titanium / Glacite / Obsidian"), cfg.xrayShowSpecial
            )
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     "Reuses the miners' block map (one source of truth), so what a miner can mine is exactly what xray shows."
                  )
               }
            )
            .setSaveConsumer(value -> cfg.xrayShowSpecial = value)

      );
      xray.add(
         eb.startBooleanToggle(Component.literal("Show Umber / Tungsten"), cfg.xrayShowMetal)
            .setDefaultValue(false)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     "Terracotta / clay / cobblestone family."
                        + "WARNING: off by default - these cover the Glacite Tunnels; turning this on floods the screen and makes it worse."
                        + "Only enable for dedicated Tungsten / Umber runs."
                  )
               }
            )
            .setSaveConsumer(value -> cfg.xrayShowMetal = value)

      );
      xray.add(
         eb.startBooleanToggle(Component.literal("Hide grey clay / terracotta fill"), cfg.xrayHideGrayClay)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     "Hardened clay (grey-brown) and clay (grey-white) are the terrain itself in the Glacite Tunnels and Mines of Divan, not ore."
                        + "\n★ They share the block map with Umber / Tungsten, so enabling that floods the screen with grey walls - worse than no xray at all."
                        + "\n★ With this on, only the recognisable brown terracotta / red sandstone / cobblestone stay visible."
                  )
               }
            )
            .setSaveConsumer(value -> cfg.xrayHideGrayClay = value)

      );
      addGroup(
         visual,
         eb,
         "Xray",
         "Non-target blocks are not rendered at all, so ores expose every face.",
         xray
      );
      return eb.categories();
   }

   private static Entry<?> backgroundOpacity(AddonSettings settings, int opacity, IntConsumer save) {
      return settings.startIntSlider(Component.literal("Background Opacity"), opacity, 0, 100)
         .setDefaultValue(63)
         .setTextGetter(value -> Component.literal(value + "%"))
         .setSaveConsumer(save::accept);
   }

   private static Entry<KeyMapping> keybind(AddonSettings settings, KeyMapping mapping) {
      return settings.fillKeybindingField(Component.translatable(mapping.getName()), mapping);
   }

   private static Entry<?> fishDelay(AddonSettings settings, String label, int current, int defaults, int limit, IntConsumer save) {
      int milliseconds = Math.clamp(current, 0, limit);
      try {
         return settings.startPreciseDecimalSlider(Component.literal(label), milliseconds / 1000.0, 0, limit)
            .setDefaultValue(defaults / 1000.0)
            .setTextGetter(value -> Component.literal(String.format(Locale.ROOT, "%.3f s", value)))
            .setSaveConsumer(value -> save.accept((int) Math.round(value * 1000)));
      } catch (NoSuchMethodError olderHost) {
         // The released host accepts whole numbers in its slider input field.
         return settings.startIntSlider(Component.literal(label + " (input ms)"), milliseconds, 0, limit)
            .setDefaultValue(defaults)
            .setTextGetter(value -> Component.literal(String.format(Locale.ROOT, "%.3f s", value / 1000.0)))
            .setSaveConsumer(save::accept);
      }
   }

   private static Entry<Double> miningRange(AddonSettings settings, double current, java.util.function.DoubleConsumer save) {
      if (!Double.isFinite(current)) current = AddonConfig.DEFAULT_MINING_RANGE;
      return miningDistance(settings, "Range", current, AddonConfig.DEFAULT_MINING_RANGE, save);
   }

   private static Entry<Double> landingDelay(AddonSettings settings, int tenths, IntConsumer save) {
      return settings.startDecimalSlider(Component.literal("Mining Delay After Landing"),
            Math.clamp(tenths, 0, MiningLanding.MAX_TENTHS) / 10.0, 0, MiningLanding.MAX_TENTHS)
         .setDefaultValue(1.0)
         .setTextGetter(value -> Component.literal(String.format(Locale.ROOT, "%.1f s", value)))
         .setTooltip(Component.literal("Wait before mining and turning again when Stop Mining While in Mid-Air is enabled."))
         .setSaveConsumer(value -> save.accept((int) Math.round(value * 10)));
   }

   private static Entry<Boolean> stopMiningMidAir(AddonSettings settings, boolean enabled, boolean defaultValue,
                                                java.util.function.Consumer<Boolean> save) {
      return settings.startBooleanToggle(Component.literal("Stop Mining While in Mid-Air"), enabled)
         .setDefaultValue(defaultValue).setSaveConsumer(save);
   }

   private static Entry<Boolean> swingHand(AddonSettings settings, boolean enabled, java.util.function.Consumer<Boolean> save) {
      return settings.startBooleanToggle(Component.literal("Swing Hand"), enabled)
         .setDefaultValue(true).setSaveConsumer(save);
   }

   private static Entry<Boolean> nuker(AddonSettings settings, boolean enabled, java.util.function.Consumer<Boolean> save) {
      return settings.startBooleanToggle(Component.literal("Nuker"), enabled)
         .setDefaultValue(false)
         .setTooltip(Component.literal("Mine nearby targets without rotating the camera."))
         .setSaveConsumer(save);
   }

   private static Entry<Boolean> dangerousMode(AddonSettings settings, boolean enabled, java.util.function.Consumer<Boolean> save) {
      return settings.startBooleanToggle(Component.literal("Dangerous Mode"), enabled)
         .setDefaultValue(false)
         .setTooltip(Component.literal("Requires Nuker. Attempts multiple nearby targets without turning, with 20 packets per second shared across miners. Pauses automatic mining abilities."))
         .setSaveConsumer(save);
   }

   private static Entry<Double> miningDistance(AddonSettings settings, String label, double current,
                                                double initial, java.util.function.DoubleConsumer save) {
      return settings.startDecimalSlider(Component.literal(label), AddonConfig.miningDistance(current), 10,
            AddonConfig.MAX_MINING_DISTANCE_TENTHS)
         .setDefaultValue(initial).setSaveConsumer(save::accept);
   }

   private static void addGroup(Category category, AddonSettings eb, String title, String tooltip, List<Entry<?>> entries) {
      category.addEntry(eb.startSubCategory(Component.literal(title),entries)
         .setTooltip(Component.literal(tooltip)));
   }
}
