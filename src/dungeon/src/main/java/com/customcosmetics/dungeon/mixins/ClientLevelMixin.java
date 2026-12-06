package com.customcosmetics.dungeon.mixins;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.customcosmetics.dungeon.api.events.EntityEvent;
import com.customcosmetics.dungeon.api.skyblock.dungeon.Floor7;
import com.customcosmetics.dungeon.api.skyblock.dungeon.enums.Phase;
import com.customcosmetics.dungeon.api.skyblock.location.Island;
import com.customcosmetics.dungeon.api.skyblock.location.Location;
import com.customcosmetics.dungeon.module.impl.render.RenderOptimiser;

@Mixin(ClientLevel.class)
public class ClientLevelMixin {

    @Inject(
            method = "addEntity",
            at = @At("TAIL")
    )
    private void csbDungeon$onAddEntity(Entity entity, CallbackInfo ci) {
        new EntityEvent.Spawn(entity).post();
    }

    @Inject(
            method = "addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void csbDungeon$hideParticle(ParticleOptions particle, double x, double y, double z, double vx, double vy, double vz, CallbackInfo ci) {
        if (RenderOptimiser.should(RenderOptimiser.getHideParticles()) &&
                !Location.INSTANCE.getCurrentArea().isArea(Island.Garden) &&
                Floor7.INSTANCE.getPhaseAt() != Phase.P5 ||
                RenderOptimiser.should(RenderOptimiser.getHidePotionBubbles()) &&
                particle.getType() == ParticleTypes.ENTITY_EFFECT) ci.cancel();
    }

    @Inject(
            method = "addParticle(Lnet/minecraft/core/particles/ParticleOptions;ZZDDDDDD)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void csbDungeon$hideParticle(ParticleOptions particle, boolean overrideLimiter, boolean alwaysShow, double x, double y, double z, double vx, double vy, double vz, CallbackInfo ci) {
        if (RenderOptimiser.should(RenderOptimiser.getHideParticles()) &&
                !Location.INSTANCE.getCurrentArea().isArea(Island.Garden) &&
                Floor7.INSTANCE.getPhaseAt() != Phase.P5  ||
                RenderOptimiser.should(RenderOptimiser.getHidePotionBubbles()) &&
                particle.getType() == ParticleTypes.ENTITY_EFFECT) ci.cancel();
    }

    @Inject(
            method = "addAlwaysVisibleParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void csbDungeon$hideAlwaysVisibleParticle(ParticleOptions particle, double x, double y, double z, double vx, double vy, double vz, CallbackInfo ci) {
        if (RenderOptimiser.should(RenderOptimiser.getHideParticles()) &&
                !Location.INSTANCE.getCurrentArea().isArea(Island.Garden) &&
                Floor7.INSTANCE.getPhaseAt() != Phase.P5  ||
                RenderOptimiser.should(RenderOptimiser.getHidePotionBubbles()) &&
                particle.getType() == ParticleTypes.ENTITY_EFFECT) ci.cancel();
    }

    @Inject(
            method = "addAlwaysVisibleParticle(Lnet/minecraft/core/particles/ParticleOptions;ZDDDDDD)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void csbDungeon$hideAlwaysVisibleParticle(ParticleOptions particle, boolean overrideLimiter, double x, double y, double z, double vx, double vy, double vz, CallbackInfo ci) {
        if (RenderOptimiser.should(RenderOptimiser.getHideParticles()) &&
                !Location.INSTANCE.getCurrentArea().isArea(Island.Garden) &&
                Floor7.INSTANCE.getPhaseAt() != Phase.P5  ||
                RenderOptimiser.should(RenderOptimiser.getHidePotionBubbles()) &&
                particle.getType() == ParticleTypes.ENTITY_EFFECT) ci.cancel();
    }
}
