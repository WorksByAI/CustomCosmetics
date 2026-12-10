// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay.mixin;

import com.customskyblock.addons.mining.gameplay.PowderAutoWalk;
import com.customskyblock.addons.mining.gameplay.PowderDrillFuel;
import com.customskyblock.addons.mining.gameplay.PowderRecovery;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class PowderFocusPauseMixin {
    @Inject(method = "pauseIfInactive", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/Minecraft;pauseGame(Z)V"), cancellable = true)
    private void csb_gameplay$allowBackgroundWalking(CallbackInfo ci) {
        Minecraft client = (Minecraft)(Object)this;
        if (PowderAutoWalk.canWalk(client) || PowderRecovery.keepsRunningOnFocusLoss(client)
            || PowderDrillFuel.keepsRunningOnFocusLoss(client)) {
            ci.cancel();
        }
    }
}
