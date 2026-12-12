// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.gameplay.mixin;

import com.customskyblock.addons.mining.gameplay.MiningProgress;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public abstract class MiningProgressMixin {
    @Inject(method = "destroyBlockProgress", at = @At("TAIL"))
    private void csb$rememberMiningProgress(int breaker, BlockPos pos, int stage, CallbackInfo callback) {
        MiningProgress.crack((ClientLevel) (Object) this, breaker, pos, stage);
    }
}
