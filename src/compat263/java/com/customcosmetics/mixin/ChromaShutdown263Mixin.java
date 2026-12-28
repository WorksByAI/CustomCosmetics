// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.mixin;

import com.customcosmetics.compatibility.ChromaCleanup263;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Observe only the affected versions. Never initialize a mod's renderer during shutdown. */
public final class ChromaShutdown263Mixin {
    @Pseudo
    @Mixin(targets = "at.hannibal2.skyhanni.utils.render.uniforms.SkyHanniChromaUniform", remap = false)
    public static class SkyHanni {
        @Inject(method = "<init>()V", at = @At("RETURN"), require = 0)
        private void csb$track(CallbackInfo ci) {
            if (this instanceof AutoCloseable uniform) ChromaCleanup263.trackSkyHanni(uniform);
        }

        @Inject(method = "close()V", at = @At("HEAD"), require = 0)
        private void csb$forget(CallbackInfo ci) {
            ChromaCleanup263.forgetSkyHanni(this);
        }
    }

    @Pseudo
    @Mixin(targets = "com.github.synnerz.devonian.utils.render.ChromaText", remap = false)
    public static class Devonian {
        @Inject(method = "setUbo(Lcom/mojang/renderpearl/api/buffers/GpuBuffer;)V", at = @At("RETURN"), require = 0)
        private void csb$track(GpuBuffer buffer, CallbackInfo ci) {
            ChromaCleanup263.trackDevonian(buffer);
        }
    }

    @Mixin(RenderSystem.class)
    public static class Shutdown {
        @Inject(method = "shutdownRenderer", at = @At("HEAD"), require = 0)
        private static void csb$closeChroma(CallbackInfo ci) {
            ChromaCleanup263.shutdown();
        }
    }
}
