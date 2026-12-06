package com.customcosmetics.dungeon.mixins;

import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import com.customcosmetics.dungeon.mixininterfaces.IGuiMessage;

// https://github.com/MeteorDevelopment/meteor-client/blob/master/src/main/java/meteordevelopment/meteorclient/mixin/ChatHudLineVisibleMixin.java

@Mixin(GuiMessage.Line.class)
public abstract class GuiMessageLineMixin implements IGuiMessage {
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
