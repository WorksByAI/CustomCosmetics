package com.customcosmetics.dungeon.mixins;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.SwingAnimation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.customcosmetics.dungeon.api.events.EntityEvent;
import com.customcosmetics.dungeon.api.events.PlayerEvent;

@Mixin(Minecraft.class)
public class MinecraftMixin {

    @Unique
    private static boolean cancelSwing = false;

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void csbDungeon$onRightClick(CallbackInfo callback) {
        Minecraft client = (Minecraft) (Object) this;
        if (client.player == null || client.level == null) return;
        if (new PlayerEvent.RightClick(client.player.getMainHandItem(), InteractionHand.MAIN_HAND, client.hitResult).post())
            callback.cancel();
    }

    @Redirect(
            method = "startAttack()Z",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;attack(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/entity/Entity;)V"
            )
    )
    private void redirectAttack(MultiPlayerGameMode gameMode, Player player, Entity entity) {
        if (new EntityEvent.Attack(entity).post()) {
            cancelSwing = true;
        } else {
            gameMode.attack(player, entity);
        }
    }

    @Redirect(
            method = "startAttack()Z",
            at = @At(
                    value = "INVOKE",
                    //~ if >=26.3 'InteractionHand;)V' -> 'InteractionHand;Lnet/minecraft/world/item/component/SwingAnimation;Z)Z'
                    target = "Lnet/minecraft/client/player/LocalPlayer;swing(Lnet/minecraft/world/InteractionHand;)V"
            )
    )
    //~ if >=26.3 'void redirectSwing' -> 'boolean redirectSwing'
    //~ if >=26.3 'InteractionHand hand)' -> 'InteractionHand hand, SwingAnimation animation, boolean sendToSwingingEntity)'
    private void redirectSwing(LocalPlayer instance, InteractionHand hand) {
        if (cancelSwing) {
            cancelSwing = false;
            //? if >=26.3
            //return false;
        } else {
            //? if <26.3 {
            instance.swing(hand);
            //?} else {
            /*return instance.swing(hand, animation, sendToSwingingEntity);
            *///?}
        }
    }
}
