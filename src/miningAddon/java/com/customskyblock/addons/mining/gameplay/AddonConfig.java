// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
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
   public static AddonConfig INSTANCE = new AddonConfig();
   public boolean nearbyMiningOres = true;
   public boolean nearbyMiningGemstones = true;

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
         Path oldMining = oldFolder.resolve("nearby-mining.properties");
         if (!input.equals(FILE) && Files.isRegularFile(oldMining)) {
            var values = new Properties();
            try (var stream = Files.newInputStream(oldMining)) { values.load(stream); }
            INSTANCE.nearbyMiningOres = Boolean.parseBoolean(values.getProperty("ores","true"));
            INSTANCE.nearbyMiningGemstones = Boolean.parseBoolean(values.getProperty("gemstones","true"));
         }
         INSTANCE.applyMigrations();
         if (!Files.exists(FILE)) save();
      } catch (IOException | RuntimeException error) {
         INSTANCE = new AddonConfig();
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

   public boolean enableFeature = true;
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
   public int nukerRadius = 6;
   public int nukesPerTick = 1;
   public int holdTargetTicks = 1;
   public boolean nukeStats = true;
   public boolean nukeTargetOutline = true;
   public int skipChancePercent = 0;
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
   public int chestRadius = 6;
   public boolean chestRequireNoScreen = true;
   public boolean chestAutoClose = true;
   public int chestCloseDelay = 0;
   public boolean chestEsp = false;
   public int chestEspRadius = 32;
   public boolean chestEspThroughWall = true;
   public boolean chestEspFill = false;
   public boolean corpseEsp = false;
   public int corpseRadius = 48;
   public boolean corpseEspThroughWall = true;
   public boolean corpseEspFill = true;
   public boolean corpseEspText = true;
   public boolean playerNametag = false;
   public int nametagRadius = 119;
   public int nametagScalePercent = 153;
   public boolean nametagHideNpc = true;
   public boolean nametagShowHealth = false;
   public boolean nametagShowDistance = true;
   public boolean nametagBackground = true;
   public boolean playerRadar = false;
   public int radarRadius = 50;
   public int radarMaxEntries = 10;
   public int radarOffsetX = 238;
   public int radarOffsetY = 199;
   public int radarScalePercent = 88;
   public boolean radarBackground = true;
   public boolean radarHideNpc = true;
   public boolean radarShowHeight = true;
   public int statsOffsetX = 8;
   public int statsOffsetY = 60;
   public int statsScalePercent = 100;
   public boolean statsBackground = true;
   public int notifyOffsetX = 8;
   public int notifyOffsetY = 8;
   public int notifyScalePercent = 100;
   public boolean notifyBackground = true;
   public boolean notifyHideOff = true;
   public boolean softBlockNuker = false;
   public boolean nukeSand = true;
   public boolean nukeRedSand = true;
   public boolean nukeGravel = true;
   public boolean nukeMycelium = true;
   public boolean softNukerAllowMidAir = true;
   public int softNukerCooldownMs = 0;
   public boolean dwarvenMiner = false;
   public int dwarvenMinerRadius = 4;
   public boolean gemMiner = false;
   public int gemMinerRadius = 4;
   public boolean oreMiner = false;
   public int oreMinerRadius = 4;
   public boolean metalMiner = false;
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
   public int crystalRadius = 4;
   public AddonConfig.PureOre crystalPureOre = AddonConfig.PureOre.ALL;
   public boolean crystalTurnPureOres = true;
   public boolean crystalTurnObsidian = true;
   public boolean crystalRequireTool = true;
   public int crystalMiningSpeed = 8000;
   public int crystalTickMargin = 1;
   public int crystalSoftCapMargin = 1;
   public boolean crystalNeighborFirst = true;
   public int crystalLeadTicks = 3;
   public boolean crystalAutoTune = true;
   public int headRotationTime = 350;
   public boolean crystalViewSmooth = true;
   public int crystalAimTolerance = 20;
   public boolean crystalStayInCluster = true;
   public boolean crystalStickyType = true;
   public boolean crystalStats = true;
   public boolean xray = false;
   public int xrayOpacity = 65;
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
   public int structNavScalePercent = 100;
   public int structNavOffsetX = -6;
   public int structNavOffsetY = 6;
   public int structScanRangeChunks = 12;
   public int structChunksPerTick = 6;
   public int structMarkScalePercent = 200;
   public boolean structFairy = true;
   public int structFairyMinBlocks = 12;
   public boolean structGoblinKing = true;
   public boolean autoReel = false;
   public int reelScanRadius = 15;
   public int reelMinDelay = 1;
   public int reelMaxDelay = 5;
   public int reelCooldown = 20;
   public boolean autoFish = false;
   public int autoFishDelayMin = 2;
   public int autoFishDelayMax = 7;
   public boolean autoClicker = false;
   public int clickMinCps = 11;
   public int clickMaxCps = 13;
   public boolean autoRightClicker = false;
   public int rightClickMinCps = 12;
   public int rightClickMaxCps = 14;
   public boolean meowEnabled = false;
   public int meowMinSeconds = 5;
   public int meowMaxSeconds = 15;
   public ChatChannel meowChannel = ChatChannel.PARTY;
   public List<String> meowPool = defaultMeowPool();
   public String meowWords = "";
   public boolean profitTracker = false;
   public boolean profitOnlyInCh = true;
   public long profitPartValue = 0L;
   public boolean profitPrices = true;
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
