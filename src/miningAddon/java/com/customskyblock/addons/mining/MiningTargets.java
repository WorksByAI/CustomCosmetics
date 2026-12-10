// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining;

import net.minecraft.resources.Identifier;

import java.util.Set;

final class MiningTargets {
    private static final Set<String> ORES = Set.of("coal","iron","copper","gold","redstone","lapis","diamond","emerald");
    private static final Set<String> GEM_COLORS = Set.of("red","orange","light_blue","lime","purple","white","yellow",
        "magenta","black","blue","brown","green");
    private static final Set<String> DWARVEN_ORES = Set.of("cyan_terracotta","gray_wool","light_blue_wool","prismarine",
        "prismarine_bricks","dark_prismarine","polished_diorite");
    private static final Set<String> GLACITE_ORES = Set.of("packed_ice","brown_terracotta","red_sandstone",
        "smooth_red_sandstone","cut_red_sandstone","chiseled_red_sandstone","clay","cobblestone",
        "mossy_cobblestone","cobblestone_slab","cobblestone_stairs","cobblestone_wall",
        "mossy_cobblestone_slab","mossy_cobblestone_stairs","mossy_cobblestone_wall");

    private MiningTargets() {}

    static boolean mineable(Identifier id,boolean ores,boolean gems,boolean dwarven,boolean gemstoneArea,boolean glacite) {
        if (!id.getNamespace().equals("minecraft")) return false;
        String name = id.getPath();
        if (gems && gemstoneArea) {
            String color = name.endsWith("_stained_glass_pane") ? name.substring(0,name.length()-19)
                : name.endsWith("_stained_glass") ? name.substring(0,name.length()-14) : "";
            if (GEM_COLORS.contains(color)) return true;
        }
        if (!ores) return false;
        if (name.equals("nether_gold_ore") || name.equals("nether_quartz_ore") || name.equals("ancient_debris")) return true;
        if (name.endsWith("_ore") && ORES.contains(name.substring(0,name.length()-4).replaceFirst("^deepslate_",""))) return true;
        if (dwarven && (DWARVEN_ORES.contains(name) || name.equals("raw_iron_block") || name.equals("raw_gold_block")
                || name.equals("raw_copper_block"))) return true;
        if (glacite && GLACITE_ORES.contains(name)) return true;
        return (dwarven || gemstoneArea) && name.endsWith("_block") && ORES.contains(name.substring(0,name.length()-6));
    }
}
