// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

/** One per play connection. The network thread publishes samples; only the client tick schedules probes. */
public final class PingSamples {
    public interface Source {
        PingSamples csb$pingSamples();
    }

    private static final long EXPIRY_MS = 5_000;
    private record Reading(int millis, long receivedAt) {}
    private volatile Reading latest;
    private long lastRequest;
    private boolean requested;

    public void accept(long millis, long now) {
        // Other mods may use a different clock in the same packet type.
        if (millis >= 0 && millis <= 60_000) latest = new Reading((int) millis, now);
    }

    public boolean sampleThisTick(boolean vanilla, long now, int intervalMs) {
        if (!vanilla) {
            // Pace from the request, not the reply. Slow links must not add their RTT to the interval.
            if (requested && now - lastRequest < intervalMs) return false;
            var value = latest;
            if (value != null && now - (value.receivedAt() - value.millis()) < intervalMs) return false;
        }
        requested = true;
        lastRequest = now;
        return true;
    }

    int latestMillis(long now, int intervalMs) {
        var value = latest;
        // At the longest intervals the next reply can arrive slightly after the five-second mark.
        long expiry = Math.max(EXPIRY_MS, intervalMs + 1_000L);
        return value == null || now - value.receivedAt() >= expiry ? -1 : value.millis();
    }
}
