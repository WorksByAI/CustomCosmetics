// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.gameplay.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Minecraft.class)
public interface FishingClientInputAccessor {
    @Invoker("pick")
    void csb$fishingPick(float tickDelta);

    @Accessor("rightClickDelay")
    int csb$fishingRightClickDelay();
}
