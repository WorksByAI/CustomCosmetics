// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.gameplay;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.slf4j.LoggerFactory;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

final class SeaCreatureCatalog {
    private static final String RESOURCE = "/assets/csb_nearby_mining/sea-creatures.json";
    private static final Pattern CHAT_TIME = Pattern.compile("^\\[\\d{1,2}:\\d{2}(?::\\d{2})?]\\s*");
    private static final String COMPACT_DOUBLE_HOOK = "DOUBLE HOOK!";
    private static final Pattern LEVEL = Pattern.compile("^(?:[^\\p{L}\\p{N}\\[]*\\[Lv\\s*[0-9,]+]\\s*)?[^\\p{L}\\p{N}]*", Pattern.CASE_INSENSITIVE);
    private static final Pattern VARIANT_PREFIX = Pattern.compile("^(?:(?:Corrupted|Runic) +[^\\p{L}\\p{N}]*)+", Pattern.CASE_INSENSITIVE);
    private static final Pattern NAME_SUFFIX = Pattern.compile("[\\s\\p{S}\\p{Co}\\p{Cf}ᛤ]+$");
    private static final String HP = "[0-9][0-9,.]*[kKmMbBtT]?";
    private static final Pattern HEALTH = Pattern.compile("\\s+" + HP + "(?:\\s*/\\s*" + HP + ")?\\s*[❤♥].*$"
        + "|\\s+" + HP + "\\s*/\\s*" + HP + "$");
    private static final Pattern HIT_COUNT = Pattern.compile("\\s+\\d+\\s*/\\s*(?:[1-9]|1[0-9]|20)(?:\\s*[❤♥].*)?$");
    private static final char SHIELDED = '\uE080';
    // SkyBlock 0.28 marks Water Hydra and Titanoboa as Shielded. The wiki records 90% magic resistance for Ragnarok and Wiki Tiki.
    private static final Set<String> DIRECT_HITS = Set.of("hub guardian", "water hydra", "titanoboa", "grinch");
    private static final Set<String> MAGIC_RESISTANT = Set.of("ragnarok", "wiki tiki");
    private static final Set<String> LOW_HEALTH_POOLS = Set.of("frozen steve", "frosty", "grinch", "nutcracker", "yeti",
        "sea walker", "sea archer", "sea leech", "outpost protector", "hub guardian", "water hydra");
    private static final Map<String, Creature> BY_MESSAGE = load();

    record Creature(Set<String> names) {
        boolean matches(Component label) {
            if (label == null) return false;
            String name = LEVEL.matcher(plain(label.getString()).replace('\u00A0', ' ')).replaceFirst("");
            name = HEALTH.matcher(name).replaceFirst("");
            name = VARIANT_PREFIX.matcher(name).replaceFirst("");
            // The Runic marker (ᛤ) is a Unicode letter. Mob type icons can be private-use glyphs.
            return names.contains(key(NAME_SUFFIX.matcher(name).replaceFirst("")));
        }

        boolean prefersDirectHits() {
            return names.stream().anyMatch(DIRECT_HITS::contains);
        }

        boolean highMagicResistance() {
            return names.stream().anyMatch(MAGIC_RESISTANT::contains);
        }

        boolean useMeleeForLabel(Component label) {
            if (label == null) return false;
            String text = plain(label.getString());
            if (text.indexOf(SHIELDED) >= 0) return true;
            // Some labels omit the type glyph. Use melee for a small hit count on a known Hub or Jerry catch.
            return HIT_COUNT.matcher(text).find() && names.stream().anyMatch(LOW_HEALTH_POOLS::contains);
        }

        boolean shouldSkip() {
            return names.contains("reindrake");
        }
    }

    record Catch(Creature creature, boolean doubleHook) {}

    private SeaCreatureCatalog() {}

    static String plain(String text) {
        return ChatFormatting.stripFormatting(text).strip();
    }

    static boolean isCatchLimit(String message) {
        return CHAT_TIME.matcher(plain(message)).replaceFirst("").startsWith("There is not enough space for another Sea Creature!");
    }

    static Catch parseCatch(String message) {
        String text = CHAT_TIME.matcher(plain(message)).replaceFirst("");
        boolean doubleHook = text.startsWith(COMPACT_DOUBLE_HOOK + " ") || text.endsWith(" " + COMPACT_DOUBLE_HOOK);
        if (text.startsWith(COMPACT_DOUBLE_HOOK + " ")) text = text.substring(COMPACT_DOUBLE_HOOK.length()).stripLeading();
        else if (doubleHook) text = text.substring(0, text.length() - COMPACT_DOUBLE_HOOK.length()).stripTrailing();
        if (text.equals("It's a Double Hook!") || text.equals("It's a Double Hook! Woot woot!")) return new Catch(null, true);
        var creature = BY_MESSAGE.get(key(text));
        return creature == null ? null : new Catch(creature, doubleHook);
    }

    private static Map<String, Creature> load() {
        try (var stream = SeaCreatureCatalog.class.getResourceAsStream(RESOURCE)) {
            if (stream == null) throw new IllegalStateException("Missing " + RESOURCE);
            var root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            Map<String, Creature> messages = new HashMap<>();
            for (var variant : root.entrySet()) {
                for (var entry : variant.getValue().getAsJsonObject().getAsJsonObject("sea_creatures").entrySet()) {
                    JsonObject data = entry.getValue().getAsJsonObject();
                    Set<String> names = new HashSet<>();
                    names.add(key(entry.getKey()));
                    if (data.has("old_names")) data.getAsJsonArray("old_names").forEach(name -> names.add(key(name.getAsString())));
                    var creature = new Creature(Set.copyOf(names));
                    if (data.has("chat_message")) messages.put(key(data.get("chat_message").getAsString()), creature);
                    if (data.has("alternate_messages")) data.getAsJsonArray("alternate_messages")
                        .forEach(message -> messages.put(key(message.getAsString()), creature));
                    addShortenedCatches(messages, creature);
                }
            }
            // Catch text introduced in SkyBlock 0.28, while the upstream snapshot still has the earlier names.
            addCatch(messages, "You've discovered a Hub Guardian of the sea.", "Hub Guardian");
            addCatch(messages, "You have awoken the Outpost Protector, prepare for a battle!", "Outpost Protector");
            addCatch(messages, "The Trash Gobbler is hungry for you!", "Trash Gobbler");
            return Map.copyOf(messages);
        } catch (Exception error) {
            LoggerFactory.getLogger("CustomSkyBlock/Addon").warn("Could not read the sea creature catalog", error);
            return Map.of();
        }
    }

    private static void addCatch(Map<String, Creature> messages, String message, String name) {
        var creature = new Creature(Set.of(key(name)));
        messages.putIfAbsent(key(message), creature);
        addShortenedCatches(messages, creature);
    }

    private static void addShortenedCatches(Map<String, Creature> messages, Creature creature) {
        for (String name : creature.names()) {
            messages.putIfAbsent("you caught a " + name + "!", creature);
            messages.putIfAbsent("you caught an " + name + "!", creature);
        }
    }

    private static String key(String name) {
        return plain(name).toLowerCase(Locale.ROOT);
    }
}
