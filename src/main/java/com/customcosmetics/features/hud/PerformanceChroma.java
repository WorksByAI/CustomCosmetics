// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.nickname.AnimationClock;
import java.awt.Color;
import java.util.EnumSet;
import java.util.Set;

/** Color roles are independent for each widget. The manual RGB values stay in the original settings. */
public enum PerformanceChroma {
    LABEL("Label Color", .12f), VALUE("Value Color", 0), TEXT("Text Color", 0),
    BACKGROUND("Background Color", .5f), PRESSED_TEXT("Pressed Text Color", .25f),
    PRESSED_BACKGROUND("Pressed Background Color", .75f), BORDER("Border Color", .06f);

    public final String label;
    private final float offset;
    PerformanceChroma(String label, float offset) { this.label = label; this.offset = offset; }

    private static Set<PerformanceChroma> selected(HudLayout.Element element) {
        return switch (element) {
            case PERFORMANCE_FPS -> ConfigManager.performanceFpsChroma;
            case PERFORMANCE_TPS -> ConfigManager.performanceTpsChroma;
            case PERFORMANCE_PING -> ConfigManager.performancePingChroma;
            case PERFORMANCE_CPS -> ConfigManager.performanceCpsChroma;
            case PERFORMANCE_KEYSTROKES -> ConfigManager.performanceKeystrokesChroma;
            default -> Set.of();
        };
    }

    public boolean enabled(HudLayout.Element element) {
        return selected(element).contains(this);
    }

    public void toggle(HudLayout.Element element) {
        var next = EnumSet.noneOf(PerformanceChroma.class);
        for (var role : selected(element)) if (role != null) next.add(role);
        if (!next.add(this)) next.remove(this);
        var saved = Set.copyOf(next);
        switch (element) {
            case PERFORMANCE_FPS -> ConfigManager.performanceFpsChroma = saved;
            case PERFORMANCE_TPS -> ConfigManager.performanceTpsChroma = saved;
            case PERFORMANCE_PING -> ConfigManager.performancePingChroma = saved;
            case PERFORMANCE_CPS -> ConfigManager.performanceCpsChroma = saved;
            case PERFORMANCE_KEYSTROKES -> ConfigManager.performanceKeystrokesChroma = saved;
            default -> throw new IllegalArgumentException("Not a performance HUD element: " + element);
        }
    }

    public int rgb(HudLayout.Element element, int manual) {
        return enabled(element) ? rainbow(AnimationClock.millis()) : manual;
    }

    int rainbow(long millis) {
        float hue = (millis % 6000L / 6000f + offset) % 1;
        // Keep text legible when the background and the foreground are both animated.
        float brightness = this == BACKGROUND || this == PRESSED_BACKGROUND ? .52f : 1f;
        return Color.HSBtoRGB(hue, .72f, brightness) & 0xFFFFFF;
    }
}
