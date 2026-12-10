// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.mixin;

import com.customskyblock.addons.mining.MiningCamera;
import com.customskyblock.addons.mining.gameplay.CrystalMiner;
import com.customskyblock.addons.mining.gameplay.PowderAutoWalk;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Camera;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Camera.class)
abstract class MiningCameraMixin {
    @WrapOperation(method="alignWithEntity",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;getViewYRot(F)F"))
    private float csbMining$cameraYaw(Entity entity,float partial,Operation<Float> original) {
        float yaw = original.call(entity,partial);
        if (entity instanceof LocalPlayer player && !player.isPassenger()) {
            yaw = CrystalMiner.viewSmoothingActive() || !(player.input instanceof PowderAutoWalk.ViewYaw walking)
                ? CrystalMiner.smoothYaw(yaw,partial) : walking.csb_gameplay$walkViewYaw(yaw,partial);
        }
        return MiningCamera.yaw(entity,yaw,partial);
    }

    @WrapOperation(method="alignWithEntity",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;getViewXRot(F)F"))
    private float csbMining$cameraPitch(Entity entity,float partial,Operation<Float> original) {
        float pitch = original.call(entity,partial);
        if (entity instanceof LocalPlayer player && !player.isPassenger()) {
            pitch = CrystalMiner.smoothPitch(pitch,partial);
        }
        return MiningCamera.pitch(entity,pitch,partial);
    }
}
