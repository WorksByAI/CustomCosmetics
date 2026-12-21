// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.utils.MessageUtils;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundBlockDestructionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.world.level.block.state.BlockState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.TimeUnit;

public final class DangerousMiningTrace {
    private static final Logger LOGGER = LoggerFactory.getLogger("CustomSkyBlock/DangerousMining");
    private static final int MAX_TARGETS = 512;
    private static final LongLinkedOpenHashSet TARGETS = new LongLinkedOpenHashSet();
    private static LocalPlayer player;
    private static ClientLevel level;
    private static long startedAt;
    private static int session;
    private static boolean announced;

    private DangerousMiningTrace() {}

    static void update(Minecraft client, boolean enabled, boolean mining) {
        if (client.player == null) announced = false;
        else if (announced != enabled) {
            announced = enabled;
            if (enabled) MessageUtils.sendEnglishMessage(mining ? "Dangerous Mode debug enabled."
                : "Dangerous Mode debug enabled. Waiting for a miner with Nuker and Dangerous Mode enabled.");
            else MessageUtils.sendEnglishMessage("Dangerous Mode debug disabled.");
        }
        LocalPlayer nextPlayer = enabled && mining && client.level != null ? client.player : null;
        if (player == nextPlayer && (player == null || level == client.level)) return;
        if (player != null) record("END", "");
        TARGETS.clear();
        player = nextPlayer;
        level = player != null ? client.level : null;
        if (player != null) {
            startedAt = System.nanoTime();
            session++;
            record("BEGIN", " player=" + player.getId());
        }
    }

    static void sent(ServerboundPlayerActionPacket packet) {
        if (player == null) return;
        var pos = packet.getPos();
        TARGETS.addAndMoveToLast(pos.asLong());
        if (TARGETS.size() > MAX_TARGETS) TARGETS.removeFirstLong();
        record("OUT", position(pos) + " action=" + packet.getAction()
            + " seq=" + packet.getSequence() + " face=" + packet.getDirection());
    }

    static void swing() {
        if (player != null) record("OUT", " action=SWING");
    }

    static void fallback(BlockPos pos) {
        if (player != null) record("SINGLE_TARGET_FALLBACK", position(pos));
    }

    static void targetChanged(BlockPos pos, BlockState state) {
        if (player != null && TARGETS.contains(pos.asLong())) {
            record("TARGET_CHANGED", position(pos) + " block=" + BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        }
    }

    public static void receiveCrack(ClientPacketListener listener, ClientboundBlockDestructionPacket packet) {
        if (player == null || player.connection != listener || level != listener.getLevel()
                || !TARGETS.contains(packet.getPos().asLong())) return;
        record("CRACK", position(packet.getPos()) + " breaker=" + packet.getId() + " stage=" + packet.getProgress());
    }

    private static String position(BlockPos pos) {
        return " pos=" + pos.getX() + "," + pos.getY() + "," + pos.getZ();
    }

    private static void record(String event, String details) {
        long elapsed = TimeUnit.NANOSECONDS.toMicros(System.nanoTime() - startedAt);
        int tick = player.tickCount;
        LOGGER.info("CSB_MINING_DEBUG session={} t_us={} tick={} event={}{}", session, elapsed, tick, event, details);
        MessageUtils.sendEnglishMessage("Mining debug +" + (elapsed / 1_000) + "ms tick=" + tick + " " + event + details);
    }
}
