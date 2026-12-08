// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.animations.PresenceWorld;
import com.customcosmetics.gui.MiningProfitScreen;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.*;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import java.util.*;

public final class MiningProfit {
    static final List<String> GEMSTONE_TIERS = List.of("DEFAULT", "ROUGH", "FLAWED", "FINE", "FLAWLESS");
    private static final long IDLE_MILLIS = 60_000;
    public record Row(MiningProfitData.Item item, double quantity, double value, boolean priced) {}
    private static final Set<String> AREAS = Set.of("gold mine", "deep caverns", "dwarven mines", "glacite tunnels",
        "glacite mineshafts", "glacite mineshaft", "crystal hollows", "the end", "crimson isle");
    private static final Map<String,Double> EARNED = new HashMap<>();
    private static MiningMarket.Snapshot market = MiningMarket.Snapshot.EMPTY;
    private static long lastDrop, activeMillis, ignoreSacksUntil, nextFetch, nextHud;
    private static boolean active, fetching, dirty = true;
    private static Object lastConnection;
    private MiningProfit() {}

    public static void init() {
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            if (!overlay && enabled() && active) readMessage(message);
            return true;
        });
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
            Identifier.fromNamespaceAndPath("customcosmetics","mining_profit"), (graphics, tick) -> {
                var screen = ClientUiAccess.screen(Minecraft.getInstance());
                if (visible() && (screen == null || screen instanceof ChatScreen)) MiningProfitHud.draw(graphics);
            });
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof ChatScreen) ScreenMouseEvents.allowMouseClick(screen).register((current,event) -> {
                if (event.button() != 0 || !visible() || !MiningProfitHud.contains(event.x(),event.y())) return true;
                client.execute(() -> ClientUiAccess.setScreen(client,new MiningProfitScreen(current)));
                return false;
            });
            if (screen instanceof AbstractContainerScreen<?> && screen instanceof MiningProfitHud.InventoryInput input)
                ScreenMouseEvents.allowMouseClick(screen).register((current,event) ->
                    event.button() != 0 || !input.csb$miningProfitClick(event.x(),event.y()));
        });
    }

    private static boolean enabled() { return ConfigManager.miningProfitEnabled; }
    static boolean visible() { return active && enabled(); }

    public static void tick(Minecraft client) {
        if (!enabled()) { active = false; return; }
        var connection = client.getConnection();
        if (connection != lastConnection) {
            if (lastConnection != null) reset();
            lastConnection = connection;
        }
        if (client.player == null || client.level == null || !PresenceWorld.isHypixel(client)
                || !PresenceWorld.isSkyblock(client)) { active = false; return; }
        var location = PresenceWorld.gameLocation(client);
        active = location == null || location.area().isBlank() || AREAS.contains(location.area().toLowerCase(Locale.ROOT));
        long now = System.currentTimeMillis();
        resetIfIdle(now);
        if (!active) return;
        if (ClientUiAccess.screen(client) instanceof AbstractContainerScreen<?> screen) {
            String title = screen.getTitle().getString().toLowerCase(Locale.ROOT);
            if (title.contains("sack") || title.contains("compactor") || title.contains("bazaar") || title.contains("crafting"))
                ignoreSacksUntil = now + 35_000;
        }
        if (dirty || now >= nextHud) {
            updateHud(now);
            nextHud = now + 1_000;
            dirty = false;
        }
        if (!ConfigManager.offlineMode && !ConfigManager.miningProfitNpcPrices && !fetching && now >= nextFetch && !EARNED.isEmpty()) {
            fetching = true;
            MiningMarket.refresh().whenComplete((value, error) -> client.execute(() -> {
                fetching = false;
                nextFetch = System.currentTimeMillis() + (error == null ? 60_000 : 120_000);
                if (error == null) market = value;
                dirty = true;
            }));
        }
    }

    private static void readMessage(Component message) {
        String text = message.getString();
        if (text.startsWith("You Supercrafted ") || text.equals("You have successfully transferred your items from this stash to your sacks!")) {
            ignoreSacksUntil = System.currentTimeMillis() + 35_000;
            return;
        }
        if (!text.startsWith("[Sacks]") && !MiningProfitData.LEGACY.matcher(text).replaceAll("").startsWith("[Sacks]")) return;
        long now = System.currentTimeMillis();
        if (now < ignoreSacksUntil) return;
        var hover = new LinkedHashSet<String>();
        message.visit((style,value) -> {
            if (style.getHoverEvent() instanceof HoverEvent.ShowText details) hover.add(details.value().getString());
            return Optional.empty();
        },Style.EMPTY);
        var changes = MiningProfitData.changes(hover);
        if (changes.values().stream().noneMatch(delta -> delta > 0)) return;
        resetIfIdle(now);
        MiningProfitData.credit(EARNED, changes);
        if (lastDrop != 0) activeMillis += Math.min(IDLE_MILLIS, Math.max(0,now - lastDrop));
        lastDrop = now;
        dirty = true;
    }

    public static boolean tracked(String id) {
        return ConfigManager.miningProfitTrackAll != ConfigManager.miningProfitItems.contains(id);
    }
    public static void trackAll(boolean value) {
        ConfigManager.miningProfitTrackAll = value;
        ConfigManager.miningProfitItems = Set.of();
        changed();
    }
    public static void toggle(String id) {
        var selected = new HashSet<>(ConfigManager.miningProfitItems);
        if (!selected.add(id)) selected.remove(id);
        ConfigManager.miningProfitItems = Set.copyOf(selected);
        changed();
    }
    public static void remove(String id) { EARNED.remove(id); dirty = true; }
    public static void reset() {
        EARNED.clear();
        lastDrop = activeMillis = ignoreSacksUntil = 0;
        MiningProfitHud.clear();
        dirty = true;
    }
    private static void changed() { dirty = true; ConfigManager.requestSave(); }
    private static void resetIfIdle(long now) {
        if (ConfigManager.miningProfitResetWhenIdle && lastDrop != 0 && now-lastDrop >= IDLE_MILLIS) reset();
    }

    static void displayChanged() {
        ConfigManager.requestSave();
        updateHud(System.currentTimeMillis());
    }

    public static List<Row> rows(boolean foundOnly) {
        long now = System.currentTimeMillis();
        boolean useNpc = ConfigManager.miningProfitNpcPrices || now-market.updatedAt() >= 900_000;
        var prices = useNpc ? Map.<String,Double>of() : market.prices();
        var rows = new ArrayList<Row>();
        for (var item : MiningProfitData.items()) {
            double quantity = EARNED.getOrDefault(item.id(), 0d);
            if (foundOnly && quantity <= 0) continue;
            double price = price(item, prices, ConfigManager.miningProfitGemstoneTier);
            rows.add(new Row(item,quantity,quantity * price,price > 0));
        }
        return rows;
    }

    private static void updateHud(long now) {
        if (EARNED.isEmpty()) { MiningProfitHud.clear(); return; }
        var items = rows(true);
        items.removeIf(row -> !tracked(row.item().id()));
        long elapsed = lastDrop == 0 ? 0 : activeMillis + Math.min(IDLE_MILLIS, Math.max(0,now-lastDrop));
        MiningProfitHud.update(items, elapsed, ConfigManager.miningProfitNpcPrices || now-market.updatedAt() >= 900_000);
    }

    static double price(MiningProfitData.Item item, Map<String,Double> prices, String tier) {
        String id = item.id();
        int target = tier == null ? -1 : GEMSTONE_TIERS.indexOf(tier);
        if (target > 0 && id.endsWith("_GEM")) {
            int separator = id.indexOf('_');
            int source = GEMSTONE_TIERS.indexOf(id.substring(0,separator));
            if (source > 0) {
                Double normalized = prices.get(tier+id.substring(separator));
                if (normalized != null) return normalized * Math.pow(80, source-target);
            }
        }
        return prices.getOrDefault(id,item.npc());
    }

    public static String compact(double value) {
        if (value >= 1_000_000_000) return String.format(Locale.ROOT,"%.2fB",value/1_000_000_000);
        if (value >= 1_000_000) return String.format(Locale.ROOT,"%.2fM",value/1_000_000);
        if (value >= 1_000) return String.format(Locale.ROOT,"%.2fK",value/1_000);
        return value == Math.rint(value) ? Long.toString((long)value) : String.format(Locale.ROOT,"%.2f",value);
    }

}
