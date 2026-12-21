// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.compatibility;

import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import net.minecraft.resources.Identifier;

import java.util.EnumMap;
import java.util.IdentityHashMap;

public final class LocalFontChroma263 {
    public static final Identifier CHROMA = Identifier.fromNamespaceAndPath("skyhanni", "textured_chroma");
    public static final Identifier GRAYSCALE_CHROMA = Identifier.fromNamespaceAndPath("customcosmetics", "compat/grayscale_chroma");
    private static final IdentityHashMap<RenderPipeline, RenderPipeline> PIPELINES = new IdentityHashMap<>();

    private LocalFontChroma263() {}

    public static RenderPipeline forGrayscaleAtlas(RenderPipeline pipeline) {
        if (!CHROMA.equals(pipeline.getShaders().get(ShaderType.FRAGMENT))) return pipeline;
        return PIPELINES.computeIfAbsent(pipeline, GrayscalePipeline::new);
    }

    public static RenderPipeline uniformSource(RenderPipeline pipeline) {
        return pipeline instanceof GrayscalePipeline gray ? gray.original : pipeline;
    }

    public static String useCoverageChannel(String source) {
        // The local R8 atlas stores coverage in red. Its alpha channel samples as one, even outside the glyph.
        return source.replace("texture(Sampler0, texCoord0) * vertexColor",
            "vec4(vec3(1.0), texture(Sampler0, texCoord0).r) * vertexColor");
    }

    private static final class GrayscalePipeline extends RenderPipeline {
        private final RenderPipeline original;

        private GrayscalePipeline(RenderPipeline original) {
            super(GRAYSCALE_CHROMA, shaders(original), original.getShaderDefines(), original.getBindGroupLayouts(),
                original.getColorTargetStates().toArray(ColorTargetState[]::new), original.getDepthStencilState(),
                original.getPolygonMode(), original.isCull(), original.getVertexFormatBindings().toArray(VertexFormat[]::new),
                original.getPrimitiveTopology(), original.pushConstantSize(), original.getSortKey());
            this.original = original;
        }

        private static EnumMap<ShaderType, Identifier> shaders(RenderPipeline original) {
            var shaders = new EnumMap<>(original.getShaders());
            shaders.put(ShaderType.FRAGMENT, GRAYSCALE_CHROMA);
            return shaders;
        }
    }
}
