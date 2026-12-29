// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import com.customcosmetics.config.ConfigManager;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** An inward border in unscaled HUD pixels. The outer bounds never change. */
public record PerformanceBorder(boolean enabled, int width, int color) {
    public static final int MIN_WIDTH = 1, MAX_WIDTH = 3;
    public static final PerformanceBorder DEFAULT = new PerformanceBorder(false, MIN_WIDTH, 0xFFFFFF);

    public PerformanceBorder {
        width = Math.clamp(width, MIN_WIDTH, MAX_WIDTH);
        color &= 0xFFFFFF;
    }

    public static PerformanceBorder get(HudLayout.Element element) {
        return switch (element) {
            case PERFORMANCE_FPS -> ConfigManager.performanceFpsBorder;
            case PERFORMANCE_TPS -> ConfigManager.performanceTpsBorder;
            case PERFORMANCE_PING -> ConfigManager.performancePingBorder;
            case PERFORMANCE_CPS -> ConfigManager.performanceCpsBorder;
            case PERFORMANCE_KEYSTROKES -> ConfigManager.performanceKeystrokesBorder;
            default -> throw new IllegalArgumentException("Not a performance HUD element: " + element);
        };
    }

    public static void set(HudLayout.Element element, PerformanceBorder border) {
        Objects.requireNonNull(border);
        switch (element) {
            case PERFORMANCE_FPS -> ConfigManager.performanceFpsBorder = border;
            case PERFORMANCE_TPS -> ConfigManager.performanceTpsBorder = border;
            case PERFORMANCE_PING -> ConfigManager.performancePingBorder = border;
            case PERFORMANCE_CPS -> ConfigManager.performanceCpsBorder = border;
            case PERFORMANCE_KEYSTROKES -> ConfigManager.performanceKeystrokesBorder = border;
            default -> throw new IllegalArgumentException("Not a performance HUD element: " + element);
        }
    }

    int inset() {
        return enabled ? width : 0;
    }

    void draw(GuiGraphicsExtractor g, HudLayout.Element element, int x, int y, int w, int h, int background, float opacity) {
        int d = inset(), right = x + w, bottom = y + h;
        // Keep the five fills disjoint so fading never double-blends the edges or corners.
        if ((background >>> 24) != 0) g.fill(x + d, y + d, right - d, bottom - d, background);
        if (!enabled) return;
        int edge = PerformanceHudText.argb(PerformanceChroma.BORDER.rgb(element, color), 1, opacity);
        if ((edge >>> 24) == 0) return;
        g.fill(x, y, right, y + d, edge);
        g.fill(x, bottom - d, right, bottom, edge);
        g.fill(x, y + d, x + d, bottom - d, edge);
        g.fill(right - d, y + d, right, bottom - d, edge);
    }
}
