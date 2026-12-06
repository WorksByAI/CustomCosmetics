package com.customcosmetics.dungeon.mixins;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import com.customcosmetics.dungeon.utils.render.EntityOverlayState;

@Mixin(LivingEntityRenderState.class)
public class LivingEntityRenderStateMixin implements EntityOverlayState {
    @Unique private int csbDungeon$overlayColour;
    @Unique private boolean csbDungeon$overlayDepth;

    @Override
    public int csbDungeon$getOverlayColour() {
        return csbDungeon$overlayColour;
    }

    @Override
    public boolean csbDungeon$getOverlayDepth() {
        return csbDungeon$overlayDepth;
    }

    @Override
    public void csbDungeon$setOverlay(int colour, boolean depth) {
        csbDungeon$overlayColour = colour;
        csbDungeon$overlayDepth = depth;
    }
}
