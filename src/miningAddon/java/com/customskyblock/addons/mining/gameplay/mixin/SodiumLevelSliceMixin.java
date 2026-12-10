// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay.mixin;

import com.customskyblock.addons.mining.gameplay.Xray;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.world.LevelSlice")
public class SodiumLevelSliceMixin {
   private static boolean csb_gameplay$reported = false;

   @Inject(
      method = "getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;",
      at = @At("RETURN"),
      cancellable = true,
      require = 0
   )
   private void csb_gameplay$xrayByPos(BlockPos pos, CallbackInfoReturnable<BlockState> cir) {
      BlockState st = (BlockState)cir.getReturnValue();
      if (st != null && !st.isAir()) {
         csb_gameplay$report();
         BlockState rep = Xray.replacement(st, pos.getX(), pos.getY(), pos.getZ());
         if (rep != null) {
            cir.setReturnValue(rep);
         }
      }
   }

   @Inject(method = "getBlockState(III)Lnet/minecraft/world/level/block/state/BlockState;", at = @At("RETURN"), cancellable = true, require = 0)
   private void csb_gameplay$xrayByXYZ(int x, int y, int z, CallbackInfoReturnable<BlockState> cir) {
      BlockState st = (BlockState)cir.getReturnValue();
      if (st != null && !st.isAir()) {
         csb_gameplay$report();
         BlockState rep = Xray.replacement(st, x, y, z);
         if (rep != null) {
            cir.setReturnValue(rep);
         }
      }
   }

   private static void csb_gameplay$report() {
      if (!csb_gameplay$reported) {
         csb_gameplay$reported = true;
         Xray.markHook("sodium");
      }
   }
}
