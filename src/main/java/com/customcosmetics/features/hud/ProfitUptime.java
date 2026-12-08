// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

/** Accumulates active time, excluding the part of each gap that exceeded the idle limit. */
final class ProfitUptime {
    private long lastGain=-1, activeMillis;

    void gain(long now,long idleMillis) {
        activeMillis=elapsed(now,idleMillis);
        lastGain=now;
    }

    long elapsed(long now,long idleMillis) {
        return lastGain<0 ? 0 : activeMillis+Math.clamp(now-lastGain,0,idleMillis);
    }

    boolean idle(long now,long idleMillis) { return lastGain>=0 && now-lastGain>=idleMillis; }
    void reset() { lastGain=-1; activeMillis=0; }
}
