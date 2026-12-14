// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientUiAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

final class AddonMouse {
    private static LocalPlayer owner;

    private AddonMouse() {}

    static void tick(Minecraft client) {
        var cfg = AddonConfig.INSTANCE;
        boolean active = client.player != null && client.player.isAlive()
            && (cfg.ungrabMouse || (cfg.powderNuker && cfg.powderUngrabMouse));
        boolean inWorldView = ClientUiAccess.screen(client) == null && !ClientUiAccess.hasOverlay(client);
        if (owner != client.player) {
            owner = null;
        }
        if (active) {
            if (inWorldView && client.mouseHandler.isMouseGrabbed()) {
                client.mouseHandler.releaseMouse();
                owner = client.player;
            }
        } else if (owner != null) {
            if (!inWorldView) {
                owner = null;
            } else if (client.isWindowActive()) {
                client.mouseHandler.grabMouse();
                owner = null;
            }
        }
    }
}
