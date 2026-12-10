// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.mixin;

import com.customcosmetics.features.hud.ProfitTracker;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Inventory.class)
abstract class ProfitTrackerDropMixin {
    @Inject(method = "removeFromSelected", at = @At("HEAD"))
    private void csb$observeThrow(boolean entireStack, CallbackInfoReturnable<ItemStack> callback) {
        ProfitTracker.observeThrow((Inventory)(Object)this,entireStack);
    }
}
