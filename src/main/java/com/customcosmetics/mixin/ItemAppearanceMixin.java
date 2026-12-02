// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.mixin;

import com.customcosmetics.features.items.ItemCosmetics;
import com.customcosmetics.features.items.HeadSkins;
import com.customcosmetics.features.items.SharedEquipment;
import com.customcosmetics.features.items.ItemModelVisibility.RenderCall;
import com.customcosmetics.features.pack.LegacyPackItems;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

public final class ItemAppearanceMixin {
    @Mixin(net.minecraft.client.renderer.texture.SpriteContents.class)
    public interface SpritePixels extends com.customcosmetics.features.items.ItemSharingPreview.SpritePixels {
        @org.spongepowered.asm.mixin.gen.Accessor("originalImage")
        com.mojang.blaze3d.platform.NativeImage customcosmetics$originalImage();
    }
    @Mixin(net.minecraft.core.component.PatchedDataComponentMap.class)
    public static class Components implements com.customcosmetics.features.items.ItemComponentIdentity {
        @org.spongepowered.asm.mixin.Shadow private it.unimi.dsi.fastutil.objects.Reference2ObjectMap<?,?> patch;
        @Override public Object customcosmetics$componentIdentity() { return patch; }
    }
    @Mixin(ItemStack.class)
    public static class Names {
        @ModifyReturnValue(method = "getHoverName", at = @At("RETURN"))
        private Component customcosmetics$itemName(Component original) {
            return ItemCosmetics.name((ItemStack) (Object) this, original);
        }
        @ModifyReturnValue(method = "hasFoil", at = @At("RETURN"))
        private boolean customcosmetics$itemGlint(boolean original) {
            ItemStack stack = (ItemStack) (Object) this;
            return ItemCosmetics.foil(stack, LegacyPackItems.foil(stack, original));
        }
    }
    @Mixin(ArmedEntityRenderState.class)
    public static class HeldEquipment {
        @WrapOperation(method = "extractArmedEntityRenderState", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getItemHeldByArm(Lnet/minecraft/world/entity/HumanoidArm;)Lnet/minecraft/world/item/ItemStack;"))
        private static ItemStack customcosmetics$sharedHeldItem(LivingEntity entity, HumanoidArm arm, Operation<ItemStack> original) {
            EquipmentSlot slot = arm == entity.getMainArm() ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
            return SharedEquipment.render(entity, slot, original.call(entity, arm));
        }
    }

    @Mixin(ItemModelResolver.class)
    public static class Models {
        @org.spongepowered.asm.mixin.Unique private static final ThreadLocal<java.util.Deque<RenderCall>> customcosmetics$calls = ThreadLocal.withInitial(java.util.ArrayDeque::new);
        @WrapMethod(method = "appendItemLayers")
        private void customcosmetics$trackModelFallback(ItemStackRenderState state, ItemStack stack, ItemDisplayContext context,
            Level level, ItemOwner owner, int seed, Operation<Void> original) {
            if(!ItemCosmetics.modelOverrideActive(stack)){original.call(state,stack,context,level,owner,seed);return;}
            stack = HeadSkins.renderProxy(stack);
            var calls = customcosmetics$calls.get(); calls.push(new RenderCall(state, stack));
            try { original.call(state, stack, context, level, owner, seed); }
            finally { calls.pop(); }
        }
        @ModifyExpressionValue(method = "appendItemLayers", order = 1100, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;get(Lnet/minecraft/core/component/DataComponentType;)Ljava/lang/Object;"))
        private Object customcosmetics$itemModel(Object original, @Local(argsOnly = true) ItemStack stack,
            @Local(argsOnly = true) ItemStackRenderState state) {
            original = LegacyPackItems.model(stack, (Identifier) original);
            if(!ItemCosmetics.modelsActive())return original;
            var calls=customcosmetics$calls.get();
            if(calls.isEmpty()||calls.peek().stack()!=stack)return original;
            // A pack's fallback for this same stack/state must reach the original model, not reselect our override.
            int depth = 0;
            for (var call : calls) if (call.state() == state && call.stack() == stack && ++depth > 1) return original;
            return ItemCosmetics.model(stack, (Identifier) original);
        }
    }
}
