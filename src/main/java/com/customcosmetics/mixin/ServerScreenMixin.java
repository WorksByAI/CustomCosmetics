// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.mixin;

import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.config.ConfigManager;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.dialog.DialogScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.gui.screens.options.controls.ControlsScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Set;

@Mixin(ClientPacketListener.class)
abstract class ServerScreenMixin {
    @Unique
    private static final Set<Class<? extends Screen>> csb$restorableScreens = Set.of(
            PauseScreen.class, OptionsScreen.class, SoundOptionsScreen.class, VideoSettingsScreen.class,
            LanguageSelectScreen.class, AccessibilityOptionsScreen.class, ControlsScreen.class,
            PackSelectionScreen.class, SocialInteractionsScreen.class);

    @WrapWithCondition(method = "handleContainerClose", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;clientSideCloseContainer()V"))
    private boolean csb$allowServerClose(LocalPlayer player) {
        if (!ConfigManager.preventClosingScreens) return true;
        Screen screen = ClientUiAccess.screen(Minecraft.getInstance());
        if (screen == null || screen instanceof MenuAccess<?> || screen instanceof DialogScreen<?>
                || screen instanceof AbstractSignEditScreen || screen instanceof BookViewScreen
                || screen instanceof BookEditScreen) return true;

        // The server has closed the menu underneath the local screen.
        player.containerMenu = player.inventoryMenu;
        return false;
    }

    @WrapOperation(method = "handleOpenScreen", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/MenuScreens;create(Lnet/minecraft/world/inventory/MenuType;Lnet/minecraft/client/Minecraft;ILnet/minecraft/network/chat/Component;)V"))
    private void csb$openServerMenu(MenuType<?> type, Minecraft client, int id, Component title,
                                    Operation<Void> original) {
        Screen previous = ConfigManager.preventClosingScreens ? ClientUiAccess.screen(client) : null;
        original.call(type, client, id, title);
        if (previous == null || !csb$restorableScreens.contains(previous.getClass())) return;

        Screen opened = ClientUiAccess.screen(client);
        if (opened != previous && opened instanceof AbstractContainerScreen<?> && opened.shouldCloseOnEsc()) {
            // Close through the menu so its container ID is acknowledged to the server.
            opened.onClose();
            if (ClientUiAccess.screen(client) == null) ClientUiAccess.setScreen(client, previous);
        }
    }
}
