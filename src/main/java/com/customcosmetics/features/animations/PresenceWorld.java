// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.animations;

import com.customcosmetics.features.map.DungeonSidebarReader;
import com.customcosmetics.features.waypoint.SkyblockIslands;
import net.minecraft.client.Minecraft;
import java.util.Locale;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/** Hypixel instance identity and a separate interest list for nearby entities. */
public final class PresenceWorld {
    private static boolean initialized;
    private static Object connection;
    private static int environment;
    private static String instance = "";
    private static boolean hypixel;
    private static String gameType, islandMode = "";
    private static GameLocation reportedLocation;
    private static DungeonSidebarReader.Snapshot cachedSidebar;
    private static GameLocation sidebarLocation;
    private static String sidebarWorld = "";
    private static Object sidebarTitle;
    private static boolean sidebarSkyblock;
    private static final Scope EMPTY = new Scope("", Set.of());
    private static String locationWorld = "", cachedHost = "", normalizedHost = "", cachedWorldKey = "", cachedWorldHash = "";
    private static boolean hypixelHost, publicHypixelHost;
    private static Scope cachedScope;
    private static Object cachedLevel,cachedPlayer;
    private static int cachedTick,cachedDistance;
    private PresenceWorld() {}
    public record Scope(String world, Set<UUID> players) {}
    public record GameLocation(String serverId, String area) {}

    public static GameLocation gameLocation(Minecraft client) {
        context(client);
        if (!inMultiplayerWorld(client)) return null;
        if (reportedLocation != null) return reportedLocation;
        readSidebarLocation(client);
        return sidebarLocation;
    }

    static GameLocation describeLocation(String instance, String gameType, String mode) {
        if (!WorldScope.validInstance(instance)) return null;
        if (!"SKYBLOCK".equals(gameType)) return new GameLocation(instance, "");
        String area = mode == null || mode.isEmpty() ? "" : SkyblockIslands.name(mode);
        return new GameLocation(instance, area);
    }
    public static boolean isHypixel(Minecraft client){
        context(client);
        return client.player!=null&&!client.hasSingleplayerServer()&&(hypixel||hypixelHost);
    }
    public static boolean hasOfficialLocation(Minecraft client) {
        context(client);
        return hypixel && gameType != null;
    }

    public static int environment(Minecraft client){context(client);return environment;}
    /** Official location wins; cache the sidebar title only until the first location packet arrives. */
    public static boolean isSkyblock(Minecraft client){
        context(client);
        if(gameType!=null)return gameType.equals("SKYBLOCK");
        var objective=client.level==null?null:client.level.getScoreboard().getDisplayObjective(net.minecraft.world.scores.DisplaySlot.SIDEBAR);
        var title=objective==null?null:objective.getDisplayName();
        if(title!=sidebarTitle){sidebarTitle=title;sidebarSkyblock=title!=null&&title.getString().toUpperCase(Locale.ROOT).contains("SKYBLOCK");}
        return sidebarSkyblock;
    }
    /** Do not rebuild the nearby-player interest list to check position-sharing eligibility. */
    public static boolean hasHypixelLocation(Minecraft client) {
        context(client);
        return inMultiplayerWorld(client) && !hypixelWorld(client).isEmpty();
    }
    public static String locationSource(Minecraft client) {
        if (!hasHypixelLocation(client)) return "unknown";
        return locationWorld.isEmpty() ? "SkyBlock sidebar" : "Hypixel Mod API";
    }
    public static String appearanceWorld(Minecraft client) {
        context(client);
        return inMultiplayerWorld(client) && "SKYBLOCK".equals(gameType) ? locationWorld : "";
    }
    private static boolean inMultiplayerWorld(Minecraft client) {
        return client.player != null && client.level != null && client.getConnection() != null && !client.hasSingleplayerServer();
    }
    private static String hypixelWorld(Minecraft client) {
        if (!locationWorld.isEmpty()) return locationWorld;
        readSidebarLocation(client);
        return sidebarWorld;
    }
    private static void readSidebarLocation(Minecraft client) {
        if (!hypixel && !publicHypixelHost) {
            clearSidebarLocation();
            return;
        }
        var sidebar = DungeonSidebarReader.read(client);
        if (sidebar == cachedSidebar) return;
        cachedSidebar = sidebar;
        var location = HypixelSidebarLocation.read(sidebar.title(), sidebar.rows(), sidebar.detected());
        if (location == null) sidebarWorld = "";
        else if (sidebarLocation == null || !location.serverId().equals(sidebarLocation.serverId()))
            sidebarWorld = WorldScope.hash(WorldScope.hypixelKey(environment, location.serverId()));
        sidebarLocation = location;
    }
    private static void clearSidebarLocation() {
        cachedSidebar = null;
        sidebarLocation = null;
        sidebarWorld = "";
    }

