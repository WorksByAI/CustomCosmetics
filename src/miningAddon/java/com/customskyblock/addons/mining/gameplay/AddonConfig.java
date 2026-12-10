// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import java.util.ArrayList;
import java.util.List;
import me.shedaniel.autoconfig.ConfigData;
import me.shedaniel.autoconfig.annotation.Config;
import me.shedaniel.autoconfig.annotation.ConfigEntry.BoundedDiscrete;

@Config(name = "customcosmetics/addons/gameplay")
public class AddonConfig implements ConfigData {
   public static AddonConfig INSTANCE = new AddonConfig();
   public boolean enableFeature = true;
   @BoundedDiscrete(min = 1L, max = 10L)
   public int delayTicks = 4;
   public boolean powderNuker = false;
   public boolean powderAutoWalk = false;
   public boolean powderAutoRecover = false;
   public boolean powderAutoRefuel = false;
   public boolean powderAvoidPlayers = true;
   public boolean powderAutoDefend = false;
   public boolean powderUngrabMouse = false;
   public int chestMaxAngle = 360;
   public PowderWalkRegion powderWalkRegion = PowderWalkRegion.ANY;
   public boolean powderOpenChest = true;
   @BoundedDiscrete(min = 1L, max = 6L)
   public int nukerRadius = 6;
   @BoundedDiscrete(min = 1L, max = 5L)
   public int nukesPerTick = 1;
   @BoundedDiscrete(min = 1L, max = 20L)
   public int holdTargetTicks = 1;
   public boolean nukeStats = true;
   public boolean nukeTargetOutline = true;
   @BoundedDiscrete(min = 0L, max = 50L)
   public int skipChancePercent = 0;
   @BoundedDiscrete(min = 0L, max = 5000L)
   public int sameBlockCooldownMs = 0;
   public boolean randomTarget = true;
   public boolean playerFacingFace = true;
   public boolean dontMineMidAir = false;
   public boolean lineOfSightCheck = false;
   public int configVersion = 0;
   public boolean nukeRequireTool = true;
   public String nukeToolKeywords = "drill, gauntlet, pickaxe";
   public boolean chestRequireMining = true;
   public int chestMinDelay = 0;
   public int chestMaxDelay = 0;
   @BoundedDiscrete(min = 1L, max = 6L)
   public int chestRadius = 6;
   public boolean chestRequireNoScreen = true;
   public boolean chestAutoClose = true;
   @BoundedDiscrete(min = 0L, max = 10L)
   public int chestCloseDelay = 0;
   public boolean chestEsp = false;
   @BoundedDiscrete(min = 8L, max = 64L)
   public int chestEspRadius = 32;
   public boolean chestEspThroughWall = true;
   public boolean chestEspFill = false;
   public boolean corpseEsp = false;
   @BoundedDiscrete(min = 8L, max = 64L)
   public int corpseRadius = 48;
   public boolean corpseEspThroughWall = true;
   public boolean corpseEspFill = true;
   public boolean corpseEspText = true;
   public boolean playerNametag = false;
   @BoundedDiscrete(min = 16L, max = 256L)
   public int nametagRadius = 119;
   @BoundedDiscrete(min = 50L, max = 600L)
   public int nametagScalePercent = 153;
   public boolean nametagHideNpc = true;
   public boolean nametagShowHealth = false;
   public boolean nametagShowDistance = true;
   public boolean nametagBackground = true;
   public boolean playerRadar = false;
   @BoundedDiscrete(min = 8L, max = 256L)
   public int radarRadius = 50;
   @BoundedDiscrete(min = 1L, max = 30L)
   public int radarMaxEntries = 10;
   @BoundedDiscrete(min = 0L, max = 600L)
   public int radarOffsetX = 238;
   @BoundedDiscrete(min = 0L, max = 600L)
   public int radarOffsetY = 199;
   @BoundedDiscrete(min = 50L, max = 200L)
   public int radarScalePercent = 88;
   public boolean radarBackground = true;
   public boolean radarHideNpc = true;
   public boolean radarShowHeight = true;
   @BoundedDiscrete(min = 0L, max = 1200L)
   public int statsOffsetX = 8;
   @BoundedDiscrete(min = 0L, max = 800L)
   public int statsOffsetY = 60;
   @BoundedDiscrete(min = 50L, max = 200L)
   public int statsScalePercent = 100;
   public boolean statsBackground = true;
   @BoundedDiscrete(min = 0L, max = 1200L)
   public int notifyOffsetX = 8;
   @BoundedDiscrete(min = 0L, max = 800L)
   public int notifyOffsetY = 8;
   @BoundedDiscrete(min = 50L, max = 200L)
   public int notifyScalePercent = 100;
   public boolean notifyBackground = true;
   public boolean notifyHideOff = true;
   public boolean softBlockNuker = false;
   public boolean nukeSand = true;
   public boolean nukeRedSand = true;
   public boolean nukeGravel = true;
   public boolean nukeMycelium = true;
   public boolean softNukerAllowMidAir = true;
   @BoundedDiscrete(min = 0L, max = 2000L)
   public int softNukerCooldownMs = 0;
   public boolean dwarvenMiner = false;
   @BoundedDiscrete(min = 1L, max = 5L)
   public int dwarvenMinerRadius = 4;
   public boolean gemMiner = false;
   @BoundedDiscrete(min = 1L, max = 5L)
   public int gemMinerRadius = 4;
   public boolean oreMiner = false;
   @BoundedDiscrete(min = 1L, max = 5L)
   public int oreMinerRadius = 4;
   public boolean metalMiner = false;
   @BoundedDiscrete(min = 1L, max = 5L)
   public int metalMinerRadius = 4;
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
   @BoundedDiscrete(min = 1L, max = 5L)
   public int crystalRadius = 4;
   public AddonConfig.PureOre crystalPureOre = AddonConfig.PureOre.ALL;
   public boolean crystalTurnPureOres = true;
   public boolean crystalTurnObsidian = true;
   public boolean crystalRequireTool = true;
   @BoundedDiscrete(min = 100L, max = 60000L)
   public int crystalMiningSpeed = 8000;
   @BoundedDiscrete(min = 0L, max = 10L)
   public int crystalTickMargin = 1;
   @BoundedDiscrete(min = 0L, max = 4L)
   public int crystalSoftCapMargin = 1;
   public boolean crystalNeighborFirst = true;
   @BoundedDiscrete(min = 0L, max = 15L)
   public int crystalLeadTicks = 3;
   public boolean crystalAutoTune = true;
   @BoundedDiscrete(min = 5L, max = 90L)
   public int crystalTurnSpeed = 25;
   public boolean crystalViewSmooth = true;
   @BoundedDiscrete(min = 0L, max = 90L)
   public int crystalAimTolerance = 20;
   public boolean crystalStayInCluster = true;
   public boolean crystalStickyType = true;
   public boolean crystalStats = true;
   public boolean xray = false;
   @BoundedDiscrete(min = 0L, max = 100L)
   public int xrayOpacity = 65;
   @BoundedDiscrete(min = 0L, max = 2L)
   public int xrayMode = 1;
   public boolean xrayFullBright = true;
   public boolean xrayShowSpecial = true;
   public boolean xrayShowMetal = false;
   public boolean xrayHideGrayClay = true;
   public boolean regionHud = false;
   public boolean structScan = false;
   public boolean structNotify = true;
   public boolean structNav = true;
   public boolean structNavUnfound = true;
   public boolean structNavAnywhere = false;
   @BoundedDiscrete(min = 50L, max = 200L)
   public int structNavScalePercent = 100;
   public int structNavOffsetX = -6;
   public int structNavOffsetY = 6;
   @BoundedDiscrete(min = 4L, max = 20L)
   public int structScanRangeChunks = 12;
   @BoundedDiscrete(min = 1L, max = 16L)
   public int structChunksPerTick = 6;
   @BoundedDiscrete(min = 100L, max = 400L)
   public int structMarkScalePercent = 200;
   public boolean structFairy = true;
   @BoundedDiscrete(min = 4L, max = 64L)
   public int structFairyMinBlocks = 12;
   public boolean structGoblinKing = true;
   public boolean autoReel = false;
   @BoundedDiscrete(min = 5L, max = 30L)
   public int reelScanRadius = 15;
   public int reelMinDelay = 1;
   public int reelMaxDelay = 5;
   @BoundedDiscrete(min = 10L, max = 60L)
   public int reelCooldown = 20;
   public boolean autoFish = false;
   @BoundedDiscrete(min = 0L, max = 40L)
   public int autoFishDelayMin = 2;
   @BoundedDiscrete(min = 1L, max = 60L)
   public int autoFishDelayMax = 7;
   public boolean autoClicker = false;
   @BoundedDiscrete(min = 1L, max = 20L)
   public int clickMinCps = 11;
   @BoundedDiscrete(min = 1L, max = 20L)
   public int clickMaxCps = 13;
   public boolean autoRightClicker = false;
   @BoundedDiscrete(min = 1L, max = 20L)
   public int rightClickMinCps = 12;
   @BoundedDiscrete(min = 1L, max = 20L)
   public int rightClickMaxCps = 14;
   public boolean meowEnabled = false;
   @BoundedDiscrete(min = 1L, max = 120L)
   public int meowMinSeconds = 5;
   @BoundedDiscrete(min = 1L, max = 300L)
   public int meowMaxSeconds = 15;
   public ChatChannel meowChannel = ChatChannel.PARTY;
   public List<String> meowPool = defaultMeowPool();
   public String meowWords = "";
   public boolean profitTracker = false;
   public boolean profitOnlyInCh = true;
   public long profitPartValue = 0L;
   public boolean profitPrices = true;
   @BoundedDiscrete(min = 1L, max = 30L)
   public int profitPriceMinutes = 5;
   public boolean gardenMenu = false;
   public String gardenPlotNames = "";
   public boolean gardenOnlyInGarden = true;
   public boolean gardenPestHighlight = true;
   public boolean gardenCloseOnClick = true;
   public int gardenOffsetX = 0;
   public int gardenOffsetY = 0;

