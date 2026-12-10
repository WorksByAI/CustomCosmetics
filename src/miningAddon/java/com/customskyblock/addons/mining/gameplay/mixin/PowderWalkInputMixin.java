// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay.mixin;

import com.customskyblock.addons.mining.gameplay.PowderAutoWalk;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(KeyboardInput.class)
public abstract class PowderWalkInputMixin implements PowderAutoWalk.ViewYaw {
    @Shadow @Final
    private Options options;

    @Unique
    private final PowderAutoWalk csb_gameplay$walk = new PowderAutoWalk();

    @Redirect(method = "tick", at = @At(value = "INVOKE", ordinal = 0,
        target = "Lnet/minecraft/client/KeyMapping;isDown()Z"))
    private boolean csb_gameplay$holdForward(KeyMapping forward) {
        boolean held = forward.isDown();
        boolean manual = held || options.keyDown.isDown() || options.keyLeft.isDown() || options.keyRight.isDown()
            || options.keyJump.isDown();
        return csb_gameplay$walk.shouldHoldForward(Minecraft.getInstance(), manual) || held;
    }

    @Redirect(method = "tick", at = @At(value = "INVOKE", ordinal = 4,
        target = "Lnet/minecraft/client/KeyMapping;isDown()Z"))
    private boolean csb_gameplay$holdJump(KeyMapping jump) {
        return jump.isDown() || csb_gameplay$walk.shouldJump();
    }

    @Redirect(method = "tick", at = @At(value = "INVOKE", ordinal = 5,
        target = "Lnet/minecraft/client/KeyMapping;isDown()Z"))
    private boolean csb_gameplay$holdSneak(KeyMapping sneak) {
        return sneak.isDown() || csb_gameplay$walk.shouldSneak();
    }

    @Override
    public float csb_gameplay$walkViewYaw(float fallback, float partialTick) {
        return csb_gameplay$walk.viewYaw(fallback, partialTick);
    }

    @Override
    public void csb_gameplay$manualLook() {
        csb_gameplay$walk.manualLook();
    }

    @Override
    public BlockPos csb_gameplay$forwardObstruction() {
        return csb_gameplay$walk.forwardObstruction();
    }
}
