// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.mixin;

import com.customskyblock.addons.mining.MiningCamera;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Camera.class)
abstract class MiningCameraMixin {
    @WrapOperation(method="alignWithEntity",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;getViewYRot(F)F"))
    private float csbMining$cameraYaw(Entity entity,float partial,Operation<Float> original) {
        return MiningCamera.yaw(entity,original.call(entity,partial),partial);
    }

    @WrapOperation(method="alignWithEntity",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;getViewXRot(F)F"))
    private float csbMining$cameraPitch(Entity entity,float partial,Operation<Float> original) {
        return MiningCamera.pitch(entity,original.call(entity,partial),partial);
    }
}
