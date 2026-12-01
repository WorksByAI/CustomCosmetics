// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.mixin;

import com.customcosmetics.client.ModErrors;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.hud.ItemCooldown;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

public final class ItemCooldownMixin {
    @Mixin(Minecraft.class)
    public static class Input {
        @Inject(method = "startUseItem", at = @At("HEAD"))
        private void csb$recordUse(CallbackInfo callback) {
            if (ConfigManager.itemCooldownEnabled) ModErrors.run(ModErrors.Key.ITEM_COOLDOWN,
                () -> ItemCooldown.onClick((Minecraft) (Object) this, false));
        }

        @Inject(method = "startAttack", at = @At("HEAD"))
        private void csb$recordAttack(CallbackInfoReturnable<Boolean> callback) {
            if (ConfigManager.itemCooldownEnabled) ModErrors.run(ModErrors.Key.ITEM_COOLDOWN,
                () -> ItemCooldown.onClick((Minecraft) (Object) this, true));
        }
    }

    @Mixin(ClientPacketListener.class)
    public static class Feedback {
        @Inject(method = "handleSoundEvent", at = @At("TAIL"))
        private void csb$observeSound(ClientboundSoundPacket packet, CallbackInfo callback) {
            if (ConfigManager.itemCooldownEnabled) ModErrors.run(ModErrors.Key.ITEM_COOLDOWN, () -> ItemCooldown.onSound(packet));
        }

        @Inject(method = "setActionBarText", at = @At("TAIL"))
        private void csb$observeMana(ClientboundSetActionBarTextPacket packet, CallbackInfo callback) {
            if (ConfigManager.itemCooldownEnabled) ModErrors.run(ModErrors.Key.ITEM_COOLDOWN, () -> ItemCooldown.actionBar(packet.text()));
        }
    }
}
