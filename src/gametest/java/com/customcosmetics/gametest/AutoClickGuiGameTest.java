// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gametest;

import com.customcosmetics.compatibility.ClientInput;
import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.gameplay.AutoClick;
import com.customcosmetics.features.gameplay.GameplayModule;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;

import java.util.Set;

public final class AutoClickGuiGameTest implements FabricClientGameTest {
    // ContainerInput.PICKUP uses 0 for left and 1 for right on both platforms.
    private static final int LEFT_PICKUP = 0, RIGHT_PICKUP = 1;

    @Override public void runTest(ClientGameTestContext context) {
        context.runOnClient(client -> {
            ConfigManager.offlineMode = true;
            ConfigManager.syncEnabled = false;
        });
        try (var world = context.worldBuilder().create()) {
            var cursor = context.computeOnClient(client -> {
                var screen = new ClickTestContainer(client.player.getInventory());
                client.player.containerMenu = screen.getMenu();
                ClientUiAccess.setScreen(client, screen);
                var window = client.getWindow();
                return new double[]{screen.slotX() * window.getScreenWidth() / (double) window.getGuiScaledWidth(),
                    screen.slotY() * window.getScreenHeight() / (double) window.getGuiScaledHeight()};
            });
            context.getInput().setCursorPos(cursor[0], cursor[1]);
            context.waitTicks(2);
            context.runOnClient(client -> checkClicks(client, false));
            context.getInput().holdShift();
            try {
                context.waitTicks(1);
                context.runOnClient(client -> checkClicks(client, true));
            } finally {
                context.getInput().releaseShift();
                context.runOnClient(client -> {
                    ClientUiAccess.setScreen(client, null);
                    client.player.containerMenu = client.player.inventoryMenu;
                });
            }
        } catch (ReflectiveOperationException error) {
            throw new AssertionError("Could not test Auto Click container ticks", error);
        }
        System.out.println("CSB_AUTO_CLICK_CONTAINER_OK");
    }

    private static void checkClicks(Minecraft client, boolean shift) throws ReflectiveOperationException {
        var screen = (ClickTestContainer) ClientUiAccess.screen(client);
        if (client.hasShiftDown() != shift) throw new AssertionError("Unexpected Shift state in click test");
        screen.clicks = 0;
        screen.expected = shift ? ContainerInput.QUICK_MOVE : ContainerInput.PICKUP;
        var tick = AutoClick.class.getDeclaredMethod("tickGui", Minecraft.class, AbstractContainerScreen.class);
        tick.setAccessible(true);
        var left = AutoClick.key(true);
        var right = AutoClick.key(false);
        var formerLeft = KeyMappingHelper.getBoundKeyOf(left);
        var formerRight = KeyMappingHelper.getBoundKeyOf(right);
        var leftBind = InputConstants.getKey("key.keyboard.c");
        var rightBind = InputConstants.Type.MOUSE.getOrCreate(ClientInput.MOUSE_RIGHT);
        long window = client.getWindow().handle();
        try {
            ConfigManager.gameplayPanelConfirmed = true;
            ConfigManager.gameplayModules = Set.of(GameplayModule.AUTO_CLICKER.name());
            ConfigManager.autoClickerLeft = ConfigManager.autoClickerRight = true;
            ConfigManager.autoClickerLeftCps = ConfigManager.autoClickerRightCps = 20;
            left.setKey(leftBind);
            right.setKey(rightBind);
            if (ConfigManager.autoClickerClickInGui) throw new AssertionError("Click in GUI is enabled by default");
            AutoClick.guiInput(window, InputConstants.PRESS, leftBind);
            for (int i = 0; i < 3; i++) tick.invoke(null, client, screen);
            if (screen.clicks != 0) throw new AssertionError("Auto Click repeated with Click in GUI disabled");

            ConfigManager.autoClickerClickInGui = true;
            AutoClick.guiInput(window, InputConstants.PRESS, leftBind);
            for (int i = 0; i < 3; i++) tick.invoke(null, client, screen);
            int held = screen.clicks;
            if (held < 2 || screen.button != LEFT_PICKUP) {
                var clientWindow = client.getWindow();
                throw new AssertionError("Auto Click did not repeat container left clicks (count=" + held
                    + ", button=" + screen.button + ", focused=" + client.isWindowActive() + ", cursor=" + client.mouseHandler.getScaledXPos(clientWindow)
                    + "," + client.mouseHandler.getScaledYPos(clientWindow) + ", slot=" + screen.slotX() + "," + screen.slotY() + ")");
            }
            AutoClick.guiInput(window, InputConstants.RELEASE, leftBind);
            for (int i = 0; i < 3; i++) tick.invoke(null, client, screen);
            if (screen.clicks != held) throw new AssertionError("Auto Click continued after release");

            AutoClick.mouse(window, ClientInput.MOUSE_RIGHT, InputConstants.PRESS);
            for (int i = 0; i < 3; i++) tick.invoke(null, client, screen);
            if (screen.clicks < held + 2 || screen.button != RIGHT_PICKUP) {
                throw new AssertionError("Auto Click did not repeat container right clicks");
            }
            AutoClick.mouse(window, ClientInput.MOUSE_RIGHT, InputConstants.RELEASE);
        } finally {
            ConfigManager.resetSettings("autoClicker*");
            left.setKey(formerLeft);
            right.setKey(formerRight);
        }
    }

    private static final class ClickTestContainer extends ContainerScreen {
        int clicks;
        int button;
        ContainerInput expected;

        ClickTestContainer(Inventory inventory) {
            super(ChestMenu.oneRow(37, inventory), inventory, Component.literal("Auto Click Test"));
        }

        int slotX() { return leftPos + getMenu().getSlot(0).x + 8; }
        int slotY() { return topPos + getMenu().getSlot(0).y + 8; }

        @Override protected void slotClicked(Slot slot, int slotIndex, int button, ContainerInput input) {
            if (slotIndex != 0 || input != expected) {
                throw new AssertionError("Unexpected container click on " + slotIndex + " with " + input + ", expected " + expected);
            }
            clicks++;
            this.button = button;
        }
    }
}
