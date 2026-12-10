// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining;

import com.customskyblock.addons.mining.gameplay.AddonConfig;
import net.minecraft.client.player.LocalPlayer;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.util.Mth;

/** Tick-based camera movement with a smooth start, a faster middle, and a brief settle. */
public final class MiningRotation {
    private LocalPlayer player;
    private Object target;
    private int startTick, ticks;
    private float fromYaw, fromPitch, goalYaw, goalPitch, lastYaw, lastPitch, correction;
    private boolean settled;

    public boolean aim(LocalPlayer player, Object target, float yaw, float pitch) {
        boolean sameTarget = this.player == player && target.equals(this.target);
        if (!sameTarget || Math.abs(Mth.wrapDegrees(yaw - goalYaw)) > 18 || Math.abs(pitch - goalPitch) > 18
                || Math.abs(Mth.wrapDegrees(player.getYRot()-lastYaw)) > 2 || Math.abs(player.getXRot()-lastPitch) > 2) {
            this.player = player;
            this.target = target;
            startTick = player.tickCount;
            fromYaw = player.getYRot();
            fromPitch = player.getXRot();
            float angle = (float)Math.hypot(Mth.wrapDegrees(yaw-fromYaw),pitch-fromPitch);
            ticks = sampleTurnTicks();
            correction = Math.min(1.6f,angle*.055f) * Math.signum(Mth.wrapDegrees(yaw-fromYaw));
        }
        goalYaw = yaw;
        goalPitch = pitch;
        float progress = Mth.clamp((player.tickCount-startTick)/(float)ticks,0,1);
        float ease = progress*progress*(3-2*progress);
        float arc = correction*4*progress*(1-progress);
        lastYaw = fromYaw+Mth.wrapDegrees(yaw-fromYaw)*ease+arc;
        lastPitch = Mth.clamp(Mth.lerp(ease,fromPitch,pitch)-arc*.45f,-90,90);
        player.setYRot(lastYaw);
        player.setXRot(lastPitch);
        settled = player.tickCount-startTick >= ticks;
        return settled;
    }

    public boolean ready(Object target) {
        return settled && target.equals(this.target);
    }

    public void reset() {
        player = null;
        target = null;
        settled = false;
    }

    private static int sampleTurnTicks() {
        var config = AddonConfig.INSTANCE;
        return ticksFor(ThreadLocalRandom.current().nextInt(
            config.minimumHeadRotationTime(), config.maximumHeadRotationTime() + 1));
    }

    public static int maximumTurnTicks() {
        return ticksFor(AddonConfig.INSTANCE.maximumHeadRotationTime());
    }

    private static int ticksFor(int millis) {
        return (millis + 49) / 50;
    }
}
