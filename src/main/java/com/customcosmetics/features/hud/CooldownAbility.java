// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

enum CooldownAbility {
    WITHER_IMPACT(5, false, true, null),
    WITHER_SHIELD_SCROLL(10, true, true, null),
    SHADOW_WARP_SCROLL(10, false, false, null),
    IMPLOSION_SCROLL(10, false, false, null),
    GYROKINETIC_WAND_LEFT(30, false, false, "Gravity Storm", true, "GYROKINETIC_WAND"),
    GYROKINETIC_WAND_RIGHT(10, false, false, null, "GYROKINETIC_WAND"),
    GIANTS_SWORD(30),
    ICE_SPRAY_WAND(5, false, false, "Ice Spray", "ICE_SPRAY_WAND", "STARRED_ICE_SPRAY_WAND"),
    RAGNAROCK_AXE(20, false, true, null),
    WAND_OF_ATONEMENT(7, false, true, null, "WAND_OF_ATONEMENT", "WAND_OF_HEALING", "WAND_OF_MENDING", "WAND_OF_RESTORATION"),
    SOS_FLARE(10),
    ALERT_FLARE(20, false, false, null, "ALERT_FLARE", "WARNING_FLARE"),
    GOLEM_SWORD(3),
    END_STONE_SWORD(5),
    SOUL_ESOWARD(20),
    PIGMAN_SWORD(5),
    EMBER_ROD(30),
    STAFF_OF_THE_VOLCANO(30),
    STARLIGHT_WAND(2),
    VOODOO_DOLL(5),
    WEIRD_TUBA(20),
    WEIRDER_TUBA(30),
    FIRE_FREEZE_STAFF(10),
    SWORD_OF_BAD_HEALTH(5),
    WITHER_CLOAK(10),
    HOLY_ICE(4),
    VOODOO_DOLL_WILTED(3),
    FIRE_FURY_STAFF(20),
    SHADOW_FURY(15, false, false, null, "SHADOW_FURY", "STARRED_SHADOW_FURY"),
    ROYAL_PIGEON(5),
    WAND_OF_STRENGTH(10, false, true, null),
    TACTICAL_INSERTION(20),
    TOTEM_OF_CORRUPTION(20),
    ENRAGER(20),
    ENDER_BOW(5, false, false, "Ender Warp", true),
    LIVID_DAGGER(5, false, false, "Throw"),
    FIRE_VEIL_WAND(5, false, false, "Fire Veil"),
    INK_WAND(30, false, false, "Ink Bomb"),
    ROGUE_SWORD(30, false, true, "Speed Boost"),
    TALBOTS_THEODOLITE(10, false, false, "Track"),
    ATOMSPLIT_KATANA(4, false, true, "Soulcry", "ATOMSPLIT_KATANA", "VORPAL_KATANA", "VOIDEDGE_KATANA"),
    ANCESTRAL_SPADE(3, false, false, "Echo");

    final int seconds;
    final boolean alternate, fixedDuration, leftClick;
    final String manaAction;
    private final List<String> ids;

    CooldownAbility(int seconds) {
        this(seconds, false, false, null);
    }

    CooldownAbility(int seconds, boolean alternate, boolean fixedDuration, String manaAction, String... ids) {
        this(seconds, alternate, fixedDuration, manaAction, false, ids);
    }

    CooldownAbility(int seconds, boolean alternate, boolean fixedDuration, String manaAction, boolean leftClick, String... ids) {
        this.seconds = seconds;
        this.alternate = alternate;
        this.fixedDuration = fixedDuration;
        this.leftClick = leftClick;
        this.manaAction = manaAction;
        this.ids = ids.length == 0 ? List.of(name()) : List.of(ids);
    }

    static final int COUNT = values().length;
    static final Map<String, List<CooldownAbility>> BY_ITEM = indexItems();
    static final Map<String, CooldownAbility> BY_MANA = indexMana();

    private static Map<String, List<CooldownAbility>> indexItems() {
        Map<String, List<CooldownAbility>> items = new HashMap<>();
        for (var ability : values()) {
            if (ability == WITHER_IMPACT || ability == WITHER_SHIELD_SCROLL || ability == SHADOW_WARP_SCROLL || ability == IMPLOSION_SCROLL) continue;
            for (String id : ability.ids) items.computeIfAbsent(id, key -> new ArrayList<>(2)).add(ability);
        }
        items.replaceAll((key, list) -> List.copyOf(list));
        return Map.copyOf(items);
    }

    private static Map<String, CooldownAbility> indexMana() {
        Map<String, CooldownAbility> actions = new HashMap<>();
        for (var ability : values()) if (ability.manaAction != null) actions.put(ability.manaAction, ability);
        return Map.copyOf(actions);
    }

    long duration(double mageMultiplier) {
        return Math.round(seconds * 1000 * (fixedDuration ? 1 : mageMultiplier));
    }
}
