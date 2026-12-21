// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.gameplay;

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
    private BlockPos manualTarget;
    private double requestedReach;
    private double activeReach;

    static void beginTick(Minecraft client) {
        requested = 0;
        requestedSwings = 0;
        MiningProgress.updateLevel(client.level);
        if (player != client.player || level != client.level) update(client, 0);
    }

    static void finishTick(Minecraft client) {
        for (var source : SOURCES) source.activeReach = source.requestedReach;
        heldSwings = requestedSwings;
        update(client, MiningAim.available(client) ? requested : 0);
        crosshair = null;
    }

    void request(boolean aimedAtFirstTarget, double reach, boolean swing) {
        if (!aimedAtFirstTarget && (held & bit()) == 0) return;
        manualTarget = null;
        requestedReach = reach;
        requested |= bit();
        if (swing) requestedSwings |= bit();
        else requestedSwings &= ~bit();
    }

    void requestAt(BlockPos pos, double reach, boolean swing) {
        request(true, reach, swing);
        manualTarget = pos.immutable();
    }

    public static boolean accepts(HitResult hit) {
        for (var source : SOURCES) {
            if ((held & source.bit()) == 0) continue;
            if (source.manualTarget == null || hit instanceof BlockHitResult block
                    && MiningAim.hits(block, source.manualTarget) && !level.isEmptyBlock(source.manualTarget)) return true;
        }
        return false;
    }

    void release(Minecraft client) {
        requested &= ~bit();
        requestedSwings &= ~bit();
        if ((held & bit()) != 0) update(client, held & ~bit());
    }

    public static boolean held(Minecraft client) {
        if (held == 0 || player != client.player || level != client.level || !MiningAim.available(client)) return false;
        var cfg = AddonConfig.INSTANCE;
        if (!cfg.vanillaMining) return false;
        if (!cfg.powderNuker || cfg.powderStopMiningMidAir && MiningLanding.paused(cfg.powderLandingDelayTenths)) {
            POWDER.release(client);
        }
        if (!cfg.softBlockNuker || cfg.softNuker
                || !cfg.softNukerAllowMidAir && MiningLanding.paused(cfg.softLandingDelayTenths)) BLOCK.release(client);
        if (!CrystalMiner.nativeMiningActive(cfg)) MINER.release(client);
        return held != 0;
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

    public static void observeAttempt(Minecraft client, BlockPos pos) {
        crosshair = pos;
        MiningProgress.touch(client.level, pos);
        MiningStats.useIfReady(client.player, pos);
        if ((held & POWDER.bit()) != 0) PowderNuker.observeNativeHit(client, pos);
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
