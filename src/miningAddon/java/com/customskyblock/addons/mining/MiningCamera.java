// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** Render interpolation for the last mining turn. Entity rotation stays on the client tick. */
public final class MiningCamera {
    private static LocalPlayer player;
    private static int tick;
    private static MiningRotation turn;
    private static float fromYaw, fromPitch, toYaw, toPitch;

    private MiningCamera() {}

    public static void record(LocalPlayer target,float oldYaw,float oldPitch,float yaw,float pitch) {
        record(target, oldYaw, oldPitch, yaw, pitch, null);
    }

    public static void record(LocalPlayer target, float oldYaw, float oldPitch, float yaw, float pitch, MiningRotation rotation) {
        turn = rotation;
        player=target;
        tick=target.tickCount;
        fromYaw=oldYaw;
        fromPitch=oldPitch;
        toYaw=yaw;
        toPitch=pitch;
    }

    public static void clear() { player=null; turn=null; }

    public static float yaw(Entity entity,float fallback,float partial) {
        return applies(entity) ? interpolate(fromYaw,toYaw,fraction(partial)) : fallback;
    }

    public static float pitch(Entity entity,float fallback,float partial) {
        return applies(entity) ? Mth.lerp(fraction(partial),fromPitch,toPitch) : fallback;
    }

    private static float fraction(float partial) {
        return turn == null ? Mth.clamp(partial, 0, 1) : turn.frameFraction(partial);
    }

    private static boolean applies(Entity entity) {
        return player != null && entity == player && player.tickCount == tick && !player.isPassenger()
            && Math.abs(Mth.wrapDegrees(player.getYRot()-toYaw)) < .01f && Math.abs(player.getXRot()-toPitch) < .01f;
    }

    static float interpolate(float from,float to,float partial) {
        return from + Mth.wrapDegrees(to-from)*Mth.clamp(partial,0,1);
    }
}
