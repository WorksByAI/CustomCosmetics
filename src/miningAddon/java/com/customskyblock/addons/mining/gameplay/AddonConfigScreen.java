// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.features.gameplay.AddonSettings;
import com.customskyblock.addons.mining.NearbyMining;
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

   static List<Category> categories(NearbyMining nearbyMining) {
      var cfg = AddonConfig.INSTANCE;
      var eb = new AddonSettings();
      Category general = eb.category(Component.literal(Lang.s("通用", "General")));
      general.addEntry(eb.action(Lang.t("调整扩展 HUD 位置", "Edit addon HUD positions"),() -> {
         var client = Minecraft.getInstance();
         ClientUiAccess.setScreen(client,new HudLayoutScreen(ClientUiAccess.screen(client)));
      }));
      general.addEntry(
         eb.startBooleanToggle(Component.literal(Lang.s("启用功能", "Enable features")), cfg.enableFeature)
            .setDefaultValue(true)
            .setSaveConsumer(value -> cfg.enableFeature = value)

      );
      general.addEntry(
         eb.startIntSlider(Component.literal(Lang.s("延迟 tick", "Latency ticks")), cfg.delayTicks, 1, 10)
            .setDefaultValue(4)
            .setTextGetter(value -> Component.literal(value + " tick"))
            .setSaveConsumer(value -> cfg.delayTicks = value)

      );
      Category keybinds = eb.category(Component.literal(Lang.s("快捷键", "Keybinds")));
      keybinds.addEntry(
         eb.startTextDescription(
               Component.literal(
                  Lang.s(
                     "点右侧按钮后按下新按键即可改动。这里和原版「选项 → 控制」改的是同一个绑定，两边实时同步。",
                     "Click the button on the right, then press a new key. This edits the same binding as Options -> Controls; both stay in sync."
                  )
               )
            )

      );
      List<Entry<?>> kbGeneral = new ArrayList<>();
      addKeybind(kbGeneral, eb, SkyBlockAddon.openConfigKey);
      addKeybind(kbGeneral, eb, SkyBlockAddon.hudLayoutKey);
      addGroup(keybinds, eb, Lang.s("通用", "General"), Lang.s("打开扩展设置", "Open addon settings"), kbGeneral, true);
      List<Entry<?>> kbMining = new ArrayList<>();
      addKeybind(kbMining, eb, SkyBlockAddon.toggleNukerKey);
      addKeybind(kbMining, eb, SkyBlockAddon.toggleChestKey);
      addKeybind(kbMining, eb, SkyBlockAddon.toggleSoftNukerKey);
      addKeybind(kbMining, eb, SkyBlockAddon.dwarvenMinerKey);
      addKeybind(kbMining, eb, SkyBlockAddon.gemMinerKey);
      addKeybind(kbMining, eb, SkyBlockAddon.oreMinerKey);
      addKeybind(kbMining, eb, SkyBlockAddon.metalMinerKey);
      addGroup(
         keybinds,
         eb,
         Lang.s("挖矿", "Mining"),
         Lang.s("粉末 Nuker 总开关 / 自动开箱 / 软方块 Nuker / 四个矿工", "Powder Nuker master / Auto chest / Soft Block Nuker / the four miners"),
         kbMining,
         true
      );
      List<Entry<?>> kbVisual = new ArrayList<>();
      addKeybind(kbVisual, eb, SkyBlockAddon.toggleChestEspKey);
      addKeybind(kbVisual, eb, SkyBlockAddon.xrayKey);
      addKeybind(kbVisual, eb, SkyBlockAddon.toggleRadarKey);
      addGroup(
         keybinds,
         eb,
         Lang.s("视觉", "Visual"),
         Lang.s("箱子透视 / Xray / 玩家雷达", "Chest ESP / Xray / Player Radar"),
         kbVisual,
         true
      );
      Category mining = eb.category(Component.literal(Lang.s("挖矿", "Mining")));
      mining.addEntry(eb.startIntSlider(Lang.t("转头时间", "Head Rotation Time"),cfg.headRotationTime,100,1500)
         .setDefaultValue(350)
         .setTextGetter(value -> Component.literal(value+" ms"))
         .setTooltip(Lang.t("采矿、自动寻路和近身防御共用的基础转头时间，实际用时随角度变化。",
            "Base turn time for mining, Auto Walk and nearby defense. Actual duration varies with the angle."))
         .setSaveConsumer(value -> cfg.headRotationTime = value));
      nearbyMining.addSettings(eb,mining);
      List<Entry<?>> powder = new ArrayList<>();
      powder.add(
         eb.startBooleanToggle(Component.literal(Lang.s("启用粉末 Nuker", "Enable Powder Nuker")), cfg.powderNuker)
            .setDefaultValue(false)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                        "总开关：自动挖掘周围石头/矿石 + 自动开启附近箱子。按 M 键也可快速切换",
                        "Master switch: auto-mines nearby stone/ores and auto-opens nearby chests. Press M to toggle."
                     )
                  )
               }
            )
            .setSaveConsumer(value -> cfg.powderNuker = value)

      );
      powder.add(
         eb.startBooleanToggle(Component.literal(Lang.s("└ 自动寻路", "└ Auto Walk")), cfg.powderAutoWalk)
            .setDefaultValue(false)
            .setTooltip(Component.literal(Lang.s(
               "优先走到能覆盖更多新硬石的位置，兼顾沿途箱子。前路受阻时先尝试开路，挖不动就换路线。",
               "Walks toward better mining coverage and favors chests along the way. Tries mining through a blocked path and reroutes if it stays blocked."
            )))
            .setSaveConsumer(value -> cfg.powderAutoWalk = value)

      );
      powder.add(
         eb.startEnumSelector(Component.literal(Lang.s("└ 寻路区域", "└ Auto Walk area")), PowderWalkRegion.class,
               cfg.powderWalkRegion == null ? PowderWalkRegion.ANY : cfg.powderWalkRegion)
            .setDefaultValue(PowderWalkRegion.ANY)
            .setEnumNameProvider(value -> Component.literal(((PowderWalkRegion)value).displayName()))
            .setTooltip(Component.literal(Lang.s(
               "锁定自动挖掘的区域。开启自动进区与重进后，离开锁定区会自动走回去。",
               "Lock the mining area. Auto Travel and Rejoin walks back after leaving the chosen area."
            )))
            .setSaveConsumer(value -> cfg.powderWalkRegion = value)

      );
      powder.add(
         eb.startBooleanToggle(Component.literal(Lang.s("└ 自动进区与重进", "└ Auto Travel and Rejoin")), cfg.powderAutoRecover)
            .setDefaultValue(false)
            .setTooltip(Component.literal(Lang.s(
               "已在锁定区就直接开挖。在同一个水晶洞窟时先尝试步行，找不到路才用 /warp cn。死亡或长时间挖不到方块时先回 Hub，4 秒后重进。",
               "Mine immediately in the chosen area. Try walking there within the same Crystal Hollows lobby, with /warp cn as a fallback. On death or a mining stall, rejoin through Hub after 4 seconds."
            )))
            .setSaveConsumer(value -> cfg.powderAutoRecover = value)

      );
      powder.add(
         eb.startBooleanToggle(Component.literal(Lang.s("└ 钻头没油时自动补油", "└ Auto Refuel Empty Drill")), cfg.powderAutoRefuel)
            .setDefaultValue(false)
            .setTooltip(Component.literal(Lang.s(
               "钻头没油时通过 /call jotraeline 打开 Drill Anvil，使用背包里的一份 Oil Barrel 或 Volta，补完后切回钻头。",
               "Use /call jotraeline to open Drill Anvil when the selected drill is empty. Add one Oil Barrel or Volta from inventory, then reselect the drill."
            )))
            .setSaveConsumer(value -> cfg.powderAutoRefuel = value)

      );
      powder.add(
         eb.startBooleanToggle(Component.literal(Lang.s("└ 避开附近玩家", "└ Avoid Nearby Players")), cfg.powderAvoidPlayers)
            .setDefaultValue(true)
            .setTooltip(Component.literal(Lang.s(
               "自动寻路优先离其他玩家远一些，沿用玩家雷达的 NPC 判定。开启自动进区与重进后，玩家挡路会自动换大厅。",
               "Auto Walk prefers routes farther from other players and uses the radar's NPC filter. With Auto Travel and Rejoin enabled, a player blocking the path triggers a lobby switch."
            )))
            .setSaveConsumer(value -> cfg.powderAvoidPlayers = value)

      );
      powder.add(
         eb.startBooleanToggle(Component.literal(Lang.s("└ 近身怪物切剑", "└ Defend with SkyBlock Sword")), cfg.powderAutoDefend)
            .setDefaultValue(false)
            .setTooltip(Component.literal(Lang.s("用快捷栏里的 SkyBlock SWORD 打附近能打到的怪物一下，然后切回原槽位。",
               "Hit a nearby reachable hostile once with a SkyBlock SWORD from the hotbar, then restore the original slot.")))
            .setSaveConsumer(value -> cfg.powderAutoDefend = value)

      );
      powder.add(
         eb.startBooleanToggle(Component.literal(Lang.s("└ 释放鼠标", "└ Ungrab Mouse")), cfg.powderUngrabMouse)
            .setDefaultValue(false)
            .setTooltip(Component.literal(Lang.s("粉末 Nuker 工作时释放鼠标，停止时恢复游戏鼠标捕获。",
               "Release the mouse while Powder Nuker is working and restore the game cursor lock when it stops.")))
            .setSaveConsumer(value -> cfg.powderUngrabMouse = value)

      );
      powder.add(
         eb.startBooleanToggle(Component.literal(Lang.s("└ 自动开箱", "└ Auto chest")), cfg.powderOpenChest)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(Lang.s("总开关的子项：是否连带自动开箱。按 G 键可单独切换", "Sub-switch of the master: also auto-open chests. Press G to toggle it separately."))
               }
            )
            .setSaveConsumer(value -> cfg.powderOpenChest = value)

      );
      powder.add(
         eb.startIntSlider(Component.literal(Lang.s("└ 最大开箱角度", "└ Maximum chest angle")), cfg.chestMaxAngle, 30, 360)
            .setDefaultValue(360)
            .setTextGetter(value -> Component.literal(value + "°"))
            .setTooltip(Component.literal(Lang.s("以朝向为中心的水平总角度。360° 包含身后，180° 仅前半圈。",
               "Total horizontal angle centered on your heading. 360° includes behind you. 180° covers the front half.")))
            .setSaveConsumer(value -> cfg.chestMaxAngle = value)

      );
      powder.add(
         eb.startBooleanToggle(Component.literal(Lang.s("└ 只在手持工具时挖", "└ Mining tool required")), cfg.nukeRequireTool)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s("★ 只有主手拿着 Drill / 拳套 / 镐子时才挖石头和矿石。", "Only mines stone and ores while a Drill / Gauntlet / pickaxe is in your main hand.")
                        + Lang.s(
                           "空手也照挖的话，一秒 20 次挥拳既不合物理直觉，也是最容易被盯上的形状。",
                           "Punching 20 times a second with an empty hand defies physics and is the easiest pattern to flag."
                        )
                        + Lang.s("只拦挖矿，不拦开箱", "Mining only; chest opening is unaffected")
                  )
               }
            )
            .setSaveConsumer(value -> cfg.nukeRequireTool = value)

      );
      powder.add(
         eb.startIntSlider(Component.literal(Lang.s("扫描半径", "Scan radius")), cfg.nukerRadius, 1, 6)
            .setDefaultValue(6)
            .setTooltip(
               new Component[]{
                  Component.literal(Lang.s("扫描半径。上限 6 格，超出可达范围无意义", "Scan radius. Capped at 6 blocks - anything further is out of reach anyway."))
               }
            )
            .setTextGetter(value -> Component.literal(value + Lang.s(" 格", " blocks")))
            .setSaveConsumer(value -> cfg.nukerRadius = value)

      );
      powder.add(
         eb.startIntSlider(Component.literal(Lang.s("每 tick 包数", "Packets per tick")), cfg.nukesPerTick, 1, 5)
            .setDefaultValue(1)
            .setTooltip(Component.literal(Lang.s(
               "常规挖掘每 tick 的包数。水晶洞窟每 tick 最多 1 个，所有挖掘模式任意一秒内最多 20 个。",
               "Mining packets per tick. Crystal Hollows caps this at 1 per tick. All mining modes share a limit of 20 in any one-second window."
            )))
            .setSaveConsumer(value -> cfg.nukesPerTick = value)

      );
      List<Entry<?>> powderAdv = new ArrayList<>();
      powderAdv.add(eb.startTextDescription(Component.literal(Lang.s("—— 挖矿 ——", "—— Mining ——"))));
      powderAdv.add(
         eb.startIntSlider(Component.literal(Lang.s("同目标连续 tick", "Hold ticks per target")), cfg.holdTargetTicks, 1, 20)
            .setDefaultValue(1)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                           "连续多少个 tick 怼同一块，碎了立刻换。1 = 关闭（每 tick 换一块）。",
                           "How many ticks to keep hitting the same block; switches as soon as it breaks. 1 = off (a new block every tick)."
                        )
                        + Lang.s(
                           "★ 用来实测服务端是「每个 START 独立结算」还是「按当前目标累积计时」——",
                           "Use this to probe whether the server settles each START on its own, or accumulates progress on the current target -"
                        )
                        + Lang.s(
                           "如果是后者，频繁换目标会让计时反复清零、每块都差一点挖不动，",
                           "if it is the latter, switching targets constantly resets the timer and every block ends up just short -"
                        )
                        + Lang.s("改成 5~10 会明显变快。开启时 Nukes Per Tick 不生效", "5~10 will be clearly faster. While enabled, Packets Per Tick is ignored.")
                  )
               }
            )
            .setTextGetter(value -> value <= 1 ? Component.literal(Lang.s("关", "Off")) : Component.literal(value + Lang.s(" tick / 块", " ticks / block")))
            .setSaveConsumer(value -> cfg.holdTargetTicks = value)

      );
      powderAdv.add(
         eb.startBooleanToggle(Component.literal(Lang.s("显示发包速率", "Show packet rate")), cfg.nukeStats)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                           "在屏幕上的统计面板显示实时发包速率（pkt/s），不再占用 ActionBar。",
                           "Shows the live packet rate (pkt/s) on a dedicated HUD panel, no longer using the ActionBar."
                        )
                        + Lang.s("所有挖掘模式共用 20 pkt/s 的滚动上限。", "All mining modes share a rolling limit of 20 pkt/s.")
                        + Lang.s("　按 H 键可拖动面板位置", "  Press H to drag the panel")
                  )
               }
            )
            .setSaveConsumer(value -> cfg.nukeStats = value)

      );
      powderAdv.add(
         eb.startBooleanToggle(Component.literal(Lang.s("目标描边", "Target outline")), cfg.nukeTargetOutline)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s("给正在挖的方块画一圈浅蓝描边。", "Draws a light-blue outline around the blocks being mined.")
                        + Lang.s(
                           "裸包模式不产生任何挖掘反馈（没进度、没裂纹粒子），没有它就只能看到方块凭空消失，",
                           "Bare packets produce no mining feedback at all (no progress, no crack particles); without this the blocks just vanish,"
                        )
                        + Lang.s("选错目标或站桩空转也发现不了。", "and you cannot tell a wrong target from standing still.")
                        + Lang.s("保留约 140ms，连续挖掘时会连成一条扫过去的线。", "It lingers about 140ms, so continuous mining reads as a sweeping line.")
                  )
               }
            )
            .setSaveConsumer(value -> cfg.nukeTargetOutline = value)

      );
      powderAdv.add(
         eb.startIntSlider(Component.literal(Lang.s("跳 tick 概率", "Skip chance")), cfg.skipChancePercent, 0, 50)
            .setDefaultValue(0)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                           "跳 tick 概率：每个 tick 有 p% 的概率整 tick 不发包（模拟「手抖漏一拍」）。0 = 不跳，最快。",
                           "Chance that a whole tick sends nothing (simulates a missed swing). 0 = never skip, fastest."
                        )
                        + Lang.s(
                           "★ 这个功能天生不显眼 —— 20 pkt/s 下 12% 只是偶尔把 50ms 的间隔拉成 100ms，",
                           "This feature is inherently subtle - at 20 pkt/s, 12% only occasionally stretches a 50ms gap into 100ms,"
                        )
                        + Lang.s("单看挖矿手感基本察觉不到，只能看吞吐。", "which you basically cannot feel; only throughput shows it.")
                        + Lang.s("实际吞吐 ≈ 20 × (1 − p)。", "Real throughput is roughly 20 x (1 - p).")
                        + Lang.s("要确认它真的生效，打开上面那个 Show Packet Rate，", "To confirm it is actually running, enable Show Packet Rate above;")
                        + Lang.s(
                           "会显示「skip N/s」的实测次数 —— 和这里的设定值对不上就说明没生效",
                           "it reports a measured skip rate - if that does not match this setting, it is not taking effect"
                        )
                  )
               }
            )
            .setTextGetter(
               value -> value == 0
                  ? Component.literal(Lang.s("关（20 包/秒）", "Off (20 pkt/s)"))
                  : Component.literal(value + " %  →  " + Math.round(20.0 * (100 - value) / 100.0) + Lang.s(" 包/秒", " pkt/s"))
            )
            .setSaveConsumer(value -> cfg.skipChancePercent = value)

      );
      powderAdv.add(
         eb.startIntSlider(Component.literal(Lang.s("同方块冷却", "Same-block cooldown")), cfg.sameBlockCooldownMs, 0, 5000)
            .setDefaultValue(0)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                        "同方块冷却（毫秒）。冷却内不重复挖，避免「破坏不存在的方块」特征。0 = 关闭",
                        "Same-block cooldown (ms). Will not re-mine the same block inside this window, avoiding the 'breaking a block that is not there' signature. 0 = off"
                     )
                  )
               }
            )
            .setTextGetter(value -> value == 0 ? Component.literal(Lang.s("关", "Off")) : Component.literal(value + Lang.s(" 毫秒", " ms")))
            .setSaveConsumer(value -> cfg.sameBlockCooldownMs = value)

      );
      powderAdv.add(
         eb.startBooleanToggle(Component.literal(Lang.s("随机选目标", "Random targets")), cfg.randomTarget)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s("随机选目标而非最近。打散破坏点云，避免规则形状", "Pick random targets instead of the nearest. Scatters the break pattern instead of a regular shape")
                  )
               }
            )
            .setSaveConsumer(value -> cfg.randomTarget = value)

      );
      powderAdv.add(
         eb.startBooleanToggle(Component.literal(Lang.s("朝玩家一侧选面", "Face toward player")), cfg.playerFacingFace)
            .setDefaultValue(true)
            .setTooltip(new Component[]{Component.literal(Lang.s("只在朝向玩家那一侧选面，更接近真人挖掘", "Only pick faces pointing at you - closer to how a human mines"))})
            .setSaveConsumer(value -> cfg.playerFacingFace = value)

      );
      powderAdv.add(
         eb.startBooleanToggle(Component.literal(Lang.s("禁止空中挖掘", "No mid-air mining")), cfg.dontMineMidAir)
            .setDefaultValue(false)
            .setTooltip(new Component[]{Component.literal(Lang.s("脚不沾地时暂停挖掘，减少不合物理直觉的行为", "Pause while airborne, avoiding behaviour that defies physics"))})
            .setSaveConsumer(value -> cfg.dontMineMidAir = value)

      );
      powderAdv.add(
         eb.startBooleanToggle(Component.literal(Lang.s("视线检查", "Line-of-sight check")), cfg.lineOfSightCheck)
            .setDefaultValue(false)
            .setTooltip(
               new Component[]{Component.literal(Lang.s("关 = 穿墙挖（墙后方块也能挖）；开 = 只挖看得见的方块", "Off = mine through walls; On = only mine blocks you can see"))}
            )
            .setSaveConsumer(value -> cfg.lineOfSightCheck = value)

      );
      powderAdv.add(eb.startTextDescription(Component.literal(Lang.s("—— 安全闸门 ——", "—— Safety gates ——"))));
      powderAdv.add(
         eb.startStrField(Component.literal(Lang.s("工具关键词", "Tool keywords")), cfg.nukeToolKeywords)
            .setDefaultValue("drill, gauntlet, pickaxe")
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                           "逗号分隔，对手持物的**显示名**和**注册名**同时做忽略大小写的子串匹配。",
                           "Comma separated. Case-insensitive substring match against both the item's display name and its registry id."
                        )
                        + Lang.s(
                           "用关键词而不是物品 ID：Hypixel 的钻头有几十种，白名单永远追不上。",
                           "Keywords instead of item ids: Hypixel has dozens of drills, a whitelist can never keep up."
                        )
                        + Lang.s("默认 drill / gauntlet / pickaxe 已覆盖 Drill、拳套、各种镐", "The defaults cover Drills, Gauntlets and every pickaxe")
                  )
               }
            )
            .setSaveConsumer(value -> cfg.nukeToolKeywords = value)

      );
      powderAdv.add(eb.startTextDescription(Component.literal(Lang.s("—— 开箱 ——", "—— Chests ——"))));
      powderAdv.add(
         eb.startBooleanToggle(Component.literal(Lang.s("仅在挖矿或寻路时开箱", "Open chests only while mining or walking")), cfg.chestRequireMining)
            .setDefaultValue(true)
            .setTooltip(Component.literal(Lang.s(
               "最近有粉末挖矿操作，或在水晶洞窟步行、寻路或收到 Great Explorer 解锁提示时，才自动开箱。",
               "Loot chests after recent powder mining or while walking, using Auto Walk, or seeing a Great Explorer unlock in the Crystal Hollows."
            )))
            .setSaveConsumer(value -> cfg.chestRequireMining = value)

      );
      powderAdv.add(
         eb.startIntSlider(Component.literal(Lang.s("开箱扫描半径", "Chest scan radius")), cfg.chestRadius, 1, 6)
            .setDefaultValue(6)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                        "开箱扫描半径。目标箱子的可见交互面必须在眼睛 6 格以内。",
                        "Chest scan radius. A visible interaction face must be within 6 blocks of your eyes."
                     )
                  )
               }
            )
            .setTextGetter(value -> Component.literal(value + Lang.s(" 格", " blocks")))
            .setSaveConsumer(value -> cfg.chestRadius = value)

      );
      powderAdv.add(
         eb.startIntSlider(Component.literal(Lang.s("开箱最短延迟", "Chest min delay")), cfg.chestMinDelay, 0, 10)
            .setDefaultValue(0)
            .setTextGetter(value -> Component.literal(value + " tick"))
            .setSaveConsumer(value -> cfg.chestMinDelay = value)

      );
      powderAdv.add(
         eb.startIntSlider(Component.literal(Lang.s("开箱最长延迟", "Chest max delay")), cfg.chestMaxDelay, 0, 10)
            .setDefaultValue(0)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s("每个箱子的额外等待时间。最短和最长都设为 0 时可以逐 tick 尝试。", "Extra wait per chest. Set both delays to 0 to allow an attempt each tick.")
                  )
               }
            )
            .setTextGetter(value -> Component.literal(value + " tick"))
            .setSaveConsumer(value -> cfg.chestMaxDelay = value)

      );
      powderAdv.add(
         eb.startBooleanToggle(Component.literal(Lang.s("开完自动关界面", "Auto-close chest screen")), cfg.chestAutoClose)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s("★ 开箱吞吐的关键。不开的话界面一弹出就再也不会关：", "The key to chest throughput. Without it the screen never closes:")
                        + Lang.s(
                           "玩家不能走、不能转头，而「界面打开时暂停」又会把开箱整个停住 ——",
                           "you cannot move or look around, and 'pause while a screen is open' stops the feature entirely -"
                        )
                        + Lang.s(
                           "弹出的普通箱子界面会自动关掉，下一个箱子最早在下一 tick 尝试。",
                           "An ordinary chest screen closes automatically. The next chest can be attempted on a later tick."
                        )
                  )
               }
            )
            .setSaveConsumer(value -> cfg.chestAutoClose = value)

      );
      powderAdv.add(
         eb.startIntSlider(Component.literal(Lang.s("关界面延迟", "Close delay")), cfg.chestCloseDelay, 0, 10)
            .setDefaultValue(0)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                           "界面出现后等几个 tick 再关，留给服务端结算战利品。0 = 立刻关（最快）。",
                           "How many ticks to wait after the screen appears before closing, giving the server time to settle loot. 0 = close at once (fastest)."
                        )
                        + Lang.s("如果发现「开了但没拿到东西」，调到 2~3", "If you notice a chest opening without giving loot, raise it to 2~3")
                  )
               }
            )
            .setTextGetter(value -> value == 0 ? Component.literal(Lang.s("立刻", "Instant")) : Component.literal(value + " tick"))
            .setSaveConsumer(value -> cfg.chestCloseDelay = value)

      );
      powderAdv.add(
         eb.startBooleanToggle(Component.literal(Lang.s("界面打开时暂停", "Pause while a screen is open")), cfg.chestRequireNoScreen)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                        "只在「开完自动关界面」关闭时有意义 —— 自动关一开，界面弹出就被关掉，停不住",
                        "Only matters when Auto-close is off - with auto-close on, the screen is closed the moment it appears, so it never stalls"
                     )
                  )
               }
            )
            .setSaveConsumer(value -> cfg.chestRequireNoScreen = value)

      );
      powder.addAll(powderAdv);
      addGroup(
         mining,
         eb,
         Lang.s("粉末 Nuker", "Powder Nuker"),
         Lang.s("挖石头/矿石 + 开箱子，一个总开关（M），开箱可单独用 G 切", "Mines stone/ores + opens chests behind one switch (M); chest opening has its own key (G)"),
         powder
      );
      List<Entry<?>> soft = new ArrayList<>();
      soft.add(
         eb.startBooleanToggle(Component.literal(Lang.s("启用软方块 Nuker", "Enable Soft Block Nuker")), cfg.softBlockNuker)
            .setDefaultValue(false)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                        "自动挖掘沙子/红沙/沙砾/菌丝。半径固定 4 格，允许挖脚下方块。按 K 键可快速切换",
                        "Auto-mines sand / red sand / gravel / mycelium. Fixed 4-block radius, may mine the block under you. Press K to toggle"
                     )
                  )
               }
            )
            .setSaveConsumer(value -> cfg.softBlockNuker = value)

      );
      soft.add(
         eb.startBooleanToggle(Component.literal(Lang.s("挖沙子", "Mine sand")), cfg.nukeSand)
            .setDefaultValue(true)
            .setTooltip(new Component[]{Component.literal(Lang.s("把沙子列为目标方块", "Treat sand as a target block"))})
            .setSaveConsumer(value -> cfg.nukeSand = value)

      );
      soft.add(
         eb.startBooleanToggle(Component.literal(Lang.s("挖红沙", "Mine red sand")), cfg.nukeRedSand)
            .setDefaultValue(true)
            .setTooltip(new Component[]{Component.literal(Lang.s("把红沙列为目标方块", "Treat red sand as a target block"))})
            .setSaveConsumer(value -> cfg.nukeRedSand = value)

      );
      soft.add(
         eb.startBooleanToggle(Component.literal(Lang.s("挖沙砾", "Mine gravel")), cfg.nukeGravel)
            .setDefaultValue(true)
            .setTooltip(new Component[]{Component.literal(Lang.s("把沙砾列为目标方块", "Treat gravel as a target block"))})
            .setSaveConsumer(value -> cfg.nukeGravel = value)

      );
      soft.add(
         eb.startBooleanToggle(Component.literal(Lang.s("挖菌丝", "Mine mycelium")), cfg.nukeMycelium)
            .setDefaultValue(true)
            .setTooltip(new Component[]{Component.literal(Lang.s("把菌丝列为目标方块", "Treat mycelium as a target block"))})
            .setSaveConsumer(value -> cfg.nukeMycelium = value)

      );
      soft.add(
         eb.startBooleanToggle(Component.literal(Lang.s("允许空中挖掘", "Allow mid-air mining")), cfg.softNukerAllowMidAir)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                        "允许空中挖掘。挖脚下会持续下落，关掉会变成挖一下停一下",
                        "Allow mid-air mining. Mining underfoot makes you fall endlessly; turning this off gives mine-pause-mine"
                     )
                  )
               }
            )
            .setSaveConsumer(value -> cfg.softNukerAllowMidAir = value)

      );
      soft.add(
         eb.startIntSlider(Component.literal(Lang.s("同方块冷却（软方块）", "Same-block cooldown (soft)")), cfg.softNukerCooldownMs, 0, 2000)
            .setDefaultValue(0)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                        "同方块冷却（毫秒）。默认 0：沙子/沙砾可再生，挖掉后能立刻重挖。调高则降低重复发包频率",
                        "Same-block cooldown (ms). Default 0: sand/gravel regenerate, so a block can be re-mined at once. Raising it lowers the repeat packet rate"
                     )
                  )
               }
            )
            .setTextGetter(value -> value == 0 ? Component.literal(Lang.s("关", "Off")) : Component.literal(value + Lang.s(" 毫秒", " ms")))
            .setSaveConsumer(value -> cfg.softNukerCooldownMs = value)

      );
      addGroup(
         mining,
         eb,
         Lang.s("软方块 Nuker", "Soft Block Nuker"),
         Lang.s("沙子 / 红沙 / 沙砾 / 菌丝，半径 4 格，可挖脚下，按 K 键开关", "Sand / red sand / gravel / mycelium, 4-block radius, may mine underfoot, K to toggle"),
         soft
      );
      List<Entry<?>> dwarven = new ArrayList<>();
      dwarven.add(
         eb.startBooleanToggle(Component.literal(Lang.s("启用矮人矿工", "Enable Dwarven Miner")), cfg.dwarvenMiner)
            .setDefaultValue(false)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                           "矮人矿洞（Mithril / Titanium）：定 tick 轮转挖掘，每块只发一个 START + 平滑转头。",
                           "Dwarven Mines (Mithril / Titanium): fixed-tick rotation, one START per block plus smooth turning."
                        )
                        + Lang.s(
                           "按 P 键快速开关。⚠ 不要和 Powder Nuker / 软方块 Nuker 同时开", "Press P to toggle. WARNING do not run this with Powder Nuker / Soft Block Nuker"
                        )
                  )
               }
            )
            .setSaveConsumer(value -> cfg.dwarvenMiner = value)

      );
      dwarven.add(
         radiusSlider(
            eb,
            Lang.s("扫描半径", "Scan radius"),
            cfg.dwarvenMinerRadius,
            Lang.s("矮人矿洞的扫描半径（格）。★ 这个半径是真实生效的球半径", "Scan radius for the Dwarven Mines. This is a real sphere radius"),
            value -> cfg.dwarvenMinerRadius = value
         )
      );
      addGroup(
         mining,
         eb,
         Lang.s("矮人矿工", "Dwarven Miner"),
         Lang.s(
            "Mithril（青陶土 / 灰羊毛 / 海晶石 / 淡蓝羊毛）+ Titanium（磨制闪长岩），按 P 键开关",
            "Mithril (cyan terracotta / gray wool / prismarine / light blue wool) + Titanium (polished diorite). P to toggle"
         ),
         dwarven
      );
      List<Entry<?>> gems = new ArrayList<>();
      gems.add(
         eb.startBooleanToggle(Component.literal(Lang.s("启用宝石矿工", "Enable Gem Miner")), cfg.gemMiner)
            .setDefaultValue(false)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                           "宝石：客户端表现为 12 种颜色的玻璃 / 玻璃板，BlockStrength 2300~5200。",
                           "Gemstones: shown as stained glass / panes in 12 colours, BlockStrength 2300~5200."
                        )
                        + Lang.s(
                           "红=Ruby 橙=Amber 黄=Topaz 黄绿=Jade 淡蓝=Sapphire 紫=Amethyst ",
                           "Red=Ruby Orange=Amber Yellow=Topaz Lime=Jade Light Blue=Sapphire Purple=Amethyst "
                        )
                        + Lang.s(
                           "品红=Jasper 白=Opal 黑=Onyx 蓝=Aquamarine 棕=Citrine 绿=Peridot。",
                           "Magenta=Jasper White=Opal Black=Onyx Blue=Aquamarine Brown=Citrine Green=Peridot."
                        )
                        + Lang.s("按 L 键快速开关", "Press L to toggle")
                  )
               }
            )
            .setSaveConsumer(value -> cfg.gemMiner = value)

      );
      gems.add(
         radiusSlider(eb, Lang.s("扫描半径", "Scan radius"), cfg.gemMinerRadius, Lang.s("宝石的扫描半径（格）", "Scan radius for gems"), value -> cfg.gemMinerRadius = value)
      );
      addGroup(mining, eb, Lang.s("宝石矿工", "Gem Miner"), Lang.s("12 色宝石（彩色玻璃 / 玻璃板），按 L 键开关", "The 12 gemstones (stained glass / panes). L to toggle"), gems);
      List<Entry<?>> ores = new ArrayList<>();
      ores.add(
         eb.startBooleanToggle(Component.literal(Lang.s("启用矿块矿工", "Enable Ore Miner")), cfg.oreMiner)
            .setDefaultValue(false)
            .setTooltip(
               new Component[]{
                  Component.literal(Lang.s("矿块（Pure Ore，BS 600）+ 黑曜石（BS 500）。按 U 键快速开关", "Pure ore blocks (BS 600) + obsidian (BS 500). Press U to toggle"))
               }
            )
            .setSaveConsumer(value -> cfg.oreMiner = value)

      );
      ores.add(
         radiusSlider(
            eb, Lang.s("扫描半径", "Scan radius"), cfg.oreMinerRadius, Lang.s("矿块的扫描半径（格）", "Scan radius for ore blocks"), value -> cfg.oreMinerRadius = value
         )
      );
      ores.add(
         eb.startEnumSelector(Component.literal(Lang.s("矿块种类", "Ore type")), AddonConfig.PureOre.class, cfg.crystalPureOre)
            .setDefaultValue(AddonConfig.PureOre.ALL)
            .setEnumNameProvider(e -> {
               return Component.literal(switch ((AddonConfig.PureOre)e) {
                  case OFF -> Lang.s("关（不挖矿块）", "Off (no ore blocks)");
                  case ALL -> Lang.s("全部矿块", "All ore blocks");
                  case DIAMOND -> Lang.s("钻石", "Diamond");
                  case GOLD -> Lang.s("金", "Gold");
                  case EMERALD -> Lang.s("绿宝石", "Emerald");
                  case IRON -> Lang.s("铁", "Iron");
                  case COAL -> Lang.s("煤", "Coal");
                  case LAPIS -> Lang.s("青金石", "Lapis");
                  case REDSTONE -> Lang.s("红石", "Redstone");
                  case QUARTZ -> Lang.s("石英", "Quartz");
                  case COPPER -> Lang.s("铜", "Copper");
                  case NETHERITE -> Lang.s("下界合金", "Netherite");
               });
            })
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s("★ 只挖这一种矿块，其余的直接跳过不碰。", "Mine only this one ore type; everything else is skipped.")
                        + Lang.s(
                           "挖矿点位上常常好几种矿混在一起，全挖会连带啃掉旁边的、白费耐久还拖慢节奏。",
                           "Mining spots usually mix several ores; mining them all eats the neighbours, wastes durability and slows you down."
                        )
                        + Lang.s("All = 和以前一样全挖；Off = 不挖矿块。", "All = mine everything as before; Off = no ore blocks.")
                        + Lang.s("粗矿块（Raw Iron/Copper/Gold Block）算在对应金属名下。", "Raw blocks (Raw Iron/Copper/Gold) count as their metal.")
                        + Lang.s("BlockStrength 全部 600，最软的一档", "All BlockStrength 600, the softest tier")
                  )
               }
            )
            .setSaveConsumer(value -> cfg.crystalPureOre = value)

      );
      ores.add(
         eb.startBooleanToggle(Component.literal(Lang.s("黑曜石", "Obsidian")), cfg.crystalObsidian)
            .setDefaultValue(true)
            .setTooltip(new Component[]{Component.literal(Lang.s("黑曜石，BlockStrength 500。归在矿块这一组下", "Obsidian, BlockStrength 500. Lives under the ore group"))})
            .setSaveConsumer(value -> cfg.crystalObsidian = value)

      );
      addGroup(mining, eb, Lang.s("矿块矿工", "Ore Miner"), Lang.s("矿物块（可选种类）+ 黑曜石，按 U 键开关", "Pure ore blocks (type-selectable) + obsidian. U to toggle"), ores);
      List<Entry<?>> metal = new ArrayList<>();
      metal.add(
         eb.startBooleanToggle(Component.literal(Lang.s("启用冰洞矿工", "Enable Metal Miner")), cfg.metalMiner)
            .setDefaultValue(false)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s("冰洞 / 冰川矿井（Glacite Tunnels & Mineshafts）：Glacite / Umber / Tungsten。", "Glacite Tunnels & Mineshafts: Glacite / Umber / Tungsten.")
                        + Lang.s("按 Z 键快速开关。", "Press Z to toggle.")
                        + Lang.s(
                           "⚠ 默认关闭：Umber / Tungsten 的外观（陶土 / 黏土 / 圆石）在主世界和自己的岛上到处都是，",
                           "WARNING off by default: Umber / Tungsten look like terracotta / clay / cobblestone, which is everywhere in the overworld,"
                        )
                        + Lang.s("打开后走路会把脚下一片圆石挖掉。下冰洞时再开", "so walking around would strip the cobble under your feet. Enable it only while you are down there")
                  )
               }
            )
            .setSaveConsumer(value -> cfg.metalMiner = value)

      );
      metal.add(
         radiusSlider(
            eb,
            Lang.s("扫描半径", "Scan radius"),
            cfg.metalMinerRadius,
            Lang.s("冰洞的扫描半径（格）。", "Scan radius for the Glacite Tunnels.")
               + Lang.s(
                  "★ 做 Base Camp 任务时调小到 3 —— 那里 Umber / Tungsten / 宝石挤在一起，半径大了会被旁边的方块抢走目标",
                  "Lower it to 3 for Base Camp commissions - umber, tungsten and gems all sit together there, and a large radius lets the neighbours steal the target"
               ),
            value -> cfg.metalMinerRadius = value
         )
      );
      metal.add(eb.startTextDescription(Component.literal(Lang.s("—— 冰洞目标 ——", "—— Targets ——"))));
      metal.add(
         eb.startBooleanToggle(Component.literal(Lang.s("Umber（陶土 / 棕陶土 / 红砂岩）", "Umber (terracotta / brown terracotta / red sandstone)")), cfg.metalUmber)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                           "Umber 的三种外观：硬化粘土（×1）、棕色硬化粘土（×2）、红砂岩系（×3）。BS 5600。",
                           "Umber looks like hardened clay (x1), brown hardened clay (x2) or red sandstone family (x3). BS 5600."
                        )
                        + Lang.s(
                           "红砂岩把 smooth / cut / chiseled 变体也一起收了 —— wiki 只写 Red Sandstone，漏一种就等于那块矿永远挖不到",
                           "The whole red sandstone family is included: the wiki only says Red Sandstone, and missing one variant means that ore never gets mined"
                        )
                  )
               }
            )
            .setSaveConsumer(value -> cfg.metalUmber = value)

      );
      metal.add(
         eb.startBooleanToggle(Component.literal(Lang.s("Tungsten（黏土 / 圆石系）", "Tungsten (clay / cobblestone family)")), cfg.metalTungsten)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s("Tungsten 的外观：黏土（×3，最划算）、圆石（×1），", "Tungsten looks like clay (x3, best yield) or cobblestone (x1),")
                        + Lang.s(
                           "★ 在冰川矿井里还会是**圆石台阶 / 圆石楼梯**（是完全不同的方块，只写圆石会漏掉）。",
                           "and in Mineshafts also cobblestone slabs / stairs, which are entirely different blocks - listing only cobblestone misses them."
                        )
                        + Lang.s("苔石家族一并收了。BS 5600", "Mossy variants are included too. BS 5600")
                  )
               }
            )
            .setSaveConsumer(value -> cfg.metalTungsten = value)

      );
      metal.add(
         eb.startBooleanToggle(Component.literal(Lang.s("Tungsten 的圆石形态也挖", "Also mine Tungsten's cobblestone form")), cfg.metalTungstenCobble)
            .setDefaultValue(false)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                           "★ 默认关：冰洞里黏土才是钨，周围的圆石是普通环境方块。",
                           "★ Off by default: in the tunnels clay is the tungsten, and the surrounding cobblestone is just terrain."
                        )
                        + Lang.s(
                           "开着会连旁边一片原石一起啃，白掉耐久还挡视线。", "Leaving it on chews through a whole patch of plain stone, wasting durability and blocking your view."
                        )
                        + Lang.s(
                           "只有做矿井里的钨任务（那时钨确实长成圆石台阶/楼梯）才需要打开。",
                           "Only turn it on for Mineshaft tungsten tasks, where tungsten really does take cobblestone slab/stairs forms."
                        )
                  )
               }
            )
            .setSaveConsumer(value -> cfg.metalTungstenCobble = value)

      );
      metal.add(
         eb.startBooleanToggle(Component.literal(Lang.s("Glacite（浮冰）", "Glacite (packed ice)")), cfg.metalGlacite)
            .setDefaultValue(false)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s("Glacite = 浮冰，BlockStrength 6000（全服最硬）。", "Glacite = packed ice, BlockStrength 6000 (the hardest block in the game).")
                        + Lang.s(
                           "★ 默认关：冰洞里到处是冰，开了会一直在啃冰，把时间花在不想要的东西上",
                           "Off by default: the tunnels are full of ice, so this would spend all your time on the wrong thing"
                        )
                  )
               }
            )
            .setSaveConsumer(value -> cfg.metalGlacite = value)

      );
      addGroup(
         mining,
         eb,
         Lang.s("冰洞矿工", "Metal Miner"),
         Lang.s("Glacite / Umber / Tungsten，三种可分别勾选，按 Z 键开关", "Glacite / Umber / Tungsten, each selectable. Z to toggle"),
         metal
      );
      List<Entry<?>> crystal = new ArrayList<>();
      crystal.add(
         eb.startBooleanToggle(Component.literal(Lang.s("只在手持工具时挖", "Only mine while holding a tool")), cfg.crystalRequireTool)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s("手上没有钻头 / 拳套 / 镐就一块都不挖（四个矿工共用这一项）。", "Mines nothing unless a Drill / Gauntlet / pickaxe is held (shared by all four miners).")
                        + Lang.s(
                           "矿工会**主动转头**，空手站着时视角自己一格一格扫过去、还对着空气发破坏包，",
                           "The miners turn the camera on their own; bare-handed that means the view sweeps around while destroy packets"
                        )
                        + Lang.s("这个形状比 Nuker 更反常，而且挖矿石本来就必须有工具。", "fly at nothing - stranger than Nuker, and mining ore requires a tool anyway.")
                        + Lang.s(
                           "关键词和 Nuker 共用（drill / gauntlet / pickaxe），被拦时聊天栏 + HUD 都会说明手上是什么。",
                           "Keywords are shared with Nuker (drill / gauntlet / pickaxe); when blocked the chat and HUD say what you are holding."
                        )
                  )
               }
            )
            .setSaveConsumer(value -> cfg.crystalRequireTool = value)

      );
      crystal.add(
         eb.startTextDescription(
               Component.literal(Lang.s("§8下面这些是四个矿工共用的：换算基准、安全余量、转头开关", "§8Shared by all four miners: the speed basis, safety margin and turning switches"))
            )

      );
      crystal.add(
         eb.startIntField(Component.literal(Lang.s("挖掘速度", "Mining Speed")), cfg.crystalMiningSpeed)
            .setMin(100)
            .setMax(60000)
            .setDefaultValue(8000)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s("★ 你的面板 Mining Speed，整个功能的换算基准。", "Your panel Mining Speed - the basis of every calculation here.")
                        + Lang.s(
                           "Hypixel 公式：ticks = floor(BlockStrength × 30 / MiningSpeed)，", "Hypixel formula: ticks = floor(BlockStrength x 30 / MiningSpeed),"
                        )
                        + Lang.s("填对这一个数，所有矿物和宝石的 tick 就都自动算出来了。", "get this one number right and every ore and gem tick count is derived for you.")
                        + Lang.s(
                           "⚠ 填静息面板值（不含临时增益）—— 填高了会「没挖穿就切走」，一块都挖不出来",
                           "WARNING enter your resting panel value (no temporary buffs) - too high and you leave before the break lands, so nothing comes out"
                        )
                  )
               }
            )
            .setSaveConsumer(value -> cfg.crystalMiningSpeed = value)

      );
      crystal.add(
         eb.startIntSlider(Component.literal(Lang.s("tick 余量", "Tick margin")), cfg.crystalTickMargin, 0, 10)
            .setDefaultValue(1)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                           "安全余量，直接加到算出来的 tick 上。公式是理论值，实际会因 ping 多出 1~2 tick。",
                           "Safety margin added on top of the computed ticks. The formula is theoretical; ping usually adds 1~2 ticks."
                        )
                        + Lang.s(
                           "★ 对已经被软下限（4 tick）夹住的方块不生效 —— 下限是确定值，没有误差需要补。",
                           "Not applied to blocks already clamped by the 4-tick softcap - a hard floor has no estimation error to cover."
                        )
                        + Lang.s(
                           "开了「自动校正 tick」之后它只是**起点**：实测不需要会被自动还回去",
                           "With Auto-tune on this is only a starting point: unused margin is given back automatically"
                        )
                  )
               }
            )
            .setTextGetter(value -> value == 0 ? Component.literal(Lang.s("+0（理论值）", "+0 (theoretical)")) : Component.literal("+" + value + " tick"))
            .setSaveConsumer(value -> cfg.crystalTickMargin = value)

      );
      crystal.add(
         eb.startIntSlider(Component.literal(Lang.s("秒破方块额外余量", "Softcap extra margin")), cfg.crystalSoftCapMargin, 0, 4)
            .setDefaultValue(1)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                           "公式算出「秒破」的方块（灰陶土、淡蓝羊毛、金块…）实际被服务端 4 tick 地板节流。",
                           "Blocks the formula says are insta-mineable (cyan terracotta, light blue wool, gold...) are actually throttled by the server's 4-tick floor."
                        )
                        + Lang.s(
                           "4 tick 是硬性节流，而发包永远落在 tick 中途 → 真实耗时在 4/5 tick 之间摆动，",
                           "That floor is hard, and packets always land mid-tick, so the real cost oscillates between 4 and 5 ticks;"
                        )
                        + Lang.s(
                           "落在 4 的那次差一口气，一块都不掉 —— 这就是「装备越好越容易 skip 失败」的原因。",
                           "on the 4-tick outcome it falls just short and no block drops - that is why better gear causes more skipped blocks."
                        )
                        + Lang.s("多给 1 tick 只亏 20% 速度，一次 miss 亏 100%。", "One extra tick costs 20% speed, one miss costs 100%.")
                  )
               }
            )
            .setTextGetter(
               value -> value == 0
                  ? Component.literal(Lang.s("+0（4 tick，会零星漏块）", "+0 (4 ticks, occasional misses)"))
                  : Component.literal("+" + value + " tick")
            )
            .setSaveConsumer(value -> cfg.crystalSoftCapMargin = value)

      );
      crystal.add(
         eb.startBooleanToggle(Component.literal(Lang.s("相邻优先", "Prefer adjacent")), cfg.crystalNeighborFirst)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s("先用 3 格小球找目标，球里一块都没有才扩大到完整半径。", "Search a 3-block sphere first, only expand to the full radius when it has no candidates at all.")
                        + Lang.s(
                           "解决的是一对互相放大的症状：选中 4~5 格外的方块 → 镜头每 200ms 大甩一次；",
                           "Fixes two symptoms that feed each other: picking a block 4-5 blocks away makes the camera swing hard every 200ms,"
                        )
                        + Lang.s(
                           "而远处的方块留给转头的时间不够（短预算方块只有 3 tick）→ 漏 tick。",
                           "and a distant block leaves too little time to turn (short-budget blocks only have 3 ticks) - so ticks get skipped."
                        )
                        + Lang.s("短预算方块成片分布，局部吃完再换位置完全不亏产量。", "Short-budget blocks come in patches, so eating a patch before moving on costs nothing.")
                  )
               }
            )
            .setSaveConsumer(value -> cfg.crystalNeighborFirst = value)

      );
      crystal.add(eb.startTextDescription(Component.literal(Lang.s("—— 转头 ——", "—— Turning ——"))));
      crystal.add(
         eb.startTextDescription(
               Component.literal(
                  Lang.s("§8宝石 / 矮人矿洞 / 冰洞 强制转头（密集目标，视角必须精确落点）", "§8Gems / Dwarven Mines / Glacite Tunnels always turn (dense targets need precise aiming)")
               )
            )

      );
      crystal.add(
         eb.startBooleanToggle(Component.literal(Lang.s("矿块转头", "Turn for ore blocks")), cfg.crystalTurnPureOres)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                           "矿物块是否转头。关掉 = 视角保持自由、看到就挖，挖得更快。",
                           "Whether to turn for pure ore blocks. Off = keep the camera free and mine whatever you see, which is faster."
                        )
                        + Lang.s(
                           "⚠ 代价是服务端会看到「视角没对着方块却发出 START」的几何矛盾，",
                           "WARNING the server then sees a START for a block you are not looking at - a geometric contradiction,"
                        )
                        + Lang.s("纯从检测角度看更显眼，自己权衡", "which is more conspicuous from a detection standpoint. Your call.")
                  )
               }
            )
            .setSaveConsumer(value -> cfg.crystalTurnPureOres = value)

      );
      crystal.add(
         eb.startBooleanToggle(Component.literal(Lang.s("黑曜石转头", "Turn for obsidian")), cfg.crystalTurnObsidian)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s("黑曜石是否转头。同上一项：关掉更快，但几何矛盾更明显", "Whether to turn for obsidian. Same trade-off: off is faster, but the contradiction is more obvious")
                  )
               }
            )
            .setSaveConsumer(value -> cfg.crystalTurnObsidian = value)

      );
      List<Entry<?>> crystalAdv = new ArrayList<>();
      crystalAdv.add(
         eb.startBooleanToggle(Component.literal(Lang.s("平滑视角", "Smooth camera")), cfg.crystalViewSmooth)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                           "相机帧级插值：把 20Hz 的 tick 台阶补成连续转动，视觉上不再一格一格跳。",
                           "Per-frame camera interpolation: turns the 20Hz tick staircase into continuous motion, no more snapping."
                        )
                        + Lang.s(
                           "只改本地渲染，发包角度不变 —— 服务端看到的还是 tick 边界的真实视角",
                           "Render-only; packet angles are unchanged - the server still sees the real tick-boundary view"
                        )
                  )
               }
            )
            .setSaveConsumer(value -> cfg.crystalViewSmooth = value)

      );
      crystalAdv.add(
         eb.startIntSlider(Component.literal(Lang.s("抢跑上限", "Max lead")), cfg.crystalLeadTicks, 0, 15)
            .setDefaultValue(3)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s("最多提前几个 tick 把视角转向下一块。", "How many ticks early the camera may swing to the next block.")
                        + Lang.s(
                           "这是本功能唯一真正的提速来源 —— 转头和挖掘并行，切块瞬间角度已对准，",
                           "This is the only real speed source here - turning runs in parallel with mining, so the camera is already on target,"
                        )
                        + Lang.s("同一 tick 就能发下一个包。", "and the next packet goes out on the same tick.")
                        + Lang.s(
                           "实际提前量按「当前视线到下一块的夹角 ÷ 转头速度」现算，这里只是上限。",
                           "The actual lead is computed from the angle to the next block divided by turn speed; this is only the cap."
                        )
                        + Lang.s("填 0 则退回串行（省下的 RTT 会被转头吃掉，等于没效果）", "0 falls back to serial (the saved RTT gets eaten by turning, so there is no net gain)")
                  )
               }
            )
            .setTextGetter(
               value -> value == 0 ? Component.literal(Lang.s("关（串行）", "Off (serial)")) : Component.literal(Lang.s("最多 ", "Up to ") + value + " tick")
            )
            .setSaveConsumer(value -> cfg.crystalLeadTicks = value)

      );
      crystalAdv.add(
         eb.startBooleanToggle(Component.literal(Lang.s("自动校正 tick", "Auto-tune ticks")), cfg.crystalAutoTune)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                           "按实测结果自动校正每一类的 tick 预算：没挖穿就加 tick，提前挖穿了就把 tick 还回去。",
                           "Auto-corrects each group's tick budget from measured results: add ticks on a miss, hand them back when the block breaks early."
                        )
                        + Lang.s(
                           "回收可以低于 0 —— 安全余量「tick 余量」只是起点，不需要就还回去，每块省 1 tick 就是 20% 产量。",
                           "It can go below 0 - the tick margin is only a starting point and gets handed back when it is not needed, and 1 tick per block is 20% more output."
                        )
                        + Lang.s(
                           "★ 冰洞里 Cold 让 Mining Speed 每点 -0.5%（满值 -100 = 速度减半、tick 翻倍）。",
                           "★ In the Glacite Tunnels each point of Cold costs 0.5% Mining Speed (-100 = half speed = double ticks)."
                        )
                        + Lang.s(
                           "这里不读服务端的 Cold 文本，只跟着实测走 —— Cold 涨它就自动加，回暖它就自动还。",
                           "This never reads the server's Cold text, it just follows measurements - it rises with Cold and gives the ticks back when you warm up."
                        )
                        + Lang.s(
                           "HUD 上的 +Nt 是当前补偿量，括号里的百分比是等效产量；掉到 50% 就该回暖了。",
                           "The +Nt on the HUD is the current offset and the percentage is effective output; at 50% it is time to warm up."
                        )
                  )
               }
            )
            .setSaveConsumer(value -> cfg.crystalAutoTune = value)

      );
      crystalAdv.add(
         eb.startIntSlider(Component.literal(Lang.s("对准阈值", "Aim tolerance")), cfg.crystalAimTolerance, 0, 90)
            .setDefaultValue(20)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s("允许发包的最大视线夹角。没转到位就继续转、不发包 —— ", "Max view angle allowed before sending. Until aligned it keeps turning and sends nothing - ")
                        + Lang.s(
                           "服务端判「你是不是在看着这块」靠的就是这个角，45 以上真人不会出现",
                           "this is exactly the angle a server would use to judge whether you are looking at the block; a human never exceeds 45"
                        )
                  )
               }
            )
            .setTextGetter(value -> Component.literal("≤ " + value + "°"))
            .setSaveConsumer(value -> cfg.crystalAimTolerance = value)

      );
      crystalAdv.add(
         eb.startBooleanToggle(Component.literal(Lang.s("贴簇挖掘", "Stay in cluster")), cfg.crystalStayInCluster)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s("贴簇模式：优先挖离「上一个目标」最近的，而不是离玩家最近的。", "Cluster mode: prefer blocks nearest the previous target rather than nearest to you.")
                        + Lang.s("宝石成簇分布，关掉会在两簇之间反复来回转头", "Gems come in clusters; turning this off makes the camera swing back and forth between two clusters")
                  )
               }
            )
            .setSaveConsumer(value -> cfg.crystalStayInCluster = value)

      );
      crystalAdv.add(
         eb.startBooleanToggle(Component.literal(Lang.s("显示速率", "Show rate")), cfg.crystalStats)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                           "在屏幕上的统计面板显示 实测/上限 · 未挖穿 · 空转 · 等对准，不再占用 ActionBar。",
                           "Shows measured/ceiling, misses, idle and aiming on a dedicated HUD panel, no longer using the ActionBar."
                        )
                        + Lang.s(
                           "「实测/上限」才是判断依据：4.8/5.0 = 贴上限，3.1/5.0 = 还有 38% 的空隙。",
                           "The measured/ceiling pair is what matters: 4.8/5.0 means at the cap, 3.1/5.0 means 38% left on the table."
                        )
                        + Lang.s("　按 H 键可拖动面板位置", "  Press H to drag the panel")
                  )
               }
            )
            .setSaveConsumer(value -> cfg.crystalStats = value)

      );
      crystalAdv.add(
         eb.startBooleanToggle(Component.literal(Lang.s("同类优先", "Prefer same type")), cfg.crystalStickyType)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                           "上一块挖的是什么，就优先继续挖同一类（异类候选 +0.8 分 ≈ 多走半格）。",
                           "Keep mining the same type you were just mining (other types score 0.8 higher, about half a block of distance)."
                        )
                        + Lang.s(
                           "★ 专治冰洞里 Umber 和 Tungsten 交错分布时「目标两边跳」。",
                           "★ Fixes the target ping-ponging between interleaved Umber and Tungsten in the Glacite Tunnels."
                        )
                        + Lang.s(
                           "只是降权不是排除：明显更近的异类照样会挖（挖秘银不会为此外放过手边的钛）",
                           "It only biases, it never excludes: a clearly closer block of another type still wins (so you will not skip nearby Titanium while mining Mithril)"
                        )
                  )
               }
            )
            .setSaveConsumer(value -> cfg.crystalStickyType = value)

      );
      crystal.addAll(crystalAdv);
      addGroup(mining,eb,Lang.s("采矿设置","Mining Settings"),
         Lang.s("四种矿工共用的设置。","Settings shared by the four miners."),crystal);
      Category fishing = eb.category(Component.literal(Lang.s("钓鱼", "Fishing")));
      List<Entry<?>> fish = new ArrayList<>();
      fish.add(
         eb.startBooleanToggle(Component.literal(Lang.s("启用自动钓鱼", "Enable Auto Fish")), cfg.autoFish)
            .setDefaultValue(false)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s("只自动收杆，不自动抛竿：抛竿仍由你决定，收杆是纯反应。", "Auto-reel only, never auto-cast: you decide where to cast, the reel is pure reaction.")
                        + Lang.s("判据是 FishingHook.biting（服务端同步的咬钩标志），不是看水花。", "Trigger is FishingHook.biting (the server-synced bite flag), not particles.")
                        + Lang.s(
                           "三道闸：钩必须是自己的 + 主手必须还是鱼竿 + 收杆后有冷却（否则第二下会变成重新抛竿）。",
                           "Three gates: your own hook, a rod still in the main hand, and a cooldown after reeling (otherwise the second click recasts)."
                        )
                        + Lang.s("★ 与「狩猎」里的 lasso 自动收杆完全独立。", "★ Completely independent of the lasso auto-reel in Hunting.")
                  )
               }
            )
            .setSaveConsumer(value -> cfg.autoFish = value)

      );
      fish.add(
         eb.startIntSlider(Component.literal(Lang.s("最短延迟", "Min delay")), cfg.autoFishDelayMin, 0, 40)
            .setDefaultValue(2)
            .setTextGetter(value -> Component.literal(value + " tick"))
            .setTooltip(new Component[]{Component.literal(Lang.s("咬钩后至少等这么多 tick 再收杆。", "Wait at least this many ticks after the bite."))})
            .setSaveConsumer(value -> cfg.autoFishDelayMin = value)

      );
      fish.add(
         eb.startIntSlider(Component.literal(Lang.s("最长延迟", "Max delay")), cfg.autoFishDelayMax, 1, 60)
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
      addGroup(
         fishing,
         eb,
         Lang.s("自动钓鱼", "Auto Fish"),
         Lang.s("钓鱼竿咬钩自动收杆，随机 tick 延迟。只收杆不抛竿", "Reels in automatically on a bite with a random tick delay. Never auto-casts"),
         fish
      );
      Category visual = eb.category(Component.literal(Lang.s("视觉", "Visual")));
      List<Entry<?>> radar = new ArrayList<>();
      radar.add(
         eb.startTextDescription(
               Component.literal(Lang.s("§e位置和大小：按 H 键直接用鼠标拖动（滑条只用于微调）", "§ePosition and size: press H and drag with the mouse (sliders are for fine-tuning)"))
            )

      );
      radar.add(
         eb.startBooleanToggle(Component.literal(Lang.s("启用玩家雷达", "Enable Player Radar")), cfg.playerRadar)
            .setDefaultValue(false)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s("屏幕上列出附近其他玩家：名字 / 距离 / 高度差，按距离排序。", "Lists nearby players on screen: name / distance / height difference, sorted by distance.")
                        + Lang.s("按 R 键也可快速切换", "Press R to toggle")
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
         eb.startIntSlider(Component.literal(Lang.s("屏幕 X", "Screen X")), cfg.radarOffsetX, 0, 600)
            .setDefaultValue(238)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                        "清单左边距（GUI 像素，从屏幕左上角算起）。被别的界面挡住时调大它", "Left offset in GUI pixels from the top-left corner. Increase it if something covers the list"
                     )
                  )
               }
            )
            .setTextGetter(value -> Component.literal(value + Lang.s(" 像素", " px")))
            .setSaveConsumer(value -> cfg.radarOffsetX = value)

      );
      radar.add(
         eb.startIntSlider(Component.literal(Lang.s("屏幕 Y", "Screen Y")), cfg.radarOffsetY, 0, 600)
            .setDefaultValue(199)
            .setTooltip(
               new Component[]{Component.literal(Lang.s("清单上边距（GUI 像素）。往下调能避开左上角的信息条", "Top offset in GUI pixels. Lower it to clear the top-left info bars"))}
            )
            .setTextGetter(value -> Component.literal(value + Lang.s(" 像素", " px")))
            .setSaveConsumer(value -> cfg.radarOffsetY = value)

      );
      radar.add(
         eb.startIntSlider(Component.literal(Lang.s("整体缩放", "Overall scale")), cfg.radarScalePercent, 50, 200)
            .setDefaultValue(88)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                           "整个清单的缩放（文字和背景一起缩）。100 = 原尺寸，调小更省画面。",
                           "Scales the whole list (text and backdrop together). 100 = original; smaller takes less screen."
                        )
                        + Lang.s("位置不受影响 —— 改缩放不会挪动左上角坐标", "Position is unaffected - scaling never moves the top-left anchor")
                  )
               }
            )
            .setTextGetter(value -> Component.literal(value + " %"))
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
         Lang.s("附近玩家清单：一行一个，名字/距离/高度差，按距离排序，按 R 键开关", "Nearby player list: one per row, name/distance/height, sorted by distance. R to toggle"),
         radar
      );
      List<Entry<?>> esp = new ArrayList<>();
      esp.add(
         eb.startBooleanToggle(Component.literal(Lang.s("启用箱子透视", "Enable Chest ESP")), cfg.chestEsp)
            .setDefaultValue(false)
            .setTooltip(new Component[]{Component.literal(Lang.s("把附近箱子用方框标出来。按 C 键也可快速切换", "Outlines nearby chests. Press C to toggle"))})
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
         Lang.s("箱子透视：方框高亮附近箱子，默认穿墙可见，按 C 键开关", "Chest ESP: outlines nearby chests, visible through walls by default. C to toggle"),
         esp
      );
      List<Entry<?>> xray = new ArrayList<>();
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
                        + Lang.s("★ 开关瞬间会有一次区块重建（顿一下）。按 X 键可快速开关。", "★ Toggling rebuilds chunks once (a short hitch). Press X to toggle.")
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
         Lang.s("非目标方块完全不渲染，矿石六面全露。按 X 键开关", "Non-target blocks are not rendered at all, so ores expose every face. X to toggle"),
         xray
      );
      List<Entry<?>> region = new ArrayList<>();
      region.add(
         eb.startBooleanToggle(Component.literal(Lang.s("在 HUD 上显示当前区域", "Show current area on the HUD")), cfg.regionHud)
            .setDefaultValue(false)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                           "读侧边栏里带 ⏣ 的那一行，显示你当前在哪个区域（如 Crystal Hollows）。",
                           "Reads the sidebar line with the ⏣ marker and shows which area you are in (e.g. Crystal Hollows)."
                        )
                        + Lang.s(
                           "★ 这个功能只显示，不拦任何东西：解析失败就是「未知」，挖矿/透视照常工作。",
                           "★ Display only - nothing is gated. If parsing fails it just shows 'unknown' and everything else keeps working."
                        )
                        + Lang.s(
                           "★ 为什么不做闸门：2026-10-22 那版拿侧边栏当挖矿闸门，误判两次都让整个 Nuker 静默罢工。",
                           "★ Why not gated: the 2026-10-22 build used the sidebar as a mining gate, got it wrong twice and silently killed the whole Nuker."
                        )
                        + Lang.s("用 /csb addons area 可以打出判定结果和侧边栏原文，方便核对。", "Use /csb addons area to print the verdict plus the raw sidebar lines.")
                  )
               }
            )
            .setSaveConsumer(value -> cfg.regionHud = value)

      );
      addGroup(
         visual, eb, Lang.s("区域探测", "Area detection"), Lang.s("只读展示当前区域，不参与任何功能判断", "Read-only display of the current area - never gates anything"), region
      );
      List<Entry<?>> notify = new ArrayList<>();
      notify.add(
         eb.startBooleanToggle(Component.literal(Lang.s("只显示已开启的功能", "Only show enabled features")), cfg.notifyHideOff)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                           "列表里只留开着的功能，一眼看完现在开了什么。关掉后九项全部列出，开的是绿点、关的是灰点。",
                           "Keep only enabled features in the list so you can see at a glance what is on. Turn this off to list all nine: green dot = on, grey dot = off."
                        )
                        + Lang.s("★ 这里显示的是功能开关的状态，不是一次性消息 —— ", "These are persistent feature states, not one-off messages - ")
                        + Lang.s(
                           "原来走 ActionBar，而那一行在 Hypixel 里长期被血量 / 防御 / 钻头燃料占着，按了键根本看不到",
                           "they used to go to the ActionBar, but that line is permanently taken by health / defense / drill fuel on Hypixel, so you never saw it"
                        )
                  )
               }
            )
            .setSaveConsumer(value -> cfg.notifyHideOff = value)

      );
      notify.add(
         eb.startIntSlider(Component.literal(Lang.s("整体缩放", "Scale")), cfg.notifyScalePercent, 50, 200)
            .setDefaultValue(100)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s("提示列表整体缩放（百分比）。按 H 键可以直接用鼠标拖动位置", "Overall scale of the list (percent). Press H to drag its position with the mouse")
                  )
               }
            )
            .setTextGetter(value -> Component.literal(value + " %"))
            .setSaveConsumer(value -> cfg.notifyScalePercent = value)

      );
      notify.add(
         eb.startBooleanToggle(Component.literal(Lang.s("半透明黑底", "Background")), cfg.notifyBackground)
            .setDefaultValue(true)
            .setTooltip(
               new Component[]{
                  Component.literal(
                     Lang.s(
                        "给文字加一层深色底。关掉更干净，但在亮色背景（天空、雪地）上会看不清",
                        "Darkens the area behind the text. Off looks cleaner, but the text gets hard to read on bright backgrounds (sky, snow)"
                     )
                  )
               }
            )
            .setSaveConsumer(value -> cfg.notifyBackground = value)

      );
      notify.add(
         eb.startTextDescription(
               Component.literal(
                  Lang.s(
                     "§8位置请按 H 键拖动 —— 滑条调坐标没有反馈，拖一次就到位", "§8Drag the position with H - coordinate sliders give no feedback; dragging gets it right in one go"
                  )
               )
            )

      );
      addGroup(
         visual,
         eb,
         Lang.s("功能状态列表", "Feature status list"),
         Lang.s("常驻显示当前开着的功能（不消失）。按 H 键可拖动位置", "Always-on list of enabled features. Press H to drag its position"),
         notify
      );
      return eb.categories();
   }

   private static void addKeybind(List<Entry<?>> entries, AddonSettings settings, KeyMapping keyMapping) {
      if (keyMapping != null) {
         entries.add(settings.fillKeybindingField(Component.translatable(keyMapping.getName()),keyMapping));
      }
   }

   private static Entry<Integer> radiusSlider(AddonSettings eb, String label, int current, String tooltip, IntConsumer saver) {
      return eb.startIntSlider(Component.literal(label), current, 1, 5)
         .setDefaultValue(4)
         .setTooltip(new Component[]{Component.literal(tooltip)})
         .setTextGetter(value -> Component.literal(value + Lang.s(" 格", " blocks")))
         .setSaveConsumer(saver::accept);
   }

   private static void addGroup(Category category, AddonSettings eb, String title, String tooltip, List<Entry<?>> entries) {
      addGroup(category,eb,title,tooltip,entries,false);
   }

   private static void addGroup(Category category, AddonSettings eb, String title, String tooltip, List<Entry<?>> entries, boolean expanded) {
      category.addEntry(eb.startSubCategory(Component.literal(title),entries)
         .setExpanded(expanded).setTooltip(Component.literal(tooltip)));
   }
}
