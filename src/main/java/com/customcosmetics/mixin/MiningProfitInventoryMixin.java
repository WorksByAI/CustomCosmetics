// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.mixin;

import com.customcosmetics.features.hud.MiningProfitHud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
abstract class MiningProfitInventoryMixin {
    @Unique private MiningProfitHud.InventoryControls csb$miningControls;

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void csb$drawMiningControls(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (csb$miningControls == null) {
            if (!MiningProfitHud.isVisibleInInventory()) return;
            csb$miningControls = new MiningProfitHud.InventoryControls((AbstractContainerScreen<?>) (Object) this);
        }
        csb$miningControls.draw(graphics,mouseX,mouseY);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void csb$clickMiningControls(MouseButtonEvent event, boolean twice, CallbackInfoReturnable<Boolean> ci) {
        if (event.button() == 0 && csb$miningControls != null && csb$miningControls.click(event.x(),event.y()))
            ci.setReturnValue(true);
    }
}
