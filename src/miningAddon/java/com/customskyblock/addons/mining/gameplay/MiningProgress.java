// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.features.animations.PresenceWorld;
import java.util.LinkedHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** Tracks crack stages reported for blocks the native mining input recently passed over. */
public final class MiningProgress {
    private static final int MAX_TRACKED = 128;
    private static final long RECENT_CONTACT = 1800;
    private static final long PROGRESS_LIFETIME = 30_000;
    private static final LinkedHashMap<Long, Progress> BLOCKS = new LinkedHashMap<>(32, .75f, true);
    private static ClientLevel level;

    private record Progress(BlockState state, long touched, long updated, int stage) {}

    private MiningProgress() {}

    static void updateLevel(ClientLevel current) {
        if (level == current) return;
        level = current;
        BLOCKS.clear();
    }

    static void touch(ClientLevel current, BlockPos pos) {
        updateLevel(current);
        var state = current.getBlockState(pos);
        long key = pos.asLong(), now = System.currentTimeMillis();
        if (state.isAir()) {
            BLOCKS.remove(key);
            return;
        }
        var old = BLOCKS.get(key);
        if (old == null && BLOCKS.size() >= MAX_TRACKED) BLOCKS.pollFirstEntry();
        BLOCKS.put(key, old == null || old.state() != state
            ? new Progress(state, now, 0, 0) : new Progress(state, now, old.updated(), old.stage()));
    }

    public static void crack(ClientLevel current, int breaker, BlockPos pos, int stage) {
        if (current != level || BLOCKS.isEmpty()) return;
        var client = Minecraft.getInstance();
        if (client.level != current || client.player == null) return;
        long key = pos.asLong(), now = System.currentTimeMillis();
        var old = BLOCKS.get(key);
        if (old == null) return;
        if (current.getBlockState(pos) != old.state()) {
            BLOCKS.remove(key);
            return;
        }
        if (stage < 0 || stage > 9) {
            if (!PresenceWorld.isSkyblock(client) && breaker == client.player.getId()) BLOCKS.remove(key);
        } else if (breaker == client.player.getId() || now - old.touched() <= RECENT_CONTACT) {
            BLOCKS.put(key, new Progress(old.state(), old.touched(), now, stage + 1));
        }
    }

    static int priority(ClientLevel current, BlockPos pos) {
        if (current != level || BLOCKS.isEmpty()) return 0;
        long key = pos.asLong();
        var old = BLOCKS.get(key);
        if (old == null || old.stage() == 0) return 0;
        if (System.currentTimeMillis() - old.updated() > PROGRESS_LIFETIME || current.getBlockState(pos) != old.state()) {
            BLOCKS.remove(key);
            return 0;
        }
        return old.stage();
    }
}
