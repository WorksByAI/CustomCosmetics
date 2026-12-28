// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.mixin;

import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.gameplay.AutoClick;
import com.customcosmetics.features.gameplay.GameplayFeatures;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

public final class GameplayMixin {
    // The particle packet became a record in 26.3. Its field names are stable across versions.
    @Mixin(net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket.class)
    public abstract static class ParticleAccess implements com.customcosmetics.features.gameplay.DojoGames.ParticleView {
        @org.spongepowered.asm.mixin.gen.Accessor("particle") public abstract net.minecraft.core.particles.ParticleOptions csb$particle();
        @org.spongepowered.asm.mixin.gen.Accessor("x") public abstract double csb$x();
        @org.spongepowered.asm.mixin.gen.Accessor("y") public abstract double csb$y();
        @org.spongepowered.asm.mixin.gen.Accessor("z") public abstract double csb$z();
    }

    @Mixin(net.minecraft.client.renderer.entity.EntityRenderer.class)
    public static class PlayerNametagDisplay {
        @Inject(method = "submitNameDisplay(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;I)V",
            at = @At("HEAD"), cancellable = true)
        private void csb$skipReplacedNametag(net.minecraft.client.renderer.entity.state.EntityRenderState state,
            com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.renderer.SubmitNodeCollector collector,
            net.minecraft.client.renderer.state.level.CameraRenderState camera, int line, CallbackInfo callback) {
            var client = Minecraft.getInstance();
            if (client.level == null || !(state instanceof com.customcosmetics.render.EntityIdentity identity)) return;
            if (com.customcosmetics.features.gameplay.PlayerNametags.replaces(client.level,identity.customcosmetics$getEntityId())) {
                callback.cancel();
            }
        }
    }

    @Mixin(LocalPlayer.class)
    public static class PlayerPicking {
        @org.spongepowered.asm.mixin.injection.ModifyArg(method = "pick", index = 4, at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/entity/projectile/ProjectileUtil;getEntityHitResult(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;D)Lnet/minecraft/world/phys/EntityHitResult;"))
        private static java.util.function.Predicate<Entity> csb$pickVisiblePlayers(java.util.function.Predicate<Entity> original) {
            if (!ConfigManager.hidePlayersClickThrough || !com.customcosmetics.features.gameplay.GameplayModule.HIDE_PLAYERS.enabled()) return original;
            return entity -> original.test(entity) && !GameplayFeatures.hidePlayer(entity);
        }
    }

    @Mixin(net.minecraft.client.multiplayer.MultiPlayerGameMode.class)
    public static class AttackEntity {
        @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
        private void csb$attunement(net.minecraft.world.entity.player.Player player, Entity target, CallbackInfo ci) {
            if (GameplayFeatures.dojoBlocksAttack(target)) ci.cancel();
        }

        @Inject(method = "useItemOn", at = @At("HEAD"))
        private void csb$simonStart(LocalPlayer player, net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit,
                                   CallbackInfoReturnable<net.minecraft.world.InteractionResult> ci) {
            if (hand == net.minecraft.world.InteractionHand.MAIN_HAND)
                com.customcosmetics.features.gameplay.FloorSevenDevices.manualSimonStart(Minecraft.getInstance(), hit.getBlockPos());
        }
    }

    @Mixin(net.minecraft.client.gui.screens.inventory.AbstractContainerScreen.class)
    public abstract static class ContainerTools implements AutoClick.ContainerSlots {
        @Override
        @Invoker("getHoveredSlot")
        public abstract Slot customcosmetics$slotAt(double x, double y);

        @Inject(method = "extractSlot", at = @At("HEAD"), cancellable = true)
        private void csb$chronoHint(net.minecraft.client.gui.GuiGraphicsExtractor graphics, Slot slot,
                                    int mouseX, int mouseY, CallbackInfo callback) {
            var hint = com.customcosmetics.features.gameplay.AutoExperiments.chronoHint(
                (net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) (Object) this, slot);
            if (hint.isEmpty()) return;
            graphics.item(hint, slot.x, slot.y);
            callback.cancel();
        }

        @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
        private void csb$experimentClick(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick,
                                        CallbackInfoReturnable<Boolean> callback) {
            if (com.customcosmetics.features.gameplay.AutoExperiments.blocksManualClick(Minecraft.getInstance(),
                (net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) (Object) this)) callback.setReturnValue(true);
        }
        @Inject(method = "extractRenderState", at = @At("TAIL"))
        private void csb$mirrorverseRecipes(net.minecraft.client.gui.GuiGraphicsExtractor graphics, int mouseX,
                                           int mouseY, float delta, CallbackInfo callback) {
            GameplayFeatures.gameplayRecipes(graphics, (net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) (Object) this);
        }

    }

