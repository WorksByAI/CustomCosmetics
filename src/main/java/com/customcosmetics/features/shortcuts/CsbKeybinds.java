// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.shortcuts;

import com.customcosmetics.client.CustomCosmeticsClient;
import com.customcosmetics.config.ConfigManager;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;

/** Uses Minecraft's input dispatch while keeping CSB bindings out of the vanilla Controls list. */
public final class CsbKeybinds {
    private static final Map<String, KeyMapping> BINDINGS = new LinkedHashMap<>();
    private static Map<String, String> legacy = Map.of();

    private CsbKeybinds() {}

    public static KeyMapping register(String name, int defaultKey, KeyMapping.Category category) {
        var mapping = new KeyMapping(name, defaultKey, category);
        BINDINGS.put(name, mapping);
        return mapping;
    }

    public static List<KeyMapping> mappings(String... names) {
        return Arrays.stream(names).map(BINDINGS::get).filter(Objects::nonNull).toList();
    }

    public static List<KeyMapping> allMappings() {
        return List.copyOf(BINDINGS.values());
    }

    public static void captureLegacy() {
        var options = new LinkedHashMap<String, String>();
        Path path = FabricLoader.getInstance().getGameDir().resolve("options.txt");
        try {
            if (Files.isRegularFile(path)) {
                for (var line : Files.readAllLines(path)) {
                    int separator = line.indexOf(':');
                    if (separator > 4 && line.startsWith("key_")) {
                        options.put(line.substring(4, separator), line.substring(separator + 1));
                    }
                }
            }
        } catch (IOException error) {
            CustomCosmeticsClient.LOGGER.warn("Could not migrate old CustomSkyBlock keybinds", error);
        }
        legacy = options;
    }

    public static void load() {
        var saved = new LinkedHashMap<String, String>();
        if (ConfigManager.csbKeybinds != null) {
            ConfigManager.csbKeybinds.forEach((id, key) -> { if (key != null) saved.put(id, key); });
        }
        for (var mapping : BINDINGS.values()) {
            String name = mapping.getName();
            var key = parse(saved.getOrDefault(name, legacy.get(name)), mapping.getDefaultKey());
            mapping.setKey(key);
            saved.put(name, key.getName());
        }
        legacy = Map.of();
        KeyMapping.resetMapping();
        if (!saved.equals(ConfigManager.csbKeybinds)) {
            ConfigManager.csbKeybinds = Map.copyOf(saved);
            ConfigManager.saveConfig();
        }
    }

    public static void bind(KeyMapping mapping, InputConstants.Key key) {
        bindAll(Map.of(mapping, key));
    }

    public static void bindAll(Map<KeyMapping, InputConstants.Key> keys) {
        if (keys.isEmpty()) return;
        var saved = new LinkedHashMap<>(ConfigManager.csbKeybinds);
        keys.forEach((mapping, key) -> {
            mapping.setDown(false);
            while (mapping.consumeClick()) { }
            mapping.setKey(key);
            saved.put(mapping.getName(), key.getName());
        });
        KeyMapping.resetMapping();
        ConfigManager.csbKeybinds = Map.copyOf(saved);
        ConfigManager.requestSave();
    }

    public static void reset(String... names) {
        var defaults = new LinkedHashMap<KeyMapping, InputConstants.Key>();
        for (var mapping : mappings(names)) defaults.put(mapping, mapping.getDefaultKey());
        bindAll(defaults);
    }

    private static InputConstants.Key parse(String value, InputConstants.Key fallback) {
        if (value == null) return fallback;
        try {
            return InputConstants.getKey(value);
        } catch (IllegalArgumentException invalid) {
            return fallback;
        }
    }
}
