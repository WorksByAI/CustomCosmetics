package com.customcosmetics.dungeon.mixins;

import com.customcosmetics.dungeon.mixininterfaces.IGuiMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(net.minecraft.client.multiplayer.chat.GuiMessage.class)
public abstract class GuiMessage implements IGuiMessage {
    @Unique
    private int csbDungeon$id;

    @Override
    public int csbDungeon$getId() {
        return csbDungeon$id;
    }

    @Override
    public void csbDungeon$setId(int id) {
        this.csbDungeon$id = id;
    }
}
