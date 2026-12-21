// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.gameplay;

import net.minecraft.core.Direction;

record DangerousMiningAttempt(int packetTick, int blockId, boolean finishing, Direction face) {
    enum Action {
        STOP, START, WAIT
    }

    Action next(int tick, int miningTicks, int confirmationTicks) {
        int elapsed = tick - packetTick;
        if (finishing) return elapsed >= confirmationTicks ? Action.START : Action.WAIT;
        return elapsed >= miningTicks ? Action.STOP : Action.WAIT;
    }

    static int miningTicks(int strength, int instantSpeed, int speed) {
        if (instantSpeed > 0 && speed >= instantSpeed) return 1;
        return Math.max(1, (int) ((strength * 30L + speed - 1) / speed));
    }
}
