// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import com.customcosmetics.client.ClientEdition;
import com.customcosmetics.config.ConfigManager;
import java.util.ArrayList;
import java.util.List;

final class HomePins {
    static final List<String> DEFAULTS = ConfigManager.DEFAULT_HOME_PINS;
    private HomePins() {}
    static List<String> entries() {
        var pins = ClientEdition.hasCheating() ? ConfigManager.pinnedCheatingModules : ConfigManager.pinnedLegitModules;
        return pins == null ? DEFAULTS : pins;
    }
    static List<String> toggle(List<String> previous, String key) {
        var next = new ArrayList<>(previous);
        if (!next.removeIf(key::equals)) next.add(key);
        next.removeIf(java.util.Objects::isNull);
        return List.copyOf(next);
    }
    static void store(List<String> pins) {
        if (ClientEdition.hasCheating()) ConfigManager.pinnedCheatingModules = pins;
        else ConfigManager.pinnedLegitModules = pins;
        ConfigManager.requestSave();
    }
}
