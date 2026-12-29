// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.mixin;

import com.customcosmetics.features.hud.PingSamples;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PingDebugMonitor;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(PingDebugMonitor.class)
public class PerformancePingMixin {
    @Shadow @Final private ClientPacketListener connection;

    // Observe the exact value written to F3+3, without reading a mutable chart buffer across threads.
    @ModifyArg(method = "onPongReceived", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/util/debugchart/LocalSampleLogger;logSample(J)V"), index = 0)
    private long csb$observePing(long millis) {
        if (connection instanceof PingSamples.Source source) source.csb$pingSamples().accept(millis, Util.getMillis());
        return millis;
    }
}
