// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

public class AddonConfig {
   private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("customcosmetics/addon.json");
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static boolean loaded;
   private static final int CURRENT_CONFIG_VERSION = 14;
   public static AddonConfig INSTANCE = freshConfig();

   private static AddonConfig freshConfig() {
      var config = new AddonConfig();
      config.configVersion = CURRENT_CONFIG_VERSION;
      return config;
   }

   public static void load() {
      if (loaded) return;
      loaded = true;
      try {
         Path oldFolder = FILE.getParent().resolve("addons");
         Path oldFile = oldFolder.resolve("gameplay.json");
         Path input = Files.isRegularFile(FILE) ? FILE : oldFile;
         if (Files.isRegularFile(input)) {
            try (var reader = Files.newBufferedReader(input)) {
               var config = GSON.fromJson(reader,AddonConfig.class);
               if (config != null) INSTANCE = config;
            }
         }
         if (INSTANCE.miningTargetShape == null) INSTANCE.miningTargetShape = MiningTargetShape.COLLISION;
         if (INSTANCE.applyMigrations(false) || !Files.exists(FILE)) save();
      } catch (IOException | RuntimeException error) {
         INSTANCE = freshConfig();
         LoggerFactory.getLogger("CustomSkyBlock/Addon").warn("Could not load addon settings",error);
      }
   }

