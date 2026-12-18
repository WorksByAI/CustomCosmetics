// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.mixin;

import com.customcosmetics.compatibility.LocalGradientPipelines;
import com.customcosmetics.compatibility.WorldFontCoverage;
import com.customcosmetics.gui.LocalFontAtlasPadding;
import com.customcosmetics.gui.UiFonts;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.ShaderType;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import net.minecraft.client.gui.font.FontTexture;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.renderer.ShaderManager;
import net.minecraft.client.renderer.state.gui.GlyphRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Supplier;

public final class LocalFontSamplingMixin {
    @Mixin(ShaderManager.class)
    public static class WorldShader {
        @ModifyReturnValue(method = "getShader", at = @At("RETURN"))
        private String customcosmetics$coverage(String source, Identifier shader, ShaderType type) {
            return type == ShaderType.FRAGMENT ? WorldFontCoverage.apply(shader, source) : source;
        }
    }

    @Mixin(FontTexture.class)
    public static abstract class World extends AbstractTexture {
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

    @Mixin(GlyphRenderState.class)
    public static class Gui {
        @Shadow @Final private TextRenderable renderable;

        @ModifyReturnValue(method = "pipeline", at = @At("RETURN"))
        private RenderPipeline customcosmetics$gradient(RenderPipeline original) {
            if (LocalGradientPipelines.GRADIENT.equals(original.getFragmentShader())
                    && UiFonts.localAtlas(renderable.textureView()) != null) {
                return (RenderPipeline) LocalGradientPipelines.grayscale(renderable, original);
            }
            return original;
        }

        // The GUI uses its own sampler rather than the FontTexture's sampler.
        @ModifyExpressionValue(method = "textureSetup", at = @At(value = "FIELD",
            target = "Lcom/mojang/blaze3d/textures/FilterMode;NEAREST:Lcom/mojang/blaze3d/textures/FilterMode;"))
        private FilterMode customcosmetics$filter(FilterMode original) {
            return UiFonts.linearLocalAtlas(renderable.textureView()) ? FilterMode.LINEAR : original;
        }
    }
}
