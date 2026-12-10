// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class Xray {
   private static final BlockState AIR = Blocks.AIR.defaultBlockState();
   private static final BlockState GLASS_TRANSLUCENT = Blocks.STAINED_GLASS.pick(DyeColor.WHITE).defaultBlockState();
   private static final BlockState GLASS_CUTOUT = Blocks.GLASS.defaultBlockState();
   private static volatile Set<Block> visible = Set.of();
   private static final Set<Block> GRAY_FILLER = Set.of(Blocks.TERRACOTTA, Blocks.CLAY);
   private static volatile boolean active = false;
   private static volatile int opacity = 65;
   private static volatile int mode = 1;
   private static boolean applied = false;
   private static String appliedKey = "";
   private static int appliedOpacity = -1;
   private static int pendingOpacity = -1;
   private static int quietTicks = 0;
   private static Double savedGamma = null;
   private static volatile long calls = 0L;
   private static final Set<String> hooks = ConcurrentHashMap.newKeySet();
   private static int probeTicks = 0;
   private static long callsAtApply = 0L;
   private static boolean warned = false;

   private static int clampPercent(int v) {
      return Math.max(0, Math.min(100, v));
   }

   private Xray() {
   }

   public static void markHook(String name) {
      if (hooks.add(name)) {
         System.out.println("[csb] Xray hook active: " + name);
      }
   }

   public static BlockState replacement(BlockState st, int x, int y, int z) {
      if (active && !st.isAir()) {
         calls++;
         if (visible.contains(st.getBlock())) {
            return null;
         }

         if (mode == 1) {
            return GLASS_TRANSLUCENT;
         }

         if (mode == 2) {
            return GLASS_CUTOUT;
         }

         int op = opacity;
         if (op >= 100) {
            return AIR;
         }

         if (op <= 0) {
            return null;
         }

         int h = x * 625341585 ^ y * -1640531535 ^ z * -2048144777;
         h ^= h >>> 15;
         h *= 625341585;
         h ^= h >>> 13;
         return (h & 0xFF) < op * 256 / 100 ? AIR : null;
      } else {
         return null;
      }
   }

   public static BlockState air() {
      return AIR;
   }

   public static void onTick(Minecraft mc) {
      AddonConfig cfg = AddonConfig.INSTANCE;
      boolean want = cfg.xray && mc.level != null;
      String key = (cfg.xrayShowSpecial ? "s" : "")
         + (cfg.xrayShowMetal ? "m" : "")
         + (cfg.xrayHideGrayClay ? "y" : "")
         + (cfg.xrayFullBright ? "b" : "")
         + "|"
         + cfg.xrayMode;
      if (want != applied || want && !key.equals(appliedKey)) {
         applied = want;
         appliedKey = key;
         if (want) {
            rebuild(cfg);
            active = !visible.isEmpty();
            opacity = clampPercent(cfg.xrayOpacity);
            mode = Math.max(0, Math.min(2, cfg.xrayMode));
            appliedOpacity = opacity;
            pendingOpacity = opacity;
            quietTicks = 0;
            applyGamma(mc, cfg.xrayFullBright);
            rebuildSections(mc);
            probeTicks = 0;
            callsAtApply = calls;
            warned = false;
         } else {
            active = false;
            applyGamma(mc, false);
            if (mc.level != null) {
               rebuildSections(mc);
            }
         }
      } else {
         int op = clampPercent(cfg.xrayOpacity);
         if (want && active && op != appliedOpacity) {
            if (op == pendingOpacity) {
               if (++quietTicks >= 12) {
                  appliedOpacity = op;
                  pendingOpacity = op;
                  opacity = op;
                  quietTicks = 0;
                  if (mc.level != null) {
                     rebuildSections(mc);
                  }
               }
            } else {
               pendingOpacity = op;
               quietTicks = 0;
            }
         }

         if (want && active && !warned && ++probeTicks == 40 && calls == callsAtApply && mc.player != null) {
            warned = true;
            mc.player
               .sendSystemMessage(
                  Component.literal(
                     "§8[csb] §cXray 没生效§8（§7原版 RenderSectionRegion 与 Sodium LevelSlice 两条挂钩都没被调用§8） §8· §7若还装了别的区块渲染 mod（Nvidium 等），它的管线不在挂钩范围内"
                  )
               );
         }
      }
   }

   private static void rebuildSections(Minecraft mc) {
      mc.levelRenderer.invalidateCompiledGeometry(mc.level, mc.options, mc.gameRenderer.mainCamera(), mc.getBlockColors());
   }

   private static void rebuild(AddonConfig cfg) {
      Set<Block> out = new HashSet<>();
      Set<Block> metal = new HashSet<>();
      CrystalMiner.xrayTargets(out, metal);
      if (!cfg.xrayShowSpecial) {
         out.clear();
      }

      if (cfg.xrayShowMetal) {
         out.addAll(metal);
      }

      if (cfg.xrayHideGrayClay) {
         out.removeAll(GRAY_FILLER);
      }

      visible = Set.copyOf(out);
   }

   private static void applyGamma(Minecraft mc, boolean on) {
      if (on) {
         if (savedGamma == null) {
            savedGamma = (Double)mc.options.gamma().get();
         }

         mc.options.gamma().set(1.0);
      } else if (savedGamma != null) {
         mc.options.gamma().set(savedGamma);
         savedGamma = null;
      }
   }

   public static String statusLine() {
      AddonConfig cfg = AddonConfig.INSTANCE;
      if (!cfg.xray) {
         return Lang.s("关", "off");
      }

      String path = hooks.isEmpty() ? Lang.s("§c未接上", "§cnot hooked") : "§a" + String.join("+", hooks);
      return Lang.s("开", "on")
         + " §8· "
         + visible.size()
         + Lang.s(" 种方块可见", " block types visible")
         + " §8· "
         + Lang.s("§7地形 §f", "§7terrain §f")
         + (mode == 0 ? opacity + "%" : (mode == 1 ? Lang.s("玻璃", "glass") : Lang.s("轮廓", "outline")))
         + " §8· "
         + path;
   }
}
