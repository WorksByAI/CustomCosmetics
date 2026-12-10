// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.gameplay;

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
    default void saveSettings() {}
    default LiteralArgumentBuilder<FabricClientCommandSource> command() { return null; }

    record Option(String label, BooleanSupplier enabled, Consumer<Boolean> setEnabled) {}
}
