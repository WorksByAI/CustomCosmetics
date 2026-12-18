// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

/** The editor and HUD renderers keep at least half of each axis on screen, where it fits. */
public final class HudViewport {
    private HudViewport() {}

    private static int visible(int viewport, int extent) {
        return Math.min(viewport, extent - extent / 2);
    }

    public static int min(int viewport, int extent) {
        return visible(viewport, extent) - extent;
    }

    public static int max(int viewport, int extent) {
        return viewport - visible(viewport, extent);
    }

    public static int clamp(int coordinate, int viewport, int extent) {
        return Math.clamp(coordinate, min(viewport, extent), max(viewport, extent));
    }

    // A resize can leave an existing target outside the allowed range. Permit movement
    // back towards the screen, without forcing other selected targets to jump.
    public static int minDelta(int origin, int viewport, int extent) {
        return Math.min(0, min(viewport, extent) - origin);
    }

    public static int maxDelta(int origin, int viewport, int extent) {
        return Math.max(0, max(viewport, extent) - origin);
    }

    public static int position(int anchor, float offset, float scale, int viewport, int extent) {
        return clamp(Math.round(anchor * scale + offset), viewport, extent);
    }
}
