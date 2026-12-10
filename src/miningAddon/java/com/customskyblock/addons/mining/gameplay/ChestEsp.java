// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.BeforeGizmos;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;

public final class ChestEsp {
   private static final int STROKE_COLOR = -13435036;
   private static final int FILL_COLOR = 674430820;
   private static final float STROKE_WIDTH = 2.0F;
   private static final double BOX_INFLATE = 0.002;
   private static final int RESCAN_INTERVAL_TICKS = 4;
   private static final int MAX_RESULTS = 512;
   private static final List<BlockPos> chests = new ArrayList<>();
   private static int tick = 0;
   private static BlockPos lastCenter = null;

   private ChestEsp() {
   }

   public static void register() {
      LevelRenderEvents.BEFORE_GIZMOS.register((BeforeGizmos)ctx -> render());
   }

   public static void onTick(Minecraft mc) {
      if (mc.player == null || mc.level == null) {
         clear();
      } else if (!AddonConfig.INSTANCE.chestEsp) {
         clear();
      } else {
         BlockPos center = mc.player.blockPosition();
         boolean moved = lastCenter == null || center.distToCenterSqr(lastCenter.getX() + 0.5, lastCenter.getY() + 0.5, lastCenter.getZ() + 0.5) > 1.0;
         if (moved || ++tick >= 4) {
            tick = 0;
            lastCenter = center.immutable();
            scan(mc, center);
         }
      }
   }

   private static void clear() {
      if (!chests.isEmpty()) {
         chests.clear();
      }

      lastCenter = null;
      tick = 0;
   }

   private static void scan(Minecraft mc, BlockPos center) {
      chests.clear();
      int r = AddonConfig.INSTANCE.chestEspRadius;
      double rSq = (double)r * r;
      int minCx = center.getX() - r >> 4;
      int maxCx = center.getX() + r >> 4;
      int minCz = center.getZ() - r >> 4;
      int maxCz = center.getZ() + r >> 4;

      for (int cx = minCx; cx <= maxCx; cx++) {
         for (int cz = minCz; cz <= maxCz; cz++) {
            if (mc.level.getChunk(cx, cz, ChunkStatus.FULL, false) instanceof LevelChunk chunk) {
               for (BlockPos pos : chunk.getBlockEntities().keySet()) {
                  if (!(pos.distToCenterSqr(center.getX() + 0.5, center.getY() + 0.5, center.getZ() + 0.5) > rSq)) {
                     BlockState state = mc.level.getBlockState(pos);
                     if (isChest(state)) {
                        chests.add(pos.immutable());
                        if (chests.size() >= 512) {
                           return;
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static boolean isChest(BlockState state) {
      return state.is(Blocks.CHEST) || state.is(Blocks.TRAPPED_CHEST);
   }

   private static void render() {
      if (!chests.isEmpty()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.level != null) {
            AddonConfig cfg = AddonConfig.INSTANCE;
            if (cfg.chestEsp) {
               GizmoStyle style = cfg.chestEspFill ? GizmoStyle.strokeAndFill(-13435036, 2.0F, 674430820) : GizmoStyle.stroke(-13435036, 2.0F);

               for (BlockPos pos : chests) {
                  AABB box = AABB.encapsulatingFullBlocks(pos, pos).inflate(0.002);
                  GizmoProperties props = Gizmos.cuboid(box, style);
                  if (cfg.chestEspThroughWall) {
                     props.setAlwaysOnTop();
                  }
               }
            }
         }
      }
   }
}
