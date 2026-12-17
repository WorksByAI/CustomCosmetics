// SPDX-License-Identifier: GPL-3.0-only
package com.customcosmetics.mixin;

import com.customcosmetics.features.gameplay.NoGemstoneDesync;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

public final class NoGemstoneDesyncMixin {
    @Mixin(Level.class)
    public static class ClientBlocks {
        @WrapMethod(method = "setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;II)Z")
        private boolean csb$refreshAdjacentGemstones(BlockPos pos, BlockState state, int flags, int updateDepth,
                Operation<Boolean> original) {
            if ((Object) this instanceof ClientLevel level && NoGemstoneDesync.shouldRefresh(level, pos, state)) {
                boolean missedNeighborUpdates = (flags & Block.UPDATE_KNOWN_SHAPE) != 0 || updateDepth <= 0;
                return NoGemstoneDesync.breakGlass(level, pos, state, missedNeighborUpdates,
                    () -> original.call(pos, state, flags, updateDepth));
            }
            return original.call(pos, state, flags, updateDepth);
        }
    }

    @Mixin(IronBarsBlock.class)
    public static class PaneShape {
        @ModifyReturnValue(method = "updateShape", at = @At("RETURN"))
        private BlockState csb$fixDisconnectedGemstonePane(BlockState updated, BlockState original, LevelReader level,
                ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighbor,
                RandomSource random) {
            return NoGemstoneDesync.updatePane(updated, level, neighborPos, neighbor);
        }
    }
}
