// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import com.customcosmetics.client.ModErrors;
import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.animations.PresenceWorld;
import com.customcosmetics.features.blocking.SwordItems;
import com.customcosmetics.features.map.DungeonSidebarReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import static com.customcosmetics.features.hud.CooldownAbility.*;

/** Read-only cooldowns inferred from the server's local-player feedback. */
public final class ItemCooldown {
    private static final long CONFIRM_WINDOW = 800;
    private static final Pattern MANA = Pattern.compile("-[0-9,]+ Mana\\s*\\(([^()]+)\\)");
    private static final Pattern TAB_MAGE = Pattern.compile("\\(Mage (\\d{1,2}|[IVXL]+)\\)\\s*$");
    private static final Set<String> WITHER_BLADES = Set.of("HYPERION", "VALKYRIE", "SCYLLA", "ASTRAEA", "NECRON_BLADE");
    private static final List<CooldownAbility> SCROLLS = List.of(WITHER_SHIELD_SCROLL, SHADOW_WARP_SCROLL, IMPLOSION_SCROLL);
    private static final List<CooldownAbility> IMPACT = List.of(WITHER_IMPACT);
    private static final WeakHashMap<CustomData, List<CooldownAbility>> ITEM_ABILITIES = new WeakHashMap<>();
    private static final long[] CLICKED_AT = new long[COUNT], DEADLINE = new long[COUNT], EFFECT_DEADLINE = new long[COUNT];
    private static final long[] DURATION = new long[COUNT];
    private static ClientLevel world;
    private static String lastManaAbility;
    private static long lastManaUpdate;
    private static double mageMultiplier = 1;
    private static int scanDelay;

    private ItemCooldown() {}

