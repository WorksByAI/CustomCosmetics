// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.StringDecomposer;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;

public final class ProfitCatalog {
    public enum Category {
        MINING("Mining"), FARMING("Farming"), FISHING("Fishing"), FORAGING("Foraging"),
        COMBAT("Combat"), SLAYER("Slayer"), DUNGEONS("Dungeons"), EVENTS("Events"), OTHER("Other");
        public final String label;
        Category(String label) { this.label=label; }
    }
    public record Item(String id, String name, double npc, Set<Category> categories, String ingredient, int units,
                       boolean sack) {}
    private record Catalog(Map<String,Item> items, Map<String,List<Item>> names) {}
    private static final class Index { static final Catalog CATALOG = load(); }
    // Encountered items extend the bundled snapshot. They are accessed only by the client thread.
    private static final Map<String,Item> OBSERVED = new HashMap<>();
    private static final Map<String,Integer> OBSERVED_RARITY=new HashMap<>();
    private static final Set<Integer> RARITY_RGB=Set.of(0xFFFFFF,0x55FF55,0x5555FF,0xAA00AA,0xFFAA00,
        0xFF55FF,0x55FFFF,0xFF5555,0xAA0000);
    private static final class Rarities { static final Map<String,Integer> COLORS=loadRarities(); }
    static final Pattern LEGACY = Pattern.compile("§.");
    private static final Pattern LINE = Pattern.compile("^\\s*([+-])([0-9][0-9,]{0,11})\\s+(.{1,160}?)\\s+\\(([^()]*)\\)\\s*$");
    private ProfitCatalog() {}

    static String normalizeId(String id) { return id.toUpperCase(Locale.ROOT).replace(':','-'); }
    static String identifier(String name) {
        return name.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+","_").replaceAll("^_|_$","");
    }
    public static Item item(String id) {
        var observed = OBSERVED.get(id);
        return observed == null ? Index.CATALOG.items().get(id) : observed;
    }

    public static Collection<Item> items() {
        if (OBSERVED.isEmpty()) return Index.CATALOG.items().values();
        var all = new LinkedHashMap<>(Index.CATALOG.items());
        all.putAll(OBSERVED);
        return all.values();
    }

    static int rarityColor(String id,int fallback) {
        int color=Rarities.COLORS.getOrDefault(id,OBSERVED_RARITY.getOrDefault(id,fallback));
        return 0xFF000000|color;
    }

    static void observeRarity(String id,Component text,String name) {
        if (Rarities.COLORS.containsKey(id) || OBSERVED_RARITY.containsKey(id) || OBSERVED_RARITY.size()>=2048) return;
        int start=StringDecomposer.getPlainText(text).indexOf(name);
        if (start<0) return;
        int[] offset={0};
        StringDecomposer.iterateFormatted(text,Style.EMPTY,(index,style,codePoint)->{
            if (offset[0]>=start) {
                var tint=style.getColor();
                if (tint!=null && RARITY_RGB.contains(tint.getValue())) OBSERVED_RARITY.put(id,tint.getValue());
                return false;
            }
            offset[0]+=Character.charCount(codePoint);
            return true;
        });
    }

    static void observe(String id, String name, Set<Category> categories) {
        if (item(id) == null && OBSERVED.size() < 2048)
            OBSERVED.put(id,new Item(id,name,0,categories,null,0,false));
    }

    static String rareItem(String name,String petTier) {
        if (petTier!=null) {
            String id="LVL_1_"+identifier(name)+"_"+petTier;
            observe(id,name,Set.of(Category.OTHER));
            return id;
        }
        var candidates=Index.CATALOG.names().get(nameKey(name));
        if (candidates!=null && !candidates.isEmpty()) return candidates.getFirst().id();
        if (name.endsWith(" Shard") || name.endsWith(" Shards")) {
            String singular=name.endsWith(" Shards") ? name.substring(0,name.length()-1) : name;
            String id="SHARD_"+identifier(singular.substring(0,singular.length()-" Shard".length()));
            observe(id,singular,Set.of(Category.OTHER));
            return id;
        }
        for (var item : OBSERVED.values()) if (item.name().equalsIgnoreCase(name)) return item.id();
        String id=identifier(name);
        var known=item(id);
        if (id.isEmpty() || known!=null && !known.name().equalsIgnoreCase(name)) id="DROP/"+nameKey(name);
        observe(id,name,Set.of(Category.OTHER));
        return id;
    }

    static void markDungeonReward(String id) {
        var item=item(id);
        if (item==null || item.categories().contains(Category.DUNGEONS)) return;
        var categories=EnumSet.of(Category.DUNGEONS);
        categories.addAll(item.categories());
        categories.remove(Category.OTHER);
        OBSERVED.put(id,new Item(id,item.name(),item.npc(),Set.copyOf(categories),item.ingredient(),item.units(),item.sack()));
    }

