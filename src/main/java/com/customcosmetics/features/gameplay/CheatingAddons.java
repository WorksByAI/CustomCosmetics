// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.gameplay;

import com.customcosmetics.client.CustomCosmeticsClient;
import net.fabricmc.loader.api.FabricLoader;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class CheatingAddons {
    private static List<CheatingAddon> addons = List.of();

    private CheatingAddons() {}

    static void init() {
        var loaded = new ArrayList<CheatingAddon>();
        for (var entry : FabricLoader.getInstance().getEntrypointContainers("csb-cheating-addon",CheatingAddon.class)) {
            try {
                var addon = entry.getEntrypoint();
                addon.init();
                loaded.add(addon);
            } catch (RuntimeException | LinkageError error) {
                CustomCosmeticsClient.LOGGER.warn("Could not initialize addon {}",entry.getProvider().getMetadata().getId(),error);
            }
        }
        loaded.sort(Comparator.comparing(CheatingAddon::name,String.CASE_INSENSITIVE_ORDER));
        addons = List.copyOf(loaded);
    }

    public static List<CheatingAddon> loaded() { return addons; }

    public static net.minecraft.client.gui.screens.Screen settings(net.minecraft.client.gui.screens.Screen parent, String id) {
        return addons.stream().filter(addon -> addon.name().equals(id)).findFirst()
            .map(addon -> com.customcosmetics.gui.AddonSettingsScreen.open(parent,addon)).orElse(parent);
    }
}
