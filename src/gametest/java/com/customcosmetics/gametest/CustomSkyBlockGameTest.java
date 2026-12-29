// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gametest;

import com.google.gson.Gson;
import com.google.gson.JsonParser;
import com.customcosmetics.compatibility.ClientInput;
import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.compatibility.MouseFocusRecovery;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.camera.CameraZoom;
import com.customcosmetics.features.gameplay.GameplayKeybinds;
import com.customcosmetics.features.gameplay.GameplayModule;
import com.customcosmetics.features.motionblur.BlurSettings;
import com.customcosmetics.features.motionblur.IntegratedClientPorts;
import com.customcosmetics.features.motionblur.MotionBlurPort;
import com.customcosmetics.features.window.WindowAppearance;
import com.customcosmetics.gui.CosmeticsScreen;
import com.customcosmetics.gui.PinkUi;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

public final class CustomSkyBlockGameTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext context) {
        context.runOnClient(client -> {
            ConfigManager.offlineMode = true;
            ConfigManager.uiAnimationsEnabled = false;
            ConfigManager.gameplayPanelConfirmed = false;
            check(com.customcosmetics.client.ClientEdition.reportedVersion().endsWith("-cheating"), "Cheating did not report its edition");
            client.getWindow().setGuiScale(1);
            ClientUiAccess.setScreen(client, new CosmeticsScreen(null, CosmeticsScreen.Page.MAIN));
        });
        context.waitTicks(2);
        context.runOnClient(client -> {
            var cheating = widget(client, "Cheating", false);
            int fixedY = cheating.getY();
            var hud = widget(client, "HUD Manager", false);
            int footerY = widget(client, "Settings", false).getY();
            check(cheating.getBottom() < hud.getY() && hud.getY() - cheating.getBottom() <= 16
                    && hud.getBottom() < footerY && footerY - hud.getBottom() <= 16,
                "Expected Cheating and HUD Manager directly above Settings in the sidebar footer");
            check(!widget(client, "Nick Changer", true).visible, "Appearance should start collapsed");
            click(client, "Appearance", false);
            check(widget(client, "Cape", true).visible, "Appearance did not open");
            click(client, "Connections", false);
            check(!widget(client, "Nick Changer", true).visible, "Opening Connections did not collapse Appearance");
            check(widget(client, "Party Sharing", true).active, "Connections did not open");
            click(client, "Appearance", false);
            click(client, "Nick Changer", true);
            click(client, "Hider", false);
            check(widget(client, "Hide My Name", false).visible, "Nick Hider did not open from Nick Changer");
            click(client, "QOL", false);
            check(cheating.visible && cheating.active && cheating.getY() == fixedY,
                "Opening the long QOL list displaced the Cheating button");
            click(client, "Appearance", false);
            click(client, "Fonts", true);
            check(widget(client, "Use Game Font", false).visible, "Offline QOL did not open Fonts");
            ClientUiAccess.setScreen(client, new CosmeticsScreen(null, CosmeticsScreen.Page.ZOOM));
            check(widget(client, "Zoom Animation", false) instanceof PinkUi.Toggle, "Zoom animation toggle is missing");
            check(widget(client, "Scroll Below Initial Zoom", false) instanceof PinkUi.Toggle, "Zoom scroll limit toggle is missing");
            check(widget(client, "Zoom In (s):", false) instanceof PinkUi.Slider
                && widget(client, "Zoom Out (s):", false) instanceof PinkUi.Slider, "Zoom transition sliders are missing");
            ClientUiAccess.setScreen(client, new CosmeticsScreen(null, CosmeticsScreen.Page.TOOLTIP_TWEAKS));
            check(widget(client, "Remove Gear Score", false) instanceof PinkUi.Toggle, "Tooltip Tweaks page did not open");
            var missingEnchants = widget(client, "Missing Enchants", false);
            check(missingEnchants instanceof PinkUi.Toggle && widget(client, "Require Shift", false) instanceof PinkUi.Toggle,
                "Missing Enchants controls are missing from Tooltip Tweaks or remain in the sidebar");
            ClientUiAccess.setScreen(client, new CosmeticsScreen(null, CosmeticsScreen.Page.HIT_COLOR));
            check(activePane(client).children().stream().anyMatch(child -> child instanceof PinkUi.Toggle toggle
                && toggle.getMessage().getString().startsWith("Hit Color") && toggle.visible), "Offline QOL did not open Hit Color");
            click(client, "Cheating", false);
            check(!widget(client, "I understand", false).active, "Confirmation was immediately enabled");
            check(widget(client, "Cancel", false).active, "Cancellation should stay available");
        });
        screenshot(context, "csb-300-confirm");
        context.waitFor(client -> widget(client, "I understand", false).active, 150);
        context.runOnClient(client -> {
            click(client, "I understand", false);
            check(ConfigManager.gameplayPanelConfirmed, "Confirmation was not saved");
            var a = widget(client, "Auto Book Combine", false);
            var b = widget(client, "Auto Clicker", false);
            var c = widget(client, "Auto Experiments", false);
            var nextRow = widget(client, "Auto GFS", false);
            check(a.getY() == b.getY() && b.getY() == c.getY() && a.getX() < b.getX() && b.getX() < c.getX()
                    && nextRow.getX() == a.getX() && nextRow.getY() > a.getY(),
                "Modules were not laid out in three sorted columns");
            click(client, "Auto Clicker", false, ClientInput.MOUSE_RIGHT);
            check(widget(client, "Left Click Keybind", false) instanceof PinkUi.Action
                && widget(client, "Right CPS:", false) instanceof PinkUi.Slider
                && widget(client, "CPS Jitter:", false) instanceof PinkUi.Slider
                && widget(client, "Required Key:", false) instanceof PinkUi.Action
                && widget(client, "Reverse Required Key", false) instanceof PinkUi.Action, "Auto Click controls are missing");
            check(widget(client, "Search modules", false).visible && widget(client, "Auto Clicker", false).visible,
                "Settings replaced the module list");
            click(client, "Auto Clicker", false, ClientInput.MOUSE_RIGHT);
            click(client, "Auto Book Combine", false, ClientInput.MOUSE_RIGHT);
            check(widget(client, "Anvil Result Delay (ticks):", false) instanceof PinkUi.Slider,
                "Auto Book Combine result delay is missing");
            click(client, "Auto Book Combine", false, ClientInput.MOUSE_RIGHT);
            click(client, "Auto Experiments", false, ClientInput.MOUSE_RIGHT);
            for (String label : java.util.List.of("Min Click Delay (ms)", "Max Click Delay (ms)", "Serums Applied"))
                check(activePane(client).children().stream().anyMatch(child -> child instanceof PinkUi.Slider slider
                    && slider.getMessage().getString().startsWith(label)), "Auto Experiments is missing " + label);
            click(client, "Auto Close", false);
            click(client, "Get Max", false);
            check(ConfigManager.experimentAutoClose && ConfigManager.experimentGetMax,
                "Auto Experiments switches did not update the settings");
            ConfigManager.experimentAutoClose = ConfigManager.experimentGetMax = false;
            click(client, "Auto Experiments", false, ClientInput.MOUSE_RIGHT);
            click(client, "Dungeon", false);
            ((PinkUi.Field) widget(client, "Search modules", false)).setValue("Device");
            click(client, "Device", false, ClientInput.MOUSE_RIGHT);
            click(client, "Auto I4", false);
            click(client, "Precise I4 Aim", false);
            check(!ConfigManager.autoI4Precise && !GameplayModule.AUTO_I4.enabled(), "Precision setting also toggled Auto I4");
            click(client, "Precise I4 Aim", false);
            for (String label : List.of("Auto Rod", "Auto Mask", "Auto Leap", "Leap To Melody", "Swap Order", "Leap Priority"))
                check(widget(client, label, false) instanceof PinkUi.Action, "Auto I4 is missing " + label);
            click(client, "Auto Rod", false);
            check(ConfigManager.autoI4Rod && !ConfigManager.autoI4Mask && !ConfigManager.autoI4Leap,
                "Auto I4 actions are not independent");
            click(client, "Auto Mask", false);
            check(ConfigManager.autoI4Mask && !ConfigManager.autoI4Leap, "Auto Mask also enabled Auto Leap");
            ConfigManager.autoI4Rod = ConfigManager.autoI4Mask = false;
            click(client, "Device", false, ClientInput.MOUSE_RIGHT);
            var leap = (PinkUi.Field) widget(client, "Search modules", false);
            leap.setValue("Health and Mana");
            check(activePane(client).children().stream().noneMatch(child -> child instanceof PinkUi.Action action
                && action.getMessage().getString().equals("Health and Mana")), "Removed HUD still has a module card");
            for (String name : java.util.List.of("Auto Kick", "Auto Sell")) {
                leap = (PinkUi.Field) widget(client, "Search modules", false);
                leap.setValue(name);
                check(activePane(client).children().stream().noneMatch(child -> child instanceof PinkUi.Action action
                    && action.getMessage().getString().equals(name)), name + " still has a module card");
            }
            check(activePane(client).children().stream().filter(AbstractWidget.class::isInstance)
                .map(AbstractWidget.class::cast).noneMatch(widget -> List.of("Kuudra", "Slayer").contains(widget.getMessage().getString())),
                "Retired categories are still visible");
            for (var module : GameplayModule.values()) {
                if (!module.localControl() || module == GameplayModule.AUTO_I4 || module == GameplayModule.DEVICE) continue;
                ((PinkUi.Field) widget(client, "Search modules", false)).setValue(module.label);
                var card = widget(client, module.label, false);
                int collapsedCount = activePane(client).children().size();
                int expandedCount = -1;
                for (int i = 0; i < 2; i++) {
                    click(client, "Settings for ", false);
                    var keybind = widget(client, "Keybind", false);
                    var reset = widget(client, "Reset Settings", false);
                    check(reset.getY() == widget(client, module.label, false).getBottom() + 14
                            && keybind.getY() == reset.getBottom() + 5,
                        "Unexpected space around the reset and keybind controls for " + module.label);
                    int count = activePane(client).children().size();
                    check(expandedCount == -1 || count == expandedCount, "Settings duplicated for " + module.label);
                    expandedCount = count;
                    click(client, "Settings for ", false);
                    check(activePane(client).children().size() == collapsedCount
                        && widget(client, module.label, false).getY() == card.getY(),
                        "Closing settings left extra space for " + module.label);
                }
            }
            ((PinkUi.Field) widget(client, "Search modules", false)).setValue("Dojo");
            click(client, "Settings for ", false);
            check(widget(client, "Swiftness: Rotation Curve", false) instanceof PinkUi.Action
                && widget(client, "Control: Prediction (ticks):", false) instanceof PinkUi.Slider,
                "Dojo rotation and prediction settings are missing");
            ((PinkUi.Field) widget(client, "Search modules", false)).setValue("Mirrorverse");
            click(client, "Settings for ", false);
            check(widget(client, "Lava Parkour", false) instanceof PinkUi.Action
                && widget(client, "Punch Delay (ticks):", false) instanceof PinkUi.Slider,
                "Mirrorverse route and dance settings are missing");
            ((PinkUi.Field) widget(client, "Search modules", false)).setValue("Auto GFS");
            click(client, "Auto GFS", false, ClientInput.MOUSE_RIGHT);
            var refillMode = widget(client, "Refill Mode", false);
            int refillY = refillMode.getY();
            int refillHeight = widget(client, "Dungeon Only", false).getY() - refillY;
            int refillWidgetCount = activePane(client).children().size();
            for (int i = 0; i < 6; i++) {
                click(client, "Refill Mode", false);
                check(widget(client, "Refill Mode", false).getY() == refillY
                    && widget(client, "Dungeon Only", false).getY() == refillY + refillHeight
                    && activePane(client).children().size() == refillWidgetCount,
                    "Rebuilding Auto GFS settings changed their layout or duplicated widgets");
            }
            ((PinkUi.Field) widget(client, "Search modules", false)).setValue("Trevor Helper");
            click(client, "Trevor Helper", false, ClientInput.MOUSE_RIGHT);
            check(widget(client, "Auto Call", false) instanceof PinkUi.Action
                && widget(client, "Cooldown Timer", false) instanceof PinkUi.Action, "Trevor Helper controls are missing");
            ((PinkUi.Field) widget(client, "Search modules", false)).setValue("Render Optimiser");
            click(client, "Render Optimiser", false, ClientInput.MOUSE_RIGHT);
            check(widget(client, "Hide Fog", false) instanceof PinkUi.Action
                && widget(client, "Hide Player Armor", false) instanceof PinkUi.Action, "Render Optimiser controls are missing");
            ((PinkUi.Field) widget(client, "Search modules", false)).setValue("World Scanner");
            click(client, "World Scanner", false, ClientInput.MOUSE_RIGHT);
            check(widget(client, "Name Scale:", false) instanceof PinkUi.Slider
                && widget(client, "Show Number of Blocks", false) instanceof PinkUi.Action, "World Scanner controls are missing");
            var cheating = ClientUiAccess.screen(client);
            click(client, "Dungeon", false);
            check(ClientUiAccess.screen(client) == cheating && widget(client, "Auto Routes", false).visible,
                "Dungeon modules did not open in the CSB grid");
            ((PinkUi.Field) widget(client, "Search modules", false)).setValue("Auto Harp");
            var harp = com.customcosmetics.features.gameplay.GameplayModule.AUTO_HARP;
            check(!harp.enabled(), "Auto Harp should start disabled");
            click(client, "Auto Harp", false);
            verifyModuleNotification(client, true);
            click(client, "Enabled Modules", false);
            check(widget(client, "Auto Harp", false).visible, "Enabled modules view omitted a module from another category");
            click(client, "Auto Harp", false);
            check(!harp.enabled() && activePane(client).children().stream()
                .noneMatch(widget -> widget instanceof PinkUi.Action action && action.getMessage().getString().equals("Auto Harp")),
                "Disabled module remained in the enabled modules view");
            verifyModuleNotification(client, false);
            click(client, "Dungeon", false);
            ((PinkUi.Field) widget(client, "Search modules", false)).setValue("Interactive Map");
            click(client, "Interactive Map", false, ClientInput.MOUSE_RIGHT);
            check(widget(client, "Keep chunks loaded", false) instanceof PinkUi.Action
                && widget(client, "Open key", false) instanceof PinkUi.Action,
                "Interactive Map lost its switch or keybind");
            click(client, "Close on", false);
            check(widget(client, "Close on", false).getMessage().getString().contains("Repress"),
                "CSB choice did not write to the dungeon setting");
            click(client, "Close on", false);
            click(client, "+ Visuals", false);
            check(widget(client, "Map scale", false) instanceof PinkUi.Slider, "Nested dungeon setting was lost");
            check(widget(client, "HUD Manager", false).active, "The shared HUD Manager is disabled");
            verifyAutoCroesusDefaults(client);
            verifyDungeonModules();
            verifyRouteImport();
        });
        context.waitTicks(6);
        screenshot(context, "csb-301-dungeon");
        screenshot(context, "csb-300-module-search");
        context.runOnClient(client -> {
            ClientUiAccess.screen(client).onClose();
            // Opening the studio restores its last pane automatically.
            ClientUiAccess.setScreen(client, new CosmeticsScreen(null, CosmeticsScreen.Page.MAIN));
            check(widget(client, "Auto Routes", false).visible, "Cheating screen did not restore the Dungeon page");
            ClientUiAccess.screen(client).onClose();
            expireCheatingSession();
            ClientUiAccess.setScreen(client, new CosmeticsScreen(null, CosmeticsScreen.Page.MAIN));
            check(widget(client, "Auto Harp", false).visible, "Expired Cheating screen did not return to General");
            check(widget(client, "HUD Manager", false).active, "HUD Manager was lost on session reset");
            ClientUiAccess.setScreen(client, null);
            try {
                var dispatcher = new com.mojang.brigadier.CommandDispatcher<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource>();
                com.customcosmetics.sync.SyncCommands.register(dispatcher);
                for (String alias : List.of("customskyblock", "csb")) {
                    check(dispatcher.execute(alias, (net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource) null) == 1,
                        "Missing settings command " + alias);
                }
                check(dispatcher.execute("csb cheating", (net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource) null) == 1,
                    "The /csb cheating alias was not executable");
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException error) {
                throw new AssertionError("/csb cheating failed", error);
            }
        });
        context.waitFor(client -> activePane(client) instanceof com.customcosmetics.gui.CheatingScreen, 30);
        verifySettingsReset(context);
        verifyWindowAppearance(context);
        try (var world = context.worldBuilder().create()) {
            try {
            context.waitTicks(12);
            context.runOnClient(client -> {
                ClientUiAccess.setScreen(client, null);
                verifyCrystalHollowsScanner(client);
                verifyMouseRefocus(client);
                verifyLegacyHeldSkull(client);
                verifyDungeonItemId();
                verifyAutoClickCommands(client);
                verifyAutoClickTicks(client);
                verifyDungeonBreakerAutoClick(client);
                check(com.customcosmetics.features.gameplay.InventoryAutomation.countEnderPearls(java.util.List.of(
                    new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ENDER_PEARL, 7),
                    new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ENDER_PEARL, 9))) == 16,
                    "Auto GFS missed pearls without a SkyBlock ID");
            });
            verifyInteractiveMap(context);
            verifyAutoRoutesTrigger(context);
            context.runOnClient(CustomSkyBlockGameTest::verifyDungeonLeapFixes);
            verifyNetworkChart(context);
            verifyDyeAndZoom(context);
            context.runOnClient(client -> {
                verifyTooltipContent();
                verifyDuplicateEnchantTooltip(client);
                check(!MotionBlurPort.getConfig().enabled, "Motion Blur should be off by default");
                var blurKeys = com.customcosmetics.features.shortcuts.CsbKeybinds.mappings("Toggle Motion Blur");
                check(blurKeys.size() == 1 && java.util.Arrays.stream(client.options.keyMappings)
                    .noneMatch(key -> key.getName().equals("Toggle Motion Blur")),
                    "Motion Blur keybind should be registered only in CSB controls");
                ClientUiAccess.setScreen(client, new CosmeticsScreen(null, CosmeticsScreen.Page.MOTION_BLUR));
                check(widget(client, "Blur Algorithm", false).visible && widget(client, "Enable OBS Spout Output", false).visible,
                    "Motion Blur settings did not open in CustomSkyBlock");
                ClientUiAccess.setScreen(client, null);
                ConfigManager.spinHeadEnabled = true;
                client.player.setYRot(40);
                com.customcosmetics.compatibility.SwingAccess.swingMainHand(client.player);
            });
            for (int i = 1; i <= 8; i++) {
                float yaw = i * 16f;
                context.runOnClient(client -> client.player.setYRot(yaw));
                context.waitTicks(1);
            }
            for (var algorithm : BlurSettings.BlurAlgorithm.values()) {
                var before = new java.util.concurrent.atomic.AtomicLong();
                context.runOnClient(client -> {
                    before.set(blurPasses());
                    MotionBlurPort.getConfig().blurAlgorithm = algorithm;
                    MotionBlurPort.getConfig().enabled = true;
                });
                for (int i = 0; i < 8; i++) {
                    float yaw = (algorithm.ordinal() * 8 + i) * 18f;
                    context.runOnClient(client -> client.player.setYRot(yaw));
                    context.waitTicks(1);
                }
                context.runOnClient(client -> check(blurPasses() > before.get(), algorithm + " did not submit a GPU pass"));
                System.out.println("CSB_MOTION_BLUR_PASS " + algorithm);
            }
            context.runOnClient(client -> {
                MotionBlurPort.getConfig().enabled = false;
                ClientUiAccess.setScreen(client, new CosmeticsScreen(null, CosmeticsScreen.Page.PACK_DISABLER));
                check(widget(client, "Hide Hypixel SkyBlock Pack", false).visible, "Pack Disabler was gated while offline");
            });
            screenshot(context, "csb-300-pack-disabler");
            } catch (RuntimeException | AssertionError failure) {
                failure.printStackTrace();
                throw failure;
            }
        }
        System.out.println("CSB300_ACCORDION_CONFIRMATION_MODULE_GRID_HUD_MOTION_PACK_OK");
    }

    private static void verifyAutoClickTicks(Minecraft client) {
        var left = com.customcosmetics.features.gameplay.AutoClick.key(true);
        var right = com.customcosmetics.features.gameplay.AutoClick.key(false);
        var requirement = com.customcosmetics.features.gameplay.AutoClick.requiredKey();
        var attack = client.options.keyAttack;
        var use = client.options.keyUse;
        var modules = ConfigManager.gameplayModules;
        boolean confirmed = ConfigManager.gameplayPanelConfirmed;
        try {
            var tick = com.customcosmetics.features.gameplay.AutoClick.class.getDeclaredMethod("tick", Minecraft.class);
            tick.setAccessible(true);
            ConfigManager.gameplayPanelConfirmed = true;
            ConfigManager.gameplayModules = java.util.Set.of("AUTO_CLICKER");
            ConfigManager.autoClickerLeft = ConfigManager.autoClickerRight = true;
            ConfigManager.autoClickerLeftCps = 25;
            ConfigManager.autoClickerRightCps = 21;
            ConfigManager.autoClickerJitter = 0;
            ConfigManager.autoClickerBreakBlocks = false;
            ConfigManager.autoClickerRequireKey = true;
            left.setDown(true);
            right.setDown(true);
            tick.invoke(null, client);
            tick.invoke(null, client);
            check(!attack.consumeClick() && !use.consumeClick(), "Auto Click ignored its required key");
            requirement.setDown(true);
            for (int i = 0; i < 20; i++) tick.invoke(null, client);
            int attacks = 0, uses = 0;
            while (attack.consumeClick()) attacks++;
            while (use.consumeClick()) uses++;
            check(attacks == 25 && uses == 21, "Wrong offline Auto Click counts: " + attacks + "/" + uses);
        } catch (ReflectiveOperationException error) {
            throw new AssertionError("Auto Click runtime test failed", error);
        } finally {
            left.setDown(false);
            right.setDown(false);
            requirement.setDown(false);
            while (attack.consumeClick()) { }
            while (use.consumeClick()) { }
            ConfigManager.gameplayModules = modules;
            ConfigManager.gameplayPanelConfirmed = confirmed;
            ConfigManager.resetSettings("autoClicker*");
        }
    }

    private static void verifyDungeonBreakerAutoClick(Minecraft client) {
        var autoClick = com.customcosmetics.features.gameplay.AutoClick.class;
        var left = com.customcosmetics.features.gameplay.AutoClick.key(true);
        var attack = client.options.keyAttack;
        var previousKey = net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.getBoundKeyOf(left);
        var mouse = net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.getBoundKeyOf(attack);
        var inventory = client.player.getInventory();
        int slot = inventory.getSelectedSlot();
        var previousItem = inventory.getItem(slot);
        boolean attackHeld = attack.isDown();
        try {
            var capture = autoClick.getDeclaredMethod("captureMouse", net.minecraft.world.item.ItemStack.class,
                com.mojang.blaze3d.platform.InputConstants.Key.class);
            var tick = autoClick.getDeclaredMethod("tickActive", Minecraft.class);
            var mining = autoClick.getDeclaredField("mining");
            for (var member : List.of(capture, tick, mining)) member.setAccessible(true);

            ConfigManager.autoClickerLeft = ConfigManager.autoClickerBlockDungeonBreaker = true;
            ConfigManager.autoClickerRequireKey = ConfigManager.autoClickerWhitelistOnly = false;
            left.setKey(mouse);
            net.minecraft.client.KeyMapping.resetMapping();
            for (boolean legacy : new boolean[]{false, true}) {
                var item = skyBlockPaper("DUNGEONBREAKER");
                var attributes = new net.minecraft.nbt.CompoundTag();
                attributes.putString("id", "DUNGEONBREAKER");
                attributes.putString("uuid", "00000000-0000-0000-0000-000000000001");
                var tag = attributes;
                if (legacy) {
                    tag = new net.minecraft.nbt.CompoundTag();
                    tag.put("ExtraAttributes", attributes);
                }
                item.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
                inventory.setItem(slot, item);

                check(!(boolean) capture.invoke(null, item, mouse), "Auto Click swallowed a Dungeon Breaker press");
                net.minecraft.client.KeyMapping.set(mouse, true);
                net.minecraft.client.KeyMapping.click(mouse);
                check(attack.consumeClick(), "The manual Dungeon Breaker click did not reach the attack key");

                mining.setBoolean(null, true);
                tick.invoke(null, client);
                tick.invoke(null, client);
                check(!mining.getBoolean(null) && !attack.consumeClick(), "Dungeon Breaker still triggered Auto Click");
                check(attack.isDown(), "Ending automatic mining released the manual attack key");
            }
        } catch (ReflectiveOperationException error) {
            throw new AssertionError("Dungeon Breaker Auto Click regression test failed", error);
        } finally {
            net.minecraft.client.KeyMapping.set(mouse, false);
            left.setKey(previousKey);
            net.minecraft.client.KeyMapping.resetMapping();
            attack.setDown(attackHeld);
            while (attack.consumeClick()) { }
            while (left.consumeClick()) { }
            inventory.setItem(slot, previousItem);
            ConfigManager.resetSettings("autoClicker*");
        }
        System.out.println("CSB_DUNGEON_BREAKER_MANUAL_CLICK_OK");
    }

    private static void verifyAutoClickCommands(Minecraft client) {
        var dispatcher = new com.mojang.brigadier.CommandDispatcher<net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource>();
        com.customcosmetics.sync.SyncCommands.register(dispatcher);
        var sourceType = net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource.class;
        var source = sourceType.cast(java.lang.reflect.Proxy.newProxyInstance(sourceType.getClassLoader(),
            new Class<?>[] {sourceType}, (proxy, method, args) -> {
                if (method.getName().equals("getPlayer")) return client.player;
                throw new UnsupportedOperationException(method.getName());
            }));
        var inventory = client.player.getInventory();
        int slot = inventory.getSelectedSlot();
        var previous = inventory.getItem(slot);
        var left = ConfigManager.autoClickerLeftItems;
        var right = ConfigManager.autoClickerRightItems;
        try {
            inventory.setItem(slot, skyBlockPaper("ASPECT_OF_THE_VOID"));
            ConfigManager.autoClickerLeftItems = ConfigManager.autoClickerRightItems = java.util.Set.of();
            dispatcher.execute("csb ac add left", source);
            dispatcher.execute("customskyblock autoclick add right", source);
            check(ConfigManager.autoClickerLeftItems.equals(java.util.Set.of("ASPECT_OF_THE_VOID")), "Left whitelist add failed");
            check(ConfigManager.autoClickerRightItems.equals(java.util.Set.of("ASPECT_OF_THE_VOID")), "Right whitelist add failed");
            dispatcher.execute("csb ac list", source);
            dispatcher.execute("csb autoclick remove left", source);
            check(ConfigManager.autoClickerLeftItems.isEmpty() && !ConfigManager.autoClickerRightItems.isEmpty(),
                "Removing an item changed the other side");
            dispatcher.execute("csb ac clear right", source);
            check(ConfigManager.autoClickerRightItems.isEmpty(), "Right whitelist clear failed");
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException error) {
            throw new AssertionError("Auto Click whitelist commands failed", error);
        } finally {
            inventory.setItem(slot, previous);
            ConfigManager.autoClickerLeftItems = left;
            ConfigManager.autoClickerRightItems = right;
        }
    }

    private static void verifySettingsReset(ClientGameTestContext context) {
        context.runOnClient(client -> {
            ((PinkUi.Field) widget(client, "Search modules", false)).setValue("Auto Clicker");
            ConfigManager.autoClickerLeftCps = 19;
            ConfigManager.harpClickDelay = 4;
            click(client, "Auto Clicker", false, ClientInput.MOUSE_RIGHT);
            click(client, "Reset Settings", false);
            check(ConfigManager.autoClickerLeftCps == 19, "First click reset Auto Clicker");
        });
        context.waitTicks(10);
        context.runOnClient(client -> {
            click(client, "Confirm Reset", false);
            check(ConfigManager.autoClickerLeftCps == 5, "Auto Click did not reset");
            check(ConfigManager.harpClickDelay == 4, "Auto Clicker reset Auto Harp");
            ((PinkUi.Field) widget(client, "Search modules", false)).setValue("Auto Blood Rush");
            var range = bloodRushRange();
            range.set().accept(6.0);
            click(client, "Auto Blood Rush", false, ClientInput.MOUSE_RIGHT);
            click(client, "Reset Settings", false);
            check(range.value().getAsDouble() == 6.0, "First click reset the dungeon setting");
        });
        context.waitTicks(10);
        context.runOnClient(client -> {
            click(client, "Confirm Reset", false);
            check(bloodRushRange().value().getAsDouble() == 5.0, "Dungeon setting did not reset");
            ClientUiAccess.setScreen(client, null);
        });
    }

    private static com.customcosmetics.features.gameplay.dungeonapi.DungeonMenu.Number bloodRushRange() {
        var module = com.customcosmetics.features.gameplay.DungeonIntegration.menu().modules().stream()
            .filter(entry -> entry.name().equals("Auto Blood Rush")).findFirst().orElseThrow();
        return (com.customcosmetics.features.gameplay.dungeonapi.DungeonMenu.Number) module.settings().get().stream()
            .filter(control -> control.name().equals("Aura range")).findFirst().orElseThrow().input();
    }

    private static void expireCheatingSession() {
        try {
            var field = com.customcosmetics.gui.CheatingScreen.class.getDeclaredField("SESSION");
            field.setAccessible(true);
            var session = field.get(null);
            var time = session.getClass().getDeclaredField("lastInteraction");
            time.setAccessible(true);
            time.setLong(session, System.currentTimeMillis() - com.customcosmetics.gui.ScreenSession.IDLE_MILLIS);
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }

    private static void verifyDungeonItemId() {
        var tool = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_PICKAXE);
        var data = new net.minecraft.nbt.CompoundTag();
        data.putString("id", "DUNGEONBREAKER");
        tool.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(data));
        try {
            var items = Class.forName("com.customcosmetics.dungeon.utils.skyblock.item.ItemUtils");
            var id = items.getMethod("getSkyblockId", net.minecraft.world.item.ItemStack.class)
                .invoke(items.getField("INSTANCE").get(null), tool);
            check("DUNGEONBREAKER".equals(id), "Dungeon modules could not access SkyBlock item custom data");
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }

    private static void verifyDungeonLeapFixes(Minecraft client) {
        var inventory = client.player.getInventory();
        int selectedSlot = inventory.getSelectedSlot();
        var oldFirst = inventory.getItem(0);
        var oldLast = inventory.getItem(8);
        try {
            var island = Class.forName("com.customcosmetics.dungeon.api.skyblock.location.Island");
            var area = Class.forName("com.customcosmetics.dungeon.api.skyblock.location.Location").getDeclaredField("currentArea");
            var manager = Class.forName("com.customcosmetics.dungeon.utils.skyblock.player.LeapManager");
            var cooldownField = manager.getDeclaredField("cooldowns");
            var selectLeap = manager.getDeclaredMethod("selectLeapId", net.minecraft.world.entity.player.Inventory.class);
            var use = Minecraft.class.getDeclaredMethod("startUseItem");
            for (var member : List.of(area, cooldownField, selectLeap, use)) member.setAccessible(true);
            Object oldArea = area.get(null);
            var cooldowns = (Map<?, ?>) cooldownField.get(null);
            var instance = manager.getField("INSTANCE").get(null);
            try {
                area.set(null, island.getField("Dungeon").get(null));
                inventory.setItem(0, skyBlockPaper("INFINITE_SPIRIT_LEAP"));
                inventory.setItem(8, skyBlockPaper("SPIRIT_LEAP"));
                inventory.setSelectedSlot(0);
                check("INFINITE_SPIRIT_LEAP".equals(selectLeap.invoke(instance, inventory)), "Wrong initial leap preference");
                use.invoke(client);
                check(Integer.valueOf(47).equals(cooldowns.get("INFINITE_SPIRIT_LEAP")), "Native right click did not start its own cooldown");
                check("SPIRIT_LEAP".equals(selectLeap.invoke(instance, inventory)), "Available Spirit Leap in the ninth slot was skipped");
                var serverTick = Class.forName("com.customcosmetics.dungeon.api.events.TickEvent$Server");
                serverTick.getMethod("post").invoke(serverTick.getConstructor(int.class).newInstance(1));
                use.invoke(client);
                check(Integer.valueOf(46).equals(cooldowns.get("INFINITE_SPIRIT_LEAP")), "Repeated click restarted an active cooldown");
                inventory.setSelectedSlot(8);
                use.invoke(client);
                check(Integer.valueOf(107).equals(cooldowns.get("SPIRIT_LEAP"))
                    && Integer.valueOf(46).equals(cooldowns.get("INFINITE_SPIRIT_LEAP")), "Spirit Leap cooldowns were mixed");
                verifyTerminalLeapDelay();
                verifyFirstDragonLeap();
                var abilities = Class.forName("com.customcosmetics.dungeon.module.impl.dungeon.DungeonAbilities");
                var triggers = abilities.getDeclaredField("ultTriggers");
                triggers.setAccessible(true);
                var goldor = ((Map<?, ?>) triggers.get(null)).get("[BOSS] Goldor: You have done it, you destroyed the factory…");
                var healer = Class.forName("com.customcosmetics.dungeon.api.skyblock.dungeon.enums.DungeonClass").getField("Healer").get(null);
                check(java.util.Set.of(healer).equals(goldor), "Goldor still triggers Tank or lost Healer");
            } finally {
                cooldowns.clear();
                area.set(null, oldArea);
            }
        } catch (ReflectiveOperationException error) {
            throw new AssertionError("Could not exercise the dungeon leap fixes", error);
        } finally {
            inventory.setItem(0, oldFirst);
            inventory.setItem(8, oldLast);
            inventory.setSelectedSlot(selectedSlot);
        }
        System.out.println("CSB_DUNGEON_LEAP_TERMINALS_GOLDOR_OK");
    }

    private static void verifyFirstDragonLeap() throws ReflectiveOperationException {
        var leaps = Class.forName("com.customcosmetics.dungeon.module.impl.floor7.autoleap.Leaps");
        var module = leaps.getField("INSTANCE").get(null);
        var autoField = leaps.getDeclaredField("autoLeap");
        autoField.setAccessible(true);
        var auto = autoField.get(module);
        var targetField = auto.getClass().getDeclaredField("firstDragonDeathLeap");
        targetField.setAccessible(true);
        var target = targetField.get(auto);
        check(Boolean.FALSE.equals(target.getClass().getMethod("getEnabled").invoke(target)), "Dragon Auto Leap defaults to on");
        var died = auto.getClass().getDeclaredField("firstDragonDied");
        died.setAccessible(true);
        var dragon = Class.forName("com.customcosmetics.dungeon.api.skyblock.dungeon.dragons.WitherDragon");
        var event = Class.forName("com.customcosmetics.dungeon.api.events.DungeonEvent$Dragon$Death");
        var reason = Class.forName(event.getName() + "$Reason");
        var constructor = event.getConstructor(dragon, reason, Class.forName("com.customcosmetics.dungeon.utils.DualTime"));
        var post = event.getMethod("post");
        var red = dragon.getField("Red").get(null);
        boolean enabled = (boolean) leaps.getMethod("getEnabled").invoke(module);
        var toggle = leaps.getMethod("toggle");
        if (!enabled) toggle.invoke(module);
        try {
            post.invoke(constructor.newInstance(red, reason.getField("SpawnTimeout").get(null), null));
            check(!died.getBoolean(auto), "A timed-out dragon spawn consumed the first-death trigger");
            post.invoke(constructor.newInstance(red, reason.getField("Health").get(null), null));
            check(died.getBoolean(auto), "An actual dragon death did not reach Auto Leap");
        } finally {
            auto.getClass().getMethod("reset").invoke(auto);
            if (!enabled) toggle.invoke(module);
        }
        System.out.println("CSB_DUNGEON_FIRST_DRAGON_EVENT_OK");
    }

    private static net.minecraft.world.item.ItemStack skyBlockPaper(String id) {
        var stack = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PAPER);
        var tag = new net.minecraft.nbt.CompoundTag();
        tag.putString("id", id);
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
        return stack;
    }

    private static void verifyTerminalLeapDelay() throws ReflectiveOperationException {
        var type = Class.forName("com.customcosmetics.dungeon.module.impl.floor7.Terminals");
        var terminal = type.getField("INSTANCE").get(null);
        var toggle = type.getMethod("toggle");
        boolean wasEnabled = (boolean) type.getMethod("getEnabled").invoke(terminal);
        var setting = type.getMethod("getSettingByName", String.class).invoke(terminal, "Leap delay ticks");
        var read = setting.getClass().getMethod("read", com.google.gson.JsonElement.class);
        var saved = setting.getClass().getMethod("write").invoke(setting);
        var ticks = Class.forName("com.customcosmetics.dungeon.api.events.core.EventDispatcher").getDeclaredField("totalTicks");
        var waiting = type.getDeclaredMethod("waitingAfterLeap");
        ticks.setAccessible(true);
        waiting.setAccessible(true);
        int oldTicks = ticks.getInt(null);
        try {
            var config = Class.forName("com.customcosmetics.dungeon.config.Config");
            var migrate = config.getDeclaredMethod("migrateTerminalLeapDelay", com.google.gson.JsonElement.class);
            migrate.setAccessible(true);
            migrate.invoke(config.getField("INSTANCE").get(null),
                JsonParser.parseString("{\"Leap delay\":true,\"Leap delay time\":0.75}"));
            check(((com.google.gson.JsonElement) setting.getClass().getMethod("write").invoke(setting)).getAsInt() == 15,
                "Old seconds setting was not converted to ticks");
            migrate.invoke(config.getField("INSTANCE").get(null),
                JsonParser.parseString("[{\"Leap delay\":false},{\"Leap delay time\":0.75}]"));
            check(((com.google.gson.JsonElement) setting.getClass().getMethod("write").invoke(setting)).getAsInt() == 0,
                "Old disabled delay was enabled during migration");
            read.invoke(setting, new com.google.gson.JsonPrimitive(10));
            if (!wasEnabled) toggle.invoke(terminal);
            var teammate = Class.forName("com.customcosmetics.dungeon.api.skyblock.dungeon.enums.DungeonPlayer");
            var companion = teammate.getField("Companion").get(null);
            var target = companion.getClass().getMethod("getEMPTY").invoke(companion);
            var leap = Class.forName("com.customcosmetics.dungeon.api.events.SkyblockPlayerEvent$Leap");
            leap.getMethod("post").invoke(leap.getConstructor(teammate).newInstance(target));
            ticks.setInt(null, oldTicks + 9);
            check((boolean) waiting.invoke(terminal), "Terminal opened before the configured tick delay");
            ticks.setInt(null, oldTicks + 10);
            check(!(boolean) waiting.invoke(terminal), "Terminal did not unblock at the configured tick");
        } finally {
            type.getMethod("onDisable").invoke(terminal);
            if (!wasEnabled) toggle.invoke(terminal);
            read.invoke(setting, saved);
            ticks.setInt(null, oldTicks);
        }
    }

    private static void verifyInteractiveMap(ClientGameTestContext context) {
        int key = com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard.j").getValue();
        context.runOnClient(client -> {
            try {
                var location = Class.forName("com.customcosmetics.dungeon.api.skyblock.location.Location");
                var island = Class.forName("com.customcosmetics.dungeon.api.skyblock.location.Island");
                var area = location.getDeclaredField("currentArea");
                area.setAccessible(true);
                area.set(null, island.getField("Dungeon").get(null));

                var mapType = Class.forName("com.customcosmetics.dungeon.module.impl.dungeon.autoclear.impl.InteractiveMap");
                var map = mapType.getField("INSTANCE").get(null);
                var setting = mapType.getMethod("getSettingByName", String.class);
                var open = setting.invoke(map, "Open key");
                check((boolean) open.getClass().getMethod("bindFromMenu", int.class).invoke(open, key),
                    "Interactive Map rejected J as Open key");
                var close = setting.invoke(map, "Close on");
                close.getClass().getMethod("setIndex", int.class).invoke(close, 0);
                if (!(boolean) mapType.getMethod("getEnabled").invoke(map)) mapType.getMethod("toggle").invoke(map);
                sendKey(client, key, com.mojang.blaze3d.platform.InputConstants.PRESS);
            } catch (ReflectiveOperationException error) {
                throw new AssertionError("Interactive Map could not accept its configured hotkey", error);
            }
        });
        context.waitFor(client -> ClientUiAccess.screen(client) != null
            && ClientUiAccess.screen(client).getTitle().getString().equals("CustomSkyBlock Dungeon Map"), 30);
        context.waitTicks(2);
        context.runOnClient(client -> sendKey(client, key, com.mojang.blaze3d.platform.InputConstants.RELEASE));
        context.waitFor(client -> ClientUiAccess.screen(client) == null, 30);
        System.out.println("CSB_INTERACTIVE_MAP_HOTKEY_OK");
    }

    private static void verifyAutoRoutesTrigger(ClientGameTestContext context) {
        context.runOnClient(client -> {
            try {
                String tiles = "com.customcosmetics.dungeon.api.skyblock.dungeon.odonscanning.tiles.";
                var roomData = Class.forName(tiles + "RoomData");
                var roomType = Class.forName(tiles + "RoomType");
                var roomState = Class.forName(tiles + "RoomState");
                var rotation = Class.forName(tiles + "Rotations");
                var roomClass = Class.forName(tiles + "OdonRoom");
                String fixture = "Auto Routes test room";
                var data = roomData.getConstructor(String.class, roomType, List.class, int.class, int.class, int.class,
                    roomState, String.class).newInstance(fixture, roomType.getField("NORMAL").get(null),
                    List.of(1), 0, 2, 0, roomState.getField("DISCOVERED").get(null), "1x1");
                var room = roomClass.getConstructor(rotation, roomData, net.minecraft.core.BlockPos.class, java.util.Set.class)
                    .newInstance(rotation.getField("NORTH").get(null), data, net.minecraft.core.BlockPos.ZERO, new java.util.HashSet<>());
                roomClass.getMethod("setHighestBlock", Integer.class).invoke(room, 70);

                var routeType = Class.forName("com.customcosmetics.dungeon.module.impl.dungeon.autoclear.impl.AutoRoutes");
                var routes = routeType.getField("INSTANCE").get(null);
                var routeNodes = routeType.getMethod("getRouteNodes").invoke(routes);
                var nodeType = Class.forName("com.customcosmetics.dungeon.api.autoroutes.nodes.RotateNode");
                var node = nodeType.getConstructor().newInstance();
                var position = client.player.position();
                float yaw = client.player.getYRot();
                float pitch = client.player.getXRot();
                nodeType.getMethod("setYaw", float.class).invoke(node, 73f);
                nodeType.getMethod("setRelative", net.minecraft.world.phys.Vec3.class).invoke(node, position);
                routeNodes.getClass().getMethod("put", Object.class, Object.class)
                    .invoke(routeNodes, fixture, new java.util.ArrayList<>(List.of(node)));
                boolean wasEnabled = (boolean) routeType.getMethod("getEnabled").invoke(routes);
                if (!wasEnabled) routeType.getMethod("toggle").invoke(routes);
                var roomEnter = Class.forName("com.customcosmetics.dungeon.api.events.DungeonEvent$Room$Enter");
                try {
                    roomEnter.getMethod("post").invoke(roomEnter.getConstructor(roomClass).newInstance(room));
                    check(position.equals(nodeType.getMethod("getPos").invoke(node)), "Auto Routes did not cache the room's route");
                    var tick = Class.forName("com.customcosmetics.dungeon.api.events.TickEvent$Start");
                    tick.getMethod("post").invoke(tick.getConstructor().newInstance());
                    check((boolean) nodeType.getMethod("getTriggered").invoke(node) && Math.abs(client.player.getYRot() - 73) < .01,
                        "Auto Routes did not execute its rotation node");
                    verifyAutoRouteRecovery(client, routeType, routes, routeNodes, fixture, roomClass, room, node);
                    verifyEtherwarpOnlyRouteStart(client, routeType, routes, routeNodes, fixture, roomClass, room, node);
                    verifyWaterBoardReentry(client, roomClass, room);
                } finally {
                    roomEnter.getMethod("post").invoke(roomEnter.getConstructor(roomClass).newInstance(new Object[]{null}));
                    if (!wasEnabled) routeType.getMethod("toggle").invoke(routes);
                    routeNodes.getClass().getMethod("remove", Object.class).invoke(routeNodes, fixture);
                    client.player.setYRot(yaw);
                    client.player.setXRot(pitch);
                    var location = Class.forName("com.customcosmetics.dungeon.api.skyblock.location.Location");
                    var area = location.getDeclaredField("currentArea");
                    area.setAccessible(true);
                    area.set(null, Class.forName("com.customcosmetics.dungeon.api.skyblock.location.Island").getField("SinglePlayer").get(null));
                }
            } catch (ReflectiveOperationException error) {
                throw new AssertionError("Could not set up the Auto Routes room", error);
            }
        });
        System.out.println("CSB_AUTOROUTES_ROOM_TRIGGER_OK");
    }

    private static void verifyAutoRouteRecovery(Minecraft client, Class<?> routeType, Object routes, Object routeNodes,
                                                String fixture, Class<?> roomClass, Object room, Object rotate)
        throws ReflectiveOperationException {
        var settings = (List<?>) routeType.getMethod("getSettings").invoke(routes);
        var settingClass = Class.forName("com.customcosmetics.dungeon.module.settings.Setting");
        var getName = settingClass.getMethod("getName");
        var toggles = new java.util.LinkedHashMap<Object, Boolean>();
        for (Object setting : settings) {
            if (List.of("Stall Recovery", "Dev Mode").contains(getName.invoke(setting))) {
                toggles.put(setting, (boolean) setting.getClass().getMethod("getEnabled").invoke(setting));
            }
        }
        check(toggles.size() == 2, "Auto Routes recovery settings missing");

        var nodeType = Class.forName("com.customcosmetics.dungeon.api.autoroutes.RouteNode");
        var chain = Class.forName("com.customcosmetics.dungeon.api.autoroutes.RouteChain").getConstructor(String.class, int.class);
        var secret = Class.forName("com.customcosmetics.dungeon.api.autoroutes.awaits.SecretAwait").getConstructor(int.class).newInstance(1);
        var item = Class.forName("com.customcosmetics.dungeon.api.autoroutes.nodes.UseItemNode").getConstructor().newInstance();
        item.getClass().getMethod("setItem", String.class).invoke(item, "CSB_FIXTURE_MISSING_ITEM");
        nodeType.getMethod("setRelative", net.minecraft.world.phys.Vec3.class).invoke(item, client.player.position());
        nodeType.getMethod("setChain", chain.getDeclaringClass()).invoke(rotate, chain.newInstance("test", 0));
        nodeType.getMethod("setChain", chain.getDeclaringClass()).invoke(item, chain.newInstance("test", 1));
        nodeType.getMethod("setAwaits", List.class).invoke(rotate, new java.util.ArrayList<>(List.of(secret)));
        var warpType = Class.forName("com.customcosmetics.dungeon.api.autoroutes.nodes.EtherwarpNode");
        var warp = warpType.getConstructor().newInstance();
        var decoy = warpType.getConstructor().newInstance();
        var vec = net.minecraft.world.phys.Vec3.class;
        var relative = roomClass.getMethod("getRelativeCoords", vec);
        var origin = client.player.position();
        var block = net.minecraft.core.BlockPos.containing(origin).offset(4, 2, 0);
        var originalBlock = client.level.getBlockState(block);
        var target = net.minecraft.world.phys.Vec3.atCenterOf(block);
        var targetRelative = relative.invoke(room, target);
        nodeType.getMethod("setRelative", vec).invoke(warp, relative.invoke(room, origin.add(8, 0, 0)));
        nodeType.getMethod("setRelative", vec).invoke(decoy, relative.invoke(room, origin));
        nodeType.getMethod("setChain", chain.getDeclaringClass()).invoke(warp, chain.newInstance("test", 2));
        nodeType.getMethod("setChain", chain.getDeclaringClass()).invoke(decoy, chain.newInstance("other branch", 1));
        warpType.getMethod("setTarget", vec).invoke(warp, targetRelative);
        warpType.getMethod("setTarget", vec).invoke(decoy, targetRelative);

        var tick = Class.forName("com.customcosmetics.dungeon.api.events.TickEvent$Start").getConstructor();
        var post = tick.getDeclaringClass().getMethod("post");
        var click = Class.forName("com.customcosmetics.dungeon.api.events.MouseEvent$Click").getConstructor(int.class, boolean.class);
        var history = net.minecraft.client.gui.components.ChatComponent.class.getDeclaredField("allMessages");
        history.setAccessible(true);
        var getSetting = routeType.getMethod("getSettingByName", String.class);
        var skipKey = getSetting.invoke(routes, "Skip to Next Etherwarp");
        int key = com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard.k").getValue();
        var bind = skipKey.getClass().getMethod("bindFromMenu", int.class);
        var inventory = client.player.getInventory();
        int slot = inventory.getSelectedSlot();
        var originalItem = inventory.getItem(slot);
        var input = net.minecraft.client.player.LocalPlayer.class.getDeclaredField("lastSentInput");
        input.setAccessible(true);
        var originalInput = input.get(client.player);
        try {
            check((boolean) bind.invoke(skipKey, key), "Auto Routes skip key could not be bound");
            inventory.setItem(slot, routeItem("ASPECT_OF_THE_VOID"));
            input.set(client.player, new net.minecraft.world.entity.player.Input(false, false, false, false, false, true, false));
            client.level.setBlock(block, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            for (Object setting : toggles.keySet()) setting.getClass().getMethod("setEnabled", boolean.class).invoke(setting, true);
            routeNodes.getClass().getMethod("put", Object.class, Object.class)
                .invoke(routeNodes, fixture, new java.util.ArrayList<>(List.of(rotate, decoy, item, warp)));
            routeType.getMethod("updateCache", roomClass).invoke(routes, room);
            post.invoke(tick.newInstance());
            check(!(boolean) nodeType.getMethod("getTriggered").invoke(rotate), "The secret wait was bypassed automatically");
            check(!(boolean) post.invoke(click.newInstance(0, true)), "Unreported stall swallowed the attack");
            expireAutoRouteWait(routeType, routes);
            post.invoke(tick.newInstance());
            post.invoke(tick.newInstance());
            check(routeMessages(client, history, "This route step is waiting for a secret event") == 1, "Missing or repeated secret wait notice");
            check(chatMessages(client, history).stream().noneMatch(message -> message.contains("[Continue]") ||
                message.contains("[Skip to Etherwarp]")), "The stall notice still included a chat button");
            float yawBeforeSkip = client.player.getYRot();
            client.player.setPos(origin.add(0, .15, 0));
            check(!(boolean) post.invoke(click.newInstance(0, true)), "Ordinary left click still resumes a stalled route");
            sendKey(client, key, com.mojang.blaze3d.platform.InputConstants.PRESS);
            sendKey(client, key, com.mojang.blaze3d.platform.InputConstants.RELEASE);
            post.invoke(tick.newInstance());
            check((boolean) nodeType.getMethod("getTriggered").invoke(warp) &&
                !(boolean) nodeType.getMethod("getTriggered").invoke(decoy) && client.player.getYRot() == yawBeforeSkip,
                "Skip did not attempt the off-ring Etherwarp in the current chain without performing the stalled step");
            check(routeMessages(client, history, "Item CSB_FIXTURE_MISSING_ITEM not found") == 0, "A skipped operation ran before Etherwarp");
            client.player.setPos(origin);

            routeType.getMethod("updateCache", roomClass).invoke(routes, room);
            post.invoke(tick.newInstance());
            sendKey(client, key, com.mojang.blaze3d.platform.InputConstants.PRESS);
            sendKey(client, key, com.mojang.blaze3d.platform.InputConstants.RELEASE);
            post.invoke(tick.newInstance());
            check((boolean) nodeType.getMethod("getTriggered").invoke(warp), "The configured skip key waited for the stall notice");

            roomClass.getMethod("setSecretsFound", Integer.class).invoke(room, 2);
            routeType.getMethod("updateCache", roomClass).invoke(routes, room);
            post.invoke(tick.newInstance());
            check((boolean) nodeType.getMethod("getTriggered").invoke(rotate), "A completed room still waited for secret events");
            roomClass.getMethod("setSecretsFound", Integer.class).invoke(room, (Object) null);
            // Several imported rooms list an outgoing warp before the secret action at the same anchor.
            nodeType.getMethod("setChain", chain.getDeclaringClass()).invoke(rotate, (Object) null);
            nodeType.getMethod("setChain", chain.getDeclaringClass()).invoke(warp, (Object) null);
            nodeType.getMethod("setRelative", vec).invoke(warp, relative.invoke(room, origin.add(0, .16, 0)));
            routeNodes.getClass().getMethod("put", Object.class, Object.class)
                .invoke(routeNodes, fixture, new java.util.ArrayList<>(List.of(warp, rotate, decoy)));
            routeType.getMethod("updateCache", roomClass).invoke(routes, room);
            post.invoke(tick.newInstance());
            expireAutoRouteWait(routeType, routes);
            post.invoke(tick.newInstance());
            client.player.setPos(origin.add(.78, 0, 0));
            post.invoke(tick.newInstance());
            sendKey(client, key, com.mojang.blaze3d.platform.InputConstants.PRESS);
            sendKey(client, key, com.mojang.blaze3d.platform.InputConstants.RELEASE);
            post.invoke(tick.newInstance());
            check((boolean) nodeType.getMethod("getTriggered").invoke(warp) &&
                !(boolean) nodeType.getMethod("getTriggered").invoke(decoy),
                "The skip key lost a reported secret wait after leaving its ring or chose the wrong imported warp");
            client.player.setPos(origin);
            client.level.setBlock(block, originalBlock, 3);
            verifyAutoRouteBlast(client, routeType, routes, routeNodes, fixture, roomClass, room, history);
            verifyAutoRouteBat(client, routeType, routes, routeNodes, fixture, roomClass, room);
            verifyAutoRouteChainedWarp(client, routeType, routes, routeNodes, fixture, roomClass, room);
            verifyAutoRouteBreakerHandoff(client, routeType, routes, routeNodes, fixture, roomClass, room, history);
            verifyAutoRoutePuzzleWait(client, routeType, routes, routeNodes, roomClass, room, history);
        } finally {
            skipKey.getClass().getMethod("reset").invoke(skipKey);
            client.player.setPos(origin);
            inventory.setItem(slot, originalItem);
            input.set(client.player, originalInput);
            client.level.setBlock(block, originalBlock, 3);
            for (var entry : toggles.entrySet()) {
                entry.getKey().getClass().getMethod("setEnabled", boolean.class).invoke(entry.getKey(), entry.getValue());
            }
        }
        System.out.println("CSB_AUTOROUTES_STALL_RECOVERY_OK");
    }

    private static void expireAutoRouteWait(Class<?> routeType, Object routes) throws ReflectiveOperationException {
        var stall = routeType.getDeclaredField("stall");
        stall.setAccessible(true);
        var wait = stall.get(routes);
        check(wait != null, "Auto Routes did not begin tracking the wait");
        var since = wait.getClass().getDeclaredField("since");
        since.setAccessible(true);
        since.setLong(wait, System.nanoTime() - 4_000_000_000L);
    }

    private static long routeMessages(Minecraft client, java.lang.reflect.Field history, String reason) throws IllegalAccessException {
        return chatMessages(client, history).stream()
            .filter(message -> message.contains("[csb] Auto Routes:") && message.contains(reason))
            .count();
    }

    private static List<String> chatMessages(Minecraft client, java.lang.reflect.Field history) throws IllegalAccessException {
        return ((List<?>) history.get(ClientUiAccess.chat(client))).stream()
            .map(net.minecraft.client.multiplayer.chat.GuiMessage.class::cast)
            .map(message -> net.minecraft.ChatFormatting.stripFormatting(message.content().getString()))
            .toList();
    }

    private static void verifyAutoRouteBlast(Minecraft client, Class<?> routeType, Object routes, Object routeNodes,
                                            String fixture, Class<?> roomClass, Object room, java.lang.reflect.Field history)
        throws ReflectiveOperationException {
        var boom = Class.forName("com.customcosmetics.dungeon.api.autoroutes.nodes.BoomNode");
        var node = boom.getConstructor().newInstance();
        var warpType = Class.forName("com.customcosmetics.dungeon.api.autoroutes.nodes.EtherwarpNode");
        var warp = warpType.getConstructor().newInstance();
        var position = client.player.position();
        var vec = net.minecraft.world.phys.Vec3.class;
        var relative = roomClass.getMethod("getRelativeCoords", vec);
        var clicked = net.minecraft.core.BlockPos.containing(position).offset(2, 0, 0);
        var wall = clicked.offset(0, 1, 1);
        var destination = clicked.offset(2, 1, 0);
        boom.getMethod("setRelative", vec).invoke(node, relative.invoke(room, position));
        boom.getMethod("setTarget", vec).invoke(node, relative.invoke(room, net.minecraft.world.phys.Vec3.atCenterOf(clicked)));
        warpType.getMethod("setRelative", vec).invoke(warp, relative.invoke(room, position.add(0, .16, 0)));
        warpType.getMethod("setTarget", vec).invoke(warp, relative.invoke(room, net.minecraft.world.phys.Vec3.atCenterOf(destination)));
        routeNodes.getClass().getMethod("put", Object.class, Object.class)
            .invoke(routeNodes, fixture, new java.util.ArrayList<>(List.of(node, warp)));
        routeType.getMethod("updateCache", roomClass).invoke(routes, room);
        var original = new java.util.LinkedHashMap<net.minecraft.core.BlockPos, net.minecraft.world.level.block.state.BlockState>();
        for (var block : List.of(clicked, wall, destination)) original.put(block, client.level.getBlockState(block));
        var inventory = client.player.getInventory();
        int slot = inventory.getSelectedSlot();
        var held = inventory.getItem(slot);
        var tick = Class.forName("com.customcosmetics.dungeon.api.events.TickEvent$Start").getConstructor();
        var post = tick.getDeclaringClass().getMethod("post");
        try {
            inventory.setItem(slot, routeItem("SUPERBOOM_TNT"));
            client.level.setBlock(clicked, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            client.level.setBlock(wall, net.minecraft.world.level.block.Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), 3);
            client.level.setBlock(destination, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            post.invoke(tick.newInstance());
            expireAutoRouteWait(routeType, routes);
            post.invoke(tick.newInstance());
            check(routeMessages(client, history, "Superboom TNT passage change was not confirmed") == 1, "Unconfirmed TNT placement was not diagnosed");
            check(!(boolean) boom.getMethod("getTriggered").invoke(node), "TNT step completed while the wall remained");
            client.level.setBlock(wall, net.minecraft.world.level.block.Blocks.CAVE_AIR.defaultBlockState(), 3);
            inventory.setItem(slot, routeItem("ASPECT_OF_THE_VOID"));
            post.invoke(tick.newInstance());
            check((boolean) boom.getMethod("getTriggered").invoke(node) &&
                client.level.getBlockState(clicked).is(net.minecraft.world.level.block.Blocks.STONE),
                "TNT step waited for the clicked support instead of the broken wall");
            post.invoke(tick.newInstance());
            check((boolean) warpType.getMethod("getTriggered").invoke(warp), "Etherwarp did not follow the opened TNT wall");
        } finally {
            inventory.setItem(slot, held);
            for (var entry : original.entrySet()) client.level.setBlock(entry.getKey(), entry.getValue(), 3);
        }
    }

    private static void verifyEtherwarpOnlyRouteStart(Minecraft client, Class<?> routeType, Object routes, Object routeNodes,
                                                     String fixture, Class<?> roomClass, Object room, Object node)
        throws ReflectiveOperationException {
        var settingType = Class.forName("com.customcosmetics.dungeon.module.settings.Setting");
        var getName = settingType.getMethod("getName");
        Object gate = null;
        for (Object setting : (List<?>) routeType.getMethod("getSettings").invoke(routes)) {
            if ("Etherwarp Only Start".equals(getName.invoke(setting))) gate = setting;
        }
        check(gate != null, "Missing Etherwarp-only start setting");
        var set = gate.getClass().getMethod("setEnabled", boolean.class);
        var wasEnabled = (boolean) gate.getClass().getMethod("getEnabled").invoke(gate);
        var tick = Class.forName("com.customcosmetics.dungeon.api.events.TickEvent$Start").getConstructor();
        var post = tick.getDeclaringClass().getMethod("post");
        var click = Class.forName("com.customcosmetics.dungeon.api.events.MouseEvent$Click").getConstructor(int.class, boolean.class);
        var sent = Class.forName("com.customcosmetics.dungeon.api.events.PacketEvent$Sent").getConstructor(net.minecraft.network.protocol.Packet.class);
        var received = Class.forName("com.customcosmetics.dungeon.api.events.PacketEvent$Received").getConstructor(net.minecraft.network.protocol.Packet.class);
        var relative = node.getClass().getMethod("setRelative", net.minecraft.world.phys.Vec3.class);
        var triggered = node.getClass().getMethod("getTriggered");
        var update = routeType.getMethod("updateCache", roomClass);
        var start = client.player.position();
        var block = net.minecraft.core.BlockPos.containing(start).offset(4, 6, 0);
        var blockState = client.level.getBlockState(block);
        var landing = new net.minecraft.world.phys.Vec3(block.getX() + .5, block.getY() + 1, block.getZ() + .5);
        var origin = landing.add(0, 4, 0);
        var recorded = landing.add(.32, .16, 0);
        var inventory = client.player.getInventory();
        var slot = inventory.getSelectedSlot();
        var held = inventory.getItem(slot);
        try {
            set.invoke(gate, true);
            node.getClass().getMethod("setAwaits", List.class).invoke(node, (Object) null);
            node.getClass().getMethod("setStart", Boolean.class).invoke(node, true);
            relative.invoke(node, roomClass.getMethod("getRelativeCoords", net.minecraft.world.phys.Vec3.class).invoke(room, recorded));
            routeNodes.getClass().getMethod("put", Object.class, Object.class)
                .invoke(routeNodes, fixture, new java.util.ArrayList<>(List.of(node)));
            update.invoke(routes, room);
            check(recorded.distanceToSqr((net.minecraft.world.phys.Vec3) node.getClass().getMethod("getPos").invoke(node)) < 1e-9,
                "Fixture route node is not on the landing block");
            client.level.setBlock(block, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);

            client.player.setPos(landing);
            post.invoke(tick.newInstance());
            check(!(boolean) triggered.invoke(node), "Walking onto the starting node began a route");
            check(!(boolean) post.invoke(click.newInstance(0, true)), "A left click bypassed the Etherwarp start gate");

            var conduit = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK);
            var tag = new net.minecraft.nbt.CompoundTag();
            tag.putString("id", "ETHERWARP_CONDUIT");
            conduit.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
            inventory.setItem(slot, conduit);
            client.player.setPos(origin);
            post.invoke(sent.newInstance(new net.minecraft.network.protocol.game.ServerboundUseItemOnPacket(
                net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(
                    landing, net.minecraft.core.Direction.UP, block, false), 0)));
            client.player.setPos(landing);
            post.invoke(tick.newInstance());
            check(!(boolean) triggered.invoke(node), "An unconfirmed Etherwarp began a route");
            post.invoke(received.newInstance(routePositionPacket(landing)));
            post.invoke(tick.newInstance());
            check((boolean) triggered.invoke(node), "A confirmed manual Etherwarp did not start the route");

            update.invoke(routes, room);
            var vec = Class.forName("com.customcosmetics.dungeon.api.vec.MutableVec3");
            var expectMapEtherwarp = java.util.Arrays.stream(routeType.getMethods())
                .filter(method -> method.getName().startsWith("expectMapEtherwarp"))
                .findFirst().orElseThrow();
            expectMapEtherwarp.invoke(routes, vec.getConstructor(net.minecraft.world.phys.Vec3.class).newInstance(landing));
            var executorType = Class.forName("com.customcosmetics.dungeon.module.impl.dungeon.autoclear.executor.ClearExecutor");
            var busy = executorType.getDeclaredField("active");
            busy.setAccessible(true);
            try {
                busy.setBoolean(null, true);
                post.invoke(received.newInstance(routePositionPacket(landing)));
                post.invoke(tick.newInstance());
                check(!(boolean) triggered.invoke(node), "Auto Routes started before the map path finished");
            } finally {
                busy.setBoolean(null, false);
            }
            post.invoke(tick.newInstance());
            check((boolean) triggered.invoke(node), "The Interactive Map's final Etherwarp did not start the route");
            client.player.setPos(origin);
            post.invoke(tick.newInstance());
            client.player.setPos(landing);
            post.invoke(tick.newInstance());
            check(!(boolean) triggered.invoke(node), "Walking back restarted the route");
        } finally {
            inventory.setItem(slot, held);
            client.level.setBlock(block, blockState, 3);
            client.player.setPos(start);
            set.invoke(gate, wasEnabled);
        }
        System.out.println("CSB_AUTOROUTES_ETHERWARP_START_OK");
    }

    private static void verifyAutoRouteBat(Minecraft client, Class<?> routeType, Object routes, Object routeNodes,
                                          String fixture, Class<?> roomClass, Object room) throws ReflectiveOperationException {
        var type = Class.forName("com.customcosmetics.dungeon.api.autoroutes.nodes.UseItemNode");
        var node = type.getConstructor().newInstance();
        var secret = Class.forName("com.customcosmetics.dungeon.api.autoroutes.awaits.SecretAwait").getConstructor(int.class).newInstance(1);
        type.getMethod("setItem", String.class).invoke(node, "STARRED_BAT_WAND");
        type.getMethod("setAwaits", List.class).invoke(node, new java.util.ArrayList<>(List.of(secret)));
        placeAutoRouteNode(client, routeType, routes, routeNodes, fixture, roomClass, room, node);
        var inventory = client.player.getInventory();
        int originalSlot = inventory.getSelectedSlot();
        int wandSlot = (originalSlot + 1) % 9;
        var original = inventory.getItem(wandSlot);
        var tick = Class.forName("com.customcosmetics.dungeon.api.events.TickEvent$Start").getConstructor();
        var post = tick.getDeclaringClass().getMethod("post");
        try {
            inventory.setItem(wandSlot, routeItem("BAT_WAND"));
            post.invoke(tick.newInstance());
            check(inventory.getSelectedSlot() == wandSlot && !(boolean) type.getMethod("getTriggered").invoke(node),
                "Bat node did not select the regular Spirit Sceptre before waiting for the secret");
            var bat = Class.forName("com.customcosmetics.dungeon.api.events.DungeonEvent$Secret$Bat").getConstructor();
            post.invoke(bat.newInstance());
            post.invoke(tick.newInstance());
            check((boolean) type.getMethod("getTriggered").invoke(node), "Bat node did not finish after its secret event");
        } finally {
            inventory.setSelectedSlot(originalSlot);
            inventory.setItem(wandSlot, original);
        }
    }

    private static void verifyAutoRouteChainedWarp(Minecraft client, Class<?> routeType, Object routes, Object routeNodes,
                                                  String fixture, Class<?> roomClass, Object room) throws ReflectiveOperationException {
        var warpType = Class.forName("com.customcosmetics.dungeon.api.autoroutes.nodes.EtherwarpNode");
        var warp = warpType.getConstructor().newInstance();
        var rotateType = Class.forName("com.customcosmetics.dungeon.api.autoroutes.nodes.RotateNode");
        var rotate = rotateType.getConstructor().newInstance();
        var originalPos = client.player.position();
        var block = net.minecraft.core.BlockPos.containing(originalPos).offset(4, 6, 0);
        var originalBlock = client.level.getBlockState(block);
        var target = new net.minecraft.world.phys.Vec3(block.getX(), block.getY() + .99, block.getZ());
        var landing = new net.minecraft.world.phys.Vec3(block.getX() + .5, block.getY() + 1, block.getZ() + .5);
        var origin = new net.minecraft.world.phys.Vec3(target.x, landing.y + 4, target.z);
        var inventory = client.player.getInventory();
        int slot = inventory.getSelectedSlot();
        var originalItem = inventory.getItem(slot);
        var playerInput = net.minecraft.client.player.LocalPlayer.class.getDeclaredField("lastSentInput");
        playerInput.setAccessible(true);
        var originalInput = playerInput.get(client.player);
        var vec = net.minecraft.world.phys.Vec3.class;
        var relative = roomClass.getMethod("getRelativeCoords", vec);
        var tick = Class.forName("com.customcosmetics.dungeon.api.events.TickEvent$Start").getConstructor();
        var post = tick.getDeclaringClass().getMethod("post");
        try {
            client.player.setPos(origin);
            client.level.setBlock(block, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            inventory.setItem(slot, routeItem("ASPECT_OF_THE_END", true));
            playerInput.set(client.player, new net.minecraft.world.entity.player.Input(false, false, false, false, false, true, false));
            var teleport = Class.forName("com.customcosmetics.dungeon.utils.skyblock.item.TeleportUtils");
            var hit = teleport.getMethod("traverseVoxels", vec, vec, boolean.class)
                .invoke(teleport.getField("INSTANCE").get(null), origin.add(0, 1.27, 0), target, true);
            check(block.equals(hit.getClass().getMethod("getPos").invoke(hit)), "A vertical ray stalled on the integer X/Z boundary");
            warpType.getMethod("setRelative", vec).invoke(warp, relative.invoke(room, origin));
            warpType.getMethod("setTarget", vec).invoke(warp, relative.invoke(room, target));
            rotateType.getMethod("setRelative", vec).invoke(rotate, relative.invoke(room, landing));
            routeNodes.getClass().getMethod("put", Object.class, Object.class)
                .invoke(routeNodes, fixture, new java.util.ArrayList<>(List.of(warp, rotate)));
            routeType.getMethod("updateCache", roomClass).invoke(routes, room);
            post.invoke(tick.newInstance());
            check((boolean) warpType.getMethod("getTriggered").invoke(warp), "Fixture did not queue the first Etherwarp");
            post.invoke(tick.newInstance());
            check((boolean) rotateType.getMethod("getTriggered").invoke(rotate) && client.player.position().equals(origin),
                "The next route action waited for the previous Etherwarp acknowledgement");
        } finally {
            playerInput.set(client.player, originalInput);
            inventory.setItem(slot, originalItem);
            client.level.setBlock(block, originalBlock, 3);
            client.player.setPos(originalPos);
        }
    }

    private static void placeAutoRouteNode(Minecraft client, Class<?> routeType, Object routes, Object routeNodes,
                                           String fixture, Class<?> roomClass, Object room, Object node) throws ReflectiveOperationException {
        var vec = net.minecraft.world.phys.Vec3.class;
        node.getClass().getMethod("setRelative", vec).invoke(node, roomClass.getMethod("getRelativeCoords", vec).invoke(room, client.player.position()));
        routeNodes.getClass().getMethod("put", Object.class, Object.class)
            .invoke(routeNodes, fixture, new java.util.ArrayList<>(List.of(node)));
        routeType.getMethod("updateCache", roomClass).invoke(routes, room);
    }

    private static void verifyAutoRouteBreakerHandoff(Minecraft client, Class<?> routeType, Object routes, Object routeNodes,
                                                      String fixture, Class<?> roomClass, Object room, java.lang.reflect.Field history)
        throws ReflectiveOperationException {
        var breakerType = Class.forName("com.customcosmetics.dungeon.api.autoroutes.nodes.BreakerNode");
        var breaker = breakerType.getConstructor().newInstance();
        var warpType = Class.forName("com.customcosmetics.dungeon.api.autoroutes.nodes.EtherwarpNode");
        var warp = warpType.getConstructor().newInstance();
        var raycast = Class.forName("com.customcosmetics.dungeon.api.autoroutes.awaits.RaycastAwait").getConstructor().newInstance();
        var vec = net.minecraft.world.phys.Vec3.class;
        var blockType = net.minecraft.core.BlockPos.class;
        var relative = roomClass.getMethod("getRelativeCoords", vec);
        var originalPos = client.player.position();
        var feet = net.minecraft.core.BlockPos.containing(originalPos);
        var origin = new net.minecraft.world.phys.Vec3(feet.getX() + .5, originalPos.y, feet.getZ() - .15);
        var broken = feet.offset(1, 1, -1);
        var cover = feet.offset(2, 1, -1);
        var destination = feet.offset(4, 1, 0);
        var target = new net.minecraft.world.phys.Vec3(destination.getX() + .25, destination.getY() + .5, destination.getZ() + .02);
        var positions = List.of(broken, cover, destination);
        var originalBlocks = positions.stream().map(client.level::getBlockState).toList();
        var tick = Class.forName("com.customcosmetics.dungeon.api.events.TickEvent$Start").getConstructor();
        var post = tick.getDeclaringClass().getMethod("post");
        try {
            client.player.setPos(origin);
            for (var block : positions) client.level.setBlock(block, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            breakerType.getMethod("setRelative", vec).invoke(breaker, relative.invoke(room, origin));
            breakerType.getMethod("setBlocks", List.class).invoke(breaker,
                List.of(roomClass.getMethod("getRelativeCoords", blockType).invoke(room, broken)));
            warpType.getMethod("setRelative", vec).invoke(warp, relative.invoke(room, origin.add(0, .16, 0)));
            warpType.getMethod("setTarget", vec).invoke(warp, relative.invoke(room, target));
            warpType.getMethod("setAwaits", List.class).invoke(warp, new java.util.ArrayList<>(List.of(raycast)));
            routeNodes.getClass().getMethod("put", Object.class, Object.class)
                .invoke(routeNodes, fixture, new java.util.ArrayList<>(List.of(breaker, warp)));
            routeType.getMethod("updateCache", roomClass).invoke(routes, room);
            post.invoke(tick.newInstance());
            expireAutoRouteWait(routeType, routes);
            post.invoke(tick.newInstance());
            check(routeMessages(client, history, "Route action did not finish (dungeon_breaker)") == 1,
                "Dungeonbreaker fixture did not enter its reported stall");
            client.level.setBlock(broken, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            post.invoke(tick.newInstance());
            check((boolean) breakerType.getMethod("getTriggered").invoke(breaker), "Dungeonbreaker did not see the final block disappear");
            post.invoke(tick.newInstance());
            var teleport = Class.forName("com.customcosmetics.dungeon.utils.skyblock.item.TeleportUtils");
            var etherRaycast = teleport.getMethod("traverseVoxels", vec, vec, boolean.class);
            var eye = origin.add(0, 1.27, 0);
            Object centerHit = etherRaycast.invoke(teleport.getField("INSTANCE").get(null), eye,
                net.minecraft.world.phys.Vec3.atCenterOf(destination), true);
            check((boolean) warpType.getMethod("getTriggered").invoke(warp), "Etherwarp did not follow Dungeonbreaker automatically: " + centerHit);
            var alternate = warpType.getDeclaredField("alternativeAim");
            alternate.setAccessible(true);
            check(alternate.get(warp) != null, "Etherwarp did not find a different visible aim on its blocked target block");
        } finally {
            client.player.setPos(originalPos);
            for (int i = 0; i < positions.size(); i++) client.level.setBlock(positions.get(i), originalBlocks.get(i), 3);
        }
    }

    private static void verifyAutoRoutePuzzleWait(Minecraft client, Class<?> routeType, Object routes, Object routeNodes,
                                                  Class<?> roomClass, Object room, java.lang.reflect.Field history)
        throws ReflectiveOperationException {
        String roomName = "Tic Tac Toe";
        var put = routeNodes.getClass().getMethod("put", Object.class, Object.class);
        var previous = routeNodes.getClass().getMethod("get", Object.class).invoke(routeNodes, roomName);
        var originalData = roomClass.getMethod("getData").invoke(room);
        var roomData = originalData.getClass();
        var roomType = Class.forName("com.customcosmetics.dungeon.api.skyblock.dungeon.odonscanning.tiles.RoomType");
        var roomState = Class.forName("com.customcosmetics.dungeon.api.skyblock.dungeon.odonscanning.tiles.RoomState");
        var puzzleData = roomData.getConstructor(String.class, roomType, List.class, int.class, int.class, int.class,
            roomState, String.class).newInstance(roomName, roomType.getField("PUZZLE").get(null),
            List.of(1), 0, 2, 0, roomState.getField("DISCOVERED").get(null), "1x1");
        var setData = roomClass.getMethod("setData", roomData);
        var puzzle = Class.forName("com.customcosmetics.dungeon.api.skyblock.dungeon.enums.Puzzle");
        var status = Class.forName("com.customcosmetics.dungeon.api.skyblock.dungeon.enums.PuzzleStatus");
        var ttt = puzzle.getField("TTT").get(null);
        var setStatus = puzzle.getMethod("setStatus", status);
        var previousStatus = puzzle.getMethod("getStatus").invoke(ttt);
        try {
            setData.invoke(room, puzzleData);
            setStatus.invoke(ttt, Class.forName(status.getName() + "$Incomplete").getField("INSTANCE").get(null));
            var type = Class.forName("com.customcosmetics.dungeon.api.autoroutes.nodes.EtherwarpNode");
            var node = type.getConstructor().newInstance();
            var raycast = Class.forName("com.customcosmetics.dungeon.api.autoroutes.awaits.RaycastAwait").getConstructor().newInstance();
            var vec = net.minecraft.world.phys.Vec3.class;
            type.getMethod("setTarget", vec).invoke(node, client.player.position().add(150, 0, 0));
            type.getMethod("setAwaits", List.class).invoke(node, new java.util.ArrayList<>(List.of(raycast)));
            placeAutoRouteNode(client, routeType, routes, routeNodes, roomName, roomClass, room, node);
            var tick = Class.forName("com.customcosmetics.dungeon.api.events.TickEvent$Start").getConstructor();
            var post = tick.getDeclaringClass().getMethod("post");
            post.invoke(tick.newInstance());
            expireAutoRouteWait(routeType, routes);
            post.invoke(tick.newInstance());
            check(routeMessages(client, history, "Etherwarp path or landing is blocked") == 0,
                "Tic Tac Toe's unopened passage was reported as an Etherwarp failure");
            setStatus.invoke(ttt, Class.forName(status.getName() + "$Completed").getField("INSTANCE").get(null));
            post.invoke(tick.newInstance());
            expireAutoRouteWait(routeType, routes);
            post.invoke(tick.newInstance());
            check(routeMessages(client, history, "Etherwarp path or landing is blocked") == 1,
                "A blocked passage stopped reporting after Tic Tac Toe was complete");
        } finally {
            setStatus.invoke(ttt, previousStatus);
            setData.invoke(room, originalData);
            if (previous == null) routeNodes.getClass().getMethod("remove", Object.class).invoke(routeNodes, roomName);
            else put.invoke(routeNodes, roomName, previous);
        }
    }

    private static net.minecraft.world.item.ItemStack routeItem(String id) {
        return routeItem(id, false);
    }

    private static net.minecraft.world.item.ItemStack routeItem(String id, boolean ethermerge) {
        var item = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PAPER);
        var data = new net.minecraft.nbt.CompoundTag();
        data.putString("id", id);
        if (ethermerge) data.putBoolean("ethermerge", true);
        item.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(data));
        return item;
    }

    private static void verifyWaterBoardReentry(Minecraft client, Class<?> roomClass, Object room)
        throws ReflectiveOperationException {
        var originalData = roomClass.getMethod("getData").invoke(room);
        var dataType = originalData.getClass();
        var roomType = Class.forName("com.customcosmetics.dungeon.api.skyblock.dungeon.odonscanning.tiles.RoomType");
        var roomState = Class.forName("com.customcosmetics.dungeon.api.skyblock.dungeon.odonscanning.tiles.RoomState");
        var data = dataType.getConstructor(String.class, roomType, List.class, int.class, int.class, int.class, roomState, String.class)
            .newInstance("Water Board", roomType.getField("PUZZLE").get(null), List.of(1), 0, 0, 0,
                roomState.getField("DISCOVERED").get(null), "1x1");
        var setData = roomClass.getMethod("setData", dataType);
        var puzzleType = Class.forName("com.customcosmetics.dungeon.module.impl.dungeon.puzzlesolvers.PuzzleSolvers");
        var puzzles = puzzleType.getField("INSTANCE").get(null);
        var toggle = puzzleType.getMethod("toggle");
        boolean wasEnabled = (boolean) puzzleType.getMethod("getEnabled").invoke(puzzles);
        if (!wasEnabled) toggle.invoke(puzzles);

        var boardType = Class.forName("com.customcosmetics.dungeon.module.impl.dungeon.puzzlesolvers.impl.WaterBoardSolver");
        var board = boardType.getField("INSTANCE").get(null);
        var pattern = boardType.getDeclaredField("patternIdentifier");
        var paused = boardType.getDeclaredField("paused");
        var restoring = boardType.getDeclaredField("restoring");
        var ticks = boardType.getDeclaredField("tickCounter");
        for (var field : List.of(pattern, paused, restoring, ticks)) field.setAccessible(true);
        var scan = boardType.getDeclaredMethod("scan", boolean.class);
        var getPlan = boardType.getDeclaredMethod("getSolutionList");
        scan.setAccessible(true);
        getPlan.setAccessible(true);
        var roomEvent = Class.forName("com.customcosmetics.dungeon.api.events.DungeonEvent$Room$Enter").getConstructor(roomClass);
        var post = roomEvent.getDeclaringClass().getMethod("post");
        var packetEvent = Class.forName("com.customcosmetics.dungeon.api.events.PacketEvent$ReceivedPost").getConstructor(net.minecraft.network.protocol.Packet.class);
        var blockType = net.minecraft.core.BlockPos.class;
        var real = roomClass.getMethod("getRealCoords", blockType);
        var levers = new java.util.ArrayList<net.minecraft.core.BlockPos>();
        var originalBlocks = new java.util.LinkedHashMap<net.minecraft.core.BlockPos, net.minecraft.world.level.block.state.BlockState>();
        var leverState = net.minecraft.world.level.block.Blocks.LEVER.defaultBlockState();
        var powered = leverState.setValue(net.minecraft.world.level.block.LeverBlock.POWERED, true);
        try {
            setData.invoke(room, data);
            for (var position : List.of(new net.minecraft.core.BlockPos(20,61,10), new net.minecraft.core.BlockPos(20,61,15),
                new net.minecraft.core.BlockPos(20,61,20), new net.minecraft.core.BlockPos(10,61,20), new net.minecraft.core.BlockPos(10,61,15),
                new net.minecraft.core.BlockPos(10,61,10), new net.minecraft.core.BlockPos(15,60,5))) {
                var block = (net.minecraft.core.BlockPos) real.invoke(room, position);
                levers.add(block);
                originalBlocks.put(block, client.level.getBlockState(block));
                client.level.setBlock(block, leverState, 3);
            }
            for (var marker : List.of(new net.minecraft.core.BlockPos(15,56,19), new net.minecraft.core.BlockPos(15,56,18),
                new net.minecraft.core.BlockPos(15,56,17), new net.minecraft.core.BlockPos(14,77,27))) {
                var block = (net.minecraft.core.BlockPos) real.invoke(room, marker);
                originalBlocks.put(block, client.level.getBlockState(block));
                client.level.setBlock(block, net.minecraft.world.level.block.Blocks.TERRACOTTA.defaultBlockState(), 3);
            }
            post.invoke(roomEvent.newInstance(room));
            scan.invoke(board, false);
            check(pattern.getInt(null) == 0, "Water Board failed to recognize the starting layout");
            var plan = (List<?>) getPlan.invoke(board);
            Object first = plan.getFirst().getClass().getMethod("getFirst").invoke(plan.getFirst());
            var getLeverPosition = first.getClass().getMethod("getLeverPos");
            getLeverPosition.setAccessible(true);
            var lever = (net.minecraft.core.BlockPos) getLeverPosition.invoke(first);
            post.invoke(packetEvent.newInstance(new net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket(lever, leverState)));
            check(((List<?>) getPlan.invoke(board)).size() == plan.size(), "An unchanged lever advanced the Water Board");
            client.level.setBlock(lever, powered, 3);
            post.invoke(packetEvent.newInstance(new net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket(lever, powered)));
            check(((List<?>) getPlan.invoke(board)).size() == plan.size() - 1, "A server-confirmed lever did not advance the Water Board");
            var wrong = levers.getFirst();
            client.level.setBlock(wrong, powered, 3);
            post.invoke(packetEvent.newInstance(new net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket(wrong, powered)));
            check(paused.getBoolean(null), "An out-of-sequence lever did not pause the Water Board");
            post.invoke(roomEvent.newInstance(new Object[]{null}));
            post.invoke(roomEvent.newInstance(room));
            scan.invoke(board, false);
            check(restoring.getBoolean(null) && !paused.getBoolean(null), "Re-entering Water Board did not re-read the changed levers");
            for (var pos : levers) client.level.setBlock(pos, leverState, 3);
            scan.invoke(board, false);
            ticks.setInt(null, ticks.getInt(null) + 41);
            scan.invoke(board, false);
            check(pattern.getInt(null) == 0 && ((List<?>) getPlan.invoke(board)).size() == plan.size(),
                "Water Board did not start a fresh plan after the levers returned to their starting positions");
        } finally {
            post.invoke(roomEvent.newInstance(new Object[]{null}));
            setData.invoke(room, originalData);
            for (var entry : originalBlocks.entrySet()) client.level.setBlock(entry.getKey(), entry.getValue(), 3);
            if (!wasEnabled) toggle.invoke(puzzles);
        }
        System.out.println("CSB_WATER_BOARD_REENTRY_OK");
    }

    private static net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket routePositionPacket(net.minecraft.world.phys.Vec3 position) {
        return new net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket(0,
            new net.minecraft.world.entity.PositionMoveRotation(position, net.minecraft.world.phys.Vec3.ZERO, 0, 0), java.util.Set.of());
    }

    private static void verifyDungeonModules() {
        try {
            var klass = Class.forName("com.customcosmetics.dungeon.module.ModuleManager");
            var modules = (java.util.List<?>) klass.getMethod("getModules").invoke(klass.getField("INSTANCE").get(null));
            var moduleClass = Class.forName("com.customcosmetics.dungeon.module.Module");
            var label = moduleClass.getMethod("getName");
            var settings = moduleClass.getMethod("getSettings");
            var names = new java.util.HashSet<String>();
            for (var module : modules) {
                String name = (String) label.invoke(module);
                names.add(name);
                check(!((java.util.List<?>) settings.invoke(module)).isEmpty(), "Missing upstream key/settings for " + name);
            }
            check(names.size() == modules.size() && names.equals(java.util.Set.of(
                "Loadout Keybinds", "Pet Keybinds", "Slot Binds", "Slayer Nametags",
                "Crystal Hollows Map", "Auto Lasso", "Auto Blood Rush", "Auto Routes", "Interactive Map",
                "Auto Croesus", "Auto Door Opener", "Blood Camp", "Dungeon Abilities", "Dungeon Breaker",
                "Dungeon ESP", "Puzzle Solvers", "Secrets", "Arrow Align", "Auto Invincibility", "Auto Leap",
                "Barrier Boom", "Crystals", "Lights Device", "Relics", "Simon Says", "Terminals", "Wither Cloak")),
                "Dungeon manifest mismatch " + names);
        } catch (ReflectiveOperationException error) {
            throw new AssertionError("Dungeon source module did not load", error);
        }
    }

    @SuppressWarnings("unchecked")
    private static void verifyAutoCroesusDefaults(Minecraft client) {
        try {
            var type = Class.forName("com.customcosmetics.dungeon.module.impl.dungeon.AutoCroesus");
            var module = type.getField("INSTANCE").get(null);
            var setting = type.getMethod("getSettingByName", String.class).invoke(module, "Always buy");
            var list = (List<String>) setting.getClass().getMethod("getValue").invoke(setting);
            var original = List.copyOf(list);
            var history = net.minecraft.client.gui.components.ChatComponent.class.getDeclaredField("allMessages");
            history.setAccessible(true);
            String label = "Add default always buy";
            try {
                list.clear();
                ((PinkUi.Field) widget(client, "Search modules", false)).setValue("Auto Croesus");
                click(client, "Auto Croesus", false, ClientInput.MOUSE_RIGHT);
                var screen = activePane(client);
                var top = screen.getClass().getDeclaredField("cardsTop");
                top.setAccessible(true);
                var button = widget(client, label, false);
                for (int i = 0; i < 12 && !button.visible; i++) {
                    screen.mouseScrolled(button.getX() + 2, top.getInt(screen) + 2, 0, -1);
                }
                check(button.visible, "Auto Croesus defaults button could not be brought into view");
                long before = chatMessages(client, history).stream().filter(line -> line.contains("default Always buy items.")).count();
                click(client, label, false);
                check(list.size() == 13 && new java.util.HashSet<>(list).size() == 13,
                    "The defaults button did not add exactly the 13 unique entries");
                click(client, label, false);
                var notices = chatMessages(client, history).stream().filter(line -> line.contains("default Always buy items.")).toList();
                var notice = notices.isEmpty() ? "" : notices.getFirst();
                if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("chatpatches"))
                    notice = notice.replaceFirst("^\\[[0-9]{2}:[0-9]{2}:[0-9]{2}\\] ", "");
                check(notices.size() == before + 1 && notice.startsWith("[csb] Added 13"),
                    "Auto Croesus repeated a no-op notification or used the wrong chat prefix");
            } finally {
                list.clear();
                list.addAll(original);
            }
        } catch (ReflectiveOperationException error) {
            throw new AssertionError("Could not verify Auto Croesus defaults", error);
        }
        System.out.println("CSB_CROESUS_DEFAULTS_NOTICE_OK");
    }

    private static void verifyRouteImport() {
        try {
            var importer = Class.forName("com.customcosmetics.dungeon.api.autoroutes.converters.RouteImport");
            var instance = importer.getField("INSTANCE").get(null);
            var read = importer.getMethod("read", File.class);
            var config = Class.forName("com.customcosmetics.dungeon.config.ConfigSystem");
            var gson = (Gson) config.getMethod("getGson").invoke(config.getField("INSTANCE").get(null));
            Path input = Path.of("rsa-route-fixture.json");
            Files.writeString(input, """
                {"Empty":[],"Fixture":[
                  {"type":"etherwarp","localPos":{"x":-5,"y":69,"z":2},"localTarget":{"x":-11,"y":70,"z":1},
                   "radius":0.5,"start":true,"awaits":{"awaitSecrets":2,"awaitEWRaytrace":true}},
                  {"type":"aotv","localPos":{"x":-2,"y":69,"z":5},"rotationVec":{"x":1,"y":0,"z":0},
                   "radius":0.75,"start":false}
                ]}
                """);
            var routes = (Map<?, ?>) read.invoke(instance, input.toFile());
            String nativeJson = gson.toJson(routes);
            var nodes = JsonParser.parseString(nativeJson).getAsJsonObject().getAsJsonArray("Fixture");
            var ether = nodes.get(0).getAsJsonObject();
            var aotv = nodes.get(1).getAsJsonObject();
            check(ether.getAsJsonObject("relative").get("x").getAsDouble() == 10
                && ether.getAsJsonObject("target").get("x").getAsDouble() == 4, "RSA coordinate conversion was incorrect");
            var waits = ether.getAsJsonArray("awaits");
            check(waits.size() == 2 && waits.get(0).getAsJsonObject().get("amount").getAsInt() == 2
                && waits.get(1).getAsJsonObject().get("type").getAsString().equals("raycast"), "An RSA wait was lost");
            check(aotv.get("type").getAsString().equals("use_item") && aotv.get("unsneak").getAsBoolean()
                && aotv.get("item").getAsString().equals("ASPECT_OF_THE_VOID") && aotv.get("yaw").getAsFloat() == -90f,
                "Ordinary AOTV retained the wrong item or posture");
            Path nativeFile = Path.of("native-route-fixture.json");
            Files.writeString(nativeFile, nativeJson);
            var reloaded = (Map<?, ?>) read.invoke(instance, nativeFile.toFile());
            check(gson.toJson(reloaded).equals(nativeJson), "Imported routes did not round-trip in the dungeon format");
            Path supplied = Path.of("rsa-import-probe.json");
            if (Files.isRegularFile(supplied)) {
                var imported = (Map<?, ?>) read.invoke(instance, supplied.toFile());
                long count = imported.values().stream().mapToLong(nodesInRoom -> ((List<?>) nodesInRoom).size()).sum();
                check(imported.size() == 120 && count == 1851, "Some routes or nodes in the original pack were lost");
                Path converted = Path.of("routes-csb.json");
                Files.writeString(converted, gson.toJson(imported));
                check(gson.toJson(read.invoke(instance, converted.toFile())).equals(gson.toJson(imported)),
                    "Converted route pack did not round-trip");
                System.out.println("CSB_RSA_IMPORT_OK rooms=" + imported.size() + " nodes=" + count);
            }
        } catch (ReflectiveOperationException | java.io.IOException error) {
            throw new AssertionError("Route import regression", error);
        }
    }

    private static long blurPasses() {
        try {
            return (long) Class.forName(IntegratedClientPorts.typeName("motionblur", "ShaderManager"))
                .getMethod("submittedPasses").invoke(null);
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }

    private static void verifyNetworkChart(ClientGameTestContext context) {
        context.runOnClient(client -> {
            var debug = client.getDebugOverlay();
            if (debug.showNetworkCharts()) debug.toggleNetworkCharts();
            debug.getPingLogger().reset();
        });
        context.waitTicks(55);
        context.runOnClient(client -> {
            var debug = client.getDebugOverlay();
            // Odin's ClientPacketListenerMixin.alwaysSendPing keeps sampling with the charts closed.
            boolean odin = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("odin");
            check(!debug.showNetworkCharts(), "A mod opened the network overlay in the background");
            check((debug.getPingLogger().size() > 0) == odin,
                odin ? "Missing Odin background ping sample" : "Unexpected background ping sample with network charts closed");
            debug.getPingLogger().reset();
            debug.toggleNetworkCharts();
            check(debug.showNetworkCharts(), "Network overlay did not open");
        });
        context.waitFor(client -> client.getDebugOverlay().getPingLogger().size() > 0, 30);
        context.runOnClient(client -> {
            var debug = client.getDebugOverlay();
            var samples = debug.getPingLogger();
            for (int i = 0; i < samples.size(); i++) {
                long sample = samples.get(i);
                check(sample >= 0 && sample < 5000, "Invalid loopback ping sample: " + sample);
            }
            debug.toggleNetworkCharts();
            System.out.println("CSB_VANILLA_NETWORK_CHART_OK");
        });
    }

    private static void verifyMouseRefocus(Minecraft client) {
        boolean sdl = WindowAppearance.usesSdl();
        var window = client.getWindow();
        var mouse = client.mouseHandler;
        boolean previousFocus = client.isWindowActive();
        try {
            // Fabric GameTest cancels the native focus callbacks at their entry point.
            var focusedState = window.getClass().getDeclaredField("focused");
            focusedState.setAccessible(true);
            var focus = java.util.Arrays.stream(window.getClass().getDeclaredMethods())
                .filter(method -> method.getName().endsWith(sdl ? "$csb$restoreRelativeMouseMode" : "$csb$restoreMouseMode"))
                .findFirst().orElseThrow();
            focus.setAccessible(true);
            setTestWindowFocus(focusedState, focus, window, sdl, true);
            var remaining = MouseFocusRecovery.class.getDeclaredField("remainingTicks");
            remaining.setAccessible(true);
            check(remaining.getInt(null) > 0, "Window focus callback did not schedule mouse recovery");

            class TestCursor implements MouseFocusRecovery.Cursor {
                boolean hasFocus;
                boolean captured;
                int attempts;
                @Override public boolean focused(long handle) { return hasFocus; }
                @Override public boolean captured(long handle) { return captured; }
                @Override public void capture(long handle) { captured = ++attempts > 1; }
            }
            var backend = new TestCursor();
            mouse.releaseMouse();
            MouseFocusRecovery.onFocus(true, backend);
            MouseFocusRecovery.tick(client);
            check(!mouse.isMouseGrabbed() && backend.attempts == 0, "Capture attempted before native focus returned");

            backend.hasFocus = true;
            MouseFocusRecovery.tick(client);
            check(mouse.isMouseGrabbed() && backend.attempts == 1, "Minecraft's mouse grab did not recover");
            MouseFocusRecovery.tick(client);
            check(backend.captured && backend.attempts == 2, "Native capture was not retried after a failed request");
            backend.captured = false;
            MouseFocusRecovery.tick(client);
            check(backend.captured && backend.attempts == 3, "Late loss of native capture was not repaired");

            ClientUiAccess.setScreen(client, new net.minecraft.client.gui.screens.inventory.InventoryScreen(client.player));
            backend.captured = false;
            MouseFocusRecovery.onFocus(true, backend);
            MouseFocusRecovery.tick(client);
            check(!mouse.isMouseGrabbed() && backend.attempts == 3, "Refocusing grabbed the cursor inside the inventory");

            setTestWindowFocus(focusedState, focus, window, sdl, false);
            ClientUiAccess.setScreen(client, null);
            check(!mouse.isMouseGrabbed(), "Closing the inventory while unfocused unexpectedly grabbed the mouse");
            setTestWindowFocus(focusedState, focus, window, sdl, true);
            MouseFocusRecovery.onFocus(true, backend);
            MouseFocusRecovery.tick(client);
            check(mouse.isMouseGrabbed() && backend.captured, "Focus did not restore gameplay after closing an unfocused inventory");
            MouseFocusRecovery.onFocus(false, backend);
            backend.captured = false;
            MouseFocusRecovery.tick(client);
            check(!backend.captured, "Pending repair survived a second focus loss");
            System.out.println("CSB_MOUSE_REFOCUS_OK " + (sdl ? "SDL" : "GLFW"));
            verifyNativeMouseCapture(client, focusedState, focus, sdl);
            setTestWindowFocus(focusedState, focus, window, sdl, previousFocus);
        } catch (ReflectiveOperationException error) {
            throw new AssertionError("Could not verify mouse refocus", error);
        } finally {
            if (!previousFocus) mouse.releaseMouse();
            MouseFocusRecovery.onFocus(false, MouseFocusRecovery.GlfwCursor.INSTANCE);
        }
    }

    private static void setTestWindowFocus(java.lang.reflect.Field state, java.lang.reflect.Method handler,
                                           com.mojang.blaze3d.platform.Window window, boolean sdl, boolean focused)
        throws ReflectiveOperationException {
        state.setBoolean(window, focused);
        if (sdl) handler.invoke(window, focused, null);
        else handler.invoke(window, window.handle(), focused, null);
    }

    private static void verifyNativeMouseCapture(Minecraft client, java.lang.reflect.Field state,
                                                 java.lang.reflect.Method handler, boolean sdl)
        throws ReflectiveOperationException {
        var backend = sdl ? (MouseFocusRecovery.Cursor) Class.forName("com.customcosmetics.compatibility.SdlCursor")
            .getField("INSTANCE").get(null) : MouseFocusRecovery.GlfwCursor.INSTANCE;
        var window = client.getWindow();
        long handle = window.handle();
        if (!backend.focused(handle)) {
            System.out.println("CSB_MOUSE_REFOCUS_NATIVE_SKIPPED: test window has no OS focus");
            return;
        }
        setTestWindowFocus(state, handler, window, sdl, false);
        if (sdl) {
            var setRelative = Class.forName("org.lwjgl.sdl.SDLMouse").getMethod("SDL_SetWindowRelativeMouseMode", long.class, boolean.class);
            check((boolean) setRelative.invoke(null, handle, false), "Could not simulate native SDL capture loss");
        } else {
            var glfw = Class.forName("org.lwjgl.glfw.GLFW");
            glfw.getMethod("glfwSetInputMode", long.class, int.class, int.class).invoke(null, handle,
                glfw.getField("GLFW_CURSOR").getInt(null), glfw.getField("GLFW_CURSOR_NORMAL").getInt(null));
        }
        check(!backend.captured(handle), "Could not simulate native capture loss");
        setTestWindowFocus(state, handler, window, sdl, true);
        MouseFocusRecovery.tick(client);
        check(backend.captured(handle), "The window's focus callback did not repair native capture");
        System.out.println("CSB_MOUSE_REFOCUS_NATIVE_OK");
    }

    private static void verifyModuleNotification(Minecraft client, boolean expected) {
        try {
            var type = Class.forName("com.customcosmetics.gui.GameplayToggleToast")
                    .asSubclass(net.minecraft.client.gui.components.toasts.Toast.class);
            var toast = client.gui.toastManager().getToast(type, "Auto Harp");
            var enabled = type.getDeclaredField("enabled");
            enabled.setAccessible(true);
            check(toast != null && enabled.getBoolean(toast) == expected, "Wrong Auto Harp toggle notification");
        } catch (ReflectiveOperationException error) {
            throw new AssertionError("Could not verify the module notification", error);
        }
    }

    private static void verifyWindowAppearance(ClientGameTestContext context) {
        var nativeWindow = new java.util.concurrent.atomic.AtomicReference<com.sun.jna.Pointer>();
        var initialIcon = new java.util.concurrent.atomic.AtomicReference<com.sun.jna.Pointer>();
        var importedIcon = new java.util.concurrent.atomic.AtomicReference<com.sun.jna.Pointer>();
        var finished = new java.util.concurrent.atomic.AtomicReference<Boolean>();
        java.nio.file.Path fixture;
        try {
            fixture = Files.createTempFile("csb-window-icon", ".png");
            var image = new java.awt.image.BufferedImage(16, 16, java.awt.image.BufferedImage.TYPE_INT_ARGB);
            image.setRGB(8, 8, 0xFFFFA6CF);
            javax.imageio.ImageIO.write(image, "png", fixture.toFile());
        } catch (java.io.IOException error) {
            throw new AssertionError("Could not prepare window icon fixture", error);
        }
        try {
            context.runOnClient(client -> {
                if (org.lwjgl.system.Platform.get() == org.lwjgl.system.Platform.WINDOWS) {
                    nativeWindow.set(nativeWindowHandle(client.getWindow().handle()));
                    initialIcon.set(nativeWindowIcon(nativeWindow.get()));
                }
                var savedIcon = com.customcosmetics.config.CosmeticsConfigDir.getCosmeticsConfigDir().resolve("window-icon.png");
                if (WindowAppearance.iconSupported() && Files.isRegularFile(savedIcon)) {
                    verifyStartupWindowIcon(savedIcon);
                    if (nativeWindow.get() != null) {
                        int visible = com.sun.jna.NativeLibrary.getInstance("user32").getFunction("IsWindowVisible")
                            .invokeInt(new Object[]{nativeWindow.get()});
                        check(visible != 0 && initialIcon.get() != null, "The startup icon did not reach the visible Windows window");
                        check(nativeIconWidth(initialIcon.get()) >= 32, "The startup taskbar icon used a low-resolution surface");
                    }
                }
                ClientUiAccess.setScreen(client, new CosmeticsScreen(null, CosmeticsScreen.Page.WINDOW));
                var title = (PinkUi.Field) widget(client, "Window Title", false);
                title.setValue("CustomSkyBlock 窗口测试");
                click(client, "Apply Window Title", false);
                client.updateTitle();
                check("CustomSkyBlock 窗口测试".equals(ConfigManager.windowTitle), "Window title was not saved");
                if (nativeWindow.get() != null) {
                    var text = new char[256];
                    com.sun.jna.NativeLibrary.getInstance("user32").getFunction("GetWindowTextW")
                        .invokeInt(new Object[]{nativeWindow.get(), text, text.length});
                    check("CustomSkyBlock 窗口测试".equals(com.sun.jna.Native.toString(text)), "Native title did not match");
                }
                title.setValue("");
                click(client, "Apply Window Title", false);
                check(ConfigManager.windowTitle.isEmpty(), "Blank title did not reset to vanilla");
                if (WindowAppearance.iconSupported()) {
                    check(widget(client, "Choose Window Icon", false).active, "Window icon picker is inactive");
                    WindowAppearance.importIcon(client, fixture, finished::set);
                } else {
                    finished.set(true);
                }
            });
            context.waitFor(client -> finished.get() != null, 180);
            check(Boolean.TRUE.equals(finished.get()), "Could not apply imported window icon");
            context.runOnClient(client -> {
                if (!WindowAppearance.iconSupported()) return;
                if (nativeWindow.get() != null) {
                    importedIcon.set(nativeWindowIcon(nativeWindow.get()));
                    check(importedIcon.get() != null && !importedIcon.get().equals(initialIcon.get()), "Native icon did not change");
                    int width = nativeIconWidth(importedIcon.get());
                    check(width >= 32, "The taskbar icon used a " + width + "px surface");
                    System.out.println("CSB_NATIVE_TASKBAR_ICON " + width + "px " + (WindowAppearance.usesSdl() ? "SDL" : "GLFW"));
                }
                var icons = WindowAppearance.standardIcons();
                check(icons != null && icons.size() > 5, "Missing imported icon sizes");
                try {
                    java.awt.image.BufferedImage icon = null;
                    for (var supplier : icons) {
                        try (var input = supplier.get()) {
                            var image = javax.imageio.ImageIO.read(input);
                            if (image.getWidth() == 48) { icon = image; break; }
                        }
                    }
                    check(icon != null && icon.getRGB(23, 24) == 0 && icon.getRGB(24, 24) == 0xFFFFA6CF &&
                        icon.getRGB(26, 26) == 0xFFFFA6CF && icon.getRGB(27, 26) == 0, "Pixel icon edges were blurred");
                } catch (java.io.IOException error) {
                    throw new AssertionError("Could not read the generated 48 pixel icon", error);
                }
                finished.set(null);
                WindowAppearance.resetIcon(client, finished::set);
            });
            context.waitFor(client -> finished.get() != null, 180);
            check(Boolean.TRUE.equals(finished.get()), "Could not restore the game icon");
            context.runOnClient(client -> {
                check(WindowAppearance.standardIcons() == null, "Custom icon stayed enabled after reset");
                if (nativeWindow.get() != null && importedIcon.get() != null) {
                    check(!importedIcon.get().equals(nativeWindowIcon(nativeWindow.get())), "Native icon did not reset");
                }
                ClientUiAccess.setScreen(client, null);
            });
            System.out.println("CSB_WINDOW_APPEARANCE_OK");
        } finally {
            try { Files.deleteIfExists(fixture); }
            catch (java.io.IOException error) { throw new AssertionError("Could not remove window icon fixture", error); }
        }
    }

    private static void verifyStartupWindowIcon(java.nio.file.Path savedIcon) {
        try {
            var checkedSavedIcon = WindowAppearance.class.getDeclaredField("checkedSavedIcon");
            checkedSavedIcon.setAccessible(true);
            check(checkedSavedIcon.getBoolean(null), "The window reached the title screen before loading its saved icon");
            var icons = WindowAppearance.standardIcons();
            check(icons != null, "The initial window icon did not use the saved image");
            try (var stream = icons.getFirst().get()) {
                var restored = javax.imageio.ImageIO.read(stream);
                var saved = javax.imageio.ImageIO.read(savedIcon.toFile());
                if (saved.getWidth() == 16 && saved.getHeight() == 16) {
                    int center = restored.getWidth() / 2;
                    check(restored.getRGB(center, center) == saved.getRGB(8, 8), "Startup used the wrong icon pixels");
                }
            }
            System.out.println("CSB_SAVED_WINDOW_ICON_ON_STARTUP_OK");
        } catch (ReflectiveOperationException | java.io.IOException error) {
            throw new AssertionError("Could not verify the saved startup window icon", error);
        }
    }

    private static com.sun.jna.Pointer nativeWindowHandle(long handle) {
        try {
            if (!WindowAppearance.usesSdl()) {
                var win32 = Class.forName("org.lwjgl.glfw.GLFWNativeWin32");
                return new com.sun.jna.Pointer((long) win32.getMethod("glfwGetWin32Window", long.class).invoke(null, handle));
            }
            var video = Class.forName("org.lwjgl.sdl.SDLVideo");
            int properties = (int) video.getMethod("SDL_GetWindowProperties", long.class).invoke(null, handle);
            var accessor = Class.forName("org.lwjgl.sdl.SDLProperties")
                .getMethod("SDL_GetPointerProperty", int.class, CharSequence.class, long.class);
            return new com.sun.jna.Pointer((long) accessor.invoke(null, properties,
                video.getField("SDL_PROP_WINDOW_WIN32_HWND_POINTER").get(null), 0L));
        } catch (ReflectiveOperationException error) {
            throw new AssertionError("Could not read the native Windows HWND", error);
        }
    }

    private static com.sun.jna.Pointer nativeWindowIcon(com.sun.jna.Pointer window) {
        return com.sun.jna.NativeLibrary.getInstance("user32").getFunction("SendMessageW")
            .invokePointer(new Object[]{window, 0x007F, 1L, 0L});
    }

    private static int nativeIconWidth(com.sun.jna.Pointer icon) {
        int pointerSize = com.sun.jna.Native.POINTER_SIZE;
        int maskOffset = pointerSize == 8 ? 16 : 12;
        var user32 = com.sun.jna.NativeLibrary.getInstance("user32");
        var gdi32 = com.sun.jna.NativeLibrary.getInstance("gdi32");
        try (var info = new com.sun.jna.Memory(maskOffset + 2L * pointerSize);
             var bitmap = new com.sun.jna.Memory(32)) {
            check(user32.getFunction("GetIconInfo").invokeInt(new Object[]{icon, info}) != 0, "Could not inspect the Windows icon");
            var mask = info.getPointer(maskOffset);
            var color = info.getPointer(maskOffset + pointerSize);
            try {
                check(gdi32.getFunction("GetObjectW").invokeInt(new Object[]{color != null ? color : mask, 32, bitmap}) != 0,
                    "Could not inspect the Windows icon bitmap");
                return bitmap.getInt(4);
            } finally {
                var delete = gdi32.getFunction("DeleteObject");
                if (color != null) delete.invokeInt(new Object[]{color});
                if (mask != null) delete.invokeInt(new Object[]{mask});
            }
        }
    }

    private static void verifyLegacyHeldSkull(Minecraft client) {
        var skull = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PLAYER_HEAD);
        var firstPerson = net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        var leftHand = net.minecraft.world.item.ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        var gui = net.minecraft.world.item.ItemDisplayContext.GUI;
        var vanillaRight = submitHead(client, skull, firstPerson);
        var vanillaLeft = submitHead(client, skull, leftHand);
        var vanillaGui = submitHead(client, skull, gui);
        ConfigManager.legacyHeldSkull = true;
        try {
            var styledRight = submitHead(client, skull, firstPerson);
            var styledLeft = submitHead(client, skull, leftHand);
            check(!styledRight.equals(vanillaRight, 0.001f) && !styledLeft.equals(vanillaLeft, 0.001f),
                "Legacy head transforms did not run for both hands");
            check(submitHead(client, skull, gui).equals(vanillaGui, 0.001f), "Legacy head transform changed GUI items");
        } finally {
            ConfigManager.legacyHeldSkull = false;
        }
    }

    private static org.joml.Matrix4f submitHead(Minecraft client, net.minecraft.world.item.ItemStack head,
                                                net.minecraft.world.item.ItemDisplayContext display) {
        var state = new net.minecraft.client.renderer.item.ItemStackRenderState();
        client.getItemModelResolver().updateForTopItem(state, head, display, client.level, client.player, 0);
        var matrix = new org.joml.Matrix4f[1];
        var collector = (net.minecraft.client.renderer.SubmitNodeCollector) java.lang.reflect.Proxy.newProxyInstance(
            CustomSkyBlockGameTest.class.getClassLoader(), new Class<?>[] {net.minecraft.client.renderer.SubmitNodeCollector.class},
            (proxy, method, args) -> {
                if (method.getName().equals("order")) return proxy;
                if (args != null) for (Object arg : args) if (arg instanceof com.mojang.blaze3d.vertex.PoseStack pose) {
                    matrix[0] = new org.joml.Matrix4f(pose.last().pose());
                    break;
                }
                return null;
            });
        var poses = new com.mojang.blaze3d.vertex.PoseStack();
        state.submit(poses, collector, 15728880, 0, 0);
        check(matrix[0] != null && poses.last().pose().equals(new org.joml.Matrix4f(), 0.001f), "Head submission did not restore the pose");
        return matrix[0];
    }

    private static void verifyCrystalHollowsScanner(Minecraft client) {
        try {
            var scanner = Class.forName("com.customcosmetics.features.gameplay.CrystalHollowsScanner");
            var start = scanner.getDeclaredMethod("startChunk", net.minecraft.world.level.chunk.LevelChunk.class);
            var advance = scanner.getDeclaredMethod("advanceChunk", Minecraft.class);
            var reset = scanner.getDeclaredMethod("reset");
            var current = scanner.getDeclaredField("scanning");
            var markers = scanner.getDeclaredField("markers");
            var grottos = scanner.getDeclaredField("grottos");
            for (var member : java.util.List.of(start, advance, reset, current, markers, grottos)) member.setAccessible(true);
            var terrain = new net.minecraft.world.level.chunk.LevelChunk(client.level, new net.minecraft.world.level.ChunkPos(16, 20));
            var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
            for (int y = 0; y < 176; y++) for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++)
                terrain.getSections()[terrain.getSectionIndex(y)].setBlockState(x, y & 15, z, stone);
            start.invoke(null, terrain);
            int steps = 0;
            while (current.get(null) != null && steps < 500) {
                advance.invoke(null, client);
                steps++;
            }
            check(steps < 20 && ((java.util.List<?>) markers.get(null)).isEmpty(), "Scanner read ordinary stone sections");

            // Temple's distinctive block is in the section above its base. Jasper has two accepted block types.
            var ids = new String[] {"bedrock", "bedrock", "bedrock", "bedrock", "stone", "clay", "clay", "clay",
                "oak_leaves", "oak_leaves", "lime_terracotta", "lime_terracotta", "green_terracotta"};
            for (int i = 0; i < ids.length; i++) {
                int y = 30 + i;
                var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                    .getOptional(net.minecraft.resources.Identifier.withDefaultNamespace(ids[i])).orElseThrow();
                terrain.getSections()[terrain.getSectionIndex(y)].setBlockState(6, y & 15, 6, block.defaultBlockState());
            }
            for (int i = 0; i < 2; i++) {
                var id = net.minecraft.resources.Identifier.withDefaultNamespace(i == 0 ? "magenta_stained_glass" : "magenta_stained_glass_pane");
                var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(id).orElseThrow();
                terrain.getSections()[terrain.getSectionIndex(60)].setBlockState(8 + i, 12, 8, block.defaultBlockState());
            }
            start.invoke(null, terrain);
            steps = 0;
            while (current.get(null) != null && steps++ < 500) advance.invoke(null, client);
            var found = (java.util.List<?>) markers.get(null);
            var clusters = grottos.get(null);
            var grottoMarkers = clusters.getClass().getDeclaredMethod("markers");
            grottoMarkers.setAccessible(true);
            var jasper = java.util.List.copyOf((java.util.Collection<?>) grottoMarkers.invoke(clusters));
            check(found.size() == 1 && found.getFirst().toString().contains("Temple"), "Scanner missed temple across sections");
            check(jasper.size() == 1, "Scanner missed Fairy Grotto");
            var count = jasper.getFirst().getClass().getDeclaredMethod("blockCount");
            count.setAccessible(true);
            check(((net.minecraft.network.chat.Component) count.invoke(jasper.getFirst())).getString().equals("2"),
                "Scanner missed a Jasper block type");
            reset.invoke(null);
            System.out.println("CSB_CRYSTAL_HOLLOWS_PALETTE_AND_MATCHES_OK");
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }

    private static void sendKey(Minecraft client, int key, int action) {
        try {
            var method = client.keyboardHandler.getClass().getDeclaredMethod("keyPress", long.class, int.class,
                net.minecraft.client.input.KeyEvent.class);
            method.setAccessible(true);
            method.invoke(client.keyboardHandler, client.getWindow().handle(), action,
                new net.minecraft.client.input.KeyEvent(key, 0, 0));
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }

    private static void verifyTooltipContent() {
        var armor = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LEATHER_CHESTPLATE);
        var attributes = new net.minecraft.nbt.CompoundTag();
        attributes.putLong("timestamp", 1_700_000_000_000L);
        armor.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(attributes));
        armor.set(net.minecraft.core.component.DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(0x064DC3));
        var lines = new java.util.ArrayList<net.minecraft.network.chat.Component>();
        lines.add(net.minecraft.network.chat.Component.literal("Test armor"));
        lines.add(net.minecraft.network.chat.Component.literal("Gear Score: 10"));
        lines.add(net.minecraft.network.chat.Component.literal("Aqua Affinity I").withStyle(net.minecraft.ChatFormatting.GOLD));
        ConfigManager.tooltipHideGearScore = ConfigManager.tooltipShowAge = ConfigManager.tooltipShowHex = true;
        try {
            var method = com.customcosmetics.features.gameplay.TooltipTweaks.class.getDeclaredMethod("updateTooltip",
                net.minecraft.world.item.ItemStack.class, java.util.List.class, long.class, boolean.class);
            method.setAccessible(true);
            method.invoke(null, armor, lines, 1_700_086_400_000L, true);
            var actual = lines.stream().map(net.minecraft.network.chat.Component::getString).toList();
            check(actual.size() == 4 && actual.get(1).contains("#064DC3") && actual.get(2).startsWith("Age: 1d")
                && actual.get(3).equals("Aqua Affinity I"), "Tooltip Tweaks did not apply the expected changes: " + actual);
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        } finally {
            ConfigManager.tooltipHideGearScore = ConfigManager.tooltipShowAge = ConfigManager.tooltipShowHex = false;
        }
        System.out.println("CSB300_TOOLTIP_CONTENT_OK");
    }

    private static void verifyDuplicateEnchantTooltip(Minecraft client) {
        var boots = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_BOOTS);
        var enchantments = client.level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        boots.enchant(enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.DEPTH_STRIDER), 3);
        boots.enchant(enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.PROTECTION), 4);
        var attributes = new net.minecraft.nbt.CompoundTag();
        attributes.putString("id", "MAXOR_BOOTS");
        boots.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(attributes));
        var lore = net.minecraft.network.chat.Component.literal("Legion V, ")
            .append(net.minecraft.network.chat.Component.literal("Depth Strider III").withColor(0xAA55FF))
            .append(", Feather Falling X");
        boots.set(net.minecraft.core.component.DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(lore)));
        var tooltipContext = net.minecraft.world.item.Item.TooltipContext.of(client.level);
        var tooltip = (java.util.function.Supplier<List<String>>) () -> boots
            .getTooltipLines(tooltipContext, client.player, net.minecraft.world.item.TooltipFlag.NORMAL)
            .stream().map(net.minecraft.network.chat.Component::getString).toList();
        check(tooltip.get().contains("Depth Strider III"), "Vanilla worlds lost a native enchantment");
        try {
            var isLocal = Minecraft.class.getDeclaredField("isLocalServer");
            var presence = com.customcosmetics.features.animations.PresenceWorld.class;
            var hypixel = presence.getDeclaredField("hypixel");
            var gameType = presence.getDeclaredField("gameType");
            for (var field : List.of(isLocal, hypixel, gameType)) field.setAccessible(true);
            var oldLocal = isLocal.getBoolean(client);
            var oldHypixel = hypixel.getBoolean(null);
            var oldGame = gameType.get(null);
            var oldHide = ConfigManager.tooltipHideVanillaEnchants;
            try {
                isLocal.setBoolean(client, false);
                hypixel.setBoolean(null, true);
                gameType.set(null, "SKYBLOCK");
                check(com.customcosmetics.features.animations.PresenceWorld.isHypixel(client)
                    && com.customcosmetics.features.animations.PresenceWorld.isSkyblock(client),
                    "Could not set up SkyBlock tooltip context");
                ConfigManager.tooltipHideVanillaEnchants = false;
                var deduped = tooltip.get();
                check(!deduped.contains("Depth Strider III") && deduped.contains(lore.getString())
                    && deduped.contains("Protection IV"), "Wrong enchantment was removed: " + deduped);
                var lower = net.minecraft.network.chat.Component.literal("Depth Strider II").withColor(0xAA55FF);
                boots.set(net.minecraft.core.component.DataComponents.LORE,
                    new net.minecraft.world.item.component.ItemLore(List.of(lower)));
                check(tooltip.get().contains("Depth Strider III"), "A different level suppressed the native enchantment");
                ConfigManager.tooltipHideVanillaEnchants = true;
                var hidden = tooltip.get();
                check(!hidden.contains("Depth Strider III") && hidden.contains("Depth Strider II")
                    && hidden.contains("Protection IV"), "Hide option removed the wrong tooltip line: " + hidden);
            } finally {
                ConfigManager.tooltipHideVanillaEnchants = oldHide;
                gameType.set(null, oldGame);
                hypixel.setBoolean(null, oldHypixel);
                isLocal.setBoolean(client, oldLocal);
            }
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
        System.out.println("CSB_TOOLTIP_NATIVE_ENCHANT_DEDUP_OK");
    }

    private static void verifyDyeAndZoom(ClientGameTestContext context) {
        context.runOnClient(client -> {
            var dye = com.customcosmetics.features.gameplay.SeymourColors.match(0x064DC3, true);
            check(dye != null && dye.delta() == 0 && dye.name().startsWith("Ocean"), "Ocean dye was not matched");
            ConfigManager.zoomEnabled = true;
            ConfigManager.zoomAnimate = false;
        });
        var key = zoomKey();
        context.runOnClient(client -> key.setDown(true));
        try {
            context.waitTicks(3);
            context.runOnClient(client -> {
                check(CameraZoom.sensitivity() < .5, "Zoom key did not update the camera");
                check(CameraZoom.scroll(client, 1), "Zoom did not consume the scroll input");
                ConfigManager.zoomScrollBelowInitial = false;
                CameraZoom.scroll(client, -100);
                CameraZoom.fov(70);
                check(CameraZoom.sensitivity() == .25, "Clamped scroll went below the initial zoom");
                ConfigManager.zoomScrollBelowInitial = true;
                CameraZoom.scroll(client, -100);
                check(CameraZoom.fov(70) == 70, "Scroll did not return to normal FOV");
            });
        } finally { context.runOnClient(client -> key.setDown(false)); }
        context.waitTicks(3);
        context.runOnClient(client -> {
            check(CameraZoom.sensitivity() == 1, "Zoom did not release");
            ConfigManager.zoomInSeconds = 1;
            ConfigManager.zoomOutSeconds = 0.5;
            ConfigManager.zoomAnimate = true;
            key.setDown(true);
            check(CameraZoom.fov(70) == 70, "Zoom-in did not start at the current field of view");
        });
        context.waitFor(client -> CameraZoom.sensitivity() < .99 && CameraZoom.sensitivity() > .26, 40);
        context.waitFor(client -> CameraZoom.sensitivity() == .25, 60);
        context.runOnClient(client -> {
            key.setDown(false);
            CameraZoom.fov(70);
            check(CameraZoom.sensitivity() == .25, "Zoom-out did not start at the current field of view");
        });
        context.waitFor(client -> CameraZoom.sensitivity() > .26 && CameraZoom.sensitivity() < .99, 30);
        context.waitFor(client -> CameraZoom.sensitivity() == 1, 40);
        context.runOnClient(client -> {
            ConfigManager.zoomEnabled = false;
        });
        System.out.println("CSB300_SEYMOUR_ZOOM_OK");
    }

    private static net.minecraft.client.KeyMapping zoomKey() {
        try {
            var field = com.customcosmetics.features.camera.CameraZoom.class.getDeclaredField("key");
            field.setAccessible(true);
            return (net.minecraft.client.KeyMapping) field.get(null);
        } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
    }

    private static void screenshot(ClientGameTestContext context, String name) {
        try { context.takeScreenshot(name); }
        catch (Exception failure) { throw new AssertionError(failure); }
    }

    private static net.minecraft.client.gui.screens.Screen activePane(Minecraft client) {
        var root = ClientUiAccess.screen(client);
        if (root instanceof CosmeticsScreen studio) {
            try {
                var field = CosmeticsScreen.class.getDeclaredField("cheatingPane");
                field.setAccessible(true);
                if (field.get(studio) instanceof net.minecraft.client.gui.screens.Screen pane) return pane;
            } catch (ReflectiveOperationException error) {
                throw new AssertionError(error);
            }
        }
        return root;
    }

    private static AbstractWidget widget(Minecraft client, String prefix, boolean sidebar) {
        var pane = sidebar || prefix.equals("HUD Manager") ? ClientUiAccess.screen(client) : activePane(client);
        return pane.children().stream().filter(AbstractWidget.class::isInstance)
            .map(AbstractWidget.class::cast).filter(widget -> widget.getMessage().getString().startsWith(prefix))
            .filter(widget -> !sidebar || widget.getX() < client.getWindow().getGuiScaledWidth() / 3)
            .findFirst().orElseThrow(() -> new AssertionError("Missing " + prefix));
    }

    private static void click(Minecraft client, String prefix, boolean sidebar) {
        click(client, prefix, sidebar, ClientInput.MOUSE_LEFT);
    }

    private static void click(Minecraft client, String prefix, boolean sidebar, int button) {
        var widget = widget(client, prefix, sidebar);
        if (ClientUiAccess.screen(client) instanceof CosmeticsScreen screen && (sidebar || !widget.visible)) {
            try {
                var navTop = CosmeticsScreen.class.getDeclaredField("navTop");
                var navBottom = CosmeticsScreen.class.getDeclaredField("navBottom");
                navTop.setAccessible(true);
                navBottom.setAccessible(true);
                int top = navTop.getInt(screen);
                int bottom = navBottom.getInt(screen);
                int offset = widget.getY() < top ? widget.getY() - top : Math.max(0, widget.getBottom() - bottom);
                if (offset != 0) screen.mouseScrolled(widget.getX() + 5, top + 3, 0, -offset / 36.0);
            } catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
        }
        var event = new MouseButtonEvent(widget.getX() + widget.getWidth() / 2.0, widget.getY() + widget.getHeight() / 2.0,
            new MouseButtonInfo(button, 0));
        check(ClientUiAccess.screen(client).mouseClicked(event, false), "Could not click " + prefix);
    }

    private static void check(boolean value, String reason) {
        if (!value) throw new AssertionError(reason);
    }
}
