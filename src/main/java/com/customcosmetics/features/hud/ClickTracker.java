// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

/** Client-thread physical transitions and generated clicks share a one-second window. */
final class ClickTracker {
    private static final long PULSE_NANOS = 50_000_000L;

    private static final class Button {
        private long[] presses = new long[16];
        private int head, size;
        private boolean down, pulsing;
        private long lastPulse;

        int count(long now) {
            while (size > 0 && now - presses[head] >= 1_000_000_000L) {
                head = (head + 1) % presses.length;
                size--;
            }
            return size;
        }

        void record(long now) {
            if (count(now) == presses.length) {
                long[] expanded = new long[size * 2];
                System.arraycopy(presses, head, expanded, 0, size - head);
                System.arraycopy(presses, 0, expanded, size - head, head);
                presses = expanded;
                head = 0;
            }
            presses[(head + size++) % presses.length] = now;
        }

        boolean highlighted(long now) { return down || pulsing && now - lastPulse < PULSE_NANOS; }
        void clear() { head = size = 0; down = pulsing = false; }
    }

    private final Button left = new Button(), right = new Button();

    void update(boolean rightButton, boolean pressed, boolean captured, long now) {
        Button button = rightButton ? right : left;
        if (pressed == button.down) return;
        button.down = pressed;
        if (pressed && !captured) button.record(now);
    }

    void automaticClick(boolean rightButton, long now) {
        Button button = rightButton ? right : left;
        button.record(now);
        button.lastPulse = now;
        button.pulsing = true;
    }

    int left(long now) { return left.count(now); }
    int right(long now) { return right.count(now); }
    boolean leftDown(long now) { return left.highlighted(now); }
    boolean rightDown(long now) { return right.highlighted(now); }
    void clear() { left.clear(); right.clear(); }
}
