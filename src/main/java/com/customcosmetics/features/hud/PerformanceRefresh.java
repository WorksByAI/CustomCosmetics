// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

/** One clock per HUD metric. A late frame never causes catch-up updates. */
public final class PerformanceRefresh {
    public static final int STEP_MS = 50, DEFAULT_MS = 250, MAX_MS = 5_000;

    private int interval;
    private long last;

    public static int normalize(int millis) {
        return Math.round(Math.clamp(millis, STEP_MS, MAX_MS) / (float) STEP_MS) * STEP_MS;
    }

    boolean due(long nowNanos, int millis, boolean invalidate) {
        if (!invalidate && interval == millis && nowNanos - last < millis * 1_000_000L) return false;
        last = nowNanos;
        interval = millis;
        return true;
    }
}
