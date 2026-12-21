// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientUiAccess;
import com.customskyblock.addons.mining.MiningCamera;
import com.customskyblock.addons.mining.MiningRotation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

final class MiningAim {
   private final MiningRotation rotation = new MiningRotation();

   private ClientLevel aimLevel;
   private BlockPos aimBlock;
   private BlockState aimState;
   private AddonConfig.MiningTargetShape aimShape;
   private Vec3 aimPoint;

   static boolean available(Minecraft client) {
      return client.player != null && client.player.isAlive() && !client.player.isSpectator()
         && client.level != null && client.gameMode != null && client.getCameraEntity() == client.player
         && !client.isPaused() && ClientUiAccess.screen(client) == null && !ClientUiAccess.hasOverlay(client);
   }

   void reset() {
      rotation.reset();
      aimLevel = null;
      aimPoint = null;
   }

   Vec3 point(Minecraft client, LocalPlayer player, BlockPos target, double reach) {
      var eye = player.getEyePosition();
      var state = client.level.getBlockState(target);
      var shapeMode = AddonConfig.INSTANCE.miningTargetShape;
      if (aimPoint != null && aimLevel == client.level && target.equals(aimBlock) && state == aimState
            && shapeMode == aimShape && reaches(client, player, target, eye, aimPoint, reach)) {
         return aimPoint;
      }
      var direct = hit(client, player, target, false, reach, player.getYRot(), player.getXRot());
      if (hits(direct, target)) return direct.getLocation();
      aimLevel = client.level;
      aimBlock = target.immutable();
      aimState = state;
      aimShape = shapeMode;
      aimPoint = nativeAimPoint(client, player, target, reach);
      return aimPoint;
   }

   BlockHitResult turnAndHit(Minecraft client, LocalPlayer player, BlockPos target, Vec3 point,
                             double reach, boolean throughWalls) {
      var aimed = hit(client, player, target, throughWalls, reach, player.getYRot(), player.getXRot());
      if (AddonConfig.INSTANCE.maximumHeadRotationAngle() == 0 || hits(aimed, target) && !rotation.turningTo(player, target)) {
         rotation.reset();
         return hits(aimed, target) ? aimed : null;
      }
      float oldYaw = player.getYRot(), oldPitch = player.getXRot();
      boolean ready = turn(rotation, player, target, point);
      MiningCamera.record(player, oldYaw, oldPitch, player.getYRot(), player.getXRot(), rotation);
      if (!ready) return null;
      BlockHitResult result = hit(client, player, target, throughWalls, reach, player.getYRot(), player.getXRot());
      return hits(result, target) ? result : null;
   }

   static boolean turn(MiningRotation rotation, LocalPlayer player, BlockPos target, Vec3 point) {
      var delta = point.subtract(player.getEyePosition());
      double horizontal = delta.horizontalDistance();
      // Yaw is undefined directly above the eye. Do not let atan2(0, 0) choose a heading.
      float yaw = horizontal < 1.0e-5 ? player.getYRot() : (float)(Math.atan2(delta.z, delta.x) * Mth.RAD_TO_DEG) - 90;
      float pitch = (float)(-Math.atan2(delta.y, horizontal) * Mth.RAD_TO_DEG);
      return rotation.aim(player, target, yaw, pitch);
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

   static BlockPos crosshair(Minecraft client, LocalPlayer player, double reach) {
      var hit = hit(client, player, null, false, reach, player.getYRot(), player.getXRot());
      return hit != null && hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : null;
   }

   static BlockHitResult hit(Minecraft client, LocalPlayer player, BlockPos target, boolean throughWalls,
                             double reach, float yaw, float pitch) {
      Vec3 eye = player.getEyePosition();
      Vec3 end = eye.add(Vec3.directionFromRotation(pitch, yaw).scale(reach));
      return hit(client, player, target, throughWalls, eye, end);
   }

   static Vec3 nativeAimPoint(Minecraft client, LocalPlayer player, BlockPos pos, double reach) {
      Vec3 eye = player.getEyePosition();
      Vec3 center = Vec3.atCenterOf(pos);
      if (eye.distanceToSqr(center) > (reach + 0.87) * (reach + 0.87)) return null;
      var state = client.level.getBlockState(pos);
      var context = CollisionContext.of(player);
      boolean collision = AddonConfig.INSTANCE.miningTargetShape == AddonConfig.MiningTargetShape.COLLISION;
      var shape = collision ? state.getCollisionShape(client.level, pos, context) : state.getShape(client.level, pos, context);
      if (center.y - eye.y > center.subtract(eye).horizontalDistance()) {
         var vertical = overheadPoint(client, player, pos, eye, shape, reach);
         if (vertical != null) return vertical;
      }
      if (!collision && reaches(client, player, pos, eye, center, reach)) return center;
      for (var box : shape.toAabbs()) {
         Vec3 middle = box.getCenter().add(pos.getX(), pos.getY(), pos.getZ());
         if (reaches(client, player, pos, eye, middle, reach)) return middle;
         double x = Mth.clamp(eye.x - pos.getX(), box.minX + 0.001, box.maxX - 0.001);
         double y = Mth.clamp(eye.y - pos.getY(), box.minY + 0.001, box.maxY - 0.001);
         double z = Mth.clamp(eye.z - pos.getZ(), box.minZ + 0.001, box.maxZ - 0.001);
         Vec3 nearest = new Vec3(pos.getX() + x, pos.getY() + y, pos.getZ() + z);
         if (reaches(client, player, pos, eye, nearest, reach)) return nearest;
         for (var axis : net.minecraft.core.Direction.Axis.values()) {
            for (boolean high : new boolean[] {false, true}) {
               double coordinate = pos.get(axis) + (high ? box.max(axis) - 0.001 : box.min(axis) + 0.001);
               Vec3 sample = middle.with(axis, coordinate);
               if (reaches(client, player, pos, eye, sample, reach)) return sample;
            }
         }
      }
      return null;
   }

   // Intersect the vertical plane of the current heading with the actual block shape.
   // Starting at the far edge gives a shallow pitch and avoids turning toward a center behind us.
   private static Vec3 overheadPoint(Minecraft client, LocalPlayer player, BlockPos pos, Vec3 eye,
                                     VoxelShape shape, double reach) {
      var forward = Vec3.directionFromRotation(0, player.getYRot()).scale(reach + 2);
      for (var bounds : shape.toAabbs()) {
         var box = bounds.move(pos.getX(), pos.getY(), pos.getZ()).deflate(.005);
         var above = new Vec3(eye.x, box.getCenter().y, eye.z);
         var edge = box.clip(above.add(forward), above).orElse(null);
         if (edge != null && reaches(client, player, pos, eye, edge, reach)) return edge;
         if (box.contains(above) && reaches(client, player, pos, eye, above, reach)) return above;
      }
      return null;
   }

   private static boolean reaches(Minecraft client, LocalPlayer player, BlockPos pos, Vec3 eye, Vec3 point, double reach) {
      if (point.distanceToSqr(eye) < 1.0E-8 || !allowsTarget(client, player, pos, point, reach, false)) return false;
      var hit = hit(client, player, pos, false, eye, point);
      return hits(hit, pos) && eye.distanceToSqr(hit.getLocation()) <= reach * reach;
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
