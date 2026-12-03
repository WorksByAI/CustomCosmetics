// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.update;

import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.client.ClientEdition;
import com.customcosmetics.client.CustomCosmeticsClient;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.gui.UiText;
import com.customcosmetics.gui.UpdateScreen;
import com.customcosmetics.sync.RemoteAccess;
import com.customcosmetics.utils.MessageUtils;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** One startup offer, with downloads only after the player opts in. */
public final class UpdateChecker {
    private static GitHubUpdateCheck check;
    private static boolean automatic;
    private static String offeredVersion;
    private UpdateChecker() {}
    public static void init() {
        if (check != null) return;
        String installed = FabricLoader.getInstance().getModContainer("customcosmetics").orElseThrow()
            .getMetadata().getVersion().getFriendlyString();
        automatic = ConfigManager.updateOnNextLaunch;
        check = new GitHubUpdateCheck(installed, ClientEdition.installed(), () -> ConfigManager.updateCheckEnabled);
        if (RemoteAccess.online()) check.start();
    }
    public static void tick(Minecraft client) {
        if (check == null || !ConfigManager.updateCheckEnabled || !RemoteAccess.online()) return;
        if(check.settled())return;
        check.start();
        var screen=ClientUiAccess.screen(client);
        boolean title=screen instanceof net.minecraft.client.gui.screens.TitleScreen;
        String latest = check.poll(title || client.level != null && client.player != null, ConfigManager.skippedUpdateVersion);
        if(latest!=null){
            offeredVersion = latest;
            if(title||automatic)ClientUiAccess.setScreen(client,new UpdateScreen(screen,check.installed(),latest,automatic));
            else ClientUiAccess.chat(client).addClientSystemMessage(message(check.installed(),latest));
        }
    }

    public static int openOptions() {
        String version = offeredVersion;
        if (check == null || version == null || version.equals(ConfigManager.skippedUpdateVersion)
            || !ConfigManager.updateCheckEnabled || !RemoteAccess.online()) return 0;
        String installed = check.installed();
        CustomCosmeticsClient.requestScreen(() -> new UpdateScreen(null, installed, version, false));
        return 1;
    }

    public static MutableComponent message(String installed, String latest) {
        var link = Component.literal("[View Release]").withStyle(style -> style.withUnderlined(true)
            .withClickEvent(new ClickEvent.OpenUrl(GitHubUpdateCheck.RELEASE_PAGE)));
        var options = Component.literal("[" + UiText.tr("Update Options") + "]").withStyle(style -> style.withUnderlined(true)
            .withClickEvent(new ClickEvent.RunCommand("/customskyblock update")));
        return MessageUtils.createMessageWithPrefix(Component.literal("Update available: " + latest
            + " (installed: " + installed + "). ").append(link).append(" ").append(options));
    }
}
