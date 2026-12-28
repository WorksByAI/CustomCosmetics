// SPDX-License-Identifier: MIT
// Adapted from HitColor X, Copyright (c) 2026 Contt.
package com.customcosmetics.mixin;

import com.customcosmetics.features.hitcolor.HitColors;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.util.ARGB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(OverlayTexture.class)
public abstract class HitColorMixin {
    @Unique private TextureResources csb$overlay;
    @Unique private NativeImage csb$pixels;
    @Unique private int csb$body;
    @Unique private int csb$parts;

    // Vanilla 26.4 keeps only the view and closes its upload handle in the constructor.
    @ModifyReturnValue(method = "getTextureView", at = @At("RETURN"))
    private GpuTextureView csb$hurtOverlay(GpuTextureView vanilla) {
        if (!HitColors.active()) return vanilla;
        int color = HitColors.rgbWithOverlayAlpha();
        int body = HitColors.Layer.BODY.selected() ? color : HitColors.CLEAR;
        if (csb$overlay != null && body == csb$body && color == csb$parts) return csb$overlay.textureView();
        if (csb$pixels == null) {
            csb$pixels = new NativeImage(16, 16, false);
            for (int x = 0; x < 16; x++) {
                int white = ARGB.white((int) ((1 - x / 15f * 0.75f) * 255));
                for (int y = 8; y < 16; y++) csb$pixels.setPixel(x, y, white);
            }
        }
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 16; x++) csb$pixels.setPixel(x, y, body);
        }
        // Preserve vanilla white overlay row 10.
        csb$pixels.setPixel(0, 8, color);
        csb$pixels.setPixel(0, 9, color);
        csb$pixels.setPixel(0, 11, color);
        csb$pixels.setPixel(0, 12, color);
        if (csb$overlay == null) {
            csb$overlay = TextureResources.from2dImage(() -> "CustomSkyBlock hit overlay", csb$pixels);
        } else {
            csb$pixels.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), csb$overlay.texture());
        }
        csb$body = body;
        csb$parts = color;
        return csb$overlay.textureView();
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void csb$closeOverlay(CallbackInfo ci) {
        if (csb$pixels != null) csb$pixels.close();
        if (csb$overlay != null) csb$overlay.close();
        csb$pixels = null;
        csb$overlay = null;
    }
}