    @Mixin(net.minecraft.client.multiplayer.ClientPacketListener.class)
    public static class GameplayPackets {
        @Inject(method = {"handleContainerSetSlot", "handleContainerContent"}, at = @At("TAIL"))
        private void customcosmetics$experimentBoard(CallbackInfo callback) {
            com.customcosmetics.features.gameplay.AutoExperiments.updated(Minecraft.getInstance());
        }

        @Inject(method = "handleParticleEvent", at = @At("TAIL"))
        private void customcosmetics$gameplayParticles(net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket packet, CallbackInfo callback) {
            GameplayFeatures.gameplayParticles(packet);
        }

        @Inject(method = "setSubtitleText", at = @At("TAIL"))
        private void customcosmetics$gameplaySubtitle(net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket packet, CallbackInfo callback) {
            GameplayFeatures.gameplaySubtitle(packet.text());
        }

        @Inject(method = "handleSoundEvent", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/multiplayer/ClientLevel;playSeededSound(Lnet/minecraft/world/entity/Entity;DDDLnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V"),
            cancellable = true)
        private void customcosmetics$gameplaySound(net.minecraft.network.protocol.game.ClientboundSoundPacket packet, CallbackInfo callback) {
            if (GameplayFeatures.gameplaySound(packet)) callback.cancel();
        }

        @Inject(method = "handleSetEntityData", at = @At("TAIL"))
        private void customcosmetics$pestMetadata(net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket packet, CallbackInfo callback) {
            GameplayFeatures.pestEntityUpdated(packet.id());
        }

        @Inject(method = "handleSetEquipment", at = @At("RETURN"))
        private void customcosmetics$equipment(net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket packet, CallbackInfo callback) {
            GameplayFeatures.gameplayEquipment(packet.getEntity());
        }

    }

    @Mixin(net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl.class)
    public static class I4Timing {
        @Inject(method = "handlePing", at = @At("TAIL"))
        private void observe(net.minecraft.network.protocol.common.ClientboundPingPacket packet, CallbackInfo callback) {
            if ((Object) this instanceof net.minecraft.client.multiplayer.ClientPacketListener && packet.getId() != 0) {
                GameplayFeatures.i4ServerTick(Minecraft.getInstance());
            }
        }
    }

    @Mixin(net.minecraft.client.gui.components.BossHealthOverlay.class)
    public static class BossBars {
        @org.spongepowered.asm.mixin.Shadow @org.spongepowered.asm.mixin.Final
        private java.util.Map<java.util.UUID, net.minecraft.client.gui.components.LerpingBossEvent> events;

        @Inject(method = "update", at = @At("TAIL"))
        private void update(net.minecraft.network.protocol.game.ClientboundBossEventPacket packet, CallbackInfo callback) {
            GameplayFeatures.bossBar(packet, events);
        }
    }

    @Mixin(net.minecraft.client.multiplayer.ClientLevel.class)
    public static class DeviceBlocks {
        @Inject(method = "setServerVerifiedBlockState", at = @At("HEAD"))
        private void beforeUpdate(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state,
                                  int flags, CallbackInfo callback) {
            com.customcosmetics.features.gameplay.SecretAura.blockChanging(pos, state);
            GameplayFeatures.otherBlockChanging(pos, state);
        }

        @Inject(method = "setServerVerifiedBlockState", at = @At("TAIL"))
        private void observe(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state,
                             int flags, CallbackInfo callback) {
            com.customcosmetics.features.gameplay.FloorSevenDevices.blockChanged(pos, state);
        }
    }

    @Mixin(value = Minecraft.class, priority = 900)
    public abstract static class Attack implements GameplayFeatures.ClickActions {
        @org.spongepowered.asm.mixin.gen.Invoker("startAttack")
        @Override public abstract boolean csb$attack();

        @org.spongepowered.asm.mixin.gen.Invoker("startUseItem")
        @Override public abstract void csb$use();

        @ModifyVariable(method = "continueAttack", at = @At("HEAD"), argsOnly = true)
        private boolean csb$includeAutoClickMining(boolean manual) {
            return manual || AutoClick.continuesMining((Minecraft) (Object) this);
        }

        @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
        private void startLeap(CallbackInfoReturnable<Boolean> callback) {
            if (GameplayFeatures.startLeap((Minecraft) (Object) this)) callback.setReturnValue(false);
        }

    }

    @Mixin(EntityRenderDispatcher.class)
    public static class HidePlayers {
        @Inject(method = "shouldRender(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/culling/Frustum;DDD)Z",
            at = @At("HEAD"), cancellable = true, require = 0)
        private void hideLegacy(Entity entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> callback) {
            if (GameplayFeatures.hidePlayer(entity)) callback.setReturnValue(false);
        }

        @Inject(method = "shouldRender(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/culling/Frustum;DDDF)Z",
            at = @At("HEAD"), cancellable = true, require = 0)
        private void hideModern(Entity entity, Frustum frustum, double x, double y, double z, float partial, CallbackInfoReturnable<Boolean> callback) {
            if (GameplayFeatures.hidePlayer(entity)) callback.setReturnValue(false);
        }
    }

}
