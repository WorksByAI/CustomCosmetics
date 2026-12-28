// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.compatibility;

import com.customcosmetics.client.CustomCosmeticsClient;
import com.mojang.renderpearl.api.buffers.GpuBuffer;

/** Keep the two known 26.3 Chroma singletons alive only until the last draw. */
public final class ChromaCleanup263 {
    private static AutoCloseable skyHanni;
    private static GpuBuffer devonian;

    private ChromaCleanup263() {}

    public static void trackSkyHanni(AutoCloseable uniform) {
        skyHanni = uniform;
    }

    public static void forgetSkyHanni(Object uniform) {
        if (uniform == skyHanni) skyHanni = null;
    }

    public static void trackDevonian(GpuBuffer uniform) {
        devonian = uniform;
    }

    public static void shutdown() {
        var chroma = skyHanni;
        var info = devonian;
        skyHanni = null;
        devonian = null;
        if (chroma != null) close("SkyHanni", chroma);
        if (info != null && !info.isClosed()) close("Devonian", info);
    }

    private static void close(String mod, AutoCloseable uniform) {
        try {
            uniform.close();
        } catch (Exception failure) {
            CustomCosmeticsClient.LOGGER.warn("Could not close {} Chroma uniform on renderer shutdown", mod, failure);
        }
    }
}
