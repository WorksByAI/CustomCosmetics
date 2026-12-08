// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.gui.MiningProfitScreen;
import com.customcosmetics.gui.UiText;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** The mining tracker text and its inventory-only controls. */
public final class MiningProfitHud {
    private static final int X = 8, Y = 48, MAX_WIDTH = 252, GAP = 9;
    private static final int GRAY = 0xFFAAAAAA, GOLD = 0xFFFFAA00, YELLOW = 0xFFFFFF55, GREEN = 0xFF55FF55;
    private record Line(String label, String value, int labelColor, int valueColor) {}
    private record Display(List<Line> lines, int width, int step, boolean aligned) {
        HudEditTarget.Bounds bounds() { return new HudEditTarget.Bounds(X,Y,width,step*lines.size()); }
    }
    private record Preview(Font font, int language, boolean full, boolean compact, Display display) {}
    private static Display live;
    private static Preview preview;

    private MiningProfitHud() {}
    static void clear() { live = null; }

    static void update(List<MiningProfit.Row> items, long elapsed, boolean npcPrices) {
        if (items.isEmpty()) { clear(); return; }
        var byValue = Comparator.comparingDouble(MiningProfit.Row::value);
        if (!ConfigManager.miningProfitAscending) byValue = byValue.reversed();
        items.sort(byValue.thenComparing(row -> row.item().name()));
        double total = items.stream().mapToDouble(MiningProfit.Row::value).sum();
        var lines = new ArrayList<Line>();
        lines.add(new Line(UiText.tr("Mining Profit"), coins(total), YELLOW, GREEN));
        if (elapsed >= 30_000) lines.add(new Line(UiText.tr("coins/h"), value(total*3_600_000/elapsed), GRAY, GOLD));
        if (npcPrices) lines.add(new Line(UiText.tr("Price Source"), UiText.tr("NPC"), GRAY, YELLOW));
        for (var row : items.subList(0, Math.min(5,items.size()))) {
            lines.add(new Line(value(row.quantity()) + "x " + row.item().name(),
                row.priced() ? value(row.value()) : UiText.tr("Unpriced"), GRAY, row.priced() ? GOLD : GRAY));
        }
        live = layout(lines);
    }

    private static String coins(double amount) { return value(amount) + " " + UiText.tr("coins"); }
    private static String value(double amount) {
        if (!ConfigManager.miningProfitFullValues) return MiningProfit.compact(amount);
        return amount == Math.rint(amount) ? String.format(Locale.ROOT, "%,.0f", amount)
            : String.format(Locale.ROOT, "%,.2f", amount);
    }

    private static Display layout(List<Line> lines) {
        var font = Minecraft.getInstance().font;
        boolean aligned = !ConfigManager.miningProfitCompactRows;
        int width = 0;
        for (var line : lines) width = Math.max(width,font.width(line.label()) + GAP + font.width(line.value()));
        return new Display(List.copyOf(lines),Math.min(MAX_WIDTH,width),font.lineHeight+2,aligned);
    }

    private static Display preview() {
        if (live != null) return live;
        var font = Minecraft.getInstance().font;
        int language = UiText.revision();
        boolean full = ConfigManager.miningProfitFullValues, compact = ConfigManager.miningProfitCompactRows;
        if (preview == null || preview.font() != font || preview.language() != language
                || preview.full() != full || preview.compact() != compact) {
            preview = new Preview(font,language,full,compact,layout(List.of(
                new Line(UiText.tr("Mining Profit"),coins(134_000),YELLOW,GREEN),
                new Line(UiText.tr("coins/h"),value(760_000),GRAY,GOLD),
                new Line("12x Enchanted Mithril",value(98_000),GRAY,GOLD),
                new Line("48x Titanium",value(36_000),GRAY,GOLD))));
        }
        return preview.display();
    }

    public static HudEditTarget.Bounds previewBounds() { return preview().bounds(); }
    public static void drawPreview(GuiGraphicsExtractor g) { draw(g,preview()); }
    static void draw(GuiGraphicsExtractor g) {
        if (live != null && shown(options())) draw(g,live);
    }

    private static HudLayout.Options options() { return HudLayout.options(HudLayout.Element.MINING_PROFIT); }
    private static boolean shown(HudLayout.Options options) { return options.visible() && options.opacity() > 0; }

    private static void draw(GuiGraphicsExtractor g, Display display) {
        var font = Minecraft.getInstance().font;
        float old = HudLayout.push(g,options());
        try {
            int y = Y;
            for (var line : display.lines()) {
                int valueWidth = font.width(line.value());
                String label = font.plainSubstrByWidth(line.label(),Math.max(0,display.width() - GAP - valueWidth));
                int valueX = X + (display.aligned() ? display.width()-valueWidth : font.width(label)+GAP);
                g.text(font,label,X,y,HudLayout.tint(line.labelColor()),true);
                g.text(font,line.value(),valueX,y,HudLayout.tint(line.valueColor()),true);
                y += display.step();
            }
        } finally { HudLayout.pop(g,old); }
    }

    private static HudEditTarget.Bounds visibleBounds() {
        var o = options();
        if (live == null || !shown(o)) return null;
        return new HudEditTarget.Bounds(Math.round(X*o.scale()+o.x()),Math.round(Y*o.scale()+o.y()),
            Math.round(live.width()*o.scale()),Math.round(live.bounds().height()*o.scale()));
    }

    static boolean contains(double x, double y) {
        var bounds = visibleBounds();
        return bounds != null && bounds.hit(x,y);
    }

    static void attach(Minecraft client, Screen screen, int width, int height) {
        var controls = new InventoryControls(client,screen,width,height);
        ScreenEvents.afterExtract(screen).register((current,graphics) -> controls.draw(graphics));
        ScreenMouseEvents.allowMouseClick(screen).register((current,event) ->
            event.button() != 0 || !controls.click(event.x(),event.y()));
    }

