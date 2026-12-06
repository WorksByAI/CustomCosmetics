package com.customcosmetics.dungeon.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.PacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.customcosmetics.dungeon.api.events.ChatEvent;
import com.customcosmetics.dungeon.api.events.EntityEvent;
import com.customcosmetics.dungeon.api.events.PacketEvent;
import com.customcosmetics.dungeon.api.events.core.EventDispatcher;
import com.customcosmetics.dungeon.module.impl.general.Tweaks;

import static com.customcosmetics.dungeon.module.impl.render.RenderOptimiser.should;

@Mixin(ClientPacketListener.class)
public class ClientPacketListenerMixin {

    // based on https://github.com/Noamm9/NoammAddons/blob/1.1.9/src/main/java/com/github/noamm9/mixin/MixinClientPacketListener.java
    @WrapOperation(
            method = "handleBundlePacket",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/network/protocol/Packet;handle(Lnet/minecraft/network/PacketListener;)V"
            )
    )
    private void csbDungeon$handleBundledPacket(Packet<?> packet, PacketListener listener, Operation<Void> original) {
        if (EventDispatcher.onPacketReceived(packet)) return;
        original.call(packet, listener);
        new PacketEvent.ReceivedPost(packet).post();
    }

    @Inject(
            method = "sendChat(Ljava/lang/String;)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void onSendChatMessage(String message, CallbackInfo ci) {
        if (new ChatEvent.Sent(message, false).post()) ci.cancel();
    }

    @Inject(
            method = "sendCommand",
            at = @At("HEAD"),
            cancellable = true
    )
    private void onSendChatCommand(String command, CallbackInfo ci) {
        if (new ChatEvent.Sent(command, true).post()) ci.cancel();
    }

    @Inject(
            method = "handleSetEntityData",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/network/syncher/SynchedEntityData;assignValues(Ljava/util/List;)V"
            )
    )
    private void onEntityTrackerUpdate(ClientboundSetEntityDataPacket packet, CallbackInfo ci, @Local Entity entity) {
        if (!entity.equals(Minecraft.getInstance().player) || !should(Tweaks.getFixDoubleSneak())) return;
        packet.packedItems().removeIf(entry -> entry.serializer().equals(EntityDataSerializers.POSE));
    }

    @Inject(method = "handleSetEquipment", at = @At("TAIL"))
    private void csbDungeon$onEquipmentUpdate(ClientboundSetEquipmentPacket packet, CallbackInfo ci) {
        if (packet.getSlots().stream().noneMatch(pair -> pair.getFirst() == EquipmentSlot.HEAD)) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return;
        Entity entity = minecraft.level.getEntity(packet.getEntity());
        if (entity instanceof ArmorStand armorStand) {
            new EntityEvent.ArmorStandHeadEquipmentUpdate(armorStand).post();
        }
    }
}
