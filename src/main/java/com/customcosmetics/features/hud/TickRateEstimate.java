// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

/** Estimates the rate of a monotonic tick counter over a bounded wall-clock window. */
final class TickRateEstimate {
    static final long SECOND = 1_000_000_000L;
    private static final long MIN_SAMPLE_GAP = SECOND / 4;
    private final long window, staleAfter, smoothingWindow;
    private final long[] tick = new long[12], time = new long[tick.length];
    private int head, size;

    TickRateEstimate(long window, long staleAfter) {
        this(window, staleAfter, window);
    }

    TickRateEstimate(long window, long staleAfter, long smoothingWindow) {
        this.window = window;
        this.staleAfter = staleAfter;
        this.smoothingWindow = smoothingWindow;
    }

    /** False means no fresh observation, e.g. a duplicate or bunched packet. */
    boolean add(long ticks, long now) {
        if (ticks < 0) { reset(); return false; }
        if (size > 0) {
            int last = (head + size - 1) % tick.length;
            long gap = now - time[last];
            if (gap < 0) return false;
            if (ticks < tick[last] || gap > window) reset();
            else if (ticks == tick[last] || gap < MIN_SAMPLE_GAP) return false;
        }
        while (size > 0 && (size == tick.length || now - time[head] > window)) {
            head = (head + 1) % tick.length;
            size--;
        }
        int next = (head + size++) % tick.length;
        tick[next] = ticks;
        time[next] = now;
        return true;
    }

    double rate(long now, double target) {
        if (size < 2 || !Double.isFinite(target) || target <= 0) return Double.NaN;
        int last = (head + size - 1) % tick.length;
        long age = now - time[last];
        if (age < 0 || age >= staleAfter) return Double.NaN;
        int first = head;
        for (int i = 1; i < size - 1 && time[last] - time[first] > smoothingWindow; i++) {
            int next = (head + i) % tick.length;
            // Keep the latest usable interval if a slow server has sparse updates.
            if (time[last] - time[next] < SECOND) break;
            first = next;
        }
        long elapsed = time[last] - time[first];
        if (elapsed < SECOND) return Double.NaN;
        // The server's advertised setting is a ceiling, not evidence of achieved TPS.
        return Math.min(target, (tick[last] - tick[first]) * (double) SECOND / elapsed);
    }

    void reset() { head = size = 0; }
}
