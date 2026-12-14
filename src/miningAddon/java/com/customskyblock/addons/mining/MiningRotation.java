// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining;

import com.customskyblock.addons.mining.gameplay.AddonConfig;
import net.minecraft.client.player.LocalPlayer;

import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Tick-based camera movement that covers most of the turn before settling onto the target. */
public final class MiningRotation {
    private static final double LEAD_RESPONSE = 7.5;
    private static final double FOLLOW_RESPONSE = 6.25;
    private LocalPlayer player;
    private Object target;
    private int startTick, ticks;
    private float fromYaw, fromPitch, goalYaw, goalPitch, lastYaw, lastPitch;
    private boolean yawLeads;
    private boolean settled;

    public boolean aim(LocalPlayer player, Object target, float yaw, float pitch) {
        return aim(player, target, yaw, pitch, AddonConfig.INSTANCE.maximumHeadRotationAngle());
    }

    public boolean aim(LocalPlayer player, Object target, float yaw, float pitch, int maximumAngle) {
        return aim(player, target, yaw, pitch, maximumAngle, 1);
    }

    public boolean aim(LocalPlayer player, Object target, float yaw, float pitch, int maximumAngle, double responseScale) {
        boolean sameTarget = this.player == player && target.equals(this.target);
        if (!allows(player.getYRot(), player.getXRot(), yaw, pitch, maximumAngle)
            || sameTarget && !allows(fromYaw, fromPitch, yaw, pitch, maximumAngle)) {
            reset();
            return false;
        }
        if (!sameTarget || Math.abs(Mth.wrapDegrees(yaw - goalYaw)) > 18 || Math.abs(pitch - goalPitch) > 18
                || Math.abs(Mth.wrapDegrees(player.getYRot()-lastYaw)) > 2 || Math.abs(player.getXRot()-lastPitch) > 2) {
            this.player = player;
            this.target = target;
            startTick = player.tickCount;
            fromYaw = player.getYRot();
            fromPitch = player.getXRot();
            ticks = sampleTurnTicks();
            yawLeads = Math.abs(Mth.wrapDegrees(yaw - fromYaw)) >= Math.abs(pitch - fromPitch);
        }
        goalYaw = yaw;
        goalPitch = pitch;
        float progress = Mth.clamp((player.tickCount-startTick)/(float)ticks,0,1);
        float lead = approach(progress, LEAD_RESPONSE * responseScale);
        float follow = approach(progress, FOLLOW_RESPONSE * responseScale);
        lastYaw = fromYaw + Mth.wrapDegrees(yaw - fromYaw) * (yawLeads ? lead : follow);
        lastPitch = Mth.clamp(Mth.lerp(yawLeads ? follow : lead, fromPitch, pitch), -90, 90);
        player.setYRot(lastYaw);
        player.setXRot(lastPitch);
        settled = player.tickCount-startTick >= ticks;
        return settled;
    }

    public static boolean allows(float fromYaw, float fromPitch, float yaw, float pitch) {
        return allows(fromYaw, fromPitch, yaw, pitch, AddonConfig.INSTANCE.maximumHeadRotationAngle());
    }

    private static boolean allows(float fromYaw, float fromPitch, float yaw, float pitch, int angle) {
        if (angle >= 180) return true;
        if (angle == 0) return Math.abs(Mth.wrapDegrees(yaw - fromYaw)) < 0.001f && Math.abs(pitch - fromPitch) < 0.001f;
        var from = Vec3.directionFromRotation(fromPitch, fromYaw);
        var to = Vec3.directionFromRotation(pitch, yaw);
        return from.dot(to) >= Math.cos(angle * Mth.DEG_TO_RAD);
    }

    static float approach(float progress, double response) {
        if (progress <= 0) return 0;
        if (progress >= 1) return 1;
        // Ease in briefly, then give the last part of the turn a longer deceleration.
        double elapsed = response * progress;
        double travel = 1 - (1 + elapsed) * Math.exp(-elapsed);
        double total = 1 - (1 + response) * Math.exp(-response);
        return (float)(travel / total);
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
