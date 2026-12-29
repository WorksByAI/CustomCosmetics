// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import com.customcosmetics.features.hud.ProfitCatalog.Category;

final class ProfitItemSources {
    private static final class Index {
        static final Map<String,Character> TYPES = load();
        static final Map<String,Set<Category>> ACTIVITIES = loadActivities();
    }

    private ProfitItemSources() {}

    static boolean includes(ProfitCatalog.Item item, boolean sackEvent, boolean drops, boolean products) {
        if (item == null) return false;
        char type = Index.TYPES.getOrDefault(item.id(), '?');
        // Compacting a resource while gathering it delivers a larger unit of the same loot.
        if (type == 'D' || item.sack() && item.ingredient() != null || Index.ACTIVITIES.containsKey(item.id())) return drops;
        if (type == 'M') return products;
        return drops && (sackEvent || item.sack());
    }

    static Set<Category> activities(ProfitCatalog.Item item) {
        var listed = Index.ACTIVITIES.get(item.id());
        if (listed == null && item.sack() && item.ingredient() != null)
            listed = Index.ACTIVITIES.get(item.ingredient());
        var existing = item.categories();
        // Rods, bait and other fishing equipment can share a catalog label with actual catches.
        if (listed == null && !existing.contains(Category.FISHING)) return existing;
        if (listed != null && !item.sack() && !existing.contains(Category.DUNGEONS)) return listed;
        if (listed != null && listed.containsAll(existing)) return listed;
        var groups = EnumSet.noneOf(Category.class);
        groups.addAll(existing);
        groups.remove(Category.OTHER);
        // Festival catches and trophy frogs have special sacks, not a second acquisition method.
        if (existing.contains(Category.FISHING)) groups.remove(Category.EVENTS);
        if (item.id().contains("_FROG_") && listed != null && listed.contains(Category.FISHING))
            groups.remove(Category.FORAGING);
        groups.remove(Category.FISHING);
        if (listed != null) groups.addAll(listed);
        return groups.isEmpty() ? Set.of(Category.OTHER) : groups;
    }

    private static Map<String,Set<Category>> loadActivities() {
        var activities = new HashMap<String,Set<Category>>();
        var asset = ProfitItemSources.class.getResourceAsStream("/assets/customcosmetics/gameplay/profit-activities.txt");
        try (var reader = new BufferedReader(new InputStreamReader(Objects.requireNonNull(asset), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank() || line.startsWith("#")) continue;
                int split = line.indexOf('\t');
                var group = Category.valueOf(line.substring(0, split));
                activities.computeIfAbsent(line.substring(split + 1), ignored -> EnumSet.noneOf(Category.class)).add(group);
            }
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
        activities.replaceAll((id, groups) -> Set.copyOf(groups));
        return Map.copyOf(activities);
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
