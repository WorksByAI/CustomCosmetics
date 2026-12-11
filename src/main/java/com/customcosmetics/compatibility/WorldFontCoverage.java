// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.compatibility;

import net.minecraft.resources.Identifier;

public final class WorldFontCoverage {
    private static final String GRAYSCALE = "texture(Sampler0, texCoord0).rrrr";
    private static final String COVERAGE = "vec4(vec3(1.0), csb_worldCoverage(texCoord0))";
    private static final String CUTOFF = "if (color.a < 0.1)";
    private static final String COVERAGE_CUTOFF = "if (color.a < 0.5 / 255.0)";
    private static final String FRAGMENT_MAIN = "void main()";
    private static final String SAMPLE_COVERAGE = """
        float csb_worldCoverage(vec2 uv) {
            vec2 texel = 1.0 / vec2(textureSize(Sampler0, 0));
            vec2 footprint = fwidth(uv);
            if (all(lessThanEqual(footprint, texel))) {
                return texture(Sampler0, uv).r;
            }
            // Limit the sample footprint to the padding between atlas glyphs.
            vec2 radius = min(footprint * 0.25, texel * 0.75);
            return 0.25 * (texture(Sampler0, uv + radius).r
                         + texture(Sampler0, uv - radius).r
                         + texture(Sampler0, uv + vec2(radius.x, -radius.y)).r
                         + texture(Sampler0, uv + vec2(-radius.x, radius.y)).r);
        }

        """;

    private WorldFontCoverage() {}

    public static String apply(Identifier shader, String source) {
        if (source == null || !shader.getNamespace().equals("minecraft") || !source.contains(GRAYSCALE)) return source;
        // The grayscale channel is coverage. Multiplying RGB by it darkens the edge again during alpha blending.
        return switch (shader.getPath()) {
            case "core/text" -> source
                .replace(FRAGMENT_MAIN, "#if defined(IS_GRAYSCALE) && !defined(IS_GUI)\n"
                    + SAMPLE_COVERAGE + "#endif\n" + FRAGMENT_MAIN)
                .replace("vec4 texColor = " + GRAYSCALE + ";", "#ifdef IS_GUI\nvec4 texColor = " + GRAYSCALE
                    + ";\n#else\nvec4 texColor = " + COVERAGE + ";\n#endif")
                .replace(CUTOFF + " {", "#if defined(IS_GRAYSCALE) && !defined(IS_GUI)\n"
                    + COVERAGE_CUTOFF + " {\n#else\n" + CUTOFF + " {\n#endif");
            case "core/rendertype_text_intensity", "core/rendertype_text_intensity_see_through" ->
                source.replace(FRAGMENT_MAIN, SAMPLE_COVERAGE + FRAGMENT_MAIN)
                    .replace(GRAYSCALE, COVERAGE).replace(CUTOFF, COVERAGE_CUTOFF);
            default -> source;
        };
    }
}
