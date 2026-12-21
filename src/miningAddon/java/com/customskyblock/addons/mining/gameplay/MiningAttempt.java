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
        sendStart(player, position, face);
        this.player = player;
        this.level = player.level();
        this.position = position.immutable();
        this.face = face;
        MiningStats.useIfReady(player, position);
    }

    void cancel(Minecraft client) {
        cancel(client, null);
    }

    boolean cancel(Minecraft client, MiningPacketBudget budget) {
        if (position != null && client.player == player && client.level == level
                && !level.isEmptyBlock(position) && player.connection.getConnection().isConnected()) {
            var packet = new ServerboundPlayerActionPacket(Action.ABORT_DESTROY_BLOCK, position, face);
            if (budget == null) player.connection.send(packet);
            else if (!budget.trySend(1, () -> {
                player.connection.send(packet);
                DangerousMiningTrace.sent(packet);
            })) return false;
        }
        player = null;
        level = null;
        position = null;
        face = null;
        return true;
    }

    private static ServerboundPlayerActionPacket sendStart(LocalPlayer player, BlockPos position, Direction face) {
        var packet = send(player, position, face, Action.START_DESTROY_BLOCK);
        if (player.level() instanceof ClientLevel clientLevel) MiningProgress.touch(clientLevel, position);
        return packet;
    }

    static void sendDangerous(LocalPlayer player, BlockPos position, Direction face, Action action) {
        var packet = action == Action.START_DESTROY_BLOCK
            ? sendStart(player, position, face) : send(player, position, face, action);
        DangerousMiningTrace.sent(packet);
    }

    private static ServerboundPlayerActionPacket send(LocalPlayer player, BlockPos position, Direction face, Action action) {
        var packet = new ServerboundPlayerActionPacket(action, position, face, MiningSequence.next());
        player.connection.send(packet);
        return packet;
    }
}
