// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.mixin;

import com.customcosmetics.features.hud.ProfitTrackerHud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
abstract class ProfitTrackerInventoryMixin implements ProfitTrackerHud.InventoryInput {
    @Unique private ProfitTrackerHud.InventoryControls csb$miningControls;

    @Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At("TAIL"))
    private void csb$drawMiningControls(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (csb$miningControls == null) {
            if (!((Object)this instanceof AbstractContainerScreen<?> container) || !ProfitTrackerHud.isVisibleInInventory()) return;
            csb$miningControls = new ProfitTrackerHud.InventoryControls(container);
        }
        csb$miningControls.draw(graphics,mouseX,mouseY);
    }

    @Override public boolean csb$miningProfitClick(double x,double y) {
        return csb$miningControls != null && csb$miningControls.click(x,y);
    }
}
