// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import static com.customcosmetics.gui.PinkUi.*;

/** Tiny floating island drawn on the GUI pixel grid. The foliage follows the user's accent. */
final class HomeIsland {
    private HomeIsland() {}
    static void draw(GuiGraphicsExtractor g, int x, int y) {
        int leaves = mix(PINK, TEXT, .15), stone = mix(MUTED, CARD, .30), soil = mix(stone, 0xff8b6148, .48);
        // The distant cloud and satellite rock give the silhouette depth without animation.
        g.fill(x + 2, y + 12, x + 16, y + 14, mix(CARD, MUTED, .40));
        g.fill(x + 8, y + 10, x + 13, y + 12, mix(CARD, MUTED, .34));
        g.fill(x + 59, y + 21, x + 69, y + 24, leaves);
        g.fill(x + 61, y + 24, x + 67, y + 27, stone);
        g.fill(x + 63, y + 27, x + 66, y + 29, stone);
        g.fill(x + 9, y + 31, x + 53, y + 35, soil);
        g.fill(x + 13, y + 35, x + 50, y + 39, soil);
        g.fill(x + 17, y + 39, x + 45, y + 43, stone);
        g.fill(x + 22, y + 43, x + 37, y + 47, stone);
        g.fill(x + 26, y + 47, x + 32, y + 51, stone);
        g.fill(x + 7, y + 28, x + 55, y + 32, mix(leaves, 0xff77b895, .48));
        g.fill(x + 11, y + 26, x + 50, y + 29, mix(leaves, 0xffa2d3a5, .50));
        g.fill(x + 28, y + 15, x + 33, y + 28, soil);
        g.fill(x + 21, y + 7, x + 39, y + 18, leaves);
        g.fill(x + 17, y + 11, x + 42, y + 16, leaves);
        g.fill(x + 25, y + 3, x + 36, y + 10, PINK);
        g.fill(x + 21, y + 8, x + 29, y + 11, PINK);
        g.fill(x + 42, y + 31, x + 45, y + 42, 0xff71bdd6);
        g.fill(x + 43, y + 42, x + 45, y + 48, 0xff94d6e8);
    }
}