    public static void init() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> ModErrors.tick(ModErrors.Key.ITEM_COOLDOWN, client, ItemCooldown::tick));
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            if (ConfigManager.itemCooldownEnabled) ModErrors.run(ModErrors.Key.ITEM_COOLDOWN, () -> {
                if (overlay) actionBar(message);
                else chat(message.getString());
            });
            return true;
        });
    }

    private static long now() {
        return System.nanoTime() / 1_000_000;
    }

    private static boolean active(Minecraft client) {
        return ConfigManager.itemCooldownEnabled && ModErrors.active(ModErrors.Key.ITEM_COOLDOWN)
            && world != null && world == client.level && client.player != null;
    }

    private static void tick(Minecraft client) {
        var level = ConfigManager.itemCooldownEnabled && client.player != null
            && PresenceWorld.isHypixel(client) && PresenceWorld.isSkyblock(client) ? client.level : null;
        if (world != level) {
            world = level;
            Arrays.fill(CLICKED_AT, 0);
            Arrays.fill(DEADLINE, 0);
            Arrays.fill(EFFECT_DEADLINE, 0);
            Arrays.fill(DURATION, 0);
            lastManaAbility = null;
            scanDelay = 0;
            mageMultiplier = 1;
            ITEM_ABILITIES.clear();
        }
        if (world == null || scanDelay-- > 0) return;
        scanDelay = 9;
        mageMultiplier = currentMageMultiplier(client);
    }

    public static void onClick(Minecraft client, boolean attack) {
        if (!active(client) || ClientUiAccess.screen(client) != null) return;
        long at = now();
        markClick(client.player.getMainHandItem(), attack, at);
        if (!attack) markClick(client.player.getOffhandItem(), false, at);
    }

    private static void markClick(ItemStack stack, boolean attack, long at) {
        for (var ability : abilities(stack))
            if (attack == ability.leftClick) CLICKED_AT[ability.ordinal()] = at;
    }

    public static void onSound(ClientboundSoundPacket packet) {
        var client = Minecraft.getInstance();
        if (!active(client)) return;
        var id = packet.getSound().value().location();
        if (!id.getNamespace().equals("minecraft")) return;
        float pitch = packet.getPitch(), volume = packet.getVolume();
        long now = now();
        if (gravityStormSound(id.getPath(), pitch, volume) && confirm(GYROKINETIC_WAND_LEFT, now)) return;
        if (client.player.distanceToSqr(packet.getX(), packet.getY(), packet.getZ()) > 100) return;
        switch (id.getPath()) {
            case "entity.ender_dragon.growl" -> {
                if (iceSpraySound(pitch, volume)) confirm(ICE_SPRAY_WAND, now);
                if (matches(pitch, volume, .4920635f, 2)) confirm(ENRAGER, now);
            }
            case "entity.zombie_villager.cure" -> {
                if (matches(pitch, volume, .6984127f, 1)) {
                    if (!confirm(WITHER_IMPACT, now) && confirm(WITHER_SHIELD_SCROLL, now))
                        EFFECT_DEADLINE[WITHER_SHIELD_SCROLL.ordinal()] = now + 5_000;
                }
                if (matches(pitch, volume, 1.8888888f, .7f) && DEADLINE[TACTICAL_INSERTION.ordinal()] > now) {
                    EFFECT_DEADLINE[TACTICAL_INSERTION.ordinal()] = 0;
                    start(TACTICAL_INSERTION, now, 17_000);
                }
            }
            case "block.lava.extinguish" -> {
                if (matches(pitch, volume, .4920635f, 1)) confirm(SHADOW_WARP_SCROLL, now);
            }
            case "block.lava.pop" -> {
                if (matches(pitch, volume, 1, 1)) confirm(FIRE_FURY_STAFF, now);
                if (matches(pitch, volume, .7619048f, .15f)) confirm(WAND_OF_ATONEMENT, now);
            }
            case "entity.enderman.teleport" -> confirm(SHADOW_FURY, now);
            case "block.anvil.land" -> {
                if (matches(pitch, volume, .4920635f, .5f)) confirm(GIANTS_SWORD, now);
            }
            case "entity.ghast.ambient" -> {
                if (matches(pitch, volume, .4920635f, .15f)) confirm(ATOMSPLIT_KATANA, now);
            }
            case "entity.bat.hurt" -> {
                if (volume == .1f) confirm(STARLIGHT_WAND, now);
            }
            case "entity.ghast.hurt" -> {
                if (volume == 1 && pitch >= 1.6f && pitch <= 1.7f && !confirm(VOODOO_DOLL, now))
                    confirm(VOODOO_DOLL_WILTED, now);
            }
            case "entity.generic.explode" -> {
                if (matches(pitch, volume, 1, 1)) confirm(IMPLOSION_SCROLL, now);
                if (matches(pitch, volume, 4.047619f, .2f)) confirm(GOLEM_SWORD, now);
                if (matches(pitch, volume, .4920635f, .5f)) confirm(STAFF_OF_THE_VOLCANO, now);
            }
            case "entity.wolf.death" -> {
                if (volume == .5f && !confirm(WEIRD_TUBA, now)) confirm(WEIRDER_TUBA, now);
            }
            case "entity.zombie_villager.converted" -> {
                if (matches(pitch, volume, 2, .3f)) confirm(END_STONE_SWORD, now);
            }
            case "entity.wolf.pant" -> {
                if (matches(pitch, volume, 1.3968254f, .4f)) confirm(SOUL_ESOWARD, now);
            }
            case "entity.piglin.angry" -> {
                if (matches(pitch, volume, 2, .3f)) confirm(PIGMAN_SWORD, now);
            }
            case "entity.ghast.shoot" -> {
                if (matches(pitch, volume, 1, .3f)) confirm(EMBER_ROD, now);
            }
            case "entity.elder_guardian.ambient" -> {
                if (matches(pitch, volume, 2, .2f)) confirm(FIRE_FREEZE_STAFF, now);
            }
            case "entity.generic.eat" -> {
                if (matches(pitch, volume, 1, 1)) confirm(STAFF_OF_THE_VOLCANO, now);
                if (matches(pitch, volume, .4920635f, 1)) confirm(WAND_OF_STRENGTH, now);
            }
            case "entity.generic.drink" -> {
                if (Math.round(pitch * 10) == 18 && volume == 1) confirm(HOLY_ICE, now);
            }
            case "entity.bat.ambient" -> {
                if (matches(pitch, volume, .4920635f, 1)) confirm(ROYAL_PIGEON, now);
            }
            case "item.flintandsteel.use" -> {
                if (matches(pitch, volume, .74603176f, 1) && confirm(TACTICAL_INSERTION, now))
                    EFFECT_DEADLINE[TACTICAL_INSERTION.ordinal()] = now + 3_000;
            }
            case "block.lever.click" -> {
                if (matches(pitch, volume, .84126985f, .5f)) confirm(TOTEM_OF_CORRUPTION, now);
            }
            case "entity.firework_rocket.launch" -> {
                if (matches(pitch, volume, 1, 3) && !confirm(ALERT_FLARE, now)) confirm(SOS_FLARE, now);
            }
            default -> { }
        }
    }

    static boolean iceSpraySound(float pitch, float volume) {
        return matches(pitch, volume, 1, 1);
    }

    static boolean gravityStormSound(String path, float pitch, float volume) {
        return path.equals("entity.enderman.teleport") && matches(pitch, volume, .61904764f, 1);
    }

    private static boolean matches(float pitch, float volume, float expectedPitch, float expectedVolume) {
        return Math.abs(pitch - expectedPitch) < .001f && Math.abs(volume - expectedVolume) < .001f;
    }

    private static boolean confirm(CooldownAbility ability, long now) {
        int index = ability.ordinal();
        if (!recentClick(ability, now)) return false;
        CLICKED_AT[index] = 0;
        start(ability, now, ability.duration(mageMultiplier));
        return true;
    }

    private static boolean recentClick(CooldownAbility ability, long now) {
        return insideConfirmationWindow(CLICKED_AT[ability.ordinal()], now);
    }

    static boolean insideConfirmationWindow(long clicked, long now) {
        return clicked != 0 && now >= clicked && now - clicked <= CONFIRM_WINDOW;
    }

    private static void start(CooldownAbility ability, long now, long duration) {
        DEADLINE[ability.ordinal()] = now + duration;
        DURATION[ability.ordinal()] = duration;
    }

    public static void actionBar(Component message) {
        var client = Minecraft.getInstance();
        if (!active(client)) return;
        String text = ChatFormatting.stripFormatting(message.getString());
        var match = MANA.matcher(text);
        long now = now();
        if (match.find()) {
            String name = match.group(1);
            var ability = manaAbility(name);
            boolean sameDisplay = name.equals(lastManaAbility) && now - lastManaUpdate < 1_200;
            if (ability != null && !sameDisplay) {
                int index = ability.ordinal();
                if (!confirm(ability, now) && DEADLINE[index] <= now
                    && (abilities(client.player.getMainHandItem()).contains(ability)
                        || abilities(client.player.getOffhandItem()).contains(ability))) {
                    start(ability, now, ability.duration(mageMultiplier));
                }
            }
            lastManaAbility = name;
            lastManaUpdate = now;
        } else {
            lastManaAbility = null;
        }
        int axe = RAGNAROCK_AXE.ordinal();
        if (text.contains("CASTING IN ") && DEADLINE[axe] <= now && recentClick(RAGNAROCK_AXE, now)) {
            start(RAGNAROCK_AXE, now, 3_000);
        } else if (text.contains("CASTING") && !text.contains("CASTING IN ")
                && EFFECT_DEADLINE[axe] <= now && DEADLINE[axe] > 0 && Math.abs(DEADLINE[axe] - now) <= 3_000) {
            start(RAGNAROCK_AXE, now, 17_000);
            EFFECT_DEADLINE[axe] = now + 10_000;
        } else if (text.contains("CANCELLED") && EFFECT_DEADLINE[axe] == 0 && DEADLINE[axe] > now
                && DEADLINE[axe] - now <= 3_000) {
            start(RAGNAROCK_AXE, now, 17_000);
        }
    }

    static CooldownAbility manaAbility(String name) {
        return BY_MANA.get(name.strip());
    }

    private static void chat(String text) {
        if (!active(Minecraft.getInstance())) return;
        text = ChatFormatting.stripFormatting(text);
        long now = now();
        if (text.equals("Creeper Veil Activated!")) {
            start(WITHER_CLOAK, now, WITHER_CLOAK.duration(mageMultiplier));
        } else if (text.equals("Creeper Veil De-activated!")) {
            start(WITHER_CLOAK, now, 5_000);
        } else if (text.equals("Creeper Veil De-activated! (Expired)") || text.equals("Not enough mana! Creeper Veil De-activated!")) {
            start(WITHER_CLOAK, now, WITHER_CLOAK.duration(mageMultiplier));
        } else if (text.equals("You aligned yourself!") || text.startsWith("You aligned ") && text.endsWith("other players!")) {
            start(GYROKINETIC_WAND_RIGHT, now, 10_000);
            EFFECT_DEADLINE[GYROKINETIC_WAND_RIGHT.ordinal()] = now + 6_000;
        } else if (text.equals("Ragnarock was cancelled due to being hit!")) {
            EFFECT_DEADLINE[RAGNAROCK_AXE.ordinal()] = 0;
            start(RAGNAROCK_AXE, now, 17_000);
        } else if (text.startsWith("You buffed yourself for ") && text.endsWith(" Strength")) {
            confirm(SWORD_OF_BAD_HEALTH, now);
        }
    }

    private static List<CooldownAbility> abilities(ItemStack stack) {
        if (stack.isEmpty()) return List.of();
        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return List.of();
        var cached = ITEM_ABILITIES.get(data);
        if (cached != null) return cached;
        String id = SwordItems.skyblockId(stack).orElse("");
        List<CooldownAbility> abilities = BY_ITEM.getOrDefault(id, List.of());
        if (WITHER_BLADES.contains(id)) {
            var root = data.copyTag();
            var scrolls = root.getListOrEmpty("ability_scroll");
            if (scrolls.isEmpty()) scrolls = root.getCompoundOrEmpty("ExtraAttributes").getListOrEmpty("ability_scroll");
            var found = new ArrayList<CooldownAbility>(3);
            for (var entry : scrolls) {
                if (!(entry instanceof StringTag value)) continue;
                if (value.value().equals("ULTIMATE_WITHER_SCROLL")) return cache(data, IMPACT);
                for (var scroll : SCROLLS)
                    if (value.value().equals(scroll.name()) && !found.contains(scroll)) found.add(scroll);
            }
            abilities = found.size() == 3 ? IMPACT : List.copyOf(found);
        }
        return cache(data, abilities);
    }

    private static List<CooldownAbility> cache(CustomData data, List<CooldownAbility> abilities) {
        if (ITEM_ABILITIES.size() >= 1_024) ITEM_ABILITIES.clear();
        ITEM_ABILITIES.put(data, abilities);
        return abilities;
    }

    private static double currentMageMultiplier(Minecraft client) {
        if (client.getConnection() == null || !DungeonSidebarReader.read(client).detected()) return 1;
        int ownLevel = -1;
        int mageCount = 0;
        for (var info : client.getConnection().getListedOnlinePlayers()) {
            var display = info.getTabListDisplayName();
            if (display == null) continue;
            var matcher = TAB_MAGE.matcher(display.getString());
            if (!matcher.find()) continue;
            mageCount++;
            if (info.getProfile().id().equals(client.player.getUUID())
                || info.getProfile().id().equals(client.getUser().getProfileId())) ownLevel = level(matcher.group(1));
        }
        return mageMultiplier(ownLevel, mageCount);
    }

    static double mageMultiplier(int level, int mageCount) {
        if (level < 0 || mageCount <= 0) return 1;
        return (mageCount == 1 ? .5 : .75) - Math.min(50, level) / 2 / 100.0;
    }

    static int level(String value) {
        if (value.charAt(0) >= '0' && value.charAt(0) <= '9') return Integer.parseInt(value);
        int total = 0, last = 0;
        for (int i = value.length() - 1; i >= 0; i--) {
            int numeral = switch (value.charAt(i)) {
                case 'I' -> 1;
                case 'V' -> 5;
                case 'X' -> 10;
                case 'L' -> 50;
                default -> 0;
            };
            total += numeral < last ? -numeral : numeral;
            last = Math.max(last, numeral);
        }
        return total;
    }

    public static String normalizeDecimals(String value) {
        return "always".equals(value) || "off".equals(value) ? value : "final";
    }

    public static String format(long millis, String decimals) {
        if (millis <= 0) return "";
        if ("always".equals(decimals) || "final".equals(decimals) && millis < 1_600) {
            long tenths = (millis + 99) / 100;
            return tenths / 10 + "." + tenths % 10;
        }
        return Long.toString((millis + 999) / 1_000);
    }

    public static void render(GuiGraphicsExtractor graphics, Font font, ItemStack stack, int x, int y) {
        var client = Minecraft.getInstance();
        if (!active(client)) return;
        var abilities = abilities(stack);
        if (abilities.isEmpty()) return;
        long now = now();
        boolean ready = showText() && ConfigManager.itemCooldownReady && ClientUiAccess.screen(client) == null;
        if (showBackground()) {
            int height = 0;
            for (var ability : abilities) {
                int index = ability.ordinal();
                height = Math.max(height, backgroundHeight(DEADLINE[index] - now, DURATION[index]));
            }
            drawBackground(graphics, x, y, height, ready && height == 0);
        }
        if (!showText()) return;
        int alternateRow = 0;
        for (var ability : abilities) {
            int index = ability.ordinal();
            long effect = EFFECT_DEADLINE[index] - now;
            long remaining = effect > 0 ? effect : DEADLINE[index] - now;
            if (remaining <= 0 && !ready) continue;
            int color = remaining > 0 ? ConfigManager.itemCooldownColor : 0x55FF55;
            String label = remaining > 0 ? format(remaining, ConfigManager.itemCooldownDecimals) : "R";
            int row = ability.alternate ? ++alternateRow : 0;
            drawLabel(graphics, font, label, color, x, y - row * 9, ability.leftClick);
        }
    }

    public static boolean showText() { return !"background".equals(ConfigManager.itemCooldownDisplay); }
    public static boolean showBackground() { return !"text".equals(ConfigManager.itemCooldownDisplay); }

    public static int backgroundHeight(long remaining, long duration) {
        if (remaining <= 0 || duration <= 0) return 0;
        return Math.min(16, (int) Math.ceil(16.0 * remaining / duration));
    }

    public static void drawBackground(GuiGraphicsExtractor graphics, int x, int y, int height, boolean ready) {
        if (height > 0) graphics.fill(x, y + 16 - height, x + 16, y + 16, 0x50000000 | ConfigManager.itemCooldownBackgroundColor);
        else if (ready) graphics.fill(x, y, x + 16, y + 16, 0x3055FF55);
    }

    public static void drawLabel(GuiGraphicsExtractor graphics, Font font, String label, int color, int x, int y,
                                 boolean leftClick) {
        int offsetX = leftClick ? ConfigManager.itemCooldownLeftX : ConfigManager.itemCooldownX;
        int offsetY = leftClick ? ConfigManager.itemCooldownLeftY - 9 : ConfigManager.itemCooldownY;
        int width = font.width(label);
        int textX = Math.clamp(x + 16 - width + offsetX, 0, Math.max(0, graphics.guiWidth() - width - 1));
        int textY = Math.clamp(y + 8 + offsetY, 0, Math.max(0, graphics.guiHeight() - font.lineHeight - 1));
        graphics.text(font, label, textX, textY, 0xFF000000 | color, true);
    }
}
