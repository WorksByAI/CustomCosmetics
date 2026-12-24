// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gametest;

import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.gameplay.AutoExperiments;
import com.customcosmetics.features.gameplay.DungeonIntegration;
import com.customcosmetics.features.gameplay.dungeonapi.DungeonMenu;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.List;

public final class ExperimentBoardGameTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext context) {
        try (var world = context.worldBuilder().create()) {
            context.runOnClient(client -> {
                var solver = Class.forName("com.customcosmetics.features.gameplay.AutoExperiments");
                var reset = solver.getDeclaredMethod("reset");
                var read = solver.getDeclaredMethod("readBoard");
                var screen = solver.getDeclaredField("screen");
                var order = solver.getDeclaredField("order");
                var playing = solver.getDeclaredField("playing");
                var index = solver.getDeclaredField("index");
                for (var field : List.of(screen, order, playing, index)) field.setAccessible(true);
                reset.setAccessible(true);
                read.setAccessible(true);
                var chrono = solver.getDeclaredField("chrono");
                chrono.setAccessible(true);
                var previous = ConfigManager.gameplayModules;
                boolean confirmed = ConfigManager.gameplayPanelConfirmed;
                boolean hints = ConfigManager.experimentChronoHints;
                boolean close = ConfigManager.experimentAutoClose;
                ConfigManager.experimentAutoClose = false;
                try {
                    reset.invoke(null);
                    var menu = ChestMenu.sixRows(1, client.player.getInventory());
                    screen.set(null, new ContainerScreen(menu, client.player.getInventory(),
                        Component.literal("Ultrasequencer (Metaphysical)")));
                    menu.slots.get(49).set(new ItemStack(Items.GLOWSTONE));
                    menu.slots.get(42).set(number(1));
                    read.invoke(null);
                    assertOrder(order.get(null), 42);
                    menu.slots.get(49).set(new ItemStack(Items.CLOCK));
                    read.invoke(null);
                    playing.set(null, true);
                    index.set(null, 1);
                    menu.slots.get(42).set(new ItemStack(Items.STONE));
                    menu.slots.get(49).set(new ItemStack(Items.GLOWSTONE));
                    read.invoke(null);

                    // The second round arrives in packets and its tiles then disappear in packets.
                    menu.slots.get(19).set(number(1));
                    read.invoke(null);
                    menu.slots.get(14).set(number(2));
                    read.invoke(null);
                    assertOrder(order.get(null), 19, 14);
                    menu.slots.get(14).set(new ItemStack(Items.STONE));
                    read.invoke(null);
                    assertOrder(order.get(null), 19, 14);
                    menu.slots.get(19).set(new ItemStack(Items.STONE));
                    read.invoke(null);
                    menu.slots.get(49).set(new ItemStack(Items.CLOCK));
                    read.invoke(null);
                    assertOrder(order.get(null), 19, 14);
                    if (!playing.getBoolean(null) || index.getInt(null) != 0)
                        throw new AssertionError("Playback was not reset for round two");

                    index.set(null, 2);
                    menu.slots.get(49).set(new ItemStack(Items.GLOWSTONE));
                    read.invoke(null);
                    assertOrder(order.get(null));
                    menu.slots.get(11).set(number(1));
                    menu.slots.get(44).set(number(3));
                    read.invoke(null);
                    assertOrder(order.get(null));
                    menu.slots.get(9).set(number(2));
                    read.invoke(null);
                    assertOrder(order.get(null), 11, 9, 44);
                    System.out.println("ULTRASEQUENCER_PACKET_REVEAL_HIDE_AND_NEXT_ROUND_OK");
                    reset.invoke(null);
                    ConfigManager.gameplayPanelConfirmed = true;
                    ConfigManager.gameplayModules = java.util.Set.of("AUTO_EXPERIMENTS");
                    ConfigManager.experimentChronoHints = true;
                    var board = new ContainerScreen(menu, client.player.getInventory(),
                        Component.literal("Chronomatron (Metaphysical)"));
                    screen.set(null, board);
                    chrono.setBoolean(null, true);
                    var first = new ItemStack(Items.STAINED_GLASS.blue());
                    var second = new ItemStack(Items.DYED_TERRACOTTA.red());
                    menu.slots.get(10).set(first);
                    menu.slots.get(11).set(second);
                    menu.slots.get(12).set(new ItemStack(Items.STAINED_GLASS.black()));
                    for (var tile : List.of(first, second)) {
                        tile.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
                        menu.slots.get(49).set(new ItemStack(Items.CLOCK));
                        read.invoke(null);
                        tile.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, false);
                        if (tile == first) {
                            index.set(null, 1);
                            menu.slots.get(49).set(new ItemStack(Items.GLOWSTONE));
                            read.invoke(null);
                            if (!AutoExperiments.chronoHint(board, menu.slots.get(10)).isEmpty())
                                throw new AssertionError("Hidden during memorization");
                        }
                    }
                    assertOrder(order.get(null), 10, 11);
                    if (!AutoExperiments.chronoHint(board, menu.slots.get(10)).is(Items.STAINED_GLASS.lime())
                        || !AutoExperiments.chronoHint(board, menu.slots.get(11)).is(Items.STAINED_GLASS.yellow())
                        || !AutoExperiments.chronoHint(board, menu.slots.get(12)).is(Items.STAINED_GLASS.lightGray())
                        || menu.slots.get(10).getItem() != first) throw new AssertionError("Incorrect playback hints");
                    index.set(null, 1);
                    if (!AutoExperiments.chronoHint(board, menu.slots.get(11)).is(Items.STAINED_GLASS.lime()))
                        throw new AssertionError("Hints did not advance");
                    ConfigManager.experimentChronoHints = false;
                    if (!AutoExperiments.chronoHint(board, menu.slots.get(11)).isEmpty())
                        throw new AssertionError("Hints cannot be disabled");
                    System.out.println("CHRONOMATRON_HINTS_OK");
                    var entries = DungeonIntegration.menu().modules();
                    var leap = entries.stream().filter(e -> e.name().equals("Auto Leap")).findFirst().orElseThrow();
                    for (var target : List.of("Maxor death leap", "Necron death leap"))
                        if (!hasSetting(leap.settings().get(), target)) throw new AssertionError(target);
                    System.out.println("DEATH_LEAP_SETTINGS_OK");
                    var rings = entries.stream().filter(e -> e.name().equals("Action Rings")).findFirst().orElseThrow();
                    var open = rings.settings().get().stream().filter(c -> c.name().equals("Open editor")).findFirst().orElseThrow();
                    ((DungeonMenu.Button) open.input()).action().run();
                } finally {
                    ConfigManager.experimentChronoHints = hints;
                    ConfigManager.gameplayPanelConfirmed = confirmed;
                    ConfigManager.gameplayModules = previous;
                    reset.invoke(null);
                    ConfigManager.experimentAutoClose = close;
                }
            });
            context.waitTicks(6);
            context.runOnClient(client -> {
                var editor = client.gui.screen();
                if (editor == null || !editor.getTitle().getString().equals("Action Rings"))
                    throw new AssertionError("Editor did not open: " + editor);
                editor.onClose();
                System.out.println("ACTION_RINGS_EDITOR_OK");
            });
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }

    private static boolean hasSetting(List<DungeonMenu.Control> controls, String name) {
        return controls.stream().anyMatch(c -> name.equals(c.name()) || hasSetting(c.children(), name));
    }

    private static ItemStack number(int number) {
        var stack = new ItemStack(Items.PAPER, number);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(Integer.toString(number)));
        return stack;
    }

    private static void assertOrder(Object actual, Integer... expected) {
        if (!List.of(expected).equals(actual))
            throw new AssertionError("Expected " + List.of(expected) + ", got " + actual);
    }
}
