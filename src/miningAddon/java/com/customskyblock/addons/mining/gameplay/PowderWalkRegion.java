// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import net.minecraft.core.BlockPos;

public enum PowderWalkRegion {
    ANY("不限象限", "Any Crystal Hollows area", null),
    JUNGLE("丛林", "Jungle", new BlockPos(453, 121, 456)),
    PRECURSOR("先驱者遗迹", "Precursor Remnants", new BlockPos(569, 120, 564)),
    GOBLIN("哥布林营地", "Goblin Holdout", new BlockPos(456, 121, 565)),
    MITHRIL("秘银矿脉", "Mithril Deposits", new BlockPos(572, 121, 459));

    private final String chinese;
    private final String english;
    private final BlockPos nucleusExit;

    PowderWalkRegion(String chinese, String english, BlockPos nucleusExit) {
        this.chinese = chinese;
        this.english = english;
        this.nucleusExit = nucleusExit;
    }

    public String displayName() {
        return Lang.s(chinese, english);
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
