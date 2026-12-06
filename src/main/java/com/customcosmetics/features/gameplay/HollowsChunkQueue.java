// SPDX-License-Identifier: BSD-3-Clause
package com.customcosmetics.features.gameplay;

import java.util.ArrayDeque;
import java.util.BitSet;

/** One discovery queue per Hollow instance. Completed chunks stay marked until reset. */
final class HollowsChunkQueue {
    private final BitSet seen = new BitSet();
    private final ArrayDeque<Integer> pending = new ArrayDeque<>();

    static boolean inBounds(int x, int z) {
        return x >= (201 >> 4) && z >= (201 >> 4) && x <= (824 >> 4) && z <= (824 >> 4);
    }

    void offer(int chunkX, int chunkZ) {
        if (!inBounds(chunkX, chunkZ)) return;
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
