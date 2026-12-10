// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.mixin;

import com.customcosmetics.features.hud.ProfitTracker;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
abstract class ProfitTrackerDropMixin {
    @Inject(method = "drop(Z)Z", at = @At("HEAD"))
    private void csb$observeThrow(boolean entireStack, CallbackInfoReturnable<Boolean> callback) {
        ProfitTracker.observeThrow((LocalPlayer)(Object)this,entireStack);
    }
}
