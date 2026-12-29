// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.gameplay;

import com.customcosmetics.client.CustomCosmeticsClient;
import com.customcosmetics.features.hud.HudEditTarget;
import net.fabricmc.loader.api.FabricLoader;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public final class CheatingAddons {
    private static List<CheatingAddon> addons = List.of();

    private static List<CheatingAddon.Hud> huds = List.of();
    private static Map<HudEditTarget, CheatingAddon> hudOwners = Map.of();
    private static List<CheatingAddon.ModuleStatus> modules = List.of();

    private CheatingAddons() {}

    static void init() {
        var loaded = new ArrayList<CheatingAddon>();
        var addonHuds = new ArrayList<CheatingAddon.Hud>();
        var owners = new IdentityHashMap<HudEditTarget, CheatingAddon>();
        var addonModules = new ArrayList<CheatingAddon.ModuleStatus>();
        for (var entry : FabricLoader.getInstance().getEntrypointContainers("csb-cheating-addon",CheatingAddon.class)) {
            try {
                var addon = entry.getEntrypoint();
                addon.init();
                var registeredHuds = List.copyOf(addon.huds());
                var registeredModules = List.copyOf(addon.modules());
                loaded.add(addon);
                addonHuds.addAll(registeredHuds);
                for (var hud : registeredHuds) owners.put(hud.target(), addon);
                addonModules.addAll(registeredModules);
            } catch (RuntimeException | LinkageError error) {
                CustomCosmeticsClient.LOGGER.warn("Could not initialize addon {}",entry.getProvider().getMetadata().getId(),error);
            }
        }
        loaded.sort(Comparator.comparing(CheatingAddon::name,String.CASE_INSENSITIVE_ORDER));
        addons = List.copyOf(loaded);
        huds = List.copyOf(addonHuds);
        hudOwners = owners;
        modules = List.copyOf(addonModules);
    }

    public static List<CheatingAddon.Hud> huds() { return huds; }
    public static CheatingAddon hudOwner(HudEditTarget target) { return hudOwners.get(target); }
    public static List<CheatingAddon.ModuleStatus> modules() { return modules; }
    public static List<CheatingAddon> loaded() { return addons; }

    public static net.minecraft.client.gui.screens.Screen settings(net.minecraft.client.gui.screens.Screen parent, String id) {
        return addons.stream().filter(addon -> addon.name().equals(id)).findFirst()
            .map(addon -> com.customcosmetics.gui.AddonSettingsScreen.open(parent,addon)).orElse(parent);
    }
}
