// SPDX-License-Identifier: BSD-3-Clause
package com.customcosmetics.features.gameplay;

import java.util.ArrayDeque;
import java.util.BitSet;

/** One discovery queue per Hollow instance. Completed chunks stay marked until reset. */
final class HollowsChunkQueue {
    private final BitSet seen = new BitSet();
    private final ArrayDeque<Integer> pending = new ArrayDeque<>();

    void offer(int chunkX, int chunkZ) {
        if (chunkX < (201 >> 4) || chunkZ < (201 >> 4) || chunkX > (824 >> 4) || chunkZ > (824 >> 4)) return;
        int key = chunkX << 8 | chunkZ;
        if (!seen.get(key)) {
            seen.set(key);
            pending.addLast(key);
        }
    }

    boolean isEmpty() { return pending.isEmpty(); }
    int next() { return pending.removeFirst(); }
    void unloadedBeforeScan(int key) { seen.clear(key); }
    void clear() {
        pending.clear();
        seen.clear();
    }
}
