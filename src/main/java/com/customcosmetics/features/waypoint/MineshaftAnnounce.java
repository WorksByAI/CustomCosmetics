// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.waypoint;

import com.customcosmetics.client.ModErrors;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.animations.PresenceWorld;
import com.customcosmetics.features.map.DungeonSidebarReader;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.regex.Pattern;

/** Announces the server's Mineshaft sidebar and tab entries once after a portal transfer. */
public final class MineshaftAnnounce {
    private static final Pattern SHAFT_ID = Pattern.compile("\\b[A-Z0-9]{4}_[0-9]{1,2}\\b");
    private static final Pattern CORPSE = Pattern.compile(
        "(?i)^\\s*(Lapis|Tungsten|Umber|Vanguard)(?: (?:Frozen )?Corpse)?\\s*:\\s*(?:NOT )?LOOTED\\s*$");
    private static final Pattern FORMATTING = Pattern.compile("§.");
    private static final List<String> TYPES = List.of("Lapis", "Tungsten", "Umber", "Vanguard");
    private static final Arrival ARRIVAL = new Arrival();

    private MineshaftAnnounce() {}

    public static void init() {
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> ModErrors.run(ModErrors.Key.MINESHAFT_ANNOUNCE,() -> {
            if (overlay || !ConfigManager.mineshaftAnnounceEnabled
                    || !message.getString().strip().equals("Sending to Mineshaft...")) return;
            var client = Minecraft.getInstance();
            if ("mining_3".equals(WaypointWorld.islandMode(client)) && PresenceWorld.isHypixel(client)) ARRIVAL.arm();
        }));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ARRIVAL.clear());
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (ARRIVAL.pending()) ModErrors.tick(ModErrors.Key.MINESHAFT_ANNOUNCE, client, MineshaftAnnounce::tick);
        });
    }

    private static void tick(Minecraft client) {
        if (!ConfigManager.mineshaftAnnounceEnabled) {
            ARRIVAL.clear();
            return;
        }
        var connection = client.getConnection();
        if (connection == null || client.player == null || client.level == null) {
            ARRIVAL.ready(false);
            return;
        }
        String mode = WaypointWorld.islandMode(client);
        if (!ARRIVAL.ready("mineshaft".equals(mode) || "glacite_mineshaft".equals(mode))
                || !PresenceWorld.isHypixel(client)) return;
        var rows = DungeonSidebarReader.read(client).rows();
        var tab = readTab(connection);
        if (rows.isEmpty() || tab.isEmpty()) return;
        String message = summary(rows, tab);
        ARRIVAL.clear();
        connection.sendCommand("pc " + message);
    }

    private static List<String> readTab(ClientPacketListener connection) {
        var rows = new ArrayList<String>();
        for (var entry : connection.getListedOnlinePlayers()) {
            var display = entry.getTabListDisplayName();
            if (display != null) rows.add(display.getString());
        }
        return rows;
    }

    static String summary(List<String> sidebar, List<String> tab) {
        String id = "unknown";
        for (String row : sidebar) {
            var match = SHAFT_ID.matcher(FORMATTING.matcher(row).replaceAll(""));
            if (match.find()) {
                id = match.group();
                break;
            }
        }
        var counts = new LinkedHashMap<String, Integer>();
        for (String type : TYPES) counts.put(type, 0);
        for (String row : tab) {
            var match = CORPSE.matcher(FORMATTING.matcher(row).replaceAll("").strip());
            if (!match.matches()) continue;
            for (String type : TYPES) if (type.equalsIgnoreCase(match.group(1))) counts.merge(type, 1, Integer::sum);
        }
        var corpses = new ArrayList<String>();
        counts.forEach((type, count) -> {
            if (count > 0) corpses.add(count + "x " + type);
        });
        return "Mineshaft " + id + " | Corpses: " + (corpses.isEmpty() ? "None" : String.join(", ", corpses));
    }

    static final class Arrival {
        private int timeLeft;
        private int shaftTicks;

        void arm() {
            timeLeft = 400;
            shaftTicks = 0;
        }

        boolean pending() { return timeLeft > 0; }

        boolean ready(boolean inShaft) {
            if (!pending()) return false;
            timeLeft--;
            if (inShaft) return ++shaftTicks >= 120 && shaftTicks % 10 == 0;
            if (shaftTicks > 0) clear();
            return false;
        }

        void clear() {
            timeLeft = 0;
            shaftTicks = 0;
        }
    }
}
