// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.gameplay.mixin;

import com.customskyblock.addons.mining.gameplay.MiningRotationGuard;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerRotationPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ClientPacketListener.class)
abstract class MiningServerRotationMixin {
    @WrapMethod(method = "handleRotatePlayer")
    private void csb_gameplay$observeRotation(ClientboundPlayerRotationPacket packet, Operation<Void> original) {
        csb_gameplay$observe(packet, original);
    }

    @WrapMethod(method = "handleMovePlayer")
    private void csb_gameplay$observeMove(ClientboundPlayerPositionPacket packet, Operation<Void> original) {
        csb_gameplay$observe(packet, original);
    }

    @Unique
    private static void csb_gameplay$observe(Object packet, Operation<Void> original) {
        var client = Minecraft.getInstance();
        if (!client.isSameThread()) {
            original.call(packet);
            return;
        }
        var player = client.player;
        if (!MiningRotationGuard.armed(client, player)) {
            original.call(packet);
            return;
        }
        float yaw = player.getYRot(), pitch = player.getXRot();
        original.call(packet);
        MiningRotationGuard.afterServerRotation(client, player, yaw, pitch);
    }
}
