// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

/** Accumulates active time, excluding the part of each gap that exceeded the idle limit. */
final class ProfitUptime {
    private long lastGain=-1, activeMillis;
    private boolean hasSackWindow, manuallyPaused;

    void gain(long now,long idleMillis) {
        gain(now,idleMillis,0);
    }

    void gain(long now,long idleMillis,long sackWindowMillis) {
        if (manuallyPaused) return;
        // The active segment already accounts for up to idleMillis since the last gain.
        // Manual resume starts a new segment at the resume time, never in the paused gap.
        long uncounted=sackWindowMillis<=0 ? 0 : lastGain<0 ? sackWindowMillis
            : Math.min(sackWindowMillis,Math.max(0,now-lastGain-idleMillis));
        activeMillis=elapsed(now,idleMillis)+uncounted;
        if (uncounted>0) hasSackWindow=true;
        lastGain=now;
    }

    long elapsed(long now,long idleMillis) {
        return lastGain<0 ? activeMillis : activeMillis+Math.clamp(now-lastGain,0,idleMillis);
    }

    boolean idle(long now,long idleMillis) { return lastGain>=0 && now-lastGain>=idleMillis; }
    boolean manuallyPaused() { return manuallyPaused; }
    void togglePause(long now,long idleMillis) {
        if (manuallyPaused) {
            manuallyPaused=false;
            lastGain=now;
        } else {
            activeMillis=elapsed(now,idleMillis);
            manuallyPaused=true;
            lastGain=-1;
        }
    }
    long minimumRateMillis(long idleMillis) { return hasSackWindow ? 1 : Math.min(30_000,idleMillis); }
    void reset() { lastGain=-1; activeMillis=0; hasSackWindow=false; manuallyPaused=false; }
}
