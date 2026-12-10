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

final class MiningAim {
   private final MiningRotation rotation = new MiningRotation();

   void reset() { rotation.reset(); }

   BlockHitResult turnAndHit(Minecraft client, LocalPlayer player, BlockPos target, Vec3 point,
                             double reach, boolean throughWalls) {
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

   static BlockHitResult hit(Minecraft client, LocalPlayer player, BlockPos target, boolean throughWalls,
                             double reach, float yaw, float pitch) {
      Vec3 eye = player.getEyePosition();
      Vec3 end = eye.add(Vec3.directionFromRotation(pitch, yaw).scale(reach));
      if (throughWalls) {
         return client.level.getBlockState(target).getShape(client.level, target).clip(eye, end, target);
      }
      return client.level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
   }

   static boolean hits(BlockHitResult hit, BlockPos target) {
      return hit != null && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(target);
   }
}
