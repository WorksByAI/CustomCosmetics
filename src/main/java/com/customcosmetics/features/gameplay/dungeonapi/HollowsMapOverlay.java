// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.gameplay.dungeonapi;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;

/** Optional map consumer of the client-thread World Scanner pass. */
public interface HollowsMapOverlay {
    final class Link {
        private Link() {}
        public static HollowsMapOverlay overlay;
        public static java.util.function.Predicate<String> worldMarkerVisible = key -> false;
    }

    static String discovery(String name, BlockPos position) {
        return name + " · " + position.toShortString();
    }

    boolean requested();
    boolean coverageRequested();
    Set<Block> anchors(Set<String> sharedKeys);
    void inspect(Block block, LevelChunk chunk, BlockPos.MutableBlockPos position);
    void landmark(String key, BlockPos base);
    void loadedChunk(int x, int z);
    void prepare(net.minecraft.client.multiplayer.ClientLevel level, long deadline);
    void clear();
}