   public static void save() {
      try {
         Files.createDirectories(FILE.getParent());
         Path temporary = Files.createTempFile(FILE.getParent(),"addon-",".tmp");
         try {
            try (var writer = Files.newBufferedWriter(temporary)) { GSON.toJson(INSTANCE,writer); }
            try { Files.move(temporary,FILE,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException ignored) { Files.move(temporary,FILE,StandardCopyOption.REPLACE_EXISTING); }
         } finally {
            Files.deleteIfExists(temporary);
         }
      } catch (IOException | RuntimeException error) {
         LoggerFactory.getLogger("CustomSkyBlock/Addon").warn("Could not save addon settings",error);
      }
   }

   static final int MAX_MINING_DISTANCE_TENTHS = 60;
   static final double DEFAULT_MINING_RANGE = 5.5;

   static double miningDistance(double value) {
      return Double.isFinite(value) ? Math.clamp(value, 1.0, MAX_MINING_DISTANCE_TENTHS / 10.0) : 4.0;
   }

   public double softNukerRadius = DEFAULT_MINING_RANGE;
   private Boolean miningTurnCamera;
   private Boolean miningAllowObstructedTargets;

   public boolean powderNuker = false;
   public boolean powderTurnCamera = false;
   public boolean powderAutoWalk = false;
   public boolean powderAutoRecover = false;
   public boolean powderAutoRefuel = false;
   public boolean powderAvoidPlayers = true;
   public boolean powderAutoDefend = false;
   public boolean powderUngrabMouse = false;
   public boolean ungrabMouse = false;
   public int chestMaxAngle = 360;
   public PowderWalkRegion powderWalkRegion = PowderWalkRegion.ANY;
   public boolean powderOpenChest = true;

   boolean openChestsActive() {
      return powderNuker && powderOpenChest;
   }
   public double nukerRadius = DEFAULT_MINING_RANGE;
   public int nukesPerTick = 1;
   public int holdTargetTicks = 1;
   static final int DEFAULT_MINING_OUTLINE_COLOR = 0x8FD9FF;
   static final double DEFAULT_MINING_OUTLINE_WIDTH = 5.0;
   static final int MIN_MINING_OUTLINE_WIDTH_TENTHS = 10;
   static final int MAX_MINING_OUTLINE_WIDTH_TENTHS = 80;
   public boolean miningTargetOutline = true;
   public boolean vanillaMining;
   public boolean dangerousMiningDebug;
   public int dangerousMiningBatchSize = 2;
   public int miningTargetOutlineColor = DEFAULT_MINING_OUTLINE_COLOR;
   public double miningTargetOutlineWidth = DEFAULT_MINING_OUTLINE_WIDTH;
   public MiningTargetShape miningTargetShape = MiningTargetShape.COLLISION;
   private Boolean nukeTargetOutline;

   int dangerousMiningBatchSize() {
      return Math.clamp(dangerousMiningBatchSize, 1, MiningPacketBudget.MAX_PACKETS);
   }

   double miningOutlineWidth() {
      return Double.isFinite(miningTargetOutlineWidth) ? Math.clamp(miningTargetOutlineWidth,
         MIN_MINING_OUTLINE_WIDTH_TENTHS / 10.0, MAX_MINING_OUTLINE_WIDTH_TENTHS / 10.0) : DEFAULT_MINING_OUTLINE_WIDTH;
   }
   public boolean playerFacingFace = true;
   public boolean powderMineThroughWalls = false;
   public boolean powderSwingHand = true;
   public int powderLandingDelayTenths = 10;
   public boolean powderStopMiningMidAir = true;

   public int configVersion = 0;
   public boolean nukeRequireTool = true;
   public boolean chestRequireMining = true;
   public double chestRadius = 6;
   public boolean chestRequireNoScreen = true;
   public boolean chestEsp = false;
   public int chestEspRadius = 32;
   public boolean chestEspThroughWall = true;
   public boolean chestEspFill = false;
   public boolean playerRadar = false;
   public int radarRadius = 50;
   public int radarMaxEntries = 10;
   public int radarOffsetX = 238;
   public int radarOffsetY = 199;
   static final int DEFAULT_RADAR_SCALE_PERCENT = 100;
   public int radarScalePercent = DEFAULT_RADAR_SCALE_PERCENT;
   public boolean radarBackground = true;
   public int radarBackgroundOpacity = 63;
   public boolean radarHideNpc = true;
   public boolean radarShowHeight = true;
   public boolean softBlockNuker = false;
   public boolean softTurnCamera = true;
   public boolean softNuker;
   public boolean softMineThroughWalls = false;
   public boolean softSwingHand = true;
   public int softLandingDelayTenths = 10;
   public boolean nukeSand = true;
   public boolean nukeRedSand = true;
   public boolean nukeGravel = true;
   public boolean nukeMycelium = true;
   public boolean nukeNetherrack = false;
   public boolean softNukerAllowMidAir = true;
   public boolean dwarvenMiner = false;
   public boolean dwarvenTurnCamera = true;
   public boolean dwarvenNuker;
   public boolean dwarvenMineThroughWalls = false;
   public boolean dwarvenSwingHand = true;
   public int dwarvenLandingDelayTenths = 10;
   public boolean dwarvenStopMiningMidAir;
   public double dwarvenMinerRadius = DEFAULT_MINING_RANGE;
   public boolean gemMiner = false;
   public boolean gemTurnCamera = true;
   public boolean gemNuker;
   public boolean gemDangerousMode;
   public boolean gemMineThroughWalls = false;
   public boolean gemSwingHand = true;
   public int gemLandingDelayTenths = 10;
   public boolean gemStopMiningMidAir;
   public double gemMinerRadius = DEFAULT_MINING_RANGE;
   public boolean oreMiner = false;
   public boolean oreTurnCamera = true;
   public boolean oreNuker;
   public boolean oreDangerousMode;
   public boolean oreMineThroughWalls = false;
   public boolean oreSwingHand = true;
   public int oreLandingDelayTenths = 10;
   public boolean oreStopMiningMidAir;
   public double oreMinerRadius = DEFAULT_MINING_RANGE;
   public boolean metalMiner = false;
   public boolean metalTurnCamera = true;
   public boolean metalNuker;
   public boolean metalDangerousMode;
   public boolean metalMineThroughWalls = false;
   public boolean metalSwingHand = true;
   public int metalLandingDelayTenths = 10;
   public boolean metalStopMiningMidAir;
   public double metalMinerRadius = DEFAULT_MINING_RANGE;
   public boolean metalUmber = true;
   public boolean metalTungsten = true;
   public boolean metalTungstenCobble = false;
   public boolean metalGlacite = false;
   public boolean crystalObsidian = true;
   @Deprecated
   public boolean crystalMiner = false;
   @Deprecated
   public boolean crystalGems = true;
   @Deprecated
   public boolean crystalDwarven = true;
   @Deprecated
   public boolean crystalGlaciteTunnels = false;
   @Deprecated
   public int crystalRadius = 4;
   public AddonConfig.PureOre crystalPureOre = AddonConfig.PureOre.ALL;
   public boolean crystalRequireTool = true;
   public int crystalMiningSpeed = 7300;
   public boolean autoMiningSpeed = true;
   public boolean autoMiningAbility;
   public int metalMinVeinBlocks = 4;
   public int crystalLeadTicks = 3;
   static final int MIN_HEAD_ROTATION_TIME_MS = 50;
   static final int MAX_HEAD_ROTATION_TIME_MS = 1500;
   private Integer headRotationTime;
   public int headRotationTimeMin = 110;
   public int headRotationTimeMax = 140;
   public int maxHeadRotationAngle = 60;

   public int maximumHeadRotationAngle() {
      return Math.clamp(maxHeadRotationAngle, 0, 360);
   }

   public int minimumHeadRotationTime() {
      return Math.clamp(Math.min(headRotationTimeMin, headRotationTimeMax), MIN_HEAD_ROTATION_TIME_MS, MAX_HEAD_ROTATION_TIME_MS);
   }

   public int maximumHeadRotationTime() {
      return Math.clamp(Math.max(headRotationTimeMin, headRotationTimeMax), MIN_HEAD_ROTATION_TIME_MS, MAX_HEAD_ROTATION_TIME_MS);
   }
   public boolean xray = false;
   public int xrayOpacity = 65;
   public int xrayMode = 1;
   public boolean xrayFullBright = true;
   public boolean xrayShowSpecial = true;
   public boolean xrayShowMetal = false;
   public boolean xrayHideGrayClay = true;
   public boolean autoFish = false;
   public boolean autoFishCast = false;
   public boolean autoFishAutoKill;
   public boolean autoFishCastOnReel;
   public boolean autoFishBatchKill;
   public int autoFishBatchSize = 5;
   public int autoFishWeaponSlot = 2;
   public int autoFishWeaponTiltMin = -99;
   public int autoFishWeaponTiltMax = -87;
   private Integer autoFishWeaponAngleMin, autoFishWeaponAngleMax;
   public AutoFishCombat.Attack autoFishAttack = AutoFishCombat.Attack.LEFT_CLICK;
   public boolean autoFishSelectMelee = true;
   public int autoFishMeleeSlot = 0;
   static final int MAX_FISH_WEAPON_TILT = 100;
   static final int MAX_FISH_CAST_DELAY_MS = 5000;
   static final int MAX_FISH_REEL_DELAY_MS = 3000;
   private Integer autoFishCastDelay;
   private Integer autoFishCastDelayMin, autoFishCastDelayMax, autoFishDelayMin, autoFishDelayMax;
   public int autoFishCastDelayMinMs = 400;
   public int autoFishCastDelayMaxMs = 800;
   public int autoFishReelDelayMinMs = 100;
   public int autoFishReelDelayMaxMs = 350;

   int minimumFishWeaponTilt() {
      return Math.clamp(Math.min(autoFishWeaponTiltMin, autoFishWeaponTiltMax), -MAX_FISH_WEAPON_TILT, MAX_FISH_WEAPON_TILT);
   }

   int maximumFishWeaponTilt() {
      return Math.clamp(Math.max(autoFishWeaponTiltMin, autoFishWeaponTiltMax), -MAX_FISH_WEAPON_TILT, MAX_FISH_WEAPON_TILT);
   }

   public void applyMigrations() {
      this.applyMigrations(false);
   }

   public boolean applyMigrations(boolean dryRun) {
      boolean changed = false;
      if (this.configVersion < 1) {
         if (!dryRun) {
            boolean was = this.crystalMiner;
            int r = Math.max(1, Math.min(5, this.crystalRadius));
            this.dwarvenMiner = was && this.crystalDwarven;
            this.gemMiner = was && this.crystalGems;
            this.oreMiner = was && (this.crystalPureOre != null && this.crystalPureOre != AddonConfig.PureOre.OFF || this.crystalObsidian);
            this.metalMiner = was && this.crystalGlaciteTunnels;
            this.metalUmber = true;
            this.metalTungsten = true;
            this.metalGlacite = false;
            this.dwarvenMinerRadius = r;
            this.gemMinerRadius = r;
            this.oreMinerRadius = r;
            this.metalMinerRadius = r;
            this.crystalMiner = false;
            this.configVersion = 1;
         }

         changed = true;
      }

      if (this.configVersion < 4) {
         if (!dryRun) {
            this.configVersion = 4;
         }

         changed = true;
      }

      if (this.configVersion < 5) {
         if (!dryRun) {
            this.configVersion = 5;
         }

         changed = true;
      }

      if (this.configVersion < 6) {
         if (!dryRun) {
            this.configVersion = 6;
         }

         changed = true;
      }

      if (this.configVersion < 7) {
         if (!dryRun) {
            this.configVersion = 7;
         }
         changed = true;
      }

      if (this.configVersion < 8) {
         if (!dryRun) {
            if (this.chestRadius == 5) {
               this.chestRadius = 6;
            }
            this.configVersion = 8;
         }
         changed = true;
      }

      if (this.configVersion < 9) {
         if (!dryRun) {
            if (headRotationTime != null) {
               headRotationTimeMin = headRotationTimeMax = Math.clamp(headRotationTime, MIN_HEAD_ROTATION_TIME_MS, MAX_HEAD_ROTATION_TIME_MS);
               headRotationTime = null;
            }
            configVersion = 9;
         }
         changed = true;
      }

      if (configVersion < 10) {
         if (!dryRun) {
            if (autoFishCastDelay != null) {
               autoFishCastDelayMin = autoFishCastDelayMax = Math.clamp(autoFishCastDelay, 0, 100);
               autoFishCastDelay = null;
            }
            configVersion = 10;
         }
         changed = true;
      }

      if (configVersion < 11) {
         if (!dryRun) {
            if (miningTurnCamera != null) {
               dwarvenTurnCamera = gemTurnCamera = oreTurnCamera = metalTurnCamera = miningTurnCamera;
               miningTurnCamera = null;
            }
            if (Boolean.TRUE.equals(miningAllowObstructedTargets)) {
               powderMineThroughWalls = softMineThroughWalls = true;
               dwarvenMineThroughWalls = gemMineThroughWalls = oreMineThroughWalls = metalMineThroughWalls = true;
            }
            miningAllowObstructedTargets = null;
            configVersion = 11;
         }
         changed = true;
      }

      if (configVersion < 12) {
         if (!dryRun) {
            if (nukeTargetOutline != null) {
               miningTargetOutline = nukeTargetOutline;
               nukeTargetOutline = null;
            }
            configVersion = 12;
         }
         changed = true;
      }

      if (configVersion < 13) {
         if (!dryRun) {
            int reelMin = Math.clamp(autoFishDelayMin == null ? 2 : autoFishDelayMin, 0, 40);
            int reelMax = Math.clamp(autoFishDelayMax == null ? 7 : autoFishDelayMax, reelMin, 60);
            int castMin = Math.clamp(autoFishCastDelayMin == null ? 8 : autoFishCastDelayMin, 0, 100);
            int castMax = Math.clamp(autoFishCastDelayMax == null ? 16 : autoFishCastDelayMax, 0, 100);
            autoFishReelDelayMinMs = reelMin * 50;
            autoFishReelDelayMaxMs = reelMax * 50;
            autoFishCastDelayMinMs = Math.min(castMin, castMax) * 50;
            autoFishCastDelayMaxMs = Math.max(castMin, castMax) * 50;
            autoFishDelayMin = autoFishDelayMax = autoFishCastDelayMin = autoFishCastDelayMax = null;
            configVersion = 13;
         }
         changed = true;
      }

      if (configVersion < 14) {
         if (!dryRun) {
            if (autoFishWeaponAngleMin != null || autoFishWeaponAngleMax != null) {
               int first = legacyWeaponTilt(autoFishWeaponAngleMin == null ? 168 : autoFishWeaponAngleMin);
               int second = legacyWeaponTilt(autoFishWeaponAngleMax == null ? 179 : autoFishWeaponAngleMax);
               autoFishWeaponTiltMin = Math.min(first, second);
               autoFishWeaponTiltMax = Math.max(first, second);
               autoFishWeaponAngleMin = autoFishWeaponAngleMax = null;
            }
            configVersion = 14;
         }
         changed = true;
      }

      return changed;
   }

   private static int legacyWeaponTilt(int angle) {
      return Math.round((90 - Math.clamp(angle, 0, 180)) * (100f / 90f));
   }

   public enum MiningTargetShape {
      FULL_BLOCK("Full Block"),
      COLLISION("Collision Shape");

      final String label;
      MiningTargetShape(String label) { this.label = label; }
   }

   public enum PureOre {
      OFF,
      ALL,
      DIAMOND,
      GOLD,
      EMERALD,
      IRON,
      COAL,
      LAPIS,
      REDSTONE,
      QUARTZ,
      COPPER,
      NETHERITE;
   }
}
