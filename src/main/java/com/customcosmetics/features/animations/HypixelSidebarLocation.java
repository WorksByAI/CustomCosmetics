// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.animations;

import com.customcosmetics.features.map.DungeonSidebar;
import net.minecraft.ChatFormatting;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Reads the instance from the date row of a SkyBlock sidebar on a known Hypixel connection. */
final class HypixelSidebarLocation {
    private static final Pattern INSTANCE = Pattern.compile("\\d{1,2}/\\d{1,2}/\\d{2} m(?:ini)?(\\d{1,6}[a-z]{1,4})");
    private static final Pattern AREA = Pattern.compile("^[⏣\ue067]\\s*([A-Za-z0-9_' .&-]{1,64})$");

    private HypixelSidebarLocation() {}

    static PresenceWorld.GameLocation read(String title, List<String> rows, boolean dungeon) {
        if (!DungeonSidebar.normalize(title).equals("skyblock")) return null;
        String instance = "";
        String area = "";
        for (String row : rows) {
            var id = INSTANCE.matcher(DungeonSidebar.normalize(row));
            if (id.matches()) {
                String candidate = "mini" + id.group(1).toUpperCase(Locale.ROOT);
                if (!instance.isEmpty() && !instance.equals(candidate)) return null;
                instance = candidate;
            }
            var location = AREA.matcher(ChatFormatting.stripFormatting(row).strip());
            if (location.matches()) area = location.group(1);
        }
        return instance.isEmpty() ? null : new PresenceWorld.GameLocation(instance, dungeon ? "Dungeons" : area);
    }
}
