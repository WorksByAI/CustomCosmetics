// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.gameplay.mixin;

import com.customskyblock.addons.mining.gameplay.DangerousMiningTrace;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockDestructionPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class DangerousMiningTraceMixin {
    @Inject(method = "handleBlockDestruction", at = @At("TAIL"))
    private void csb$recordServerCrack(ClientboundBlockDestructionPacket packet, CallbackInfo callback) {
        DangerousMiningTrace.receiveCrack((ClientPacketListener) (Object) this, packet);
    }
}
