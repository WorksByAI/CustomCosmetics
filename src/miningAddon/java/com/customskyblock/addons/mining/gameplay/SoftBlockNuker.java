// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
   private static final MiningAim AIM = new MiningAim();
   private static BlockPos aimTarget;
   private static BlockPos aimAnchor;
   private static long nextAimRefill;

   public static void onTick(Minecraft mc) {
      MiningTargetOutline.Source.SOFT.beginTick(mc.level);
      var cfg = AddonConfig.INSTANCE;
      if (!cfg.softBlockNuker || mc.player == null || mc.level == null) {
         reset();
         return;
      }
      LocalPlayer player = mc.player;
      if (!cfg.softNukerAllowMidAir && MiningLanding.paused(cfg.softLandingDelayTenths)) {
         reset();
         return;
      }

      if (!cfg.softNuker && cfg.softTurnCamera && (!cfg.vanillaMining || cfg.maximumHeadRotationAngle() != 0)) {
         tickAimed(mc, player, cfg);
         return;
      }
      if (cfg.softNuker || !cfg.vanillaMining) MiningAttack.BLOCK.release(mc);
      AIM.reset();
      aimTarget = null;
      aimAnchor = null;
      if (!cfg.softNuker) {
         if (cfg.vanillaMining) MiningAttempt.BLOCK.cancel(mc);
         if (!MiningAim.available(mc)) return;
         double reach = AddonConfig.miningDistance(cfg.softNukerRadius);
         var hit = MiningAim.hit(mc, player, null, false, reach, player.getYRot(), player.getXRot());
         if (hit != null && hit.getType() == Type.BLOCK && isTargetBlock(mc.level.getBlockState(hit.getBlockPos()))) {
            if (cfg.vanillaMining) {
               MiningTargetOutline.Source.SOFT.select(hit.getBlockPos());
               MiningAttack.BLOCK.requestAt(hit.getBlockPos(), reach, cfg.softSwingHand);
            } else {
               sendStart(player, hit.getBlockPos(), hit.getDirection(), cfg.softSwingHand);
            }
         }
         return;
      }
      for (Cand candidate : acquireBatch(mc, player, cfg.nukesPerTick)) {
         BlockPos pos = candidate.pos();
         Direction face = cfg.playerFacingFace ? pickPlayerFacingFace(player, pos) : pickNearestFace(player, pos);
         sendStart(player, pos, face, cfg.softSwingHand);
      }
   }

   private static void tickAimed(Minecraft client, LocalPlayer player, AddonConfig cfg) {
      if (!MiningAim.available(client)) {
         AIM.reset();
         return;
      }
      if (aimTarget == null || !stillValid(client, player, aimTarget)) {
         if (aimTarget != null) aimAnchor = aimTarget;
         if (cfg.maximumHeadRotationAngle() != 0) {
            aimTarget = nextAimedTarget(client, player);
            if (aimTarget == null) return;
         } else {
            aimTarget = null;
            List<Cand> candidates = acquireBatch(client, player, 1);
            if (candidates.isEmpty()) return;
            aimTarget = candidates.getFirst().pos();
         }
      }
      double reach = AddonConfig.miningDistance(cfg.softNukerRadius);
      boolean turning = cfg.maximumHeadRotationAngle() != 0;
      Vec3 point = turning ? AIM.point(client, player, aimTarget, reach)
         : aimPoint(client, player, aimTarget, cfg, reach);
      if (point == null || !turning && !MiningAim.allowsTarget(client, player, aimTarget, point, reach, cfg.softMineThroughWalls)) {
         aimTarget = null;
         AIM.reset();
         return;
      }
      MiningTargetOutline.Source.SOFT.select(aimTarget);
      var hit = AIM.turnAndHit(client, player, aimTarget, point,
         reach, !turning && cfg.softMineThroughWalls);
      if (turning && cfg.vanillaMining) {
         MiningAttempt.BLOCK.cancel(client);
         MiningAttack.BLOCK.request(hit != null, reach, cfg.softSwingHand);
         return;
      }
      MiningAttack.BLOCK.release(client);
      if (hit != null) {
         sendStart(player, aimTarget, hit.getDirection(), cfg.softSwingHand);
         aimAnchor = aimTarget;
         aimTarget = null;
      } else if (turning && cfg.softSwingHand) {
         AddonSwing.mining(player);
      }
   }

   private static Vec3 aimPoint(Minecraft client, LocalPlayer player, BlockPos pos, AddonConfig cfg, double reach) {
      return cfg.miningTargetShape == AddonConfig.MiningTargetShape.COLLISION
         ? MiningAim.collisionAimPoint(client, player, pos, reach, cfg.softMineThroughWalls) : Vec3.atCenterOf(pos);
   }

   private static void sendStart(LocalPlayer player, BlockPos pos, Direction face, boolean swing) {
      MiningAttempt.BLOCK.start(player, pos, face);
      MiningTargetOutline.Source.SOFT.attempted(pos);
      if (swing) AddonSwing.mining(player);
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

   private static BlockPos nextAimedTarget(Minecraft client, LocalPlayer player) {
      double reach = AddonConfig.miningDistance(AddonConfig.INSTANCE.softNukerRadius);
      var direct = MiningAim.crosshair(client, player, reach);
      if (direct != null && stillValid(client, player, direct)) return direct;
      var order = new MiningOrder(client, player, aimAnchor);
      java.util.function.Predicate<BlockPos> eligible = pos -> stillValid(client, player, pos);
      order.considerNeighbors(reach, eligible);
      for (Cand candidate : cache) order.consider(candidate.pos(), reach, eligible);
      long now = System.currentTimeMillis();
      if (now >= nextAimRefill) {
         nextAimRefill = now + 100L;
         refill(client, player);
         for (Cand candidate : cache) order.consider(candidate.pos(), reach, eligible);
      }
      return order.target();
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
            if (stillValid(mc, p, c.pos()) && !out.contains(c)) {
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

   static void reset() {
      Minecraft client = Minecraft.getInstance();
      MiningAttack.BLOCK.release(client);
      MiningAttempt.BLOCK.cancel(client);
      AIM.reset();
      aimTarget = null;
      aimAnchor = null;
      nextAimRefill = 0;
      cache.clear();
      cacheIdx = 0;
   }

   private static boolean stillValid(Minecraft mc, LocalPlayer p, BlockPos pos) {
      double reach = AddonConfig.miningDistance(AddonConfig.INSTANCE.softNukerRadius);
      var cfg = AddonConfig.INSTANCE;
      return isTargetBlock(mc.level.getBlockState(pos)) && distSq(p, pos) <= reach * reach
         && (cfg.softMineThroughWalls || hasLineOfSight(mc, p, pos))
         && (cfg.softNuker || !cfg.softTurnCamera || cfg.maximumHeadRotationAngle() >= 180
            || MiningAim.allowsTarget(mc, p, pos, aimPoint(mc, p, pos, cfg, reach), reach, cfg.softMineThroughWalls));
   }

   private static void refill(Minecraft mc, LocalPlayer p) {
      cache.clear();
      cacheIdx = 0;
      BlockPos pp = p.blockPosition();
      var cfg = AddonConfig.INSTANCE;
      boolean losCheck = !cfg.softMineThroughWalls;
      double reach = AddonConfig.miningDistance(AddonConfig.INSTANCE.softNukerRadius);
      int radius = (int)Math.ceil(reach);

      for (BlockPos pos : BlockPos.betweenClosed(pp.offset(-radius, -radius, -radius), pp.offset(radius, radius, radius))) {
         if (distSq(p, pos) <= reach * reach
            && isTargetBlock(mc.level.getBlockState(pos))
            && (!losCheck || hasLineOfSight(mc, p, pos))) {
            cache.add(new SoftBlockNuker.Cand(pos.immutable()));
         }
      }

      Collections.shuffle(cache, ThreadLocalRandom.current());

   }

   private static boolean hasLineOfSight(Minecraft mc, LocalPlayer p, BlockPos pos) {
      var cfg = AddonConfig.INSTANCE;
      if ((cfg.softTurnCamera || cfg.softNuker) && cfg.miningTargetShape == AddonConfig.MiningTargetShape.COLLISION) {
         return MiningAim.collisionAimPoint(mc, p, pos, AddonConfig.miningDistance(cfg.softNukerRadius), false) != null;
      }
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
      return (cfg.nukeSand && s.is(Blocks.SAND))
         || (cfg.nukeRedSand && s.is(Blocks.RED_SAND))
         || (cfg.nukeGravel && s.is(Blocks.GRAVEL))
         || (cfg.nukeMycelium && s.is(Blocks.MYCELIUM))
         || (cfg.nukeNetherrack && s.is(Blocks.NETHERRACK));
   }

   private record Cand(BlockPos pos) {
   }
}
