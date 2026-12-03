// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gametest;

import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.compatibility.ClientInput;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.gui.UpdateScreen;
import com.customcosmetics.sync.SyncCommands;
import com.customcosmetics.update.GitHubUpdateCheck;
import com.customcosmetics.update.UpdateChecker;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

final class UpdateNotificationGameTest {
    static void check(ClientGameTestContext context) throws ReflectiveOperationException, CommandSyntaxException {
        var field = UpdateChecker.class.getDeclaredField("check"); field.setAccessible(true);
        Object original = field.get(null);
        var fixture = new GitHubUpdateCheck("1.0.0", com.customcosmetics.client.ClientEdition.installed(), () -> true);
        var start = GitHubUpdateCheck.class.getDeclaredMethod("start", Supplier.class, Executor.class); start.setAccessible(true);
        start.invoke(fixture, (Supplier<Optional<String>>)() -> Optional.of("1.0.1"), (Executor)Runnable::run);
        if (fixture.poll(false, "") != null) throw new AssertionError("Update appeared before a world was ready");
        boolean notification = ConfigManager.syncNotifications;
        String previousSkip = ConfigManager.skippedUpdateVersion;
        boolean nextLaunch = ConfigManager.updateOnNextLaunch;
        var offered = UpdateChecker.class.getDeclaredField("offeredVersion");
        offered.setAccessible(true);
        Object previousOffer = offered.get(null);
        try {
            context.runOnClient(client -> {
                ClientUiAccess.chat(client).clearMessages(true);
                ConfigManager.syncNotifications = false;
                ConfigManager.skippedUpdateVersion = "";
                field.set(null, fixture);
                UpdateChecker.tick(client); UpdateChecker.tick(client);
            });
            context.waitTicks(5);
            context.runOnClient(client -> {
                var messages = net.minecraft.client.gui.components.ChatComponent.class.getDeclaredField("allMessages");
                messages.setAccessible(true);
                int count = 0;
                for (Object line : (java.util.List<?>)messages.get(ClientUiAccess.chat(client))) {
                    var content = (net.minecraft.network.chat.Component)line.getClass().getMethod("content").invoke(line);
                    if (content.getString().startsWith("[csb] Update available:")) {
                        count++;
                        if (!content.getString().equals("[csb] Update available: 1.0.1 (installed: 1.0.0). [View Release] [Update Options]"))
                            throw new AssertionError("Wrong update chat message");
                        content.visit((style,text) -> {
                            if (style.getColor() == null || style.getColor().getValue() != 0xFFA8CA)
                                throw new AssertionError("Update notification is not GUI pink");
                            return Optional.empty();
                        }, content.getStyle());
                    }
                }
                if (count != 1) throw new AssertionError("Expected one real update chat message, got " + count);
            });
            context.takeScreenshot("update-checker-pink-chat-once");
            var commands = new CommandDispatcher<FabricClientCommandSource>();
            context.runOnClient(client -> {
                SyncCommands.register(commands);
                if (commands.execute("customskyblock update", (FabricClientCommandSource) null) != 1)
                    throw new AssertionError("Update Options could not open the available update");
            });
            context.waitTicks(3);
            context.takeScreenshot("update-checker-skip-version");
            context.runOnClient(client -> {
                if (!(ClientUiAccess.screen(client) instanceof UpdateScreen screen))
                    throw new AssertionError("Update Options did not open an update screen");
                var skip = screen.children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast)
                    .filter(widget -> widget.getMessage().getString().equals("Skip This Version")).findFirst().orElseThrow();
                var click = new MouseButtonEvent(skip.getX() + 5, skip.getY() + 5, new MouseButtonInfo(ClientInput.MOUSE_LEFT, 0));
                ConfigManager.updateOnNextLaunch = true;
                if (!screen.mouseClicked(click, false) || ClientUiAccess.screen(client) == screen
                    || !"1.0.1".equals(ConfigManager.skippedUpdateVersion) || ConfigManager.updateOnNextLaunch)
                    throw new AssertionError("Skip did not dismiss and remember the specific release");
                if (commands.execute("customskyblock update", (FabricClientCommandSource) null) != 0)
                    throw new AssertionError("A stale chat option reopened the skipped release");
            });
            ConfigManager.awaitPendingSaves();
            var configPath = com.customcosmetics.config.CosmeticsConfigDir.getCosmeticsConfigDir().resolve("config.json");
            try {
                var settings = com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(configPath))
                    .getAsJsonObject().getAsJsonObject("settings");
                if (!"1.0.1".equals(settings.get("skippedUpdateVersion").getAsString()))
                    throw new AssertionError("The skipped release was not saved to disk");
            } catch (java.io.IOException failure) {
                throw new AssertionError("Could not read saved update settings", failure);
            }
            System.out.println("UPDATE_CHECKER_REAL_CHAT_ONCE_PINK_OK");
            System.out.println("UPDATE_CHECKER_SKIP_VERSION_OK");
        } finally {
            context.runOnClient(client -> {
                field.set(null, original);
                offered.set(null, previousOffer);
                ConfigManager.syncNotifications = notification;
                ConfigManager.skippedUpdateVersion = previousSkip;
                ConfigManager.updateOnNextLaunch = nextLaunch;
                ConfigManager.requestSave();
            });
        }
    }
}
