// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import com.customcosmetics.client.ClientEdition;
import com.customcosmetics.config.ConfigManager;
import java.util.ArrayList;
import java.util.List;

/** Local navigation only. Opening a history entry never changes a module's enabled state. */
final class RecentModules {
    static final int LIMIT = 5;
    static final String GAME = "game:";
    private RecentModules() {}

    static List<String> entries() {
        var saved = ClientEdition.hasCheating() ? ConfigManager.recentCheatingModules : ConfigManager.recentLegitModules;
        return saved == null ? List.of() : saved;
    }
    static List<String> prepend(List<String> previous, String key) {
        var next = new ArrayList<String>(LIMIT);
        next.add(key);
        for (String entry : previous) {
            if (entry != null && !entry.isBlank() && entry.length() <= 128 && !next.contains(entry)) next.add(entry);
            if (next.size() == LIMIT) break;
        }
        return List.copyOf(next);
    }
    static void visit(String key) {
        var previous = entries();
        if (!previous.isEmpty() && key.equals(previous.getFirst())) return;
        store(prepend(previous, key));
    }
    static void clear() { store(List.of()); }
    private static void store(List<String> entries) {
        if (ClientEdition.hasCheating()) ConfigManager.recentCheatingModules = entries;
        else ConfigManager.recentLegitModules = entries;
        ConfigManager.requestSave();
    }
}
