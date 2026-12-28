// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

final class HudGrid {
    static final int SPACING = 5;
    private static final int MAJOR_SPACING = SPACING * 5;

    private HudGrid() {}

    static int snap(double position) {
        return (int) Math.round(position / SPACING) * SPACING;
    }

    static float fraction(double position, int viewport, int maximum) {
        return (float) Math.clamp(snap(position), 0, maximum / SPACING * SPACING) / viewport;
    }

    static void draw(GuiGraphicsExtractor graphics) {
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        // The 5 px snap still applies, but only draw the major guides during a drag.
        for (int x = MAJOR_SPACING; x < width; x += MAJOR_SPACING)
            graphics.fill(x, 0, x + 1, height, 0x32BACBE3);
        for (int y = MAJOR_SPACING; y < height; y += MAJOR_SPACING)
            graphics.fill(0, y, width, y + 1, 0x32BACBE3);
        graphics.fill(width / 2, 0, width / 2 + 1, height, 0x78FFFFFF);
        graphics.fill(0, height / 2, width, height / 2 + 1, 0x78FFFFFF);
    }
}
