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
      return com.customcosmetics.features.gameplay.CheatingAddons.settings(parent,"Gameplay Addon");
   }

   static List<Category> categories() {
      var cfg = AddonConfig.INSTANCE;
      var eb = new AddonSettings();
      Category general = eb.category(Component.literal(Lang.s("通用", "General")));
      general.addEntry(keybind(eb, SkyBlockAddon.openConfigKey));
      general.addEntry(eb.action(Lang.t("调整扩展 HUD 位置", "Edit addon HUD positions"),() -> {
         var client = Minecraft.getInstance();
         ClientUiAccess.setScreen(client,new com.customcosmetics.gui.HudLayoutEditor(ClientUiAccess.screen(client),true));
      }));
      Category mining = eb.category(Component.literal(Lang.s("挖矿", "Mining")));
      mining.addEntry(eb.startIntSlider(Lang.t("最短转头时间", "Min Head Rotation Time"), cfg.headRotationTimeMin,
            AddonConfig.MIN_HEAD_ROTATION_TIME_MS, AddonConfig.MAX_HEAD_ROTATION_TIME_MS)
         .setDefaultValue(300)
         .setTextGetter(value -> Component.literal(value + " ms"))
         .setTooltip(Lang.t("每次转向开始时，在最短与最长时间之间随机抽取一次。",
            "A duration between these limits is chosen when each turn begins."))
         .setSaveConsumer(value -> cfg.headRotationTimeMin = value));
      mining.addEntry(eb.startIntSlider(Lang.t("最长转头时间", "Max Head Rotation Time"), cfg.headRotationTimeMax,
            AddonConfig.MIN_HEAD_ROTATION_TIME_MS, AddonConfig.MAX_HEAD_ROTATION_TIME_MS)
         .setDefaultValue(450)
         .setTextGetter(value -> Component.literal(value + " ms"))
         .setSaveConsumer(value -> cfg.headRotationTimeMax = value));
      List<Entry<?>> powder = new ArrayList<>();
      powder.add(eb.startBooleanToggle(Lang.t("启用粉末 Nuker", "Enable Powder Nuker"), cfg.powderNuker)
         .setDefaultValue(false)
         .setTooltip(Lang.t("在水晶洞窟瞬挖硬石和矿石，无需转头。",
            "Insta mining hardstones and ores while in Crystal Hollows. (Without Rotation!)"))
         .setSaveConsumer(value -> cfg.powderNuker = value));
      powder.add(keybind(eb, SkyBlockAddon.toggleNukerKey));
      powder.add(eb.startBooleanToggle(Lang.t("自动转头", "Rotate Camera"), cfg.powderTurnCamera)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.powderTurnCamera = value));
      powder.add(eb.startBooleanToggle(Lang.t("隔墙挖掘", "Through Walls"), cfg.powderMineThroughWalls)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.powderMineThroughWalls = value));

      powder.add(eb.startBooleanToggle(Lang.t("自动寻路", "PathFinder"), cfg.powderAutoWalk)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.powderAutoWalk = value));
      powder.add(eb.startEnumSelector(Lang.t("寻路区域", "PathFinder Area"), PowderWalkRegion.class,
            cfg.powderWalkRegion == null ? PowderWalkRegion.ANY : cfg.powderWalkRegion)
         .setDefaultValue(PowderWalkRegion.ANY)
         .setEnumNameProvider(value -> Component.literal(value.displayName()))
         .setSaveConsumer(value -> cfg.powderWalkRegion = value));
      powder.add(eb.startBooleanToggle(Lang.t("卡住时重进", "Rejoin when stuck"), cfg.powderAutoRecover)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.powderAutoRecover = value));
      powder.add(eb.startBooleanToggle(Lang.t("钻头没油时自动补油", "Auto Refuel Empty Drill"), cfg.powderAutoRefuel)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.powderAutoRefuel = value));
      powder.add(eb.startBooleanToggle(Lang.t("避开附近玩家", "Avoid Nearby Players"), cfg.powderAvoidPlayers)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.powderAvoidPlayers = value));
      powder.add(eb.startBooleanToggle(Lang.t("攻击怪物", "Hit Mobs"), cfg.powderAutoDefend)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.powderAutoDefend = value));
      powder.add(eb.startBooleanToggle(Lang.t("释放鼠标", "Ungrab Mouse"), cfg.powderUngrabMouse)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.powderUngrabMouse = value));

      powder.add(eb.startBooleanToggle(Lang.t("只在手持工具时挖", "Mining tool required"), cfg.nukeRequireTool)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.nukeRequireTool = value));
      powder.add(miningDistance(eb, Lang.s("扫描半径", "Scan Radius"), cfg.nukerRadius, 6, value -> cfg.nukerRadius = value));
      powder.add(eb.startIntSlider(Lang.t("每 tick 包数", "Packets per tick"), cfg.nukesPerTick, 1, 5)
         .setDefaultValue(1).setSaveConsumer(value -> cfg.nukesPerTick = value));
      powder.add(eb.startIntSlider(Lang.t("同目标连续 tick", "Hold ticks per target"), cfg.holdTargetTicks, 1, 20)
         .setDefaultValue(1)
         .setTooltip(Lang.t("同一方块最多挖几个 tick，挖掉就换。1 表示不持续挖同一块。",
            "Keep mining the same block for up to this many ticks. At 1, the target is not held."))
         .setSaveConsumer(value -> cfg.holdTargetTicks = value));
      powder.add(eb.startBooleanToggle(Lang.t("目标描边", "Target outline"), cfg.nukeTargetOutline)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.nukeTargetOutline = value));
      powder.add(eb.startBooleanToggle(Lang.t("朝玩家一侧选面", "Face toward player"), cfg.playerFacingFace)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.playerFacingFace = value));
      powder.add(eb.startBooleanToggle(Lang.t("自动开箱", "Open Chests"), cfg.powderOpenChest)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.powderOpenChest = value));
      powder.add(keybind(eb, SkyBlockAddon.toggleChestKey));
      powder.add(eb.startIntSlider(Lang.t("最大开箱角度", "Maximum chest angle"), cfg.chestMaxAngle, 30, 360)
         .setDefaultValue(360).setTextGetter(value -> Component.literal(value + "°"))
         .setSaveConsumer(value -> cfg.chestMaxAngle = value));
      powder.add(eb.startBooleanToggle(Lang.t("仅在挖矿或寻路时开箱", "Open chests only while mining or walking"), cfg.chestRequireMining)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.chestRequireMining = value));
      powder.add(miningDistance(eb, Lang.s("开箱距离", "Chest Reach"), cfg.chestRadius, 6, value -> cfg.chestRadius = value));
      powder.add(eb.startBooleanToggle(Lang.t("界面打开时暂停", "Pause while a screen is open"), cfg.chestRequireNoScreen)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.chestRequireNoScreen = value));
      mining.addEntry(eb.startSubCategory(Lang.t("粉末 Nuker", "Powder Nuker"), powder));
      List<Entry<?>> soft = new ArrayList<>();
      soft.add(keybind(eb, SkyBlockAddon.toggleSoftNukerKey));
      soft.add(eb.startBooleanToggle(Lang.t("启用软方块 Nuker", "Enable Soft Block Nuker"), cfg.softBlockNuker)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.softBlockNuker = value));
      soft.add(eb.startBooleanToggle(Lang.t("自动转头", "Rotate Camera"), cfg.softTurnCamera)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.softTurnCamera = value));
      soft.add(eb.startBooleanToggle(Lang.t("隔墙挖掘", "Through Walls"), cfg.softMineThroughWalls)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.softMineThroughWalls = value));
      soft.add(miningDistance(eb, Lang.s("扫描半径", "Scan Radius"), cfg.softNukerRadius, 4,
         value -> cfg.softNukerRadius = value));
      soft.add(eb.startBooleanToggle(Lang.t("挖沙子", "Mine sand"), cfg.nukeSand)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.nukeSand = value));
      soft.add(eb.startBooleanToggle(Lang.t("挖红沙", "Mine red sand"), cfg.nukeRedSand)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.nukeRedSand = value));
      soft.add(eb.startBooleanToggle(Lang.t("挖沙砾", "Mine gravel"), cfg.nukeGravel)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.nukeGravel = value));
      soft.add(eb.startBooleanToggle(Lang.t("挖菌丝", "Mine mycelium"), cfg.nukeMycelium)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.nukeMycelium = value));
      soft.add(eb.startBooleanToggle(Lang.t("允许空中挖掘", "Allow mid-air mining"), cfg.softNukerAllowMidAir)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.softNukerAllowMidAir = value));
      soft.add(eb.startIntSlider(Lang.t("同方块冷却（软方块）", "Same-block cooldown (soft)"), cfg.softNukerCooldownMs, 0, 2000)
         .setDefaultValue(0)
         .setTextGetter(value -> value == 0 ? Lang.t("关", "Off") : Component.literal(value + " ms"))
         .setSaveConsumer(value -> cfg.softNukerCooldownMs = value));
      mining.addEntry(eb.startSubCategory(Lang.t("软方块 Nuker", "Soft Block Nuker"), soft));

      List<Entry<?>> mithril = new ArrayList<>();
      mithril.add(keybind(eb, SkyBlockAddon.dwarvenMinerKey));
      mithril.add(eb.startBooleanToggle(Lang.t("启用秘银", "Enable Mithril"), cfg.dwarvenMiner)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.dwarvenMiner = value));
      mithril.add(eb.startBooleanToggle(Lang.t("自动转头", "Rotate Camera"), cfg.dwarvenTurnCamera)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.dwarvenTurnCamera = value));
      mithril.add(eb.startBooleanToggle(Lang.t("隔墙挖掘", "Through Walls"), cfg.dwarvenMineThroughWalls)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.dwarvenMineThroughWalls = value));
      mithril.add(miningDistance(eb, Lang.s("扫描半径", "Scan Radius"), cfg.dwarvenMinerRadius, 4,
         value -> cfg.dwarvenMinerRadius = value));
      mining.addEntry(eb.startSubCategory(Lang.t("秘银", "Mithril"), mithril));

      List<Entry<?>> gems = new ArrayList<>();
      gems.add(keybind(eb, SkyBlockAddon.gemMinerKey));
      gems.add(eb.startBooleanToggle(Lang.t("启用宝石", "Enable Gemstone"), cfg.gemMiner)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.gemMiner = value));
      gems.add(eb.startBooleanToggle(Lang.t("自动转头", "Rotate Camera"), cfg.gemTurnCamera)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.gemTurnCamera = value));
      gems.add(eb.startBooleanToggle(Lang.t("隔墙挖掘", "Through Walls"), cfg.gemMineThroughWalls)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.gemMineThroughWalls = value));
      gems.add(miningDistance(eb, Lang.s("扫描半径", "Scan Radius"), cfg.gemMinerRadius, 4,
         value -> cfg.gemMinerRadius = value));
      mining.addEntry(eb.startSubCategory(Lang.t("宝石", "Gemstone"), gems));

      List<Entry<?>> ores = new ArrayList<>();
      ores.add(keybind(eb, SkyBlockAddon.oreMinerKey));
      ores.add(eb.startBooleanToggle(Lang.t("启用矿块", "Enable Ore"), cfg.oreMiner)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.oreMiner = value));
      ores.add(eb.startBooleanToggle(Lang.t("自动转头", "Rotate Camera"), cfg.oreTurnCamera)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.oreTurnCamera = value));
      ores.add(eb.startBooleanToggle(Lang.t("隔墙挖掘", "Through Walls"), cfg.oreMineThroughWalls)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.oreMineThroughWalls = value));
      ores.add(miningDistance(eb, Lang.s("扫描半径", "Scan Radius"), cfg.oreMinerRadius, 4,
         value -> cfg.oreMinerRadius = value));
      ores.add(eb.startEnumSelector(Lang.t("矿块种类", "Ore type"), AddonConfig.PureOre.class, cfg.crystalPureOre)
         .setDefaultValue(AddonConfig.PureOre.ALL)
         .setEnumNameProvider(value -> switch (value) {
            case OFF -> Lang.t("关", "Off");
            case ALL -> Lang.t("全部矿块", "All ore blocks");
            case DIAMOND -> Lang.t("钻石", "Diamond");
            case GOLD -> Lang.t("金", "Gold");
            case EMERALD -> Lang.t("绿宝石", "Emerald");
            case IRON -> Lang.t("铁", "Iron");
            case COAL -> Lang.t("煤", "Coal");
            case LAPIS -> Lang.t("青金石", "Lapis");
            case REDSTONE -> Lang.t("红石", "Redstone");
            case QUARTZ -> Lang.t("石英", "Quartz");
            case COPPER -> Lang.t("铜", "Copper");
            case NETHERITE -> Lang.t("下界合金", "Netherite");
         })
         .setSaveConsumer(value -> cfg.crystalPureOre = value));
      ores.add(eb.startBooleanToggle(Lang.t("黑曜石", "Obsidian"), cfg.crystalObsidian)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.crystalObsidian = value));
      mining.addEntry(eb.startSubCategory(Lang.t("矿块", "Ore"), ores));

      List<Entry<?>> metal = new ArrayList<>();
      metal.add(keybind(eb, SkyBlockAddon.metalMinerKey));
      metal.add(eb.startBooleanToggle(Lang.t("启用金属", "Enable Metal"), cfg.metalMiner)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.metalMiner = value));
      metal.add(eb.startBooleanToggle(Lang.t("自动转头", "Rotate Camera"), cfg.metalTurnCamera)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.metalTurnCamera = value));
      metal.add(eb.startBooleanToggle(Lang.t("隔墙挖掘", "Through Walls"), cfg.metalMineThroughWalls)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.metalMineThroughWalls = value));
      metal.add(miningDistance(eb, Lang.s("扫描半径", "Scan Radius"), cfg.metalMinerRadius, 4,
         value -> cfg.metalMinerRadius = value));
      metal.add(eb.startBooleanToggle(Component.literal("Umber"), cfg.metalUmber)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.metalUmber = value));
      metal.add(eb.startBooleanToggle(Component.literal("Tungsten"), cfg.metalTungsten)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.metalTungsten = value));
      metal.add(eb.startBooleanToggle(Lang.t("Tungsten 的圆石形态", "Tungsten's cobblestone form"), cfg.metalTungstenCobble)
         .setDefaultValue(false)
         .setTooltip(Lang.t("冰川矿井中的钨可能是圆石台阶或楼梯。开启后也可能把普通圆石识别为钨。",
            "Mineshaft tungsten can appear as cobblestone stairs or slabs. This option can also target ordinary cobblestone."))
         .setSaveConsumer(value -> cfg.metalTungstenCobble = value));
      metal.add(eb.startBooleanToggle(Component.literal("Glacite"), cfg.metalGlacite)
         .setDefaultValue(false).setSaveConsumer(value -> cfg.metalGlacite = value));
      mining.addEntry(eb.startSubCategory(Lang.t("金属", "Metal"), metal));

      List<Entry<?>> crystal = new ArrayList<>();
      crystal.add(eb.startBooleanToggle(Lang.t("仅限工具", "Tools only"), cfg.crystalRequireTool)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.crystalRequireTool = value));
      crystal.add(eb.startIntField(Lang.t("挖掘速度", "Mining Speed"), cfg.crystalMiningSpeed)
         .setMin(100).setMax(60000).setDefaultValue(8000).setSaveConsumer(value -> cfg.crystalMiningSpeed = value));
      crystal.add(eb.startIntSlider(Lang.t("提前转头上限", "Max lead"), cfg.crystalLeadTicks, 0, 15)
         .setDefaultValue(3).setTextGetter(value -> Component.literal(value + " ticks"))
         .setSaveConsumer(value -> cfg.crystalLeadTicks = value));
      crystal.add(eb.startBooleanToggle(Lang.t("自动校正 tick", "Auto-tune ticks"), cfg.crystalAutoTune)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.crystalAutoTune = value));
      crystal.add(eb.startIntSlider(Lang.t("对准阈值", "Aim tolerance"), cfg.crystalAimTolerance, 0, 90)
         .setDefaultValue(20).setTextGetter(value -> Component.literal("≤ " + value + "°"))
         .setSaveConsumer(value -> cfg.crystalAimTolerance = value));
      crystal.add(eb.startBooleanToggle(Lang.t("贴簇挖掘", "Stay in cluster"), cfg.crystalStayInCluster)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.crystalStayInCluster = value));
      crystal.add(eb.startBooleanToggle(Lang.t("同类优先", "Prefer same type"), cfg.crystalStickyType)
         .setDefaultValue(true).setSaveConsumer(value -> cfg.crystalStickyType = value));
      mining.addEntry(eb.startSubCategory(Lang.t("采矿设置", "Mining Settings"), crystal));
      Category fishing = eb.category(Component.literal(Lang.s("钓鱼", "Fishing")));
      List<Entry<?>> fish = new ArrayList<>();
      fish.add(
         eb.startBooleanToggle(Component.literal(Lang.s("启用自动钓鱼", "Enable Auto Fish")), cfg.autoFish)
            .setDefaultValue(false)
            .setSaveConsumer(value -> cfg.autoFish = value)

      );
      fish.add(
         eb.startIntSlider(Component.literal(Lang.s("最短收杆延迟", "Min Reel Delay")), cfg.autoFishDelayMin, 0, 40)
            .setDefaultValue(2)
            .setTextGetter(value -> Component.literal(value + " tick"))
            .setTooltip(new Component[]{Component.literal(Lang.s("咬钩后至少等这么多 tick 再收杆。", "Wait at least this many ticks after the bite."))})
            .setSaveConsumer(value -> cfg.autoFishDelayMin = value)

      );
      fish.add(
         eb.startIntSlider(Component.literal(Lang.s("最长收杆延迟", "Max Reel Delay")), cfg.autoFishDelayMax, 1, 60)
            .setDefaultValue(7)
            .setTextGetter(value -> Component.literal(value + " tick"))
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                        "实际延迟在这个区间里随机摇 —— 固定延迟是可以逐帧量出来的签名（误差 0 tick）。",
                        "The real delay is random within this range - a fixed delay is a signature anyone can measure frame by frame."
                     )
                  )
               }
            )
            .setSaveConsumer(value -> cfg.autoFishDelayMax = value)

      );
      fish.add(eb.startBooleanToggle(Lang.t("自动抛竿", "Auto Cast"), cfg.autoFishCast)
         .setDefaultValue(false)
         .setSaveConsumer(value -> cfg.autoFishCast = value));
      fish.add(eb.startIntSlider(Lang.t("最短抛竿延迟", "Min Cast Delay"), cfg.autoFishCastDelayMin,
            0, AddonConfig.MAX_FISH_CAST_DELAY_TICKS)
         .setDefaultValue(8)
         .setTextGetter(value -> Component.literal(value + " ticks"))
         .setTooltip(Lang.t("每次抛竿前，在最短和最长延迟之间随机抽取一次。", "Choose one random delay before each cast."))
         .setSaveConsumer(value -> cfg.autoFishCastDelayMin = value));
      fish.add(eb.startIntSlider(Lang.t("最长抛竿延迟", "Max Cast Delay"), cfg.autoFishCastDelayMax,
            0, AddonConfig.MAX_FISH_CAST_DELAY_TICKS)
         .setDefaultValue(16)
         .setTextGetter(value -> Component.literal(value + " ticks"))
         .setSaveConsumer(value -> cfg.autoFishCastDelayMax = value));
      addGroup(
         fishing,
         eb,
         Lang.s("自动钓鱼", "Auto Fish"),
         Lang.s("咬钩后自动收杆，可选自动抛竿", "Reels in on a bite, with optional automatic casting"),
         fish
      );
      Category visual = eb.category(Component.literal(Lang.s("视觉", "Visual")));
      List<Entry<?>> radar = new ArrayList<>();
      radar.add(keybind(eb, SkyBlockAddon.toggleRadarKey));
      radar.add(backgroundOpacity(eb, cfg.radarBackgroundOpacity, value -> cfg.radarBackgroundOpacity = value));
      radar.add(
         eb.startTextDescription(
               Lang.t("在 HUD 编辑器里调整位置和大小。", "Move and resize in the HUD Editor.")
            )

      );
      radar.add(
         eb.startBooleanToggle(Component.literal(Lang.s("启用玩家雷达", "Enable Player Radar")), cfg.playerRadar)
            .setDefaultValue(false)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s("屏幕上列出附近其他玩家：名字 / 距离 / 高度差，按距离排序。", "Lists nearby players on screen: name / distance / height difference, sorted by distance.")
                  )
               }
            )
            .setSaveConsumer(value -> cfg.playerRadar = value)

      );
      radar.add(
         eb.startIntSlider(Component.literal(Lang.s("搜索半径", "Search radius")), cfg.radarRadius, 8, 256)
            .setDefaultValue(50)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s("搜索半径（格，3D 直线距离）。⚠ 同样受服务端跟踪距离限制，", "Search radius (blocks, 3D distance). WARNING also limited by server tracking distance;")
                        + Lang.s(
                           "多数服务器只有 48~96 格 —— 填更大也列不出没同步给你的玩家",
                           "most servers only send 48~96 blocks - a bigger number cannot list players you were never sent"
                        )
                  )
               }
            )
            .setTextGetter(value -> Component.literal(value + Lang.s(" 格", " blocks")))
            .setSaveConsumer(value -> cfg.radarRadius = value)

      );
      radar.add(
         eb.startIntSlider(Component.literal(Lang.s("最多行数", "Max rows")), cfg.radarMaxEntries, 1, 30)
            .setDefaultValue(10)
            .setTooltip(new Component[]{Component.literal(Lang.s("清单最多显示几行，超出的汇总成 +N more", "How many rows to list; the rest collapse into +N more"))})
            .setTextGetter(value -> Component.literal(value + Lang.s(" 行", " rows")))
            .setSaveConsumer(value -> cfg.radarMaxEntries = value)

      );
      radar.add(
         eb.startIntSlider(Lang.t("缩放", "Scale"), cfg.radarScalePercent, 50, 200)
            .setDefaultValue(AddonConfig.DEFAULT_RADAR_SCALE_PERCENT)
            .setTextGetter(value -> Component.literal(value + "%"))
            .setSaveConsumer(value -> cfg.radarScalePercent = value)

      );
      radar.add(
         eb.startBooleanToggle(Component.literal(Lang.s("背景板", "Backdrop")), cfg.radarBackground)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s("半透明黑底，压在雪地/白色建筑上也看得清。关掉只剩文字", "A translucent black backdrop keeps it readable over snow or white builds. Off leaves text only")
                  )
               }
            )
            .setSaveConsumer(value -> cfg.radarBackground = value)

      );
      radar.add(
         eb.startBooleanToggle(Component.literal(Lang.s("隐藏 NPC", "Hide NPCs")), cfg.radarHideNpc)
            .setDefaultValue(true)
            .setTooltip(new Component[]{Component.literal(Lang.s("清单里不列 NPC（与 Player Nametag 用同一套判定）", "Do not list NPCs (same detection as Player Nametag)"))})
            .setSaveConsumer(value -> cfg.radarHideNpc = value)

      );
      radar.add(
         eb.startBooleanToggle(Component.literal(Lang.s("显示高度差", "Show height difference")), cfg.radarShowHeight)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                        "显示高度差：+5m 绿（比你高）/ -12m 红（比你低）。1 格以内不显示。关掉只留名字和距离",
                        "Height difference: +5m green (above you) / -12m red (below you). Hidden within 1 block. Off leaves name and distance only"
                     )
                  )
               }
            )
            .setSaveConsumer(value -> cfg.radarShowHeight = value)

      );
      addGroup(
         visual,
         eb,
         Lang.s("玩家雷达", "Player Radar"),
         Lang.s("附近玩家清单：一行一个，名字/距离/高度差，按距离排序", "Nearby player list: one per row, name/distance/height, sorted by distance."),
         radar
      );
      List<Entry<?>> esp = new ArrayList<>();
      esp.add(keybind(eb, SkyBlockAddon.toggleChestEspKey));
      esp.add(
         eb.startBooleanToggle(Component.literal(Lang.s("启用箱子透视", "Enable Chest ESP")), cfg.chestEsp)
            .setDefaultValue(false)
            .setTooltip(new Component[]{Component.literal(Lang.s("把附近箱子用方框标出来。", "Outlines nearby chests."))})
            .setSaveConsumer(value -> cfg.chestEsp = value)

      );
      esp.add(
         eb.startIntSlider(Component.literal(Lang.s("透视范围", "ESP range")), cfg.chestEspRadius, 8, 64)
            .setDefaultValue(32)
            .setTooltip(
               new Component[]{
                  Component.literal(Lang.s("透视范围（格）。默认 32 —— 可见范围内的箱子基本都能标出来", "ESP range (blocks). Default 32 covers basically everything in view"))
               }
            )
            .setTextGetter(value -> Component.literal(value + Lang.s(" 格", " blocks")))
            .setSaveConsumer(value -> cfg.chestEspRadius = value)

      );
      esp.add(
         eb.startBooleanToggle(Component.literal(Lang.s("穿墙显示", "Through walls")), cfg.chestEspThroughWall)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(Lang.s("方框无视墙体遮挡，永远画在最上层。关掉则被墙挡住就看不见", "Boxes ignore occlusion and always draw on top. Off means walls hide them"))
               }
            )
            .setSaveConsumer(value -> cfg.chestEspThroughWall = value)

      );
      esp.add(
         eb.startBooleanToggle(Component.literal(Lang.s("填充方框", "Filled boxes")), cfg.chestEspFill)
            .setDefaultValue(false)
            .setTooltip(
               new Component[]{
                  Component.literal(Lang.s("方框内加一层半透明填充。关掉只剩描边，视野更干净", "Add a translucent fill inside the box. Off leaves outlines only, for a cleaner view"))
               }
            )
            .setSaveConsumer(value -> cfg.chestEspFill = value)

      );
      addGroup(
         visual,
         eb,
         Lang.s("箱子透视", "Chest ESP"),
         Lang.s("箱子透视：方框高亮附近箱子，默认穿墙可见", "Chest ESP: outlines nearby chests, visible through walls by default."),
         esp
      );
      List<Entry<?>> xray = new ArrayList<>();
      xray.add(keybind(eb, SkyBlockAddon.xrayKey));
      xray.add(
         eb.startBooleanToggle(Component.literal(Lang.s("启用 Xray 透视", "Enable Xray")), cfg.xray)
            .setDefaultValue(false)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                           "真透视：非目标方块**完全不渲染**（不是变透明，是根本不进区块网格），矿石因此六面全露。",
                           "Real xray: non-target blocks are not rendered at all (not made transparent - they are never compiled), so ores show every face."
                        )
                        + Lang.s(
                           "★ 世界会真的看不见 —— 走位靠记忆或小地图，或者先关掉透视再走过去。",
                           "★ The world genuinely disappears - navigate by memory or a minimap, or turn xray off while walking."
                        )
                        + Lang.s("★ 开关瞬间会有一次区块重建（顿一下）。", "★ Toggling rebuilds chunks once (a short hitch).")
                  )
               }
            )
            .setSaveConsumer(value -> cfg.xray = value)

      );
      xray.add(
         eb.startIntSlider(Component.literal(Lang.s("显示方式", "Render style")), cfg.xrayMode, 0, 2)
            .setDefaultValue(1)
            .setTextGetter(v -> {
               return Component.literal(switch (v) {
                  case 0 -> Lang.s("挖空（点阵）", "Cull (dots)");
                  case 1 -> Lang.s("半透明玻璃", "Translucent glass");
                  default -> Lang.s("玻璃轮廓", "Glass outline");
               });
            })
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                           "半透明玻璃：地形全部换成染色玻璃，由引擎做 back-to-front 混合 —— 这才是真半透明，形状、层次、矿石位置全在。",
                           "Translucent glass: terrain becomes stained glass and the engine blends it back-to-front - real translucency, with shapes, layers and ores all still readable."
                        )
                        + Lang.s(
                           "\n玻璃轮廓：换成普通玻璃，只留网格线，像蓝图，认得清结构又不挡视线。",
                           "\nGlass outline: plain glass, grid lines only - a blueprint look that keeps the structure readable."
                        )
                        + Lang.s(
                           "\n挖空（点阵）：把比例的地形变成空气。最省性能，但走近会像马蜂窝。",
                           "\nCull (dots): turns a share of the terrain into air. Cheapest, but looks like swiss cheese up close."
                        )
                        + Lang.s(
                           "\n★ 玻璃模式整片地形都在 translucent 层，对显卡要求高一点；卡就切回挖空。",
                           "\n★ Glass mode puts the whole terrain in the translucent layer, so it costs a bit more; switch back to culling if it stutters."
                        )
                  )
               }
            )
            .setSaveConsumer(value -> cfg.xrayMode = value)

      );
      xray.add(
         eb.startIntSlider(Component.literal(Lang.s("地形透明度（%）", "Terrain see-through (%)")), cfg.xrayOpacity, 0, 100)
            .setDefaultValue(65)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                           "100% = 只留矿物、地形全消失（老行为）；65% = 既能看出地形轮廓，也能一眼看到矿；0% = 不挖。",
                           "100% = only ores, terrain gone (the old behaviour); 65% = you still see the terrain outline and the ores at a glance; 0% = nothing removed."
                        )
                        + Lang.s(
                           "\n★ 这是「按坐标挖空」——远端看是半透明，近看是点阵。26.1.2 的渲染管线把混合模式写死在管线对象里，真 alpha 要替换原版 + Sodium 两套地形管线，写错就是黑屏。",
                           "\n★ This culls blocks by coordinate hash - it reads as translucency from a distance and as a dot pattern up close. 26.1.2 bakes blend state into pipeline objects; real alpha would mean replacing both the vanilla and the Sodium terrain pipelines, and getting it wrong means a black screen."
                        )
                        + Lang.s(
                           "\n★ 改完要等半秒左右才生效（拖动时不重建区块，否则会一卡一卡）。",
                           "\n★ Changes apply after about half a second (chunks are not rebuilt while you drag, or it would stutter)."
                        )
                  )
               }
            )
            .setSaveConsumer(value -> cfg.xrayOpacity = value)

      );
      xray.add(
         eb.startBooleanToggle(Component.literal(Lang.s("透视时全亮", "Full bright")), cfg.xrayFullBright)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                           "方块藏了但光照没变，地下依然是黑的 —— 所以临时把亮度拉到最大。",
                           "Blocks are hidden but lighting is unchanged, so deep areas stay black - this maxes out brightness while xray is on."
                        )
                        + Lang.s("关闭透视时还原成你原来的亮度值。", "Your original brightness is restored when xray is turned off.")
                  )
               }
            )
            .setSaveConsumer(value -> cfg.xrayFullBright = value)

      );
      xray.add(
         eb.startBooleanToggle(
               Component.literal(Lang.s("显示宝石 / 矿块 / 秘银 / 钛 / 冰川 / 黑曜石", "Show gems / ores / Mithril / Titanium / Glacite / Obsidian")), cfg.xrayShowSpecial
            )
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                        "复用矿工的方块映射表（只有一份来源），所以「矿工认得出」和「透视看得见」永远一致。",
                        "Reuses the miners' block map (one source of truth), so what a miner can mine is exactly what xray shows."
                     )
                  )
               }
            )
            .setSaveConsumer(value -> cfg.xrayShowSpecial = value)

      );
      xray.add(
         eb.startBooleanToggle(Component.literal(Lang.s("显示 Umber / Tungsten", "Show Umber / Tungsten")), cfg.xrayShowMetal)
            .setDefaultValue(false)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s("陶土 / 黏土 / 圆石族。", "Terracotta / clay / cobblestone family.")
                        + Lang.s(
                           "⚠ 默认关：冰川隧道里这几个方块满地都是，打开后屏幕糊成一片，比不开还看不清。",
                           "WARNING: off by default - these cover the Glacite Tunnels; turning this on floods the screen and makes it worse."
                        )
                        + Lang.s("只有专门刷钨/琥珀任务时再开。", "Only enable for dedicated Tungsten / Umber runs.")
                  )
               }
            )
            .setSaveConsumer(value -> cfg.xrayShowMetal = value)

      );
      xray.add(
         eb.startBooleanToggle(Component.literal(Lang.s("不显示灰粘土 / 陶土底色", "Hide grey clay / terracotta fill")), cfg.xrayHideGrayClay)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                           "硬化粘土（灰褐）和黏土（灰白）在冰川隧道 / 秘金矿场里就是地形本身，不是矿。",
                           "Hardened clay (grey-brown) and clay (grey-white) are the terrain itself in the Glacite Tunnels and Mines of Divan, not ore."
                        )
                        + Lang.s(
                           "\n★ 它们和 Umber / Tungsten 共用一张方块映射表，所以「显示 Umber / Tungsten」一开，整片灰墙就跟着上屏 —— 比不透视还看不清。",
                           "\n★ They share the block map with Umber / Tungsten, so enabling that floods the screen with grey walls - worse than no xray at all."
                        )
                        + Lang.s(
                           "\n★ 打开后只留棕色陶土 / 红砂岩 / 圆石那些真正有辨识度的。",
                           "\n★ With this on, only the recognisable brown terracotta / red sandstone / cobblestone stay visible."
                        )
                  )
               }
            )
            .setSaveConsumer(value -> cfg.xrayHideGrayClay = value)

      );
      addGroup(
         visual,
         eb,
         Lang.s("Xray 透视", "Xray"),
         Lang.s("非目标方块完全不渲染，矿石六面全露。", "Non-target blocks are not rendered at all, so ores expose every face."),
         xray
      );
      return eb.categories();
   }

   private static Entry<?> backgroundOpacity(AddonSettings settings, int opacity, IntConsumer save) {
      return settings.startIntSlider(Lang.t("背景不透明度", "Background Opacity"), opacity, 0, 100)
         .setDefaultValue(63)
         .setTextGetter(value -> Component.literal(value + "%"))
         .setSaveConsumer(save::accept);
   }

   private static Entry<KeyMapping> keybind(AddonSettings settings, KeyMapping mapping) {
      return settings.fillKeybindingField(Component.translatable(mapping.getName()), mapping);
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
