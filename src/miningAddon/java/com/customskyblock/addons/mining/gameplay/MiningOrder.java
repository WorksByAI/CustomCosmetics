// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.gameplay;

import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Give crack progress and the turn needed to reach a visible aim point equal weight. */
final class MiningOrder {
    private final Minecraft client;
    private final LocalPlayer player;
    private final BlockPos origin;
    private final Vec3 eye;
    private final Vec3 look;
    private BlockPos best;
    private final int turnLimit = Math.clamp(AddonConfig.INSTANCE.maximumHeadRotationAngle(), 1, 180);
    private int bestScore = Integer.MIN_VALUE;
    private int bestTurn;
    private int bestVein;

    MiningOrder(Minecraft client, LocalPlayer player, BlockPos origin) {
        this.client = client;
        this.player = player;
        this.origin = origin;
        eye = player.getEyePosition();
        look = player.getLookAngle();
    }

    void considerNeighbors(double reach, Predicate<BlockPos> eligible) {
        if (origin == null) return;
        for (Direction direction : Direction.values()) consider(origin.relative(direction), reach, eligible);
    }

    void consider(BlockPos candidate, double reach, Predicate<BlockPos> eligible) {
        if (eligible.test(candidate)) consider(candidate, reach, 0);
    }

    void consider(BlockPos candidate, double reach, int vein) {
        int progress = MiningProgress.priority(client.level, candidate);
        // The best possible score at zero turn can already rule out a ray cast.
        if (score(progress, 0, turnLimit) < bestScore) return;
        var point = MiningAim.nativeAimPoint(client, player, candidate, reach);
        if (point == null) return;
        double cosine = look.dot(point.subtract(eye).normalize());
        int turn = (int) Math.round(Math.toDegrees(Math.acos(Math.clamp(cosine, -1.0, 1.0))) * 1000);
        int score = score(progress, turn, turnLimit);
        if (score < bestScore || score == bestScore && !winsTie(candidate, vein, turn)) return;
        best = candidate.immutable();
        bestScore = score;
        bestTurn = turn;
        bestVein = vein;
    }

    // Compare progress / 10 - turn / limit in integer millidegrees for stable ties.
    static int score(int progress, int turnMilliDegrees, int limitDegrees) {
        return progress * limitDegrees * 100 - turnMilliDegrees;
    }

    private boolean winsTie(BlockPos candidate, int vein, int turn) {
        if (turn != bestTurn) return turn < bestTurn;
        if (vein != bestVein) return vein > bestVein;
        if (origin != null) {
            int gap = Double.compare(origin.distSqr(candidate), origin.distSqr(best));
            if (gap != 0) return gap < 0;
        }
        return candidate.asLong() < best.asLong();
    }

    BlockPos target() {
        return best;
    }
}
