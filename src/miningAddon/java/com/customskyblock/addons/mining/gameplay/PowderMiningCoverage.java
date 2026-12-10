// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

final class PowderMiningCoverage {
    private static final int LOOK_DOWN = 4;
    private static final int LOOK_UP = 4;
    private static final Direction[] EXPOSED_FACES = {
        Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST
    };
    private final int radius;
    private final int size;
    private final BlockPos origin;
    private final byte[] weights;
    private final int[][] rowWidths;
    private boolean populated;

    PowderMiningCoverage(ClientLevel level, BlockPos start, PowderWalkRegion region, int pathRadius,
                         double miningRadius, double eyeHeight) {
        double reach = AddonConfig.miningDistance(miningRadius);
        radius = (int)Math.ceil(reach);
        int scan = pathRadius + radius;
        size = 2 * scan + 1;
        origin = start.offset(-scan, -LOOK_DOWN, -scan);
        weights = new byte[size * size * (LOOK_DOWN + LOOK_UP + 1)];
        rowWidths = new int[LOOK_UP + 1][2 * radius + 1];
        for (int y = 0; y <= LOOK_UP; y++) {
            for (int x = -radius; x <= radius; x++) {
                double dy = y + 0.5 - eyeHeight;
                double remaining = reach * reach - dy * dy - x * x;
                rowWidths[y][x + radius] = remaining < 0.0 ? -1 : Math.min(radius, (int)Math.sqrt(remaining));
            }
        }

        BlockPos.MutableBlockPos neighbor = new BlockPos.MutableBlockPos();
        for (BlockPos pos : BlockPos.betweenClosed(origin, start.offset(scan, LOOK_UP, scan))) {
            if (!level.hasChunkAt(pos) || !region.allows(pos) || !PowderNuker.isWalkMineable(level, pos, level.getBlockState(pos))) {
                continue;
            }
            for (Direction face : EXPOSED_FACES) {
                BlockPos adjacent = neighbor.setWithOffset(pos, face);
                if (level.hasChunkAt(adjacent) && level.getBlockState(adjacent).isAir()) {
                    int x = pos.getX() - start.getX();
                    int y = pos.getY() - start.getY();
                    int z = pos.getZ() - start.getZ();
                    boolean alreadyInRange = y >= 0 && y <= LOOK_UP && Math.abs(x) <= radius
                        && Math.abs(z) <= rowWidths[y][x + radius];
                    weights[index(pos.getX(), pos.getY(), pos.getZ())] = (byte)(alreadyInRange ? 2 : 4);
                    populated = true;
                    break;
                }
            }
        }
    }

    int score(BlockPos stand) {
        if (!populated) {
            return 0;
        }
        int score = 0;
        for (int y = 0; y <= LOOK_UP; y++) {
            int worldY = stand.getY() + y;
            if (worldY < origin.getY() || worldY > origin.getY() + LOOK_DOWN + LOOK_UP) {
                continue;
            }
            for (int x = -radius; x <= radius; x++) {
                int halfWidth = rowWidths[y][x + radius];
                if (halfWidth < 0) {
                    continue;
                }
                int index = index(stand.getX() + x, worldY, stand.getZ() - halfWidth);
                for (int z = 0; z <= 2 * halfWidth; z++) {
                    score += weights[index + z];
                }
            }
        }
        return score;
    }

    private int index(int x, int y, int z) {
        return ((y - origin.getY()) * size + (x - origin.getX())) * size + (z - origin.getZ());
    }
}
