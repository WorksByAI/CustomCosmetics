// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.SwingAccess;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class SoftBlockNuker {
   private static final List<SoftBlockNuker.Cand> cache = new ArrayList<>();
   private static int cacheIdx = 0;
   private static final Long2LongOpenHashMap cooldown = new Long2LongOpenHashMap();

   public static void onTick(Minecraft mc) {
      var cfg = AddonConfig.INSTANCE;
      if (!cfg.softBlockNuker || mc.player == null || mc.level == null) {
         reset();
         return;
      }
      LocalPlayer player = mc.player;
      if (!cfg.softNukerAllowMidAir && !player.onGround()) return;

      long now = System.currentTimeMillis();
      for (Cand candidate : acquireBatch(mc, player, cfg.nukesPerTick)) {
         BlockPos pos = candidate.pos();
         if (now < cooldown.getOrDefault(pos.asLong(), 0L)) continue;
         Direction face = cfg.playerFacingFace ? pickPlayerFacingFace(player, pos) : pickNearestFace(player, pos);
         player.connection.send(new ServerboundPlayerActionPacket(Action.START_DESTROY_BLOCK, pos, face, MiningSequence.next()));
         if (cfg.softNukerCooldownMs > 0) cooldown.put(pos.asLong(), now + cfg.softNukerCooldownMs);
         SwingAccess.swingMainHand(player);
      }
   }

   private static Direction pickPlayerFacingFace(LocalPlayer p, BlockPos pos) {
      List<Direction> faces = new ArrayList<>(3);
      double px = p.getX();
      double py = p.getY();
      double pz = p.getZ();
      if (pos.getX() >= px) {
         faces.add(Direction.WEST);
      }

      if (pos.getX() <= px) {
         faces.add(Direction.EAST);
      }

      if (pos.getZ() >= pz) {
         faces.add(Direction.NORTH);
      }

      if (pos.getZ() <= pz) {
         faces.add(Direction.SOUTH);
      }

      if (pos.getY() >= py) {
         faces.add(Direction.DOWN);
      }

      if (pos.getY() <= py) {
         faces.add(Direction.UP);
      }

      return faces.isEmpty() ? Direction.UP : faces.get(ThreadLocalRandom.current().nextInt(faces.size()));
   }

   private static Direction pickNearestFace(LocalPlayer p, BlockPos pos) {
      double dx = p.getX() - (pos.getX() + 0.5);
      double dy = p.getEyeY() - (pos.getY() + 0.5);
      double dz = p.getZ() - (pos.getZ() + 0.5);
      double ax = Math.abs(dx);
      double ay = Math.abs(dy);
      double az = Math.abs(dz);
      if (ax >= ay && ax >= az) {
         return dx > 0.0 ? Direction.EAST : Direction.WEST;
      } else if (ay >= az) {
         return dy > 0.0 ? Direction.UP : Direction.DOWN;
      } else {
         return dz > 0.0 ? Direction.SOUTH : Direction.NORTH;
      }
   }

   private static List<SoftBlockNuker.Cand> acquireBatch(Minecraft mc, LocalPlayer p, int maxN) {
      List<SoftBlockNuker.Cand> out = new ArrayList<>();
      if (maxN <= 0) {
         return out;
      }

      boolean refilled = false;

      while (out.size() < maxN) {
         while (cacheIdx < cache.size()) {
            SoftBlockNuker.Cand c = cache.get(cacheIdx++);
            if (stillValid(mc, p, c.pos())) {
               out.add(c);
               if (out.size() >= maxN) {
                  return out;
               }
            }
         }

         if (refilled) {
            break;
         }

         refilled = true;
         refill(mc, p);
         if (cache.isEmpty()) {
            break;
         }
      }

      return out;
   }

   private static void reset() {
      cache.clear();
      cacheIdx = 0;
      cooldown.clear();
   }

   private static boolean stillValid(Minecraft mc, LocalPlayer p, BlockPos pos) {
      double reach = AddonConfig.miningDistance(AddonConfig.INSTANCE.softNukerRadius);
      var cfg = AddonConfig.INSTANCE;
      return isTargetBlock(mc.level.getBlockState(pos)) && distSq(p, pos) <= reach * reach
         && (cfg.miningAllowObstructedTargets || hasLineOfSight(mc, p, pos));
   }

   private static void refill(Minecraft mc, LocalPlayer p) {
      cache.clear();
      cacheIdx = 0;
      BlockPos pp = p.blockPosition();
      long nowMs = System.currentTimeMillis();
      long cd = AddonConfig.INSTANCE.softNukerCooldownMs;
      var cfg = AddonConfig.INSTANCE;
      boolean losCheck = !cfg.miningAllowObstructedTargets;
      double reach = AddonConfig.miningDistance(AddonConfig.INSTANCE.softNukerRadius);
      int radius = (int)Math.ceil(reach);

      for (BlockPos pos : BlockPos.betweenClosed(pp.offset(-radius, -radius, -radius), pp.offset(radius, radius, radius))) {
         long key = pos.asLong();
         if ((cd <= 0L || nowMs >= cooldown.getOrDefault(key, 0L))
            && distSq(p, pos) <= reach * reach
            && isTargetBlock(mc.level.getBlockState(pos))
            && (!losCheck || hasLineOfSight(mc, p, pos))) {
            cache.add(new SoftBlockNuker.Cand(pos.immutable()));
         }
      }

      Collections.shuffle(cache, ThreadLocalRandom.current());

      if (cooldown.size() > 4096) {
         cooldown.long2LongEntrySet().removeIf(e -> nowMs >= e.getLongValue());
      }
   }

   private static boolean hasLineOfSight(Minecraft mc, LocalPlayer p, BlockPos pos) {
      Vec3 from = p.getEyePosition();
      Vec3 to = new Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
      BlockHitResult hit = mc.level.clip(new ClipContext(from, to, Block.OUTLINE, Fluid.NONE, p));
      return hit.getType() == Type.MISS || hit.getBlockPos().equals(pos);
   }

   private static double distSq(LocalPlayer p, BlockPos pos) {
      double dx = pos.getX() + 0.5 - p.getX();
      double dy = pos.getY() + 0.5 - (p.getY() + 0.9);
      double dz = pos.getZ() + 0.5 - p.getZ();
      return dx * dx + dy * dy + dz * dz;
   }

   private static boolean isTargetBlock(BlockState s) {
      AddonConfig cfg = AddonConfig.INSTANCE;
      if (cfg.nukeSand && s.is(Blocks.SAND)) {
         return true;
      } else if (cfg.nukeRedSand && s.is(Blocks.RED_SAND)) {
         return true;
      } else {
         return cfg.nukeGravel && s.is(Blocks.GRAVEL) ? true : cfg.nukeMycelium && s.is(Blocks.MYCELIUM);
      }
   }

   private record Cand(BlockPos pos) {
   }
}
