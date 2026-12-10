// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay.mixin;

import com.customskyblock.addons.mining.gameplay.AutoReel;
import com.customskyblock.addons.mining.gameplay.PowderNuker;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public class ActionBarMixin {
   @Inject(method = "setActionBarText", at = @At("HEAD"))
   private void onActionBarText(ClientboundSetActionBarTextPacket packet, CallbackInfo ci) {
      Component text = packet.text();
      if (text != null) {
         AutoReel.onActionBar(text.getString());
      }
   }

   @Inject(method = "setActionBarText", at = @At("RETURN"))
   private void csb_gameplay$readMiningProtection(ClientboundSetActionBarTextPacket packet, CallbackInfo ci) {
      PowderNuker.onProtectionMessage(packet.text());
   }
}
