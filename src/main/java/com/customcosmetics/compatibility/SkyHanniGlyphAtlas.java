// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.compatibility;

import net.minecraft.resources.Identifier;

public final class SkyHanniGlyphAtlas {
    private SkyHanniGlyphAtlas() {}

    // SkyHanni 9.9.0 still hooks createForIntensityTexture, renamed in 26.3.
    // Only look up its optional mixin field when an atlas is created, never per glyph.
    public static void fillMissingIdentifier(Object types, Identifier atlas) {
        try {
            var field = types.getClass().getDeclaredField("skyhanni$identifier");
            if (field.getType() == Identifier.class && field.trySetAccessible() && field.get(types) == null) {
                field.set(types, atlas);
            }
        } catch (NoSuchFieldException | IllegalAccessException | SecurityException ignored) {
            // SkyHanni is absent or its implementation has changed.
        }
    }
}
