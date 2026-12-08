// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;

public final class MiningProfitData {
    public record Item(String id, String name, double npc, String ingredient, int units) {}
    static final Pattern LEGACY = Pattern.compile("§.");
    private static final Pattern LINE = Pattern.compile("^\\s*([+-])([0-9][0-9,]{0,11})\\s+(.+?)\\s+\\(([^()]*)\\)\\s*$");
    private static final Set<String> SACKS = Set.of("mining", "enchanted mining", "gemstone", "dwarven", "dwarven mines", "crystal hollows");
    private static final class Catalog {
        static final Map<String,Item> BY_ID = load();
        static final Map<String,String> BY_NAME = names();
    }
    private MiningProfitData() {}
    public static Collection<Item> items() { return Catalog.BY_ID.values(); }
    public static Item item(String id) { return Catalog.BY_ID.get(id); }

    static Map<String,Long> changes(Collection<String> hoverLines) {
        var result = new LinkedHashMap<String,Long>();
        var unique = new HashSet<String>();
        for (String tooltip : hoverLines) {
            if (tooltip.length() > 16_384 || !unique.add(tooltip)) continue;
            int expected = 0;
            for (String raw : tooltip.split("\\R")) {
                String line = LEGACY.matcher(raw).replaceAll("").strip();
                if (line.equals("Added items:")) { expected = 1; continue; }
                if (line.equals("Removed items:")) { expected = -1; continue; }
                var matcher = LINE.matcher(line);
                if (expected == 0 || !matcher.matches()) continue;
                int sign = matcher.group(1).equals("+") ? 1 : -1;
                String sacks = matcher.group(4).toLowerCase(Locale.ROOT);
                if (sign != expected || Arrays.stream(sacks.split(",\\s*"))
                        .map(name -> name.strip().replaceFirst(" sack$", "")).noneMatch(SACKS::contains)) continue;
                String id = Catalog.BY_NAME.get(key(matcher.group(3)));
                if (id == null) continue;
                long count = Long.parseLong(matcher.group(2).replace(",", ""));
                if (count > 0) result.merge(id, sign * count, Long::sum);
            }
        }
        return result;
    }

    /** Apply observed drops, treating a matching ingredient withdrawal as a conversion, not a second drop. */
    static void credit(Map<String,Double> earned, Map<String,Long> changes) {
        var removed = new HashMap<String,Double>();
        changes.forEach((id, delta) -> { if (delta < 0) removed.put(id, -(double)delta); });
        for (var addition : changes.entrySet()) {
            if (addition.getValue() <= 0) continue;
            double output = addition.getValue(), uncredited = 0, ratio = 1;
            Item tier = item(addition.getKey());
            for (int depth = 0; tier != null && tier.ingredient() != null && depth < 6; depth++) {
                ratio *= tier.units();
                String ingredient = tier.ingredient();
                double matching = Math.min(removed.getOrDefault(ingredient, 0d), (output - uncredited) * ratio);
                if (matching > 0) {
                    removed.put(ingredient, removed.get(ingredient) - matching);
                    double held = earned.getOrDefault(ingredient, 0d);
                    double converted = Math.min(held, matching);
                    if (held == converted) earned.remove(ingredient);
                    else earned.put(ingredient, held - converted);
                    uncredited += (matching - converted) / ratio;
                    // Each output unit can be matched against at most one tier of withdrawals.
                    output -= converted / ratio;
                }
                tier = item(ingredient);
            }
            double value = addition.getValue() - uncredited;
            if (value > 0) earned.merge(addition.getKey(), value, Double::sum);
        }
    }

    private static Map<String,Item> load() {
        try (var stream = MiningProfitData.class.getResourceAsStream("/assets/customcosmetics/gameplay/mining-profit.json");
             var reader = new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8)) {
            var items = new LinkedHashMap<String,Item>();
            for (var value : JsonParser.parseReader(reader).getAsJsonArray()) {
                var row = value.getAsJsonArray();
                var item = new Item(row.get(0).getAsString(), row.get(1).getAsString(), row.get(2).getAsDouble(),
                    row.size() == 5 ? row.get(3).getAsString() : null, row.size() == 5 ? row.get(4).getAsInt() : 0);
                items.put(item.id(), item);
            }
            return Collections.unmodifiableMap(items);
        } catch (java.io.IOException error) {
            throw new java.io.UncheckedIOException(error);
        }
    }

    private static Map<String,String> names() {
        var result = new HashMap<String,String>();
        for (Item item : Catalog.BY_ID.values()) {
            result.put(key(item.name()), item.id());
            result.putIfAbsent(key(item.id().replace('_', ' ')), item.id());
        }
        return Map.copyOf(result);
    }
    private static String key(String name) { return name.strip().toLowerCase(Locale.ROOT); }
}
