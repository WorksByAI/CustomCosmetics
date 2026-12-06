package com.customcosmetics.dungeon.mixins;

import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.CharacterEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.customcosmetics.dungeon.api.events.GuiEvent;
import com.customcosmetics.dungeon.api.events.KeyEvent;
import com.customcosmetics.dungeon.api.input.Keybinds;

@Mixin(KeyboardHandler.class)
public class KeyboardHandlerMixin {
    @Unique Minecraft mc = Minecraft.getInstance();

    @Inject(
            method = "keyPress",
            at = @At("HEAD"),
            cancellable = true
    )
    private void csbDungeon$onKey(long window, int action, net.minecraft.client.input.KeyEvent input, CallbackInfo ci) {
        if (input.input() == Keybinds.KEY_NONE) return;

        if (com.customcosmetics.dungeon.compat.GameAccess.INSTANCE.screen() != null) {
            if (action == 1) {
                if (new GuiEvent.Key.Press(com.customcosmetics.dungeon.compat.GameAccess.INSTANCE.screen(), input.input()).post()) ci.cancel();
            } else if (action == 0) {
                if (new GuiEvent.Key.Release(com.customcosmetics.dungeon.compat.GameAccess.INSTANCE.screen(), input.input()).post()) ci.cancel();
            }
            return;
        }
        if (action == 1) {
            if (new KeyEvent.Press(input.input(), input.scancode(), input.modifiers()).post()) ci.cancel();
        } else if (action == 0) {
            if (new KeyEvent.Release(input.input(), input.scancode(), input.modifiers()).post()) ci.cancel();
        }
    }

    @Inject(
            method = "charTyped",
            at = @At("HEAD"),
            cancellable = true
    )
    public void csbDungeon$onKeyPressed(long window, CharacterEvent characterEvent, CallbackInfo ci) {
        if (com.customcosmetics.dungeon.compat.GameAccess.INSTANCE.screen() == null || !characterEvent.isAllowedChatCharacter()) return;
        if (new GuiEvent.Char(com.customcosmetics.dungeon.compat.GameAccess.INSTANCE.screen(), (char) characterEvent.codepoint()).post()) ci.cancel();
    }
}
