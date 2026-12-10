// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientUiAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

final class PowderMouse {
    private static LocalPlayer owner;

    private PowderMouse() {}

    static void tick(Minecraft client, boolean active) {
        if (owner != client.player) {
            owner = null;
        }
        if (active && client.player != null) {
            if (ClientUiAccess.screen(client) == null && client.mouseHandler.isMouseGrabbed()) {
                client.mouseHandler.releaseMouse();
                owner = client.player;
            }
        } else if (owner != null) {
            if (ClientUiAccess.screen(client) != null) {
                owner = null;
            } else if (client.isWindowActive()) {
                client.mouseHandler.grabMouse();
                owner = null;
            }
        }
    }
}
