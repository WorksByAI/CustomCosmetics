// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

final class ProfitItemSources {
    private static final class Index {
        static final Map<String,Character> TYPES = load();
    }

    private ProfitItemSources() {}

    static boolean includes(ProfitCatalog.Item item, boolean sackEvent, boolean drops, boolean products) {
        if (item == null) return false;
        char type = Index.TYPES.getOrDefault(item.id(), '?');
        // Compacting a resource while gathering it delivers a larger unit of the same loot.
        if (type == 'D' || item.sack() && item.ingredient() != null) return drops;
        if (type == 'M') return products;
        return drops && (sackEvent || item.sack());
    }

    private static Map<String,Character> load() {
        var types = new HashMap<String,Character>();
        var asset = ProfitItemSources.class.getResourceAsStream("/assets/customcosmetics/gameplay/profit-item-sources.txt");
        try (var reader = new BufferedReader(new InputStreamReader(Objects.requireNonNull(asset), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.length() > 2 && line.charAt(1) == '\t') types.put(line.substring(2), line.charAt(0));
            }
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
        return Map.copyOf(types);
    }
}
