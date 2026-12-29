// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import com.customcosmetics.config.ConfigManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Util;

/** Client FPS, server tick cadence, and the most recent vanilla network chart RTT. */
public final class PerformanceMetrics {
    /** Unknown TPS is NaN, and unknown FPS/ping is -1. Only remote packet TPS is estimated. */
    public record Snapshot(int fps, double tps, int ping, boolean estimatedTps) {}
    private record LocalReading(IntegratedServer server, int epoch, double rate, long observedAt) {}

    private static final long SECOND = TickRateEstimate.SECOND;
    private static final long LOCAL_STALE = 3 * SECOND;
    private static final TickRateEstimate REMOTE = new TickRateEstimate(15 * SECOND, 6 * SECOND, 5 * SECOND);
    private static ClientLevel remoteLevel;
    private static ClientPacketListener remoteConnection;
    private static volatile int localEpoch;
    private static volatile LocalReading localReading;
    private static boolean wasPaused;
    private static Snapshot snapshot = new Snapshot(-1, Double.NaN, -1, false);

    // The integrated server owns this sampler and publishes only immutable readings.
    private static final class LocalSampler {
        final TickRateEstimate estimate = new TickRateEstimate(4 * SECOND, LOCAL_STALE);
        int epoch;
    }
    private static final ThreadLocal<LocalSampler> LOCAL = ThreadLocal.withInitial(LocalSampler::new);

    private PerformanceMetrics() {}

    /** Called after a time packet is handled on the client thread. Never sends a packet. */
    public static void onServerTime(long gameTime) {
        var client = Minecraft.getInstance();
        updateRemoteScope(client);
        if (remoteConnection != null && client.getSingleplayerServer() == null) REMOTE.add(gameTime, System.nanoTime());
    }

    /** Called once per real integrated-server tick, from the server thread. */
    public static void onIntegratedTick(MinecraftServer server) {
        if (!(server instanceof IntegratedServer integrated) || server.isPaused() || server.tickRateManager().isFrozen()) return;
        var sampler = LOCAL.get();
        int epoch = localEpoch;
        if (sampler.epoch != epoch) {
            sampler.estimate.reset();
            sampler.epoch = epoch;
        }
        long now = System.nanoTime();
        if (sampler.estimate.add(server.overworld().getGameTime(), now))
            localReading = new LocalReading(integrated, epoch, sampler.estimate.rate(now, server.tickRateManager().tickrate()), now);
    }

    /** Called on the client thread by the HUD. */
    public static Snapshot sample() {
        var client = Minecraft.getInstance();
        updateRemoteScope(client);
        int fps = client.getFps();
        if (fps <= 0) fps = -1;
        int ping = -1;
        double tps = Double.NaN;
        boolean estimated = false;
        var integrated = client.getSingleplayerServer();
        if (integrated != null) {
            boolean paused = client.isPaused();
            if (paused && !wasPaused) {
                localEpoch++;
                localReading = null;
            }
            wasPaused = paused;
            var reading = localReading;
            if (!paused && client.level != null && !client.level.tickRateManager().isFrozen()
                    && reading != null && reading.server() == integrated && reading.epoch() == localEpoch
                    && System.nanoTime() - reading.observedAt() < LOCAL_STALE) tps = reading.rate();
        } else if (remoteConnection != null) {
            wasPaused = false;
            if (remoteConnection instanceof PingSamples.Source source)
                ping = source.csb$pingSamples().latestMillis(Util.getMillis(), ConfigManager.performancePingUpdateMs);
            var tickRate = client.level.tickRateManager();
            if (!tickRate.isFrozen()) tps = REMOTE.rate(System.nanoTime(), tickRate.tickrate());
            estimated = Double.isFinite(tps);
        }
        if (fps != snapshot.fps() || Double.compare(tps, snapshot.tps()) != 0
                || ping != snapshot.ping() || estimated != snapshot.estimatedTps())
            snapshot = new Snapshot(fps, tps, ping, estimated);
        return snapshot;
    }

    public static void reset() {
        remoteLevel = null;
        remoteConnection = null;
        REMOTE.reset();
        localEpoch++;
        localReading = null;
        wasPaused = false;
    }

    private static void updateRemoteScope(Minecraft client) {
        var level = client.level;
        var connection = level != null && client.player != null ? client.getConnection() : null;
        if (remoteLevel != level || remoteConnection != connection) {
            REMOTE.reset();
            remoteLevel = level;
            remoteConnection = connection;
        }
    }
}
