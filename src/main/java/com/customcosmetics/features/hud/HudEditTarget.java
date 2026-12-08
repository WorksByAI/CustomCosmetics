// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import net.minecraft.client.gui.GuiGraphicsExtractor;

public interface HudEditTarget {
    record Bounds(int x, int y, int width, int height) {
        public boolean hit(double mouseX,double mouseY) {
            return mouseX >= x-2 && mouseY >= y-2 && mouseX < x+width+2 && mouseY < y+height+2;
        }
    }
    String name();
    Bounds bounds(int width,int height);
    boolean enabled();
    float scale();
    void move(int x,int y,int width,int height);
    void scale(double scroll);
    default void reset() {}
    default void save() {}
    default void draw(GuiGraphicsExtractor graphics) {}
    default boolean hasPreview() { return false; }
}
