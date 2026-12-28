// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.mixin;

import com.customcosmetics.gui.LocalFontAtlasPadding;
import com.customcosmetics.gui.UiFonts;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import net.minecraft.client.gui.font.FontTexture;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 26.4 publishes the sampler with the immutable texture resources in the constructor. */
@Mixin(FontTexture.class)
public abstract class LocalFontSamplingWorld263Mixin {
    @Shadow @Final private TextureResources texture;
    @Shadow @Final private Identifier textureId;
    @Shadow @Final private boolean colored;

    @ModifyExpressionValue(method = "<init>", at = @At(value = "INVOKE",
        target = "Lcom/mojang/blaze3d/systems/SamplerCache;getRepeat(Lcom/mojang/renderpearl/api/textures/FilterMode;)Lcom/mojang/renderpearl/api/textures/GpuSampler;"))
    private GpuSampler csb$fontSampler(GpuSampler vanilla) {
        return UiFonts.linearLocalAtlasId(textureId)
            ? RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR) : vanilla;
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void csb$registerAtlas(CallbackInfo ci) {
        if (!UiFonts.registerLocalAtlas(textureId::toString, texture, texture.textureView())) return;
        var device = RenderSystem.getDevice();
        if (!LocalFontAtlasPadding.needsClear(device.getDeviceInfo().backendName(), colored)) return;
        // Clear the uninitialized gutter between glyphs before the first filtered read.
        var atlas = texture.texture();
        try (var clear = new NativeImage(NativeImage.Format.LUMINANCE, atlas.getWidth(0), atlas.getHeight(0), true)) {
            clear.writeToGpuTexture(device.createCommandEncoder(), atlas);
        }
    }
}
