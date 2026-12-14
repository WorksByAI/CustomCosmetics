// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.mixin;

import com.customcosmetics.config.ConfigManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.server.packs.resources.ReloadInstance;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LoadingOverlay.class)
public abstract class ResourceReloadOverlayMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow @Final private ReloadInstance reload;
    @Shadow @Final private boolean fadeIn;
    @Shadow private long fadeOutStart;

    @Inject(method = "isReadyToFadeOut", at = @At("HEAD"), cancellable = true)
    private void csb$skipInvisibleFade(CallbackInfoReturnable<Boolean> callback) {
        if (csb$hideReloadOverlay()) callback.setReturnValue(true);
    }

    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void csb$extractBackgroundReload(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta,
                                            CallbackInfo callback) {
        if (!csb$hideReloadOverlay()) return;
        if (fadeOutStart >= 0 && minecraft.gui.overlay() == (Object) this) minecraft.gui.setOverlay(null);

        // Gui leaves screen extraction to the active overlay. Keep the current screen visible during reload.
        var screen = minecraft.gui.screen();
        if (screen != null) screen.extractRenderStateWithTooltipAndSubtitles(graphics, mouseX, mouseY, delta);
        else minecraft.gui.hud.extractDeferredSubtitles();

        if (fadeOutStart < 0 && ConfigManager.resourceReloadShowProgress) {
            int width = Math.min(160, graphics.guiWidth() / 2);
            int left = (graphics.guiWidth() - width) / 2;
            int top = graphics.guiHeight() - 18;
            int progress = Math.round(width * Mth.clamp(reload.getActualProgress(), 0f, 1f));
            graphics.nextStratum();
            graphics.fill(left - 1, top - 1, left + width + 1, top + 5, 0xB0000000);
            if (progress > 0) graphics.fill(left, top, left + progress, top + 4, 0xFFFFFFFF);
        }
        callback.cancel();
    }

    @Unique private boolean csb$hideReloadOverlay() {
        // Vanilla only fades in during a regular in-session reload, including resource pack switches.
        return fadeIn && ConfigManager.resourceReloadHideOverlay;
    }
}
