// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.gameplay;

import com.customskyblock.addons.mining.MiningCamera;
import com.customskyblock.addons.mining.MiningRotation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

final class MiningAim {
   private final MiningRotation rotation = new MiningRotation();

   void reset() { rotation.reset(); }

   BlockHitResult turnAndHit(Minecraft client, LocalPlayer player, BlockPos target, Vec3 point,
                             double reach, boolean throughWalls) {
      if (AddonConfig.INSTANCE.maximumHeadRotationAngle() == 0) {
         rotation.reset();
         var aimed = hit(client, player, target, throughWalls, reach, player.getYRot(), player.getXRot());
         return hits(aimed, target) ? aimed : null;
      }
      Vec3 delta = point.subtract(player.getEyePosition());
      float yaw = (float)(Math.atan2(delta.z, delta.x) * Mth.RAD_TO_DEG) - 90;
      float pitch = (float)(-Math.atan2(delta.y, delta.horizontalDistance()) * Mth.RAD_TO_DEG);
      float oldYaw = player.getYRot(), oldPitch = player.getXRot();
      boolean ready = rotation.aim(player, target, yaw, pitch);
      MiningCamera.record(player, oldYaw, oldPitch, player.getYRot(), player.getXRot());
      if (!ready || !hits(hit(client, player, target, throughWalls, reach, oldYaw, oldPitch), target)) return null;
      BlockHitResult result = hit(client, player, target, throughWalls, reach, player.getYRot(), player.getXRot());
      return hits(result, target) ? result : null;
   }

   static boolean allowsTarget(Minecraft client, LocalPlayer player, BlockPos pos, Vec3 point,
                               double reach, boolean throughWalls) {
      if (point == null) return false;
      int limit = AddonConfig.INSTANCE.maximumHeadRotationAngle();
      if (limit >= 180) return true;
      float yaw = player.getYRot(), pitch = player.getXRot();
      if (limit == 0) return hits(hit(client, player, pos, throughWalls, reach, yaw, pitch), pos);
      Vec3 delta = point.subtract(player.getEyePosition());
      return Vec3.directionFromRotation(pitch, yaw).dot(delta.normalize()) >= Math.cos(limit * Mth.DEG_TO_RAD);
   }

   static BlockHitResult hit(Minecraft client, LocalPlayer player, BlockPos target, boolean throughWalls,
                             double reach, float yaw, float pitch) {
      Vec3 eye = player.getEyePosition();
      Vec3 end = eye.add(Vec3.directionFromRotation(pitch, yaw).scale(reach));
      return hit(client, player, target, throughWalls, eye, end);
   }

   static VoxelShape collisionShape(Minecraft client, LocalPlayer player, BlockPos target) {
      return client.level.getBlockState(target).getCollisionShape(client.level, target, CollisionContext.of(player));
   }

   static BlockHitResult targetHit(Minecraft client, LocalPlayer player, BlockPos target, double reach, boolean throughWalls) {
      Vec3 eye = player.getEyePosition();
      Vec3 point = AddonConfig.INSTANCE.miningTargetShape == AddonConfig.MiningTargetShape.COLLISION
         ? collisionAimPoint(client, player, target, reach, throughWalls) : Vec3.atCenterOf(target);
      if (point == null) return null;
      var result = hit(client, player, target, throughWalls, eye, point);
      return hits(result, target) && eye.distanceToSqr(result.getLocation()) <= reach * reach ? result : null;
   }

   static Vec3 collisionAimPoint(Minecraft client, LocalPlayer player, BlockPos target,
                                 double reach, boolean throughWalls) {
      var shape = collisionShape(client, player, target);
      if (shape.isEmpty()) return null;

      Vec3 eye = player.getEyePosition();
      Vec3 center = Vec3.atCenterOf(target);
      double reachSquared = reach * reach;
      if (shape == Shapes.block()) {
         var result = hit(client, player, target, throughWalls, eye, center);
         return hits(result, target) && eye.distanceToSqr(result.getLocation()) <= reachSquared ? center : null;
      }
      Vec3 closest = null;
      double distance = Double.POSITIVE_INFINITY;
      for (var box : shape.toAabbs()) {
         Vec3 point = box.getCenter().add(target.getX(), target.getY(), target.getZ());
         double nextDistance = eye.distanceToSqr(point);
         if (nextDistance >= distance) continue;
         var result = hit(client, player, target, throughWalls, eye, point);
         if (hits(result, target) && eye.distanceToSqr(result.getLocation()) <= reachSquared) {
            closest = point;
            distance = nextDistance;
         }
      }
      return closest;
   }

   private static BlockHitResult hit(Minecraft client, LocalPlayer player, BlockPos target,
                                     boolean throughWalls, Vec3 eye, Vec3 end) {
      if (throughWalls) {
         return client.level.getBlockState(target).getShape(client.level, target, CollisionContext.of(player)).clip(eye, end, target);
      }
      return client.level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
   }

   static boolean hits(BlockHitResult hit, BlockPos target) {
      return hit != null && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(target);
   }
}
