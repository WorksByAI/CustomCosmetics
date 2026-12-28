// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gametest;

import com.customcosmetics.client.ClientEdition;
import com.customcosmetics.compatibility.ClientInput;
import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.compatibility.UiFontAccess;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.nickname.NickHider;
import com.customcosmetics.features.text.TextReplacements;
import com.customcosmetics.gui.CosmeticsScreen;
import com.customcosmetics.gui.PinkUi;
import com.customcosmetics.gui.UiFonts;
import com.customcosmetics.sync.SyncCommands;
import com.customcosmetics.utils.NickRenderUtils;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

public final class LegitEditionGameTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext context) {
        context.runOnClient(client -> {
            ConfigManager.offlineMode = true;
            verify(ClientEdition.installed() == ClientEdition.LEGIT, "Wrong test edition");
            verify(ClientEdition.reportedVersion().endsWith("-legit"), "Legit did not report its edition");
            verify(!FabricLoader.getInstance().isModLoaded("customskyblock-dungeon"), "Legit loaded dungeon modules");
            ConfigManager.gameplayPanelConfirmed = true;
            ConfigManager.gameplayModules = java.util.Set.of("AUTO_CLICKER");
            ClientUiAccess.setScreen(client, new CosmeticsScreen(null, CosmeticsScreen.Page.MAIN));
            var screen = ClientUiAccess.screen(client);
            verify(screen.getTitle().getString().equals("CustomSkyBlock"), "Wrong settings title");
            verify(screen.children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast)
                .noneMatch(widget -> widget.getMessage().getString().equals("Cheating")), "Cheating button visible with an old config");
            var dispatcher = new CommandDispatcher<FabricClientCommandSource>();
            SyncCommands.register(dispatcher);
            var root = dispatcher.getRoot().getChild("customskyblock");
            for (String name : new String[]{"cheating", "autoclick", "ac", "autoclicker", "leap"}) {
                verify(root.getChild(name) == null, "Legit registered " + name);
            }
            verify(root.getChild("waypoint") != null && root.getChild("shortcuts") != null, "Missing QOL commands");
            for (String alias : new String[]{"customskyblock", "csb"}) {
                try { verify(dispatcher.execute(alias, (FabricClientCommandSource) null) == 1, "Missing settings command " + alias); }
                catch (CommandSyntaxException error) { throw new AssertionError(error); }
            }
        });
        try (var world = context.worldBuilder().create()) {
            context.waitTicks(6);
            context.runOnClient(client -> {
                ClientUiAccess.setScreen(client, new CosmeticsScreen(null, CosmeticsScreen.Page.ZOOM));
                verify(ClientUiAccess.screen(client).children().stream().filter(AbstractWidget.class::isInstance)
                    .map(AbstractWidget.class::cast).anyMatch(widget -> widget.getMessage().getString().equals("Zoom")),
                    "Missing QOL controls");
                ClientUiAccess.setScreen(client, new CosmeticsScreen(null, CosmeticsScreen.Page.NICK_HIDER));
                verify(ClientUiAccess.screen(client).children().stream().filter(AbstractWidget.class::isInstance)
                    .map(AbstractWidget.class::cast).anyMatch(widget -> widget.getMessage().getString().equals("Hide My Name")),
                    "Missing Nick Hider controls");
                String account = client.player.getGameProfile().name();
                ConfigManager.nickHiderSelf = true;
                NickHider.changed(client);
                verify(TextReplacements.apply("Profile: " + account).equals("Profile: Player-1"), "Self alias was not applied");
                ConfigManager.nickTweaksEnabled = true;
                ConfigManager.nickTweaksNickChanger = "ChangerName";
                var field = (PinkUi.Field) button(ClientUiAccess.screen(client), "My Alias");
                field.setValue("Local Alias");
                var nametag = Component.literal(account);
                verify(TextReplacements.apply("Profile: " + account).equals("Profile: Local Alias"), "Custom self alias was not applied");
                verify(NickRenderUtils.handleFormattedText(nametag).getString().equals(account),
                    "Nick Changer rewrote the nametag before Nick Hider could apply");
                field.setValue("&6Time&#FF66BBDeo");
                var renderedAlias = new StringBuilder();
                var colors = new java.util.ArrayList<Integer>();
                nametag.getVisualOrderText().accept((index, style, codePoint) -> {
                    renderedAlias.appendCodePoint(codePoint);
                    colors.add(style.getColor().getValue());
                    return true;
                });
                verify(renderedAlias.toString().equals("TimeDeo") && colors.equals(java.util.List.of(
                    0xFFAA00, 0xFFAA00, 0xFFAA00, 0xFFAA00, 0xFF66BB, 0xFF66BB, 0xFF66BB)),
                    "Self alias formatting was visible as text or used incorrect colors");
                verify(client.font.width(account) == client.font.width(nametag.getVisualOrderText()),
                    "The raw and styled self alias widths differ");
                field.setValue("");
                verify(TextReplacements.apply(account).equals("Player-1"), "Clearing the field did not restore the automatic alias");
                ConfigManager.nickHiderSelf = false;
                NickHider.changed(client);
                verify(TextReplacements.apply(account).equals(account), "Disabling Nick Hider left its alias active");
                verify(NickRenderUtils.handleFormattedText(nametag).getString().equals("ChangerName"),
                    "Disabling Nick Hider did not restore the Nick Changer name");
                ConfigManager.nickTweaksEnabled = false;
                NickRenderUtils.invalidateLocalTargetsCache();
                ClientUiAccess.setScreen(client, null);
            });
            context.runOnClient(client -> {
                ConfigManager.itemCooldownDisplay = "text";
                ClientUiAccess.setScreen(client, new CosmeticsScreen(null, CosmeticsScreen.Page.ITEM_COOLDOWN));
                var screen = ClientUiAccess.screen(client);
                button(screen, "Item Cooldown");
                button(screen, "Ready Indicator");
                button(screen, "Display Mode: Text Only  ▾");
            });
            context.waitTicks(10);
            context.runOnClient(client -> {
                var screen = ClientUiAccess.screen(client);
                var dropdown = button(screen, "Display Mode: Text Only  ▾");
                dropdown.keyPressed(new net.minecraft.client.input.KeyEvent(ClientInput.ENTER, 0, 0));
                dropdown.keyPressed(new net.minecraft.client.input.KeyEvent(ClientInput.UP, 0, 0));
                dropdown.keyPressed(new net.minecraft.client.input.KeyEvent(ClientInput.ENTER, 0, 0));
                verify("background".equals(ConfigManager.itemCooldownDisplay), "Display mode did not switch to background only");
            });
            verifyModuleReset(context);
            verifyVanillaFix(context);
            verifyHudPositionEditor(context);
            verifyFontCoverage(context);
        }
        System.out.println("CSB_LEGIT_EDITION_OK");
    }

    private static void verifyHudPositionEditor(ClientGameTestContext context) {
        var itemName = com.customcosmetics.features.hud.HudLayout.Element.ITEM_NAME;
        context.runOnClient(client -> {
            ConfigManager.hudLayoutEnabled = false;
            ConfigManager.hudLayoutGrid = true;
            ConfigManager.hudLayout.clear();
            ClientUiAccess.setScreen(client, new CosmeticsScreen(null, CosmeticsScreen.Page.HUD_LAYOUT));
        });
        context.waitTicks(8);
        context.runOnClient(client -> {
            var parent = ClientUiAccess.screen(client);
            verify(parent.children().stream().noneMatch(item -> item instanceof AbstractWidget widget
                && widget.getMessage().getString().equals("Reset HUD Element")), "Fine adjustments should start collapsed");
            clickButton(parent, "Fine adjustments");
            verify(button(parent, "Reset HUD Element").active, "Fine adjustments did not open");
            clickButton(parent, "Fine adjustments");
            clickButton(parent, "Edit HUD Positions");
            var editor = ClientUiAccess.screen(client);
            verify(editor != parent && ConfigManager.hudLayoutEnabled, "HUD position editor did not open");
            int x = client.getWindow().getGuiScaledWidth() / 2;
            int y = client.getWindow().getGuiScaledHeight() - 47;
            var left = new MouseButtonInfo(ClientInput.MOUSE_LEFT, 0);
            var start = new MouseButtonEvent(x, y, left);
            var end = new MouseButtonEvent(x + 53, y - 32, left);
            editor.mouseClicked(start, false);
            verify(editor.mouseDragged(end, 53, -32), "HUD item-name drag was not accepted");
            editor.mouseReleased(end);
            var options = com.customcosmetics.features.hud.HudLayout.options(itemName);
            // The editor snaps the absolute label origin, not the mouse delta.
            var font = com.customcosmetics.gui.UiFonts.get(client.font);
            int originX = x - Math.max(58, font.width(com.customcosmetics.gui.UiText.tr(itemName.label)) + 12) / 2;
            int originY = client.getWindow().getGuiScaledHeight() - 53;
            int snappedX = Math.round((originX + 53) / 5f) * 5;
            int snappedY = Math.round((originY - 32) / 5f) * 5;
            verify(options.x() == snappedX - originX && options.y() == snappedY - originY, "Item-name offset did not snap to the 5 px grid");
            com.customcosmetics.features.hud.HudLayout.set(itemName,
                new com.customcosmetics.features.hud.HudLayout.Options(false, 1, 1, 0, 0));
            // A press on empty space can start a selection rectangle.
            editor.mouseClicked(start, false);
            editor.mouseDragged(end, 53, -32);
            editor.mouseReleased(end);
            var hidden = com.customcosmetics.features.hud.HudLayout.options(itemName);
            verify(!hidden.visible() && hidden.x() == 0 && hidden.y() == 0, "A hidden HUD retained its drag handle");
            com.customcosmetics.features.hud.HudLayout.set(itemName, options);
            clickButton(editor, "Done");
            verify(ClientUiAccess.screen(client) == parent, "HUD editor did not return to HUD Manager");
            verify(com.customcosmetics.features.hud.HudLayout.options(itemName).equals(options), "HUD offset was lost on exit");
            ClientUiAccess.setScreen(client, editor);
        });
        context.waitTicks(5);
        context.takeScreenshot("hud-manager-position-editor");
        context.runOnClient(client -> ClientUiAccess.setScreen(client, null));
        System.out.println("HUD_MANAGER_POSITION_EDITOR_OK");
    }

    private static void verifyVanillaFix(ClientGameTestContext context) {
        context.runOnClient(client -> {
            ClientUiAccess.setScreen(client, new CosmeticsScreen(null, CosmeticsScreen.Page.EXPERIMENTAL));
            button(ClientUiAccess.screen(client), "Vanilla Fixes");
        });
        context.waitTicks(10);
        context.runOnClient(client -> clickButton(ClientUiAccess.screen(client), "Vanilla Fixes"));
        context.waitTicks(10);
        context.runOnClient(client -> {
            var screen = ClientUiAccess.screen(client);
            for (String label : new String[]{"Command Tooltips", "Fast Ping", "Hit Color", "HUD Manager",
                    "Inventory Blur", "Long Sign Text", "2D Drop", "Optifine Skies", "Prevent Closing Screens", "Snaplook", "Windowed Fullscreen", "Zoom"}) button(screen, label);
            clickButton(screen, "Hit Color");
            verify(ConfigManager.hitOpacity == .73f, "Vanilla Fix entry changed a saved setting");
            button(screen, "Reset Settings");
        });
        context.waitTicks(10);
        context.runOnClient(client -> {
            var screen = ClientUiAccess.screen(client);
            clickButton(screen, "Back to Vanilla Fixes");
            button(screen, "Long Sign Text");
            ConfigManager.uiFontCoverage = "all";
            ClientUiAccess.setScreen(client, new CosmeticsScreen(null, CosmeticsScreen.Page.FONTS));
        });
        context.waitTicks(10);
        context.runOnClient(client -> {
            var dropdown = button(ClientUiAccess.screen(client), "Character Scope: All Characters  ▾");
            dropdown.keyPressed(new net.minecraft.client.input.KeyEvent(ClientInput.ENTER, 0, 0));
            dropdown.keyPressed(new net.minecraft.client.input.KeyEvent(ClientInput.DOWN, 0, 0));
            dropdown.keyPressed(new net.minecraft.client.input.KeyEvent(ClientInput.ENTER, 0, 0));
            verify("chinese".equals(ConfigManager.uiFontCoverage), "Character Scope did not switch to Chinese Only");
            ClientUiAccess.setScreen(client, null);
        });
    }

    private static void verifyFontCoverage(ClientGameTestContext context) {
        String windows = System.getenv("WINDIR");
        if (windows == null) return;
        Path font = Path.of(windows, "Fonts", "msyh.ttc");
        if (!Files.isRegularFile(font)) return;
        var loaded = new CompletableFuture<Boolean>();
        context.runOnClient(client -> {
            ConfigManager.useFontInGame = false;
            UiFonts.clear();
            ConfigManager.uiFontCoverage = "chinese";
            UiFonts.load(client, font, new UiFonts.Style(12, 2, 3, 0, 1), loaded::complete);
        });
        context.waitFor(client -> loaded.isDone(), 100);
        context.runOnClient(client -> {
            try {
                verify(loaded.getNow(false), "Could not load the CJK font fixture");
                String english = "English 123";
                String mixed = english + " 中文";
                int englishWidth = client.font.width(english);
                int mixedWidth = client.font.width(mixed);
                var uiFont = UiFonts.get(client.font);
                verify(uiFont.width(english) == englishWidth, "Chinese Only changed the GUI width of English text");
                int localWidth = uiFont.width(mixed);
                verify(localWidth != mixedWidth, "Chinese Only did not use the CJK font in mixed GUI text");
                int wrapWidth = Math.min(mixedWidth, localWidth);
                var mixedText = Component.literal(mixed);
                int vanillaLines = client.font.split(mixedText, wrapWidth).size();
                int localLines = uiFont.split(mixedText, wrapWidth).size();
                verify(vanillaLines != localLines, "Mixed GUI text wrapped using the wrong font metrics");
                var boldEnglish = Component.literal(english).withStyle(net.minecraft.ChatFormatting.BOLD);
                verify(uiFont.width(boldEnglish) == client.font.width(boldEnglish), "Chinese Only changed bold English");
                ConfigManager.useFontInGame = true;
                var fallback = ((UiFontAccess) (Object) client.font).customcosmetics$provider().glyphs(FontDescription.DEFAULT);
                var local = UiFonts.gameSource(FontDescription.DEFAULT, fallback);
                verify(local.getGlyph('A') == fallback.getGlyph('A'), "English did not use the vanilla game glyph");
                verify(local.getGlyph('中') != fallback.getGlyph('中'), "Chinese did not use the selected game glyph");
                verify(client.font.width(english) == englishWidth && client.font.width(mixed) == uiFont.width(mixed),
                    "Global font metrics did not match the GUI font");
                verify(client.font.split(mixedText, wrapWidth).size() == localLines, "Global wrap ignored the font scope");
                ConfigManager.uiFontCoverage = "custom";
                ConfigManager.uiFontCharacters = "文";
                verify(local.getGlyph('中') == fallback.getGlyph('中') && local.getGlyph('文') != fallback.getGlyph('文'),
                    "Changing the scope did not update the active font");
                verify(local.getGlyph(0xE000) == fallback.getGlyph(0xE000), "A resource-pack icon was replaced");
            } finally {
                UiFonts.clear();
                ConfigManager.useFontInGame = false;
                ConfigManager.uiFontCoverage = "all";
                ConfigManager.uiFontCharacters = "";
            }
        });
        System.out.println("CSB_FONT_COVERAGE_OK");
    }

    private static void verifyModuleReset(ClientGameTestContext context) {
        context.runOnClient(client -> {
            ConfigManager.zoomFactor = 9;
            ConfigManager.zoomEnabled = true;
            ConfigManager.hitOpacity = .73f;
            ClientUiAccess.setScreen(client, new CosmeticsScreen(null, CosmeticsScreen.Page.ZOOM));
        });
        context.waitTicks(10);
        context.runOnClient(client -> {
            var screen = ClientUiAccess.screen(client);
            clickButton(screen, "Reset Settings");
            verify(ConfigManager.zoomFactor == 9 && ConfigManager.zoomEnabled, "First click reset the Zoom module");
            verify(button(screen, "QOL").visible, "Clicking the header left sidebar controls hidden");
        });
        context.waitTicks(10);
        context.runOnClient(client -> {
            clickButton(ClientUiAccess.screen(client), "Confirm Reset");
            verify(ConfigManager.zoomFactor == 4 && !ConfigManager.zoomEnabled, "Zoom settings did not reset");
            verify(ConfigManager.hitOpacity == .73f, "Zoom reset changed the Hit Color module");
            ClientUiAccess.setScreen(client, null);
        });
    }

    private static AbstractWidget button(Screen screen, String label) {
        return screen.children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast)
            .filter(widget -> widget.getMessage().getString().equals(label)).findFirst().orElseThrow();
    }

    private static void clickButton(Screen screen, String label) {
        var button = screen.children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast)
            .filter(widget -> widget.visible && widget.active && widget.getMessage().getString().equals(label))
            .reduce((first, last) -> last).orElseThrow(() -> new AssertionError("No visible button " + label));
        var click = new MouseButtonEvent(button.getX() + 4, button.getY() + 4, new MouseButtonInfo(ClientInput.MOUSE_LEFT, 0));
        verify(screen.mouseClicked(click, false), "Could not click " + label);
        screen.mouseReleased(click);
    }

    private static void verify(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
