// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.compatibility;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SkyHanniGlyphAtlasTest {
    private static final class Layers {
        private Identifier skyhanni$identifier;
    }

    @Test void fillsEachGrayscaleAtlasIndependentlyAndPreservesUpstreamValues() {
        var first = new Layers();
        var second = new Layers();
        var a = Identifier.withDefaultNamespace("font/first");
        var b = Identifier.withDefaultNamespace("font/second");
        SkyHanniGlyphAtlas.fillMissingIdentifier(first, a);
        SkyHanniGlyphAtlas.fillMissingIdentifier(second, b);
        SkyHanniGlyphAtlas.fillMissingIdentifier(first, b);
        assertSame(a, first.skyhanni$identifier);
        assertSame(b, second.skyhanni$identifier);
    }

    @Test void ignoresAbsentOrIncompatibleSkyHanni() {
        var atlas = Identifier.withDefaultNamespace("font/test");
        var changed = new Object() { private String skyhanni$identifier; };
        SkyHanniGlyphAtlas.fillMissingIdentifier(new Object(), atlas);
        SkyHanniGlyphAtlas.fillMissingIdentifier(changed, atlas);
        assertNull(changed.skyhanni$identifier);
    }
}