    private enum Option {
        GEMSTONE("Gemstone Type"), PRICE("Price Source"), IDLE("Idle Tracker"), SORT("Price Sorting"),
        NUMBER("Value Format"), DISPLAY("Display Type"), ITEMS("Manage Tracked Items");

        private final String label;
        Option(String label) { this.label=label; }

        String value() {
            return UiText.tr(switch (this) {
                case GEMSTONE -> switch (ConfigManager.miningProfitGemstoneTier) {
                    case "ROUGH" -> "Rough"; case "FLAWED" -> "Flawed"; case "FINE" -> "Fine";
                    case "FLAWLESS" -> "Flawless"; case null, default -> "Drop Tier";
                };
                case PRICE -> ConfigManager.miningProfitNpcPrices ? "NPC" : "Bazaar";
                case IDLE -> ConfigManager.miningProfitResetWhenIdle ? "Reset after 60s" : "Pause after 60s";
                case SORT -> ConfigManager.miningProfitAscending ? "Ascending" : "Descending";
                case NUMBER -> ConfigManager.miningProfitFullValues ? "Full" : "Short";
                case DISPLAY -> ConfigManager.miningProfitCompactRows ? "Compact" : "Aligned";
                case ITEMS -> "Open";
            });
        }

        void toggle(Minecraft client, Screen parent) {
            switch (this) {
                case GEMSTONE -> {
                    var tiers = MiningProfit.GEMSTONE_TIERS;
                    var tier = ConfigManager.miningProfitGemstoneTier;
                    int index = tier == null ? -1 : tiers.indexOf(tier);
                    ConfigManager.miningProfitGemstoneTier = tiers.get((index+1)%tiers.size());
                }
                case PRICE -> ConfigManager.miningProfitNpcPrices = !ConfigManager.miningProfitNpcPrices;
                case IDLE -> ConfigManager.miningProfitResetWhenIdle = !ConfigManager.miningProfitResetWhenIdle;
                case SORT -> ConfigManager.miningProfitAscending = !ConfigManager.miningProfitAscending;
                case NUMBER -> ConfigManager.miningProfitFullValues = !ConfigManager.miningProfitFullValues;
                case DISPLAY -> ConfigManager.miningProfitCompactRows = !ConfigManager.miningProfitCompactRows;
                case ITEMS -> {
                    client.execute(() -> ClientUiAccess.setScreen(client,new MiningProfitScreen(parent)));
                    return;
                }
            }
            MiningProfit.displayChanged();
        }
    }

    private static final class InventoryControls {
        private static final Option[] OPTIONS = Option.values();
        private final Minecraft client;
        private final Screen parent;
        private final int width, height;
        private HudEditTarget.Bounds panel;
        private boolean open;

        InventoryControls(Minecraft client, Screen parent, int width, int height) {
            this.client=client; this.parent=parent; this.width=width; this.height=height;
        }

        void draw(GuiGraphicsExtractor g) {
            var hud = MiningProfit.visible() ? visibleBounds() : null;
            if (hud == null) { open=false; panel=null; return; }
            g.nextStratum();
            MiningProfitHud.draw(g);
            double x = client.mouseHandler.getScaledXPos(client.getWindow());
            double y = client.mouseHandler.getScaledYPos(client.getWindow());
            if (!hud.hit(x,y) && !(open && panel != null && panel.hit(x,y))) { open=false; panel=null; return; }

            var font = client.font;
            int step = font.lineHeight+4, panelHeight = OPTIONS.length*step+6;
            int panelWidth = 0;
            for (var option : OPTIONS) panelWidth = Math.max(panelWidth,font.width(UiText.tr(option.label)+" ["+option.value()+"]"));
            panelWidth = Math.min(width,Math.max(panelWidth+10,panel == null ? 0 : panel.width()));
            int left = Math.clamp(hud.x(),0,width-panelWidth);
            int below = hud.y()+hud.height();
            int top = panel != null ? panel.y()
                : below+panelHeight <= height || height-below >= hud.y() ? below : hud.y()-panelHeight;
            top = Math.clamp(top,0,Math.max(0,height-panelHeight));
            panel = new HudEditTarget.Bounds(left,top,panelWidth,panelHeight);
            open = true;
            g.fill(left,top,left+panelWidth,top+panelHeight,0xB0141210);
            for (int i=0; i<OPTIONS.length; i++) {
                var option = OPTIONS[i];
                int rowY = top+3+i*step;
                String choice = option.value();
                String label = font.plainSubstrByWidth(UiText.tr(option.label),
                    Math.max(0,panelWidth-13-font.width("["+choice+"]")));
                boolean hot = x >= left && x < left+panelWidth && y >= rowY && y < rowY+step;
                if (hot) g.fill(left+1,rowY,left+panelWidth-1,rowY+step,0x36FFFFFF);
                g.text(font,label,left+5,rowY+2,hot ? 0xFFFFFFFF : GRAY,true);
                int at = left+8+font.width(label);
                g.text(font,"[",at,rowY+2,GREEN,true);
                at += font.width("[");
                g.text(font,choice,at,rowY+2,YELLOW,true);
                g.text(font,"]",at+font.width(choice),rowY+2,GREEN,true);
            }
        }

        boolean click(double x, double y) {
            if (!open || panel == null || !MiningProfit.visible() || visibleBounds() == null
                    || x < panel.x() || x >= panel.x()+panel.width() || y < panel.y()+3) return false;
            int row = ((int)y-panel.y()-3)/(client.font.lineHeight+4);
            if (row >= OPTIONS.length) return false;
            OPTIONS[row].toggle(client,parent);
            return true;
        }
    }
}
