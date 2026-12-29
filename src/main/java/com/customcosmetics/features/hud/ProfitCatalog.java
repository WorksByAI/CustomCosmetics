// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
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
    record Catalog(Map<String,Item> items, Map<String,List<Item>> names, Map<String,String> aliases, Map<String,Integer> colors) {}
    private static final class Index { static final Catalog CATALOG = load(); }
    private static Catalog refreshed;
    // Encountered items extend the bundled snapshot. They are accessed only by the client thread.
    private static final Map<String,Item> OBSERVED = new HashMap<>();
    private static final Map<String,Integer> OBSERVED_RARITY=new HashMap<>();
    private static final Set<Integer> RARITY_RGB=Set.of(0xFFFFFF,0x55FF55,0x5555FF,0xAA00AA,0xFFAA00,
        0xFF55FF,0x55FFFF,0xFF5555,0xAA0000);
    static final Pattern LEGACY = Pattern.compile("§.");
    private static final Pattern LINE = Pattern.compile("^\\s*([+-])([0-9][0-9,]{0,11})\\s+(.{1,160}?)\\s+\\(([^()]*)\\)\\s*$");
    private ProfitCatalog() {}

    private static Catalog catalog() { return refreshed==null ? Index.CATALOG : refreshed; }

    static void install(Catalog catalog) {
        refreshed=catalog;
        OBSERVED.keySet().removeIf(catalog.items()::containsKey);
    }

    static String normalizeId(String id) { return id.toUpperCase(Locale.ROOT).replace(':','-'); }
    static String identifier(String name) {
        return name.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]+","_").replaceAll("^_|_$","");
    }
    public static Item item(String id) {
        var observed = OBSERVED.get(id);
        return observed == null ? catalog().items().get(id) : observed;
    }

    public static Collection<Item> items() {
        if (OBSERVED.isEmpty()) return catalog().items().values();
        var all = new LinkedHashMap<>(catalog().items());
        all.putAll(OBSERVED);
        return all.values();
    }

    static int rarityColor(String id,int fallback) {
        int color=catalog().colors().getOrDefault(id,OBSERVED_RARITY.getOrDefault(id,fallback));
        return 0xFF000000|color;
    }

    static void observeRarity(String id,Component text,String name) {
        if (catalog().colors().containsKey(id) || OBSERVED_RARITY.containsKey(id) || OBSERVED_RARITY.size()>=2048) return;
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

    private static final Set<String> PET_TIERS = Set.of("COMMON","UNCOMMON","RARE","EPIC","LEGENDARY","MYTHIC");

    /** Earlier chat announcements placed the rarity after the pet name, unlike inventory and auction IDs. */
    public static String savedItemId(String id) {
        if (!id.startsWith("LVL_1_")) return id;
        int last = id.lastIndexOf('_');
        if (last <= 6 || PET_TIERS.contains(id.substring(6, id.indexOf('_',6)))) return id;
        String tier = id.substring(last+1);
        return PET_TIERS.contains(tier) ? "LVL_1_" + tier + "_" + id.substring(6,last) : id;
    }

    static String rareItem(String name,String petTier) {
        if (petTier!=null) {
            String id="LVL_1_"+petTier+"_"+identifier(name);
            observe(id,name,Set.of(Category.OTHER));
            return id;
        }
        var candidates=catalog().names().get(nameKey(name));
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
        var candidates = catalog().names().getOrDefault(nameKey(name),List.of());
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
        var aliases = new HashMap<String,String>();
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
                if (present(fields[6])) aliases.put(item.id(),fields[6]);
            }
        } catch (IOException error) { throw new UncheckedIOException(error); }
        return index(items,aliases,loadRarities());
    }

    static Catalog merge(JsonObject official,JsonObject repository) {
        var bundled=Index.CATALOG;
        var items=new LinkedHashMap<>(bundled.items());
        var aliases=new HashMap<>(bundled.aliases());
        var colors=new HashMap<>(bundled.colors());
        var sacks=new HashMap<String,EnumSet<Category>>();
        if (repository!=null) for (var entry : repository.getAsJsonObject("sacks").entrySet()) {
            var category=sackCategory(entry.getKey());
            if (!entry.getValue().isJsonObject()) continue;
            var contents=entry.getValue().getAsJsonObject().get("contents");
            if (contents==null || !contents.isJsonArray()) continue;
            for (var token : contents.getAsJsonArray()) {
                String id=feedId(token);
                if (!id.isEmpty()) sacks.computeIfAbsent(id,ignored->EnumSet.noneOf(Category.class)).add(category);
            }
        }
        if (official!=null) for (var element : official.getAsJsonArray("items")) {
            if (!element.isJsonObject()) continue;
            var entry=element.getAsJsonObject();
            String id=feedId(entry.get("id"));
            String name=LEGACY.matcher(string(entry.get("name"))).replaceAll("").strip();
            if (id.isEmpty() || name.isEmpty() || name.length()>160 || name.codePoints().anyMatch(Character::isISOControl)) continue;
            var previous=items.get(id);
            if (previous!=null && !previous.name().equals(name)) aliases.putIfAbsent(id,previous.name());
            double npc=0;
            var price=entry.get("npc_sell_price");
            if (price!=null && price.isJsonPrimitive() && price.getAsJsonPrimitive().isNumber()) npc=price.getAsDouble();
            if (!Double.isFinite(npc) || npc<0) npc=0;
            var groups=previous==null ? Set.of(equipmentCategory(string(entry.get("category")))) : previous.categories();
            items.put(id,new Item(id,name,npc,groups,previous==null ? null : previous.ingredient(),
                previous==null ? 0 : previous.units(),previous!=null && previous.sack()));
            var color=rarity(string(entry.get("tier")));
            if (color!=null) colors.put(id,color);
        }
        sacks.forEach((id,groups)->{
            var item=items.get(id);
            if (item==null) return;
            groups.addAll(item.categories());
            if (groups.size()>1) groups.remove(Category.OTHER);
            items.put(id,new Item(id,item.name(),item.npc(),Set.copyOf(groups),item.ingredient(),item.units(),true));
        });
        return index(items,aliases,colors);
    }

    private static Catalog index(Map<String,Item> items,Map<String,String> aliases,Map<String,Integer> colors) {
        var names=new HashMap<String,List<Item>>();
        for (var item : items.values()) {
            addName(names,item.name(),item);
            var alias=aliases.get(item.id());
            if (alias!=null) addName(names,alias,item);
            addName(names,item.id().replace('_',' '),item);
        }
        return new Catalog(Collections.unmodifiableMap(items),Map.copyOf(names),Map.copyOf(aliases),Map.copyOf(colors));
    }

    private static String string(JsonElement value) {
        return value!=null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() ? value.getAsString() : "";
    }

    private static String feedId(JsonElement value) {
        String id=normalizeId(string(value));
        return id.length()>128 || id.codePoints().anyMatch(Character::isISOControl) ? "" : id;
    }

    private static Category equipmentCategory(String category) {
        return switch(category) {
            case "FISHING_ROD","FISHING_WEAPON" -> Category.FISHING;
            case "HOE","FARMING_TOOL","VACUUM" -> Category.FARMING;
            case "PICKAXE","DRILL","MINING_TOOL" -> Category.MINING;
            case "AXE","FORAGING_TOOL" -> Category.FORAGING;
            case "SWORD","BOW","WAND","HELMET","CHESTPLATE","LEGGINGS","BOOTS","GAUNTLET","GLOVES","CLOAK","BELT","NECKLACE","LONGSWORD" -> Category.COMBAT;
            default -> Category.OTHER;
        };
    }

    private static Integer rarity(String tier) {
        return switch(tier) {
            case "COMMON" -> 0xFFFFFF;
            case "UNCOMMON" -> 0x55FF55;
            case "RARE" -> 0x5555FF;
            case "EPIC" -> 0xAA00AA;
            case "LEGENDARY" -> 0xFFAA00;
            case "MYTHIC" -> 0xFF55FF;
            case "DIVINE" -> 0x55FFFF;
            case "SPECIAL","VERY_SPECIAL" -> 0xFF5555;
            case "SUPREME","ULTIMATE","ADMIN" -> 0xAA0000;
            default -> null;
        };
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
