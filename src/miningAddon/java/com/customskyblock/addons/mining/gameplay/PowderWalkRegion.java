// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import net.minecraft.core.BlockPos;

public enum PowderWalkRegion {
    ANY("Any Crystal Hollows area", null),
    JUNGLE("Jungle", new BlockPos(453, 121, 456)),
    PRECURSOR("Precursor Remnants", new BlockPos(569, 120, 564)),
    GOBLIN("Goblin Holdout", new BlockPos(456, 121, 565)),
    MITHRIL("Mithril Deposits", new BlockPos(572, 121, 459));

    private final String english;
    private final BlockPos nucleusExit;

    PowderWalkRegion(String english, BlockPos nucleusExit) {
        this.english = english;
        this.nucleusExit = nucleusExit;
    }

    public String displayName() {
        return english;
    }

    boolean allows(BlockPos pos) {
        return allows(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
    }

    boolean allows(double x, double y, double z) {
        return this == ANY ? Region.coordInBounds(x, y, z) : this == Region.quadrantAt(x, y, z);
    }

    BlockPos nucleusExit() {
        return nucleusExit;
    }

    static PowderWalkRegion nearestNucleusExit(BlockPos start) {
        PowderWalkRegion closest = JUNGLE;
        for (PowderWalkRegion candidate : values()) {
            if (candidate.nucleusExit != null && start.distSqr(candidate.nucleusExit) < start.distSqr(closest.nucleusExit)) {
                closest = candidate;
            }
        }
        return closest;
    }
}
