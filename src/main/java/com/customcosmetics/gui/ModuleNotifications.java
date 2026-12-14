// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.utils.MessageUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class ModuleNotifications {
    private ModuleNotifications() {}

    public static void show(String module, boolean enabled) {
        show(module, enabled ? "Enabled" : "Disabled", enabled);
    }

    public static void showGameplay(String module, boolean enabled) {
        var client = Minecraft.getInstance();
        if (client == null) return;
        client.execute(() -> GameplayToggleToast.show(client, module, enabled));
    }

    public static void showAll(boolean enabled) {
        show("Module Manager", enabled ? "All modules enabled" : "All modules disabled", enabled);
    }

    private static void show(String title, String message, boolean enabled) {
        var client = Minecraft.getInstance();
        if (client == null) return;
        var heading = Component.literal(UiText.display(title, false));
        ClientUiAccess.chat(client).addClientSystemMessage(MessageUtils.createMessageWithPrefix(heading)
            .append(": ").append(Component.literal(UiText.display(message, false) + ".").withColor(enabled ? 0x55FF55 : 0xFF7777)));
    }
}
