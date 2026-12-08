// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.animations.PresenceWorld;
import com.customcosmetics.gui.MiningProfitScreen;
import com.customcosmetics.gui.UiText;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.*;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import java.util.*;

public final class MiningProfit {
    public static final int X = 8, Y = 48, WIDTH = 168, HEIGHT = 89;
    public record Row(MiningProfitData.Item item, double quantity, double value, boolean priced) {}
    private static final Set<String> AREAS = Set.of("gold mine", "deep caverns", "dwarven mines", "glacite tunnels",
        "glacite mineshafts", "glacite mineshaft", "crystal hollows", "the end", "crimson isle");
    private static final Map<String,Double> EARNED = new HashMap<>();
    private static MiningMarket.Snapshot market = MiningMarket.Snapshot.EMPTY;
    private static List<String> hudLines = List.of();
    private static long started, lastDrop, activeMillis, ignoreSacksUntil, nextFetch, nextHud;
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
                if (active && enabled() && (screen == null || screen instanceof ChatScreen)) draw(graphics,false);
            });
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof ChatScreen) ScreenMouseEvents.allowMouseClick(screen).register((current,event) -> {
                if (event.button() != 0 || !active || !enabled() || !contains(event.x(),event.y())) return true;
                client.execute(() -> ClientUiAccess.setScreen(client,new MiningProfitScreen(current)));
                return false;
            });
        });
    }

    private static boolean enabled() { return ConfigManager.miningProfitEnabled; }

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
        if (!active) return;
        long now = System.currentTimeMillis();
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
        if (!ConfigManager.offlineMode && !fetching && now >= nextFetch && !EARNED.isEmpty()) {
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
        MiningProfitData.credit(EARNED, changes);
        if (started == 0) started = now;
        if (lastDrop != 0) activeMillis += Math.min(60_000, Math.max(0,now - lastDrop));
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
        started = lastDrop = activeMillis = ignoreSacksUntil = 0;
        dirty = true;
    }
    private static void changed() { dirty = true; ConfigManager.requestSave(); }

    public static List<Row> rows(boolean foundOnly) {
        long now = System.currentTimeMillis();
        var rows = new ArrayList<Row>();
        for (var item : MiningProfitData.items()) {
            double quantity = EARNED.getOrDefault(item.id(), 0d);
            if (foundOnly && quantity <= 0) continue;
            double price = now-market.updatedAt() < 900_000 ? market.prices().getOrDefault(item.id(), item.npc()) : item.npc();
            rows.add(new Row(item,quantity,quantity * price,price > 0));
        }
        return rows;
    }

    private static void updateHud(long now) {
        if (EARNED.isEmpty()) { hudLines = List.of(); return; }
        var items = rows(true);
        items.removeIf(row -> !tracked(row.item().id()));
        if (items.isEmpty()) { hudLines = List.of(); return; }
        items.sort(Comparator.comparingDouble(Row::value).reversed().thenComparing(row -> row.item().name()));
        double value = items.stream().mapToDouble(Row::value).sum();
        var lines = new ArrayList<String>(7);
        lines.add(UiText.tr("Mining Profit") + " · " + compact(value));
        long elapsed = started == 0 ? 0 : activeMillis + Math.min(60_000, Math.max(0,now - lastDrop));
        if (elapsed >= 30_000) lines.add(compact(value * 3_600_000 / elapsed) + " " + UiText.tr("coins/h"));
        if (market.updatedAt() == 0 || now - market.updatedAt() >= 900_000) lines.add(UiText.tr("NPC prices"));
        if (items.stream().anyMatch(row -> !row.priced())) lines.add(UiText.tr("Some items have no price"));
        for (var row : items.subList(0, Math.min(4,items.size())))
            lines.add(row.item().name() + " ×" + compact(row.quantity()));
        hudLines = List.copyOf(lines);
    }

    public static String compact(double value) {
        if (value >= 1_000_000_000) return String.format(Locale.ROOT,"%.2fB",value/1_000_000_000);
        if (value >= 1_000_000) return String.format(Locale.ROOT,"%.2fM",value/1_000_000);
        if (value >= 1_000) return String.format(Locale.ROOT,"%.2fK",value/1_000);
        return value == Math.rint(value) ? Long.toString((long)value) : String.format(Locale.ROOT,"%.2f",value);
    }

    public static void draw(GuiGraphicsExtractor g, boolean preview) {
        var option = HudLayout.options(HudLayout.Element.MINING_PROFIT);
        if (!preview && (!option.visible() || option.opacity() == 0)) return;
        var lines = preview ? List.of(UiText.tr("Mining Profit") + " · 134.00K", "760.00K " + UiText.tr("coins/h"),
            "Enchanted Mithril ×12", "Titanium ×48") : hudLines;
        if (lines.isEmpty()) return;
        var font = Minecraft.getInstance().font;
        float old = HudLayout.push(g, option);
        try {
            g.fill(X,Y,X+WIDTH,Y+8+lines.size()*11,HudLayout.tint(0xB019202B));
            for (int i = 0; i < lines.size(); i++)
                g.text(font,font.plainSubstrByWidth(lines.get(i), WIDTH - 10),X+5,Y+4+i*11,
                    HudLayout.tint(i == 0 ? 0xFFFFD888 : 0xFFF5F3F5),true);
        } finally { HudLayout.pop(g,old); }
    }
    private static boolean contains(double mouseX, double mouseY) {
        var o = HudLayout.options(HudLayout.Element.MINING_PROFIT);
        if (!o.visible() || o.opacity() == 0 || hudLines.isEmpty()) return false;
        double x = (mouseX-o.x())/o.scale(), y = (mouseY-o.y())/o.scale();
        return x >= X && x < X+WIDTH && y >= Y && y < Y+8+hudLines.size()*11;
    }
}
