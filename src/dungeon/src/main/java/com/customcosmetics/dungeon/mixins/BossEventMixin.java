package com.customcosmetics.dungeon.mixins;

import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.BossEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.customcosmetics.dungeon.api.events.BossBarEvent;
import com.customcosmetics.dungeon.mixins.accessors.LerpingBossEventAccessor;
import com.customcosmetics.dungeon.utils.StringUtils;

@Mixin(BossEvent.class)
public abstract class BossEventMixin {
    @Inject(method = "setName", at = @At("TAIL"))
    private void onSetName(Component name, CallbackInfo ci) {
        if ((Object) this instanceof LerpingBossEvent bossEvent) {
            String message = StringUtils.INSTANCE.getFormattedString(name);
            float progress = ((LerpingBossEventAccessor) bossEvent).getTargetPercent();
            new BossBarEvent.Update(message, StringUtils.INSTANCE.getNoControlCodes(message), name, progress).post();
        }
    }
}
