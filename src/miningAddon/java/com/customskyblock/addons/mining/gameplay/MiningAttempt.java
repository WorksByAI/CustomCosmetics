// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.gameplay;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.world.level.Level;

enum MiningAttempt {
    POWDER, BLOCK, MINER;

    private LocalPlayer player;
    private Level level;
    private BlockPos position;
    private Direction face;

    void start(LocalPlayer player, BlockPos position, Direction face) {
        player.connection.send(new ServerboundPlayerActionPacket(Action.START_DESTROY_BLOCK, position, face, MiningSequence.next()));
        if (player.level() instanceof ClientLevel clientLevel) MiningProgress.touch(clientLevel, position);
        this.player = player;
        this.level = player.level();
        this.position = position.immutable();
        this.face = face;
        MiningStats.useIfReady(player, position);
    }

    void cancel(Minecraft client) {
        if (position != null && client.player == player && client.level == level
                && !level.isEmptyBlock(position) && player.connection.getConnection().isConnected()) {
            player.connection.send(new ServerboundPlayerActionPacket(Action.ABORT_DESTROY_BLOCK, position, face));
        }
        player = null;
        level = null;
        position = null;
        face = null;
    }
}
