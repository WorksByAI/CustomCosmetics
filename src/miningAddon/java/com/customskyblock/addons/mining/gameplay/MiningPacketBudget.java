// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.gameplay;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.LongSupplier;

final class MiningPacketBudget {
    static final int MAX_PACKETS = 20;
    private static final long WINDOW_NANOS = 1_000_000_000L;
    private final Deque<Long> packets = new ArrayDeque<>(MAX_PACKETS);
    private final LongSupplier nanoTime;

    MiningPacketBudget(LongSupplier nanoTime) {
        this.nanoTime = nanoTime;
    }

    int remaining() {
        long now = nanoTime.getAsLong();
        while (!packets.isEmpty() && now - packets.getFirst() >= WINDOW_NANOS) {
            packets.removeFirst();
        }
        return MAX_PACKETS - packets.size();
    }

    boolean trySend(int count, Runnable send) {
        if (count > remaining()) return false;
        try {
            send.run();
        } finally {
            // Count from after the send so time spent dispatching cannot shorten the window.
            long sentAt = nanoTime.getAsLong();
            for (int i = 0; i < count; i++) packets.addLast(sentAt);
        }
        return true;
    }
}