   public static List<String> defaultMeowPool() {
      return new ArrayList<>(List.of("meow", "miaow", "miaou", "mew", "miau", "mrow", "meaw", "nyaa", "nyan", "nyah", "myaa", "purr", "trill", "hiss", "yowl"));
   }

   public void applyMigrations() {
      this.applyMigrations(false);
   }

   public boolean applyMigrations(boolean dryRun) {
      boolean changed = false;
      if (this.meowWords != null && !this.meowWords.isBlank()) {
         if (!dryRun) {
            if (this.meowPool == null) {
               this.meowPool = new ArrayList<>();
            }

            for (String raw : this.meowWords.split(",")) {
               String w = raw.trim();
               if (!w.isEmpty() && !this.meowPool.contains(w)) {
                  this.meowPool.add(w);
               }
            }

            this.meowWords = "";
         }

         changed = true;
      }

      if (this.meowPool == null && !dryRun) {
         this.meowPool = new ArrayList<>();
      }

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
            this.gardenMenu = false;
            this.configVersion = 5;
         }

         changed = true;
      }

      if (this.configVersion < 6) {
         if (!dryRun) {
            this.profitTracker = false;
            this.profitPrices = true;
            this.configVersion = 6;
         }

         changed = true;
      }

      if (this.configVersion < 7) {
         if (!dryRun) {
            if (this.chestMinDelay == 1 && this.chestMaxDelay == 2) {
               this.chestMinDelay = 0;
               this.chestMaxDelay = 0;
            }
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

      return changed;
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
