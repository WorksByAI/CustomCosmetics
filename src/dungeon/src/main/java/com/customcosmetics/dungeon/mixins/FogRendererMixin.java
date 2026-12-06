package com.customcosmetics.dungeon.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import com.customcosmetics.dungeon.module.impl.general.Tweaks;
import com.customcosmetics.dungeon.module.impl.render.RenderOptimiser;
import static com.customcosmetics.dungeon.module.impl.render.RenderOptimiser.should;

@Mixin(FogRenderer.class)
public class FogRendererMixin {

    @ModifyVariable(
            method = "getBuffer",
            at = @At("HEAD"),
            ordinal = 0,
            argsOnly = true
    )
    private FogRenderer.FogMode disableFog(FogRenderer.FogMode value) {
        return should(RenderOptimiser.getDisableFog()) ? FogRenderer.FogMode.NONE : value;
    }

    @WrapOperation(
            method = "computeFogColor",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/GameRenderer;nightVisionScale(Lnet/minecraft/world/entity/LivingEntity;F)F"
            ), require = 1
    )
    private float fixCrimsonIsleFog(LivingEntity entity, float partialTick, Operation<Float> original) {
        return Tweaks.shouldFixCrimsonIsleFog() ? 0.0F : original.call(entity, partialTick);
    }
}
