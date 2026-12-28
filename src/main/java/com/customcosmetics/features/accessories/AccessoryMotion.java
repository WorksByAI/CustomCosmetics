// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.accessories;

import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/**
 * Read the interpolated vanilla pose once. No wall clock, per-frame integration, entity
 * references or shared animation cursors: previews and remote players can render in any order.
 */
record AccessoryMotion(double time, double stride, double step, double turn, double flight) {
    static AccessoryMotion of(AvatarRenderState state) {
        return new AccessoryMotion(state.ageInTicks + (state.id & 255) * .91,
            Math.clamp(state.walkAnimationSpeed, 0, 1), state.walkAnimationPos * .6662,
            Math.sin(Math.toRadians(Math.clamp(state.yRot, -80, 80))),
            Math.max(state.fallFlyingScale(), state.swimAmount));
    }

    double sway() {
        return stride * Math.sin(step);
    }

    double bounce() {
        return stride * (.5 - .5 * Math.cos(2 * step));
    }

    double breath() {
        return Math.sin(time * .087) * .75 + Math.sin(time * .051 + 1.7) * .25;
    }

    /** Smooth, infrequent actions with a resting interval, shifted independently on each side. */
    static double pulse(double phase, double threshold) {
        double x = Math.max(0, (Math.sin(phase) - threshold) / (1 - threshold));
        return x * x * (3 - 2 * x);
    }

    double earTwitch(int side) {
        double phase = time * .061 + side * 1.77;
        return pulse(phase, .88) * Math.sin(phase * 11);
    }

    double shoulderBob() {
        return (.42 * Math.sin(time * .096) + .18 * breath() - .65 * bounce()) / 16;
    }
}
