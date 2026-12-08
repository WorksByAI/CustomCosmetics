// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.mixin;

import com.customcosmetics.features.hud.ProfitTrackerHud;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
abstract class ProfitTrackerInventoryMixin implements ProfitTrackerHud.InventoryInput {
    @Unique private ProfitTrackerHud.InventoryControls csb$miningControls;

    @Inject(method = "extractRenderStateWithTooltipAndSubtitles", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;extractDeferredElements(IIF)V"))
    private void csb$drawMiningControls(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (csb$miningControls == null) {
            if (!((Object)this instanceof AbstractContainerScreen<?> container) || !ProfitTrackerHud.isVisibleInInventory()) return;
            csb$miningControls = new ProfitTrackerHud.InventoryControls(container);
        }
        csb$miningControls.draw(graphics,mouseX,mouseY);
    }

    @Override public boolean csb$miningProfitClick(MouseButtonEvent event) {
        return csb$miningControls != null && csb$miningControls.click(event);
    }

    @Override public boolean csb$miningProfitDragging(MouseButtonEvent event) {
        return csb$miningControls != null && csb$miningControls.drag(event);
    }

    @Override public boolean csb$miningProfitRelease(int button) {
        return csb$miningControls != null && csb$miningControls.release(button);
    }

    @Override public boolean csb$profitScroll(double x,double y,double vertical) {
        return csb$miningControls != null && csb$miningControls.scroll(x,y,vertical);
    }

    @Override public boolean csb$profitKey(KeyEvent event) {
        return csb$miningControls != null && csb$miningControls.key(event);
    }

    @Override public boolean csb$profitCharacter(CharacterEvent event) {
        return csb$miningControls != null && csb$miningControls.character(event);
    }

    @Override public boolean csb$profitPreedit(PreeditEvent event) {
        return csb$miningControls != null && csb$miningControls.preedit(event);
    }

    @Mixin(KeyboardHandler.class)
    abstract static class TextInput {
        @WrapOperation(method = "charTyped", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/Screen;charTyped(Lnet/minecraft/client/input/CharacterEvent;)Z"))
        private boolean csb$typeProfitSearch(Screen screen,CharacterEvent event,Operation<Boolean> original) {
            return screen instanceof ProfitTrackerHud.InventoryInput input && input.csb$profitCharacter(event)
                || original.call(screen,event);
        }

        @WrapOperation(method = "submitPreeditEvent", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/events/GuiEventListener;preeditUpdated(Lnet/minecraft/client/input/PreeditEvent;)Z"))
        private static boolean csb$updateProfitSearchPreedit(GuiEventListener listener,PreeditEvent event,Operation<Boolean> original) {
            return listener instanceof ProfitTrackerHud.InventoryInput input && input.csb$profitPreedit(event)
                || original.call(listener,event);
        }
    }
}
