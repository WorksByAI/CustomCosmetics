// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

/** Shared responsive geometry for the studio and its pointer clipping. */
public record StudioLayout(int x, int y, int width, int height, int sidebarWidth, int moduleWidth,
                           int contentX, int contentWidth, int contentTop, int contentBottom,
                           int navigationTop, int navigationBottom) {
    public static StudioLayout of(int screenWidth, int screenHeight) {
        return of(screenWidth, screenHeight, false);
    }

    public static StudioLayout of(int screenWidth, int screenHeight, boolean glass) {
        return calculate(screenWidth, screenHeight, glass, false);
    }

    public static StudioLayout clickGui(int screenWidth,int screenHeight,boolean glass) {
        return calculate(screenWidth,screenHeight,glass,screenWidth>=664 && screenHeight>=330);
    }

    private static StudioLayout calculate(int screenWidth,int screenHeight,boolean glass,boolean split) {
        int horizontalMargin = screenWidth < 440 ? 16 : glass ? 64 : 24;
        int verticalMargin = glass && screenHeight >= 400 ? 64 : 20;
        int width = Math.min(820, Math.max(1, screenWidth - horizontalMargin));
        int height = Math.min(510, Math.max(1, screenHeight - verticalMargin));
        int x = (screenWidth - width) / 2, y = (screenHeight - height) / 2;
        int sidebar = split ? 112 : width < 440 ? 112 : 146;
        int modules = split ? Math.clamp(width / 5, 134, 160) : 0;
        int gap = width < 440 ? 12 : 20;
        int contentX = x + sidebar + modules + gap;
        return new StudioLayout(x, y, width, height, sidebar, modules, contentX,
            Math.max(1, width - sidebar - modules - gap - 20), y + 88, y + height - 16,
            y + 59, y + height - 55);
    }

    static StudioLayout cheatingPane(int screenWidth, int screenHeight, boolean glass) {
        var host = clickGui(screenWidth, screenHeight, glass);
        int x = host.x + host.sidebarWidth;
        int width = host.width - host.sidebarWidth;
        int categories = host.moduleWidth > 0 ? host.moduleWidth : Math.clamp(width / 3, 52, 105);
        int content = x + categories + 8;
        return new StudioLayout(x, host.y, width, host.height, categories, 0, content,
            Math.max(1, x + width - 12 - content), host.contentTop, host.contentBottom,
            host.navigationTop, host.navigationBottom);
    }

    public int contentX(boolean showModules) {
        return showModules ? contentX : contentX - moduleWidth;
    }

    public int contentWidth(boolean showModules) {
        return showModules ? contentWidth : contentWidth + moduleWidth;
    }

    public static boolean contains(double x, double y, int left, int top, int right, int bottom) {
        return x >= left && x < right && y >= top && y < bottom;
    }
}
