// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.customcosmetics.client.ModErrors;
import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.hud.HudLayout;
import com.customcosmetics.features.hud.PerformanceMetrics;
import com.customcosmetics.features.hud.PingSamples;
import com.customcosmetics.gui.HudLayoutEditor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class PerformanceHudTimeMixin implements PingSamples.Source {
    @Unique private final PingSamples csb$ping = new PingSamples();

    @Override public PingSamples csb$pingSamples() { return csb$ping; }

    // Reuse the one vanilla PingDebugMonitor.tick() call. Never change the overlay itself.
    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/components/DebugScreenOverlay;showNetworkCharts()Z"))
    private boolean csb$sampleHudPing(boolean vanilla) {
        if (!ConfigManager.performancePingEnabled || !ModErrors.active(ModErrors.Key.PERFORMANCE_HUD)) return vanilla;
        var client = Minecraft.getInstance();
        if (client.getConnection() != (Object)this || client.getSingleplayerServer() != null
                || client.player == null || client.level == null || client.gui.hud.isHidden()
                || ClientUiAccess.screen(client) instanceof HudLayoutEditor) return vanilla;
        var options = HudLayout.options(HudLayout.Element.PERFORMANCE_PING);
        if (!options.visible() || options.opacity() <= 0) return vanilla;
        return csb$ping.sampleThisTick(vanilla, Util.getMillis(), ConfigManager.performancePingUpdateMs);
    }

    @Inject(method = "handleSetTime", at = @At("TAIL"))
    private void csb$trackServerTime(ClientboundSetTimePacket packet, CallbackInfo ci) {
        if (ConfigManager.performanceTpsEnabled && Minecraft.getInstance().getConnection() == (Object)this)
            ModErrors.run(ModErrors.Key.PERFORMANCE_HUD, () -> PerformanceMetrics.onServerTime(packet.gameTime()));
    }
}
