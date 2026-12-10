// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay.mixin;

import com.customskyblock.addons.mining.gameplay.CrystalMiner;
import com.customskyblock.addons.mining.gameplay.PowderAutoWalk;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
public class LocalPlayerViewMixin {
   @Inject(method = "getViewYRot(F)F", at = @At("RETURN"), cancellable = true)
   private void csb_gameplay$smoothViewYaw(float partialTick, CallbackInfoReturnable<Float> cir) {
      LocalPlayer player = (LocalPlayer)(Object)this;
      if (!player.isPassenger()) {
         float original = cir.getReturnValueF();
         float yaw = CrystalMiner.viewSmoothingActive() || !(player.input instanceof PowderAutoWalk.ViewYaw walking)
            ? CrystalMiner.smoothYaw(original, partialTick) : walking.csb_gameplay$walkViewYaw(original, partialTick);
         cir.setReturnValue(yaw);
      }
   }

   @Inject(method = "getViewXRot(F)F", at = @At("RETURN"), cancellable = true)
   private void csb_gameplay$smoothViewPitch(float partialTick, CallbackInfoReturnable<Float> cir) {
      if (!((LocalPlayer)(Object)this).isPassenger()) {
         Float original = (Float)cir.getReturnValue();
         if (original != null) {
            cir.setReturnValue(CrystalMiner.smoothPitch(original, partialTick));
         }
      }
   }
}
