// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay.mixin;

import com.customskyblock.addons.mining.gameplay.PowderAutoWalk;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(MouseHandler.class)
public abstract class PowderMouseInputMixin {
    @Redirect(method = "turnPlayer", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
    private void csb_gameplay$observeManualLook(LocalPlayer player, double yaw, double pitch) {
        player.turn(yaw, pitch);
        if ((yaw != 0.0 || pitch != 0.0) && player.input instanceof PowderAutoWalk.ViewYaw walk) {
            walk.csb_gameplay$manualLook();
        }
    }
}
