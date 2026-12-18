// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

/** Client-only display orientation; never writes back to the actual avatar. */
final class PaperDollMotion {
    private static final long RESTORE_DELAY = 100_000_000;
    private boolean ready;
    private float previousYaw, relativeYaw;
    private long previousTime, lastTurn;

    float observe(float yaw, long now, float limit, float speed) {
        if (!Float.isFinite(yaw)) {
            reset();
            return 0;
        }
        if (!ready || now < previousTime || now - previousTime > 1_000_000_000) {
            ready = true;
            previousYaw = yaw;
            previousTime = lastTurn = now;
            relativeYaw = 0;
            return 0;
        }
        float range = clamp(limit, 0, 90, 30);
        float step = (float)Math.IEEEremainder((double)yaw - previousYaw, 360);
        if (Math.abs(step) >= 0.015f) {
            relativeYaw = signed(relativeYaw + step * .5f, range);
            lastTurn = now;
        } else if (now - lastTurn >= RESTORE_DELAY) {
            float seconds = (now - Math.max(previousTime, lastTurn + RESTORE_DELAY)) / 1_000_000_000f;
            float reduction = 120 * clamp(speed, .25f, 2, 1) * Math.max(0, seconds);
            relativeYaw = Math.copySign(Math.max(0, Math.abs(relativeYaw) - reduction), relativeYaw);
        }
        previousYaw = yaw;
        previousTime = now;
        relativeYaw = signed(relativeYaw, range);
        return relativeYaw;
    }

    void reset() {
        ready = false;
        relativeYaw = 0;
    }

    static float headAngle(float value, float limit, float fallbackLimit) {
        return signed(value, clamp(limit, 0, 90, fallbackLimit));
    }

    static float facing(float configured) {
        return clamp(configured, -180, 180, 20);
    }

    static float signed(float angle, float limit) {
        return clamp(angle, -limit, limit, 0);
    }

    private static float clamp(float value, float min, float max, float fallback) {
        return Float.isFinite(value) ? Math.max(min, Math.min(max, value)) : fallback;
    }

    static int anchor(int viewport, int box, float fraction) {
        return Math.max(0, Math.min(Math.max(0, viewport - box), Math.round(viewport * fraction)));
    }
}