    static Map<String,Long> changes(Collection<String> hoverLines) {
        var result = new LinkedHashMap<String,Long>();
        for (String tooltip : new LinkedHashSet<>(hoverLines)) {
            if (tooltip.length() > 16_384) continue;
            int expected = 0;
            for (String raw : tooltip.split("\\R")) {
                String line = LEGACY.matcher(raw).replaceAll("").strip();
                if (line.equals("Added items:")) { expected=1; continue; }
                if (line.equals("Removed items:")) { expected=-1; continue; }
                var matcher = LINE.matcher(line);
                if (expected == 0 || !matcher.matches() || (matcher.group(1).equals("+") ? 1 : -1) != expected) continue;
                String name = matcher.group(3).strip();
                var category = sackCategory(matcher.group(4));
                var id = sackItem(name,category);
                long count = Long.parseLong(matcher.group(2).replace(",",""));
                if (count > 0) result.merge(id,expected * count,Long::sum);
            }
        }
        return result;
    }

    private static String sackItem(String name, Category category) {
        var candidates = Index.CATALOG.names().getOrDefault(nameKey(name),List.of());
        var item = candidates.stream().filter(i -> i.sack() && i.categories().contains(category)).findFirst()
            .or(() -> candidates.stream().filter(Item::sack).findFirst()).orElseGet(() -> candidates.isEmpty() ? null : candidates.getFirst());
        if (item != null) {
            if (!item.categories().contains(category) && category != Category.OTHER) {
                var groups = EnumSet.copyOf(item.categories());
                groups.remove(Category.OTHER);
                groups.add(category);
                OBSERVED.put(item.id(),new Item(item.id(),item.name(),item.npc(),Set.copyOf(groups),item.ingredient(),item.units(),true));
            }
            return item.id();
        }
        String id = "SACK/"+nameKey(name);
        if (!OBSERVED.containsKey(id) && OBSERVED.size() < 2048)
            OBSERVED.put(id,new Item(id,name,0,Set.of(category),null,0,true));
        return id;
    }

    private static Category sackCategory(String value) {
        String key = nameKey(value);
        if (key.contains("mining") || key.contains("gemstone") || key.contains("dwarven") || key.contains("crystal hollows")) return Category.MINING;
        if (key.contains("fishing") || key.contains("bait")) return Category.FISHING;
        if (key.contains("agronomy") || key.contains("garden") || key.contains("husbandry") || key.contains("mutation")) return Category.FARMING;
        if (key.contains("foraging") || key.contains("flower") || key.contains("frog") || key.contains("vinyl")) return Category.FORAGING;
        if (key.contains("slayer")) return Category.SLAYER;
        if (key.contains("dungeon")) return Category.DUNGEONS;
        if (key.contains("combat") || key.contains("dragon") || key.contains("rune") || key.contains("nether")) return Category.COMBAT;
        if (key.contains("event") || key.contains("spooky") || key.contains("winter") || key.contains("witch")) return Category.EVENTS;
        return Category.OTHER;
    }

    private static String nameKey(String name) { return name.strip().toLowerCase(Locale.ROOT); }

    private static Catalog load() {
        var items = new LinkedHashMap<String,Item>();
        var names = new HashMap<String,List<Item>>();
        try (var reader = new BufferedReader(new InputStreamReader(Objects.requireNonNull(ProfitCatalog.class
                .getResourceAsStream("/assets/customcosmetics/gameplay/profit-catalog.txt")),StandardCharsets.UTF_8))) {
            String line;
            while ((line=reader.readLine())!=null) {
                if (line.startsWith("#")) continue;
                String[] fields = Arrays.copyOf(line.split("\t",-1),8);
                var categories = EnumSet.noneOf(Category.class);
                for (String token : fields[3].split(",")) categories.add(Category.valueOf(token));
                var item = new Item(fields[0],fields[1],present(fields[2]) ? Double.parseDouble(fields[2]) : 0,
                    Set.copyOf(categories),present(fields[4]) ? fields[4] : null,
                    present(fields[5]) ? Integer.parseInt(fields[5]) : 0,"s".equals(fields[7]));
                items.put(item.id(),item);
                addName(names,item.name(),item);
                if (present(fields[6])) addName(names,fields[6],item);
                addName(names,item.id().replace('_',' '),item);
            }
        } catch (IOException error) { throw new UncheckedIOException(error); }
        return new Catalog(Collections.unmodifiableMap(items),Map.copyOf(names));
    }

    private static Map<String,Integer> loadRarities() {
        var colors=new HashMap<String,Integer>();
        try (var reader=new BufferedReader(new InputStreamReader(Objects.requireNonNull(ProfitCatalog.class
                .getResourceAsStream("/assets/customcosmetics/gameplay/profit-rarity.txt")),StandardCharsets.UTF_8))) {
            for (String line; (line=reader.readLine())!=null;) {
                int separator=line.indexOf('\t');
                if (line.startsWith("#") || separator<1 || separator+2!=line.length()) continue;
                var format=ChatFormatting.getByCode(line.charAt(separator+1));
                var color=format==null ? null : TextColor.fromLegacyFormat(format);
                if (color!=null) colors.put(line.substring(0,separator),color.getValue());
            }
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
        return Map.copyOf(colors);
    }

    private static boolean present(String value) { return value!=null && !value.isEmpty(); }
    private static void addName(Map<String,List<Item>> names,String name,Item item) {
        var entries = names.computeIfAbsent(nameKey(name),ignored->new ArrayList<>());
        if (!entries.contains(item)) entries.add(item);
    }
}
