// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.gameplay.mixin;

import com.customskyblock.addons.mining.gameplay.MiningAttack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

@Mixin(Minecraft.class)
public abstract class MiningAttackMixin {
    @Shadow private void pick(float partialTick) { throw new AssertionError(); }
    @Unique private boolean csb$usingMiningInput;
    @Unique private boolean csb$suppressMiningSwing;

    @WrapOperation(method = "handleKeybinds", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/Minecraft;continueAttack(Z)V"))
    private void csb$holdMiningAttack(Minecraft client, boolean manualAttack, Operation<Void> attack) {
        if (!MiningAttack.held(client)) {
            attack.call(client, manualAttack);
            return;
        }
        pick(1.0F);
        var vanillaHit = client.hitResult;
        csb$usingMiningInput = true;
        csb$suppressMiningSwing = !manualAttack && !MiningAttack.swingEnabled();
        try {
            client.hitResult = MiningAttack.miningHit(client, vanillaHit);
            attack.call(client, manualAttack || MiningAttack.accepts(client.hitResult));
        } finally {
            client.hitResult = vanillaHit;
            csb$usingMiningInput = false;
            csb$suppressMiningSwing = false;
        }
    }

    @WrapOperation(method = "continueAttack", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;continueDestroyBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z"))
    private boolean csb$trackMiningAttempt(MultiPlayerGameMode gameMode, BlockPos pos, Direction face, Operation<Boolean> original) {
        if (csb$usingMiningInput && ((MiningGameModeAccessor) gameMode).csb$getDestroyDelay() <= 0) {
            MiningAttack.observeAttempt((Minecraft) (Object) this, pos);
        }
        return original.call(gameMode, pos, face);
    }

    // Both versions have finished the block attack before swinging. In 26.3 the punch packet follows the swing.
    @Inject(method = "continueAttack", at = {
        @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;swing(Lnet/minecraft/world/InteractionHand;)V"),
        @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;swing(Lnet/minecraft/world/InteractionHand;Lnet/minecraft/world/item/component/SwingAnimation;Z)Z")
    }, cancellable = true)
    private void csb$skipAddonSwing(boolean attacking, CallbackInfo callback) {
        if (csb$suppressMiningSwing) callback.cancel();
    }
}
