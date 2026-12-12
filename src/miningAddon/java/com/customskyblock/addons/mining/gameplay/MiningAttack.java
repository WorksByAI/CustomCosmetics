// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientUiAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Supplies a held attack to the vanilla keybind path without modifying the player's key state. */
public enum MiningAttack {
    POWDER, BLOCK, MINER;

    private static int requested;
    private static int held;
    private static int requestedSwings;
    private static int heldSwings;
    private static LocalPlayer player;
    private static ClientLevel level;
    private static BlockPos crosshair;
    private static final MiningAttack[] SOURCES = values();
    private double requestedReach;
    private double activeReach;

    static boolean available(Minecraft client) {
        return client.player != null && client.player.isAlive() && !client.player.isSpectator()
            && client.level != null && client.gameMode != null && client.getCameraEntity() == client.player
            && !client.isPaused()
            && ClientUiAccess.screen(client) == null && !ClientUiAccess.hasOverlay(client);
    }

    static void beginTick(Minecraft client) {
        requested = 0;
        requestedSwings = 0;
        MiningProgress.updateLevel(client.level);
        if (player != client.player || level != client.level) update(client, 0);
    }

    static void finishTick(Minecraft client) {
        for (var source : SOURCES) source.activeReach = source.requestedReach;
        heldSwings = requestedSwings;
        update(client, available(client) ? requested : 0);
    }

    void request(boolean aimedAtFirstTarget, double reach, boolean swing) {
        if (!aimedAtFirstTarget && (held & bit()) == 0) return;
        requestedReach = reach;
        requested |= bit();
        if (swing) requestedSwings |= bit();
        else requestedSwings &= ~bit();
    }

    void release(Minecraft client) {
        requested &= ~bit();
        requestedSwings &= ~bit();
        if ((held & bit()) != 0) update(client, held & ~bit());
    }

    public static boolean held(Minecraft client) {
        return held != 0 && player == client.player && level == client.level && available(client);
    }

    public static boolean swingEnabled() {
        return (held & heldSwings) != 0;
    }

    public static HitResult miningHit(Minecraft client, HitResult vanillaHit) {
        if (vanillaHit != null && vanillaHit.getType() != HitResult.Type.MISS) return vanillaHit;
        double reach = client.player.blockInteractionRange();
        double configured = reach;
        for (var source : SOURCES) {
            if ((held & source.bit()) != 0) configured = Math.max(configured, source.activeReach);
        }
        if (configured == reach) return vanillaHit;
        var eye = client.player.getEyePosition();
        var end = eye.add(client.player.getLookAngle().scale(configured));
        var hit = client.level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, client.player));
        return hit.getType() == HitResult.Type.BLOCK ? hit : vanillaHit;
    }

    public static void observeHit(Minecraft client) {
        crosshair = null;
        if (client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            crosshair = hit.getBlockPos();
            MiningProgress.touch(client.level, crosshair);
            if ((held & POWDER.bit()) != 0) PowderNuker.observeNativeHit(client, crosshair);
        }
    }

    BlockPos crosshair() {
        return (held & bit()) != 0 ? crosshair : null;
    }

    private static void update(Minecraft client, int next) {
        if (held != 0 && next == 0 && player == client.player && level == client.level && client.gameMode != null
                && player.connection.getConnection().isConnected() && !client.options.keyAttack.isDown()) {
            client.gameMode.stopDestroyBlock();
        }
        if (next == 0) crosshair = null;
        held = next;
        player = next == 0 ? null : client.player;
        level = next == 0 ? null : client.level;
    }

    private int bit() {
        return 1 << ordinal();
    }
}
