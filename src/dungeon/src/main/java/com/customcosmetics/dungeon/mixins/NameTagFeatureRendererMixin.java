//~ name_tag_rendering

package com.customcosmetics.dungeon.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import com.customcosmetics.dungeon.module.impl.render.NameTags;
import net.minecraft.client.renderer.feature.NameTagFeatureRenderer;

@Mixin(NameTagFeatureRenderer.class)
public class NameTagFeatureRendererMixin {

    @ModifyArg(
            method = "prepareText",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/Font;prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;"
            ),
            //~ if >=26.3 'index = 4' -> 'index = 3'
            index = 4
    )
    private static boolean csbDungeon$modifyShadow(boolean shadow) {
        return NameTags.INSTANCE.getEnabled() ? NameTags.getShadow() : shadow;
    }

    @ModifyArg(
            method = "prepareText",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/Font;prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;"
            ),
            //~ if >=26.3 'index = 6' -> 'index = 5'
            index = 6
    )
    private static int csbDungeon$modifyBackground(int backgroundColor) {
        return NameTags.INSTANCE.getEnabled() && NameTags.getCustomBg() ? NameTags.getBgColour().getRgb() : backgroundColor;
    }
}