    public static void init() {
        if (initialized) return;
        initialized = true;
        HypixelLocationBridge.register(PresenceWorld.class.getClassLoader(),
            value -> accept(() -> { environment = value; instance = ""; gameType = null; islandMode = ""; }),
            location -> accept(() -> {
                instance = location.instance();
                gameType = location.gameType();
                islandMode = location.mode();
            }));
    }
    private static void accept(Runnable update) {
        var client = Minecraft.getInstance();
        var source = client.getConnection();
        client.execute(() -> {
            if (source == null || source != client.getConnection()) return;
            context(client);
            hypixel = true; update.run();cachedScope=null;
            clearSidebarLocation();
            String key = WorldScope.hypixelKey(environment, instance);
            locationWorld = key.isEmpty() ? "" : WorldScope.hash(key);
            reportedLocation = describeLocation(instance, gameType, islandMode);
        });
    }
    private static void context(Minecraft client){
        init();
        if (connection != client.getConnection()) {
            connection = client.getConnection(); instance = ""; hypixel = false; environment = 0;cachedScope=null;
            gameType=null;islandMode="";reportedLocation=null;sidebarTitle=null;sidebarSkyblock=false;
            locationWorld = ""; cachedWorldKey = cachedWorldHash = "";
            clearSidebarLocation();
        }
        var server = client.getCurrentServer();
        String host = server == null ? "" : server.ip;
        if (!Objects.equals(host, cachedHost)) {
            cachedHost = host; normalizedHost = host.toLowerCase(Locale.ROOT);
            hypixelHost = WorldScope.isHypixelHost(host);
            publicHypixelHost = WorldScope.isPublicHypixelAddress(normalizedHost);
            cachedScope = null;
        }
        if(client.level==null||client.player==null){cachedScope=null;cachedLevel=cachedPlayer=null;clearSidebarLocation();}
    }
    /** Party membership and location relays need the instance ID without nearby entity interest. */
    public static String world(Minecraft client) {
        context(client);
        return inMultiplayerWorld(client) ? instanceWorld(client) : "";
    }
    private static String instanceWorld(Minecraft client) {
        if (hypixel || hypixelHost) return hypixelWorld(client);
        String key = normalizedHost.isEmpty() ? "" : normalizedHost + ":" + client.level.dimension().identifier();
        if (!key.equals(cachedWorldKey)) {
            cachedWorldKey = key;
            cachedWorldHash = key.isEmpty() ? "" : WorldScope.hash(key);
        }
        return cachedWorldHash;
    }
    public static Scope read(Minecraft client) {
        context(client);
        if (!inMultiplayerWorld(client)) return EMPTY;
        int distance=client.options.getEffectiveRenderDistance();
        if(cachedScope!=null&&cachedLevel==client.level&&cachedPlayer==client.player&&cachedTick==client.player.tickCount&&cachedDistance==distance)return cachedScope;
        String world = instanceWorld(client);
        cachedLevel=client.level;cachedPlayer=client.player;cachedTick=client.player.tickCount;cachedDistance=distance;
        if (world.isEmpty()) return cachedScope = EMPTY;
        double maximum = distance * 16.0; maximum *= maximum;
        Set<UUID> players = cachedScope == null ? Set.of() : cachedScope.players();
        int visibleCount = 0;
        boolean changed = false;
        var loaded = client.level.players();
        for (int i=0;i<loaded.size();i++) {
            var player=loaded.get(i);
            if (player != client.player && client.player.distanceToSqr(player) <= maximum) {
                visibleCount++;
                if (!players.contains(player.getUUID())) changed = true;
            }
        }
        if (changed || visibleCount != players.size()) {
            var visible = new HashSet<UUID>();
            for (int i=0;i<loaded.size();i++) {
                var player=loaded.get(i);
                if (player != client.player && client.player.distanceToSqr(player) <= maximum) visible.add(player.getUUID());
            }
            players = Set.copyOf(visible);
        }
        if (cachedScope != null && cachedScope.world().equals(world) && cachedScope.players() == players) return cachedScope;
        return cachedScope = new Scope(world, players);
    }
}
