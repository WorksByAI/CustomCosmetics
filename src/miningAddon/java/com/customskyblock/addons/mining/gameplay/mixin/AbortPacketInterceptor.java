// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay.mixin;

import com.customskyblock.addons.mining.gameplay.CrystalMiner;
import com.customskyblock.addons.mining.gameplay.AddonConfig;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Connection.class)
public class AbortPacketInterceptor {
   @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"), cancellable = true)
   private void csb_gameplay_interceptAbort(Packet<?> packet, CallbackInfo ci) {
      if (AddonConfig.INSTANCE.powderNuker || AddonConfig.INSTANCE.softBlockNuker || CrystalMiner.active()) {
         if (packet instanceof ServerboundPlayerActionPacket p && p.getAction() == Action.ABORT_DESTROY_BLOCK) {
            ci.cancel();
         }
      }
   }
}
