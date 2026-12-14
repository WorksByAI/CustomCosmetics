// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.features.animations.PresenceWorld;
import com.customcosmetics.features.blocking.SwordItems;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;

public final class MiningStats {
    private static final String NUMBER = "([0-9][0-9,]{0,8}(?:\\.[0-9]{1,2})?)";
    private static final String SPEED = "(?:[\uE015\u2E15]\\s*)?Mining Speed|[\uE015\u2E15]";
    private static final String SPREAD = "(?:[\uE016\u259A]\\s*)?Mining Spread|[\uE016\u259A]";
    private static final Pattern SPEED_STAT = stat(SPEED);
    private static final Pattern SPREAD_STAT = stat(SPREAD);
    private static final Pattern LEVEL = Pattern.compile("^Level (\\d{1,3})\\b");
    private static final Pattern EQUIPMENT = Pattern.compile("\\b(?:NECKLACE|CLOAK|BELT|GLOVES|BRACELET)$");
    private static final Pattern DURATION = Pattern.compile("(?i)(\\d{1,3})\\s*(minutes?|mins?|m|seconds?|secs?|s)\\b");
    private static final Pattern CLOCK = Pattern.compile("\\b(\\d{1,2}):(\\d{2})\\b");
    private static final Pattern TOOL_ABILITY = Pattern.compile("^Pickaxe Ability:\\s*(.+?)(?:\\s+RIGHT.CLICK)?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern USED = Pattern.compile("^You used your (.+) Pickaxe Ability!$");
    private static final Pattern READY = Pattern.compile("^(.+) is now available!$");
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final Map<String, Integer> perks = new HashMap<>();
    private static UUID playerId;
    private static ClientLevel level;
    private static String profile;
    private static String lastCooldownLine;
    private static long nextRead, nextUse, lastAttempt, boostUntil;
    private static int tabSpeed = -1, tabSpread = -1, gearSpeed, equipmentSpeed, boostLevel, preBoostTab = -1;
    private static int toolSpeed = -1;
    private static boolean inSkyBlock, blueCheese;
    private static Ability toolAbility, selectedAbility, tabAbility;

    enum Ability {
        SPEED_BOOST("Mining Speed Boost"), PICKOBULUS("Pickobulus"), TUNNEL_VISION("Tunnel Vision"),
        MANIAC_MINER("Maniac Miner"), GEMSTONE_INFUSION("Gemstone Infusion"), SHEER_FORCE("Sheer Force");

        final String label;

        Ability(String label) {
            this.label = label;
        }

        int cooldown(int level) {
            return switch (this) {
                case PICKOBULUS -> 70 - 10 * level;
                case TUNNEL_VISION -> level == 1 ? 120 : 110;
                default -> 120;
            };
        }

        static Ability named(String name) {
            if (name.equalsIgnoreCase("Anomalous Desire")) return TUNNEL_VISION;
            for (var ability : values()) if (ability.label.equalsIgnoreCase(name)) return ability;
            return null;
        }
    }

    private MiningStats() {}

    private static Pattern stat(String label) {
        String stat = "(?:" + label + ")";
        return Pattern.compile("(?i)^(?:" + stat + "\\s*:?\\s*[\\p{Co}\u2E15\u259A]?\\s*\\+?" + NUMBER
            + "|\\+" + NUMBER + "\\s*[^\\p{L}\\p{N}]*" + stat + ")(?:\\s*(?:[\\p{Co}\u2E15\u259A]|\\([^)]*\\)))*$");
    }

    static int statValue(String line, Pattern pattern) {
        var match = pattern.matcher(line);
        if (!match.matches()) return -1;
        return (int) Math.round(Double.parseDouble((match.group(1) == null ? match.group(2) : match.group(1)).replace(",", "")));
    }

    private static String plain(Component text) {
        return ChatFormatting.stripFormatting(text.getString()).replace('\u00A0', ' ').strip();
    }

    static void tick(Minecraft client) {
        var player = client.player;
        inSkyBlock = player != null && client.level != null && PresenceWorld.isSkyblock(client);
        if (!inSkyBlock) {
            level = null;
            return;
        }
        if (!player.getUUID().equals(playerId)) {
            playerId = player.getUUID();
            profile = null;
            resetProfile();
        }
        if (level != client.level) {
            level = client.level;
            nextRead = 0;
            tabSpeed = tabSpread = -1;
            tabAbility = null;
            lastCooldownLine = null;
            boostUntil = 0;
        }
        long now = Util.getMillis();
        if (now < nextRead) return;
        nextRead = now + 250;
        readHeldItem(player.getMainHandItem());
        readMenu(client, player);
        var config = AddonConfig.INSTANCE;
        if (!CrystalMiner.active() && !config.powderNuker && !config.softBlockNuker) return;
        gearSpeed = equipmentSpeed;
        for (var slot : ARMOR) gearSpeed += Math.max(0, loreStat(player.getItemBySlot(slot), SPEED_STAT));
        readTab(client, now);
    }

    private static void resetProfile() {
        perks.clear();
        selectedAbility = null;
        tabAbility = null;
        equipmentSpeed = 0;
        tabSpeed = tabSpread = -1;
        nextUse = lastAttempt = boostUntil = 0;
        lastCooldownLine = null;
    }

    private static void readMenu(Minecraft client, LocalPlayer player) {
        if (!(ClientUiAccess.screen(client) instanceof AbstractContainerScreen<?> screen)) return;
        String title = plain(screen.getTitle());
        if (title.equals("Heart of the Mountain")) {
            Map<String, Integer> snapshot = new HashMap<>();
            Ability selected = null;
            int nodes = 0;
            for (var slot : screen.getMenu().slots) {
                if (slot.container == player.getInventory()) continue;
                var item = slot.getItem();
                var lore = item.get(DataComponents.LORE);
                if (lore == null) continue;
                String name = plain(item.getHoverName());
                int rank = 0;
                boolean enabled = false;
                for (var text : lore.lines()) {
                    String line = plain(text);
                    var match = LEVEL.matcher(line);
                    if (rank == 0 && match.find()) rank = Integer.parseInt(match.group(1));
                    enabled |= line.equals("ENABLED") || line.equals("SELECTED");
                }
                if (rank > 0) nodes++;
                if (rank > 0 && name.equals("Core of the Mountain")) snapshot.put(name, rank);
                if (enabled) {
                    if (rank > 0) snapshot.put(name, rank);
                    var ability = Ability.named(name);
                    if (ability != null) selected = ability;
                }
            }
            if (nodes > 0) {
                perks.clear();
                perks.putAll(snapshot);
                selectedAbility = selected;
            }
        } else if (title.equals("Your Equipment") || title.equals("Equipment") || title.equals("Your Equipment and Stats")) {
            int speed = 0;
            for (var slot : screen.getMenu().slots) {
                if (slot.container == player.getInventory()) continue;
                var item = slot.getItem();
                var lore = item.get(DataComponents.LORE);
                if (lore != null && lore.lines().stream().anyMatch(line -> EQUIPMENT.matcher(plain(line)).find())) {
                    speed += Math.max(0, loreStat(item, SPEED_STAT));
                }
            }
            equipmentSpeed = speed;
        }
    }

    private static int loreStat(ItemStack item, Pattern pattern) {
        var lore = item.get(DataComponents.LORE);
        if (lore == null) return -1;
        for (var line : lore.lines()) {
            int value = statValue(plain(line), pattern);
            if (value >= 0) return value;
        }
        return -1;
    }

    private static void readHeldItem(ItemStack stack) {
        toolSpeed = loreStat(stack, SPEED_STAT);
        blueCheese = false;
        var custom = stack.get(DataComponents.CUSTOM_DATA);
        if (custom != null) {
            var root = custom.copyTag();
            var data = root.getCompound("ExtraAttributes").orElse(root);
            blueCheese = data.getStringOr("drill_part_upgrade_module", "").equalsIgnoreCase("GOBLIN_OMELETTE_BLUE_CHEESE");
        }
        toolAbility = null;
        var lore = stack.get(DataComponents.LORE);
        if (lore == null) return;
        for (var line : lore.lines()) {
            var match = TOOL_ABILITY.matcher(plain(line));
            if (match.matches()) toolAbility = Ability.named(match.group(1));
            if (toolAbility != null) break;
        }
    }

    private static void readTab(Minecraft client, long now) {
        tabSpeed = tabSpread = -1;
        tabAbility = null;
        var connection = client.getConnection();
        if (connection == null) return;
        String cooldown = null;
        int abilityRows = 0;
        var rows = connection.getOnlinePlayers().stream().sorted(Comparator.comparingInt(PlayerInfo::getTabListOrder)).toList();
        for (var row : rows) {
            var component = row.getTabListDisplayName();
            if (component == null) continue;
            for (String raw : plain(component).split("\\R")) {
                String line = raw.strip();
                int speed = statValue(line, SPEED_STAT);
                int spread = statValue(line, SPREAD_STAT);
                if (speed >= 0) tabSpeed = speed;
                if (spread >= 0) tabSpread = spread;
                if (line.startsWith("Pickaxe Ability:")) abilityRows = 3;
                if (abilityRows > 0 && !line.isEmpty()) {
                    abilityRows--;
                    for (var ability : Ability.values()) {
                        if (line.startsWith(ability.label) || line.startsWith("Pickaxe Ability: " + ability.label)) tabAbility = ability;
                    }
                    if (remainingSeconds(line) >= 0 && (line.startsWith("Pickaxe Ability:") || tabAbility != null
                        || line.startsWith("Cooldown:") || line.startsWith("Status:"))) {
                        cooldown = line;
                        abilityRows = 0;
                    }
                }
            }
        }
        if (cooldown != null && !Objects.equals(lastCooldownLine, cooldown)) {
            nextUse = now + remainingSeconds(cooldown) * 1000L;
        }
        lastCooldownLine = cooldown;
    }

    static int remainingSeconds(String line) {
        if (line.toUpperCase(Locale.ROOT).matches(".*\\b(?:READY|AVAILABLE)!?$")) return 0;
        var clock = CLOCK.matcher(line);
        if (clock.find()) return Integer.parseInt(clock.group(1)) * 60 + Integer.parseInt(clock.group(2));
        var duration = DURATION.matcher(line);
        int seconds = 0;
        boolean found = false;
        while (duration.find()) {
            int multiplier = duration.group(2).toLowerCase(Locale.ROOT).startsWith("m") ? 60 : 1;
            seconds += Integer.parseInt(duration.group(1)) * multiplier;
            found = true;
        }
        return found ? seconds : -1;
    }

    private static int perk(String name) {
        int value = perks.getOrDefault(name, 0);
        return value > 0 && blueCheese ? value + 1 : value;
    }

    private static Ability activeAbility() {
        return toolAbility != null ? toolAbility : tabAbility != null ? tabAbility : selectedAbility;
    }

    private static int abilityLevel() {
        return 1 + (perks.getOrDefault("Core of the Mountain", 0) >= 2 ? 1 : 0) + (blueCheese ? 1 : 0);
    }

    static int effectiveSpeed(AddonConfig cfg, boolean gemstone, boolean metal) {
        int bonus = (gemstone && perk("Professional") > 0 ? 50 + 5 * perk("Professional") : 0)
            + (metal ? 5 * perk("Strong Arm") : 0);
        boolean reading = inSkyBlock && cfg.autoMiningSpeed;
        int speed = reading && tabSpeed > 0 ? tabSpeed : Math.max(1, cfg.crystalMiningSpeed);
        if (reading && tabSpeed <= 0 && toolSpeed > 0 && !perks.isEmpty()) {
            speed = toolSpeed + gearSpeed + 20 * perk("Mining Speed") + 40 * perk("Speedy Mineman")
                + (perk("Mining Madness") > 0 ? 50 : 0);
        }
        if (inSkyBlock && Util.getMillis() < boostUntil && (!reading || tabSpeed <= 0 || tabSpeed == preBoostTab)) {
            speed = speed * (5 + boostLevel) / 2;
        }
        return Math.max(1, speed + (reading ? bonus : 0));
    }

    static int spread() {
        return inSkyBlock ? (tabSpread >= 0 ? tabSpread : 3 * perk("Efficient Miner")) : 0;
    }

    public static void onSystemMessage(Component component) {
        var player = Minecraft.getInstance().player;
        if (!inSkyBlock || player == null) return;
        String line = plain(component);
        if (line.startsWith("You are playing on profile: ") && !line.equals(profile)) {
            if (profile != null) resetProfile();
            profile = line;
            return;
        }
        long now = Util.getMillis();
        var activation = USED.matcher(line);
        if (activation.matches()) {
            var ability = Ability.named(activation.group(1));
            if (ability == null) return;
            readHeldItem(player.getMainHandItem());
            int rank = abilityLevel();
            nextUse = now + ability.cooldown(rank) * 1000L;
            if (ability == Ability.SPEED_BOOST) {
                preBoostTab = tabSpeed;
                boostLevel = rank;
                boostUntil = now + (5 + 5 * rank) * 1000L;
            }
            return;
        }
        var ready = READY.matcher(line);
        if (ready.matches() && Ability.named(ready.group(1)) != null) {
            nextUse = now;
            return;
        }
        if (line.equals("Your Mining Speed Boost has expired!") || line.equals("Mining Speed Boost has expired!")) boostUntil = 0;
        String lower = line.toLowerCase(Locale.ROOT);
        if (lastAttempt != 0 && now - lastAttempt < 2500 && (lower.contains("cooldown") || lower.contains("you must wait")
            || lower.startsWith("you can use this ability"))) {
            int seconds = remainingSeconds(line);
            if (seconds > 0) nextUse = now + seconds * 1000L;
        }
    }

    static void useIfReady(LocalPlayer player, BlockPos miningTarget) {
        if (!AddonConfig.INSTANCE.autoMiningAbility || !inSkyBlock) return;
        long now = Util.getMillis();
        if (now < nextUse || lastAttempt != 0 && now - lastAttempt < 2500) return;
        var client = Minecraft.getInstance();
        var stack = player.getMainHandItem();
        if (client.player != player || client.gameMode == null || ClientUiAccess.screen(client) != null
            || ClientUiAccess.hasOverlay(client) || !player.isAlive() || player.isSpectator() || !PowderNuker.isMiningTool(stack)
            || player.isUsingItem() || player.isHandsBusy() || client.options.keyUse.isDown()
            || player.getCooldowns().isOnCooldown(stack) || SwordItems.skyblockId(stack).isEmpty()) return;
        readHeldItem(stack);
        var ability = activeAbility();
        if (ability == null) return;
        if (ability == Ability.PICKOBULUS && (!(client.hitResult instanceof BlockHitResult hit)
            || !hit.getBlockPos().equals(miningTarget))) return;
        lastAttempt = now;
        // A server-ready message or tab timer can shorten this fallback.
        nextUse = now + ability.cooldown(abilityLevel()) * 1000L;
        client.gameMode.useItem(player, InteractionHand.MAIN_HAND);
    }
}
