// SPDX-License-Identifier: GPL-3.0-only
package com.customcosmetics.features.gameplay;

import com.customcosmetics.features.waypoint.Waypoints;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.Set;
import java.util.function.BooleanSupplier;

public final class NoGemstoneDesync {
    private static final Set<String> AREAS = Set.of("mining_3", "crystal_hollows", "mineshaft",
        "glacite_mineshaft", "crimson_isle", "rift");
    private static ClientLevel refreshingLevel;
    private static BlockPos brokenGlass;

    private NoGemstoneDesync() {}

    public static boolean shouldRefresh(ClientLevel level, BlockPos pos, BlockState next) {
        if (!next.isAir() || !GameplayModule.NO_GEMSTONE_DESYNC.enabled() || !isGlass(level.getBlockState(pos))) {
            return false;
        }
        String area = Waypoints.currentIslandMode();
        return area != null && AREAS.contains(area);
    }

    public static boolean breakGlass(ClientLevel level, BlockPos pos, BlockState air, boolean missedNeighborUpdates,
                                     BooleanSupplier change) {
        ClientLevel previousLevel = refreshingLevel;
        BlockPos previousBlock = brokenGlass;
        refreshingLevel = level;
        brokenGlass = pos;
        try {
            boolean changed = change.getAsBoolean();
            if (changed && missedNeighborUpdates && level.getBlockState(pos).isAir()) {
                air.updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
            }
            return changed;
        } finally {
            refreshingLevel = previousLevel;
            brokenGlass = previousBlock;
        }
    }

    public static BlockState updatePane(BlockState pane, LevelReader level, BlockPos neighborPos, BlockState neighbor) {
        if (level != refreshingLevel || !neighborPos.equals(brokenGlass) || !neighbor.isAir()
                || !(pane.getBlock() instanceof StainedGlassPaneBlock)
                || pane.getValue(BlockStateProperties.NORTH) || pane.getValue(BlockStateProperties.EAST)
                || pane.getValue(BlockStateProperties.SOUTH) || pane.getValue(BlockStateProperties.WEST)) return pane;
        return pane.setValue(BlockStateProperties.NORTH, true).setValue(BlockStateProperties.EAST, true)
            .setValue(BlockStateProperties.SOUTH, true).setValue(BlockStateProperties.WEST, true);
    }

    private static boolean isGlass(BlockState state) {
        return state.getBlock() instanceof StainedGlassBlock || state.getBlock() instanceof StainedGlassPaneBlock;
    }
}
