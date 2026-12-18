// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.mixin;

import com.customcosmetics.client.ModErrors;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.hud.PerformanceMetrics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class PerformanceHudTimeMixin {
    @Inject(method = "handleSetTime", at = @At("TAIL"))
    private void csb$trackServerTime(ClientboundSetTimePacket packet, CallbackInfo ci) {
        if (ConfigManager.performanceTpsEnabled && Minecraft.getInstance().getConnection() == (Object)this)
            ModErrors.run(ModErrors.Key.PERFORMANCE_HUD, () -> PerformanceMetrics.onServerTime(packet.gameTime()));
    }
}
