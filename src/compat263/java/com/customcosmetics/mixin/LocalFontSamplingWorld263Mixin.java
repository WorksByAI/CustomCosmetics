// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.mixin;

import com.customcosmetics.gui.LocalFontAtlasPadding;
import com.customcosmetics.gui.UiFonts;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import java.util.function.Supplier;
import net.minecraft.client.gui.font.FontTexture;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import net.minecraft.client.renderer.texture.AbstractTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FontTexture.class)
public abstract class LocalFontSamplingWorld263Mixin extends AbstractTexture {
    @Inject(method = "<init>", at = @At("TAIL"))
    private void customcosmetics$filter(Supplier<String> name, GlyphRenderTypes types, boolean colored, CallbackInfo ci) {
        if (UiFonts.registerLocalAtlas(name, this, getTextureView())) {
            var device = RenderSystem.getDevice();
            if (LocalFontAtlasPadding.needsClear(device.getDeviceInfo().backendName(), colored)) {
                // Vanilla uploads glyph rectangles only. Linear filtering can sample the unwritten gutter.
                var atlas = getTexture();
                try (var clear = new NativeImage(NativeImage.Format.LUMINANCE, atlas.getWidth(0), atlas.getHeight(0), true)) {
                    device.createCommandEncoder().writeToTexture(atlas, clear);
                }
            }
            sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }
    }
}
