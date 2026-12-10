// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay.mixin;

import com.customskyblock.addons.mining.gameplay.Xray;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RenderSectionRegion.class)
public class RenderSectionRegionMixin {
   private static boolean csb_gameplay$reported = false;

   @Inject(method = "getBlockState", at = @At("RETURN"), cancellable = true, require = 0)
   private void csb_gameplay$xrayCull(BlockPos pos, CallbackInfoReturnable<BlockState> cir) {
      BlockState st = (BlockState)cir.getReturnValue();
      if (st != null && !st.isAir()) {
         if (!csb_gameplay$reported) {
            csb_gameplay$reported = true;
            Xray.markHook("vanilla");
         }

         BlockState rep = Xray.replacement(st, pos.getX(), pos.getY(), pos.getZ());
         if (rep != null) {
            cir.setReturnValue(rep);
         }
      }
   }
}
