// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.gameplay;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

final class MiningVein {
    private static final Direction[] FACES = Direction.values();
    static final int MAX_BLOCKS = 24;
    private final LongOpenHashSet visited = new LongOpenHashSet(6 * MAX_BLOCKS);
    private final BlockPos[] queue = new BlockPos[MAX_BLOCKS];

    int size(BlockPos origin, int limit, Predicate<BlockPos> matches) {
        if (limit <= 1) return 1;
        visited.clear();
        queue[0] = origin.immutable();
        visited.add(origin.asLong());
        int count = 1;
        for (int i = 0; i < count; i++) {
            for (var face : FACES) {
                BlockPos next = queue[i].relative(face);
                if (next.distManhattan(origin) > 4 || !visited.add(next.asLong()) || !matches.test(next)) continue;
                queue[count++] = next;
                if (count == limit) return count;
            }
        }
        return count;
    }
}
