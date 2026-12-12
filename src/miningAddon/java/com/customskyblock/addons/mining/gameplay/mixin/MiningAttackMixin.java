// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.gameplay.mixin;

import com.customskyblock.addons.mining.gameplay.MiningAttack;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

@Mixin(Minecraft.class)
public abstract class MiningAttackMixin {
    @Shadow private void pick(float partialTick) { throw new AssertionError(); }

    @WrapOperation(method = "handleKeybinds", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/Minecraft;continueAttack(Z)V"))
    private void csb$holdMiningAttack(Minecraft client, boolean manualAttack, Operation<Void> attack) {
        if (!MiningAttack.held(client)) {
            attack.call(client, manualAttack);
            return;
        }
        pick(1.0F);
        var vanillaHit = client.hitResult;
        try {
            client.hitResult = MiningAttack.miningHit(client, vanillaHit);
            MiningAttack.observeHit(client);
            attack.call(client, true);
        } finally {
            client.hitResult = vanillaHit;
        }
    }
}
