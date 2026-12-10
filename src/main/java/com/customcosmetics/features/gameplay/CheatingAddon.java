// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.gameplay;

import com.customcosmetics.features.hud.HudEditTarget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Optional CSB client addon, discovered only by the Cheating edition. */
public interface CheatingAddon {
    String name();
    void init();
    default List<Option> options() { return List.of(); }
    default List<AddonSettings.Category> categories() { return List.of(); }
    /** Module HUDs use the main editor for layout and the host HUD layer for rendering. */
    default List<Hud> huds() { return List.of(); }
    /** Labels in this list are also used by the host's per-module visibility settings. */
    default List<ModuleStatus> modules() { return List.of(); }
    default void saveSettings() {}
    default LiteralArgumentBuilder<FabricClientCommandSource> command() { return null; }

    record Hud(HudEditTarget target, Consumer<GuiGraphicsExtractor> render) {}
    record ModuleStatus(String label, GameplayModule.Category category, BooleanSupplier enabled) {}
    record Option(String label, BooleanSupplier enabled, Consumer<Boolean> setEnabled) {}
}
