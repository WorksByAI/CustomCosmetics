// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.mixin;

import com.customcosmetics.compatibility.LocalFontChroma263;
import com.customcosmetics.compatibility.LocalGradientPipelines;
import com.customcosmetics.compatibility.SkyHanniGlyphAtlas;
import com.customcosmetics.features.nickname.GradientGlyph;
import com.customcosmetics.gui.LocalFontAtlasPadding;
import com.customcosmetics.gui.UiFonts;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.gui.font.GlyphRenderTypes;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.FontTexture;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.state.gui.GlyphRenderState;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Supplier;

public final class LocalFontSampling263Mixin {
    @Pseudo
    @Mixin(targets = "at.hannibal2.skyhanni.features.chroma.ChromaFontManager", remap = false)
    public static class ChromaGlyphState {
        @Shadow private static boolean glyphIsChroma;

        // 9.9.0 returns early when disabled, leaving the previous glyph's flag set.
        @Inject(method = "checkIfGlyphIsChroma", at = @At("HEAD"))
        private static void csb$resetChromaGlyph(CallbackInfo ci) {
            glyphIsChroma = false;
        }
    }

    @Pseudo
    @Mixin(targets = "at.hannibal2.skyhanni.mixins.hooks.GuiRendererHook", remap = false)
    public static class ChromaUniforms {
        // SkyHanni checks pipeline identity before binding SkyHanniChromaUniforms.
        // Only its binding hook needs the original. The draw still uses the R8 shader.
        @ModifyVariable(method = "insertChromaSetUniform(Lcom/mojang/renderpearl/api/commands/RenderPass;Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
        private static RenderPipeline csb$chromaUniformSource(RenderPipeline pipeline) {
            return LocalFontChroma263.uniformSource(pipeline);
        }
    }

    @Mixin(GlyphRenderTypes.class)
    public static class WorldLayers {
        @Shadow @Final private RenderType normal;
        @Shadow @Final private RenderType seeThrough;
        @Shadow @Final private RenderType polygonOffset;

        @ModifyReturnValue(method = "createForGrayscaleTexture", at = @At("RETURN"))
        private static GlyphRenderTypes customcosmetics$rememberGrayscaleAtlas(GlyphRenderTypes types, Identifier atlas) {
            SkyHanniGlyphAtlas.fillMissingIdentifier(types, atlas);
            return types;
        }

        @WrapMethod(method = "select")
        private RenderType customcosmetics$selectOwnedGradientLayer(Font.DisplayMode mode, Operation<RenderType> original) {
            if (!GradientGlyph.selectingOwnRenderType()) return original.call(mode);
            if (mode == Font.DisplayMode.SEE_THROUGH) return seeThrough;
            if (mode == Font.DisplayMode.POLYGON_OFFSET) return polygonOffset;
            return normal;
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
            if (LocalGradientPipelines.GRADIENT.equals(original.getShaders().get(ShaderType.FRAGMENT))
                    && UiFonts.localAtlas(renderable.textureView()) != null) {
                return (RenderPipeline) LocalGradientPipelines.grayscale(renderable, original);
            }
            return original;
        }

        // The GUI uses its own sampler rather than the FontTexture's sampler.
        @ModifyExpressionValue(method = "textureSetup", at = @At(value = "FIELD",
            target = "Lcom/mojang/renderpearl/api/textures/FilterMode;NEAREST:Lcom/mojang/renderpearl/api/textures/FilterMode;"))
        private FilterMode customcosmetics$filter(FilterMode original) {
            return UiFonts.linearLocalAtlas(renderable.textureView()) ? FilterMode.LINEAR : original;
        }
    }

    @Mixin(GuiRenderer.class)
    public static class GuiChroma {
        @ModifyVariable(method = "addElementToMesh", at = @At("STORE"), ordinal = 0)
        private RenderPipeline customcosmetics$localFontChroma(RenderPipeline pipeline, GuiElementRenderState element) {
            // Chroma selects its pipeline at this call site, after GlyphRenderState.pipeline().
            if (element instanceof GlyphRenderState glyph && UiFonts.localAtlas(glyph.renderable().textureView()) != null) {
                return LocalFontChroma263.forGrayscaleAtlas(pipeline);
            }
            return pipeline;
        }
    }
}
