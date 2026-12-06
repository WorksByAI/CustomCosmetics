package com.customcosmetics.dungeon.mixins;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.customcosmetics.dungeon.module.impl.misc.catmode.impl.CatModel;

@Mixin(EntityRenderDispatcher.class)
public class EntityRenderDispatcherMixin {
    @Unique
    private CatModel.Renderer csbDungeon$catRenderer;

    @ModifyArg(
            method = "onResourceManagerReload",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EntityRenderers;createEntityRenderers(Lnet/minecraft/client/renderer/entity/EntityRendererProvider$Context;)Ljava/util/Map;"),
            index = 0
    )
    private EntityRendererProvider.Context csbDungeon$createCatRenderer(EntityRendererProvider.Context context) {
        csbDungeon$catRenderer = new CatModel.Renderer(context);
        return context;
    }

    @Inject(
            method = "getRenderer(Lnet/minecraft/world/entity/Entity;)Lnet/minecraft/client/renderer/entity/EntityRenderer;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void csbDungeon$catEntityRenderer(Entity entity, CallbackInfoReturnable<EntityRenderer<?, ?>> cir) {
        if (entity instanceof AbstractClientPlayer player && CatModel.shouldRender(player)) {
            cir.setReturnValue(csbDungeon$catRenderer);
        }
    }

    @Inject(
            method = "getRenderer(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;)Lnet/minecraft/client/renderer/entity/EntityRenderer;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void csbDungeon$catStateRenderer(EntityRenderState entityRenderState, CallbackInfoReturnable<EntityRenderer<?, ?>> cir) {
        if (entityRenderState instanceof CatModel.RenderState) cir.setReturnValue(csbDungeon$catRenderer);
    }
}
