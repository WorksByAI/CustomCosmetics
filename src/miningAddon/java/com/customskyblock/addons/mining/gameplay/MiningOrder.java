// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.gameplay;

import java.util.function.Predicate;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Keeps aimed mining on the current vein before considering a farther block. */
final class MiningOrder {
    private final ClientLevel level;
    private final BlockPos origin;
    private final Vec3 eye;
    private final Vec3 look;
    private BlockPos best;
    private double bestGap;
    private double bestCost;
    private int bestProgress;
    private int bestVein;

    MiningOrder(ClientLevel level, LocalPlayer player, BlockPos origin) {
        this.level = level;
        this.origin = origin;
        eye = player.getEyePosition();
        look = Vec3.directionFromRotation(player.getXRot(), player.getYRot());
    }

    void considerNeighbors(Predicate<BlockPos> eligible) {
        if (origin == null) return;
        for (Direction direction : Direction.values()) consider(origin.relative(direction), eligible);
    }

    void consider(BlockPos candidate, Predicate<BlockPos> eligible) {
        if (prefers(candidate) && eligible.test(candidate)) select(candidate);
    }

    boolean prefers(BlockPos candidate) {
        return prefers(candidate, 0);
    }

    boolean prefers(BlockPos candidate, int vein) {
        if (best == null) return true;
        if (vein > 0 && bestVein > 0 && vein != bestVein) return vein > bestVein;
        int progress = MiningProgress.priority(level, candidate);
        if ((progress != 0) != (bestProgress != 0)) return progress != 0;
        double gap = gap(candidate);
        if (gap < bestGap) return true;
        if (gap > bestGap) return false;
        if (progress != bestProgress) return progress > bestProgress;
        double cost = lookCost(candidate);
        int comparison = Double.compare(cost, bestCost);
        return comparison < 0 || comparison == 0 && candidate.asLong() < best.asLong();
    }

    void select(BlockPos candidate) {
        select(candidate, 0);
    }

    void select(BlockPos candidate, int vein) {
        best = candidate.immutable();
        bestVein = vein;
        bestProgress = MiningProgress.priority(level, candidate);
        bestGap = gap(candidate);
        bestCost = lookCost(candidate);
    }

    BlockPos target() {
        return best;
    }

    private double gap(BlockPos candidate) {
        // Squared block distance gives face neighbors priority over edges, corners and gaps.
        return origin == null ? 0 : origin.distSqr(candidate);
    }

    private double lookCost(BlockPos candidate) {
        double x = candidate.getX() + 0.5 - eye.x;
        double y = candidate.getY() + 0.5 - eye.y;
        double z = candidate.getZ() + 0.5 - eye.z;
        double distance = Math.sqrt(x * x + y * y + z * z);
        double cosine = distance < 1.0E-6 ? 1.0 : (x * look.x + y * look.y + z * look.z) / distance;
        return distance + (1.0 - cosine) * 8.0;
    }
}
