// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import com.customcosmetics.compatibility.ClientInput;
import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.gui.ProfitTrackerScreen;
import com.customcosmetics.gui.UiText;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

/** The profit tracker HUD and its inventory-only controls. */
public final class ProfitTrackerHud {
    public interface InventoryInput {
        boolean csb$miningProfitClick(MouseButtonEvent event);
        boolean csb$miningProfitRelease(int button);
        boolean csb$miningProfitDragging(int button);
    }
    private static final int X = 8, Y = 48, MAX_WIDTH = 252, GAP = 9;
    private static final int GRAY = 0xFFAAAAAA, GOLD = 0xFFFFAA00, YELLOW = 0xFFFFFF55, GREEN = 0xFF55FF55;
    private record Line(String label, String value, int labelColor, int valueColor, String itemId) {
        Line(String label, String value, int labelColor, int valueColor) {
            this(label,value,labelColor,valueColor,null);
        }
        boolean hidden() { return itemId!=null && hiddenItems.contains(itemId); }
    }
    private record Display(Component title, List<Line> lines, int width, int step, boolean aligned) {
        HudEditTarget.Bounds bounds() { return new HudEditTarget.Bounds(X,Y,width,step*(lines.size()+1)); }
    }
    private record Preview(Font font, int language, boolean full, boolean compact, Display display) {}
    private static final HashSet<String> hiddenItems = new HashSet<>();
    private static Display live, inventory;
    private static Preview preview;
    private static double pausedRate=Double.NaN;

    private ProfitTrackerHud() {}
    static void clear() { live=inventory=null; clearPausedRate(); }
    static void reset() { hiddenItems.clear(); clear(); }
    static void forget(String id) { hiddenItems.remove(id); }
    static void clearPausedRate() { pausedRate=Double.NaN; }

    static void update(List<ProfitTracker.Row> items,long elapsed,long minimumElapsed,boolean idle,boolean npcPrices) {
        if (items.isEmpty()) { clear(); return; }
        var byValue = Comparator.comparingDouble(ProfitTracker.Row::value);
        if (!ConfigManager.miningProfitAscending) byValue = byValue.reversed();
        items.sort(byValue.thenComparing(row -> row.item().name()));
        double total = items.stream().mapToDouble(ProfitTracker.Row::value).sum();
        var lines = new ArrayList<Line>();
        for (var row : items.subList(0, Math.min(5,items.size()))) {
            lines.add(new Line(value(row.quantity()) + "x " + row.item().name(),
                row.priced() ? value(row.value()) : UiText.tr("Unpriced"), GRAY, row.priced() ? GOLD : GRAY, row.item().id()));
        }
        lines.add(new Line(UiText.tr("Session Profit"), coins(total), GRAY, GREEN));
        if (!idle) clearPausedRate();
        if (elapsed>=minimumElapsed) {
            double rate=idle && Double.isFinite(pausedRate) ? pausedRate : total*3_600_000/elapsed;
            if (idle) pausedRate=rate;
            lines.add(new Line(UiText.tr("coins/h"),value(rate),GRAY,GOLD));
        }
        if (npcPrices) lines.add(new Line(UiText.tr("Price Source"), UiText.tr("NPC"), GRAY, YELLOW));
        inventory = layout(lines);
        live = hiddenItems.isEmpty() ? inventory : layout(lines.stream().filter(line -> !line.hidden()).toList());
    }

    private static String coins(double amount) { return value(amount) + " " + UiText.tr("coins"); }
    private static String value(double amount) {
        if (!ConfigManager.miningProfitFullValues) return ProfitTracker.compact(amount);
        return amount == Math.rint(amount) ? String.format(Locale.ROOT, "%,.0f", amount)
            : String.format(Locale.ROOT, "%,.2f", amount);
    }

    private static Display layout(List<Line> lines) {
        var font = Minecraft.getInstance().font;
        boolean aligned = !ConfigManager.miningProfitCompactRows;
        var title = UiText.component("Profit Tracker").withStyle(ChatFormatting.BOLD);
        int width = font.width(title);
        for (var line : lines) width = Math.max(width,font.width(line.label()) + GAP + font.width(line.value()));
        return new Display(title,List.copyOf(lines),Math.min(MAX_WIDTH,width),font.lineHeight+2,aligned);
    }

    private static Display preview() {
        if (live != null) return live;
        var font = Minecraft.getInstance().font;
        int language = UiText.revision();
        boolean full = ConfigManager.miningProfitFullValues, compact = ConfigManager.miningProfitCompactRows;
        if (preview == null || preview.font() != font || preview.language() != language
                || preview.full() != full || preview.compact() != compact) {
            preview = new Preview(font,language,full,compact,layout(List.of(
                new Line("12x Enchanted Mithril",value(98_000),GRAY,GOLD),
                new Line("48x Titanium",value(36_000),GRAY,GOLD),
                new Line(UiText.tr("Session Profit"),coins(134_000),GRAY,GREEN),
                new Line(UiText.tr("coins/h"),value(760_000),GRAY,GOLD))));
        }
        return preview.display();
    }

    public static HudEditTarget.Bounds previewBounds() { return preview().bounds(); }
    public static void drawPreview(GuiGraphicsExtractor g,int x,int y) {
        var o=options();
        draw(g,preview(),new HudLayout.Options(true,o.scale(),1,x-X*o.scale(),y-Y*o.scale()));
    }
    static void draw(GuiGraphicsExtractor g) {
        var o=options();
        if (live != null && shown(o)) draw(g,live,o);
    }

    private static HudLayout.Options options() { return HudLayout.options(HudLayout.Element.MINING_PROFIT); }
    private static boolean shown(HudLayout.Options options) { return options.visible() && options.opacity() > 0; }

    private static void draw(GuiGraphicsExtractor g, Display display,HudLayout.Options o) {
        draw(g,display,o,-1);
    }

    private static void draw(GuiGraphicsExtractor g, Display display,HudLayout.Options o,int hovered) {
        var font = Minecraft.getInstance().font;
        float old = HudLayout.push(g,o);
        try {
            String background = ConfigManager.miningProfitBackground;
            float opacity = ConfigManager.miningProfitBackgroundOpacity;
            int backgroundColor = HudLayout.tint(Math.round(Math.clamp(opacity,0,1)*255)<<24);
            boolean rowBackground = "rows".equals(background) && (backgroundColor >>> 24) != 0;
            boolean shadow = !"off".equals(ConfigManager.miningProfitTextShadow);
            boolean strong = "strong".equals(ConfigManager.miningProfitTextShadow);
            if ("panel".equals(background)) g.fill(X-3,Y-2,X+display.width()+3,Y+display.bounds().height(),backgroundColor);
            if (rowBackground) g.fill(X-3,Y-1,X+display.width()+3,Y+display.step()-1,backgroundColor);
            if (strong) g.text(font,display.title(),X+1,Y+1,HudLayout.tint(0xD0000000),false);
            g.text(font,display.title(),X,Y,HudLayout.tint(YELLOW),shadow);
            int y = Y+display.step();
            for (int i=0; i<display.lines().size(); i++) {
                var line=display.lines().get(i);
                int valueWidth = font.width(line.value());
                String label = font.plainSubstrByWidth(line.label(),Math.max(0,display.width() - GAP - valueWidth));
                int valueX = X + (display.aligned() ? display.width()-valueWidth : font.width(label)+GAP);
                if (rowBackground) g.fill(X-3,y-1,X+display.width()+3,y+display.step()-1,backgroundColor);
                if (i==hovered) g.fill(X-2,y-1,X+display.width()+2,y+display.step()-1,HudLayout.tint(0x46FFFFFF));
                if (strong) {
                    int shadowColor = HudLayout.tint(0xD0000000);
                    g.text(font,label,X+1,y+1,shadowColor,false);
                    g.text(font,line.value(),valueX+1,y+1,shadowColor,false);
                }
                int labelColor=line.hidden() ? 0xFF808080 : line.labelColor();
                int valueColor=line.hidden() ? 0xFF808080 : line.valueColor();
                g.text(font,label,X,y,HudLayout.tint(labelColor),shadow);
                g.text(font,line.value(),valueX,y,HudLayout.tint(valueColor),shadow);
                if (line.hidden() && !label.isEmpty()) g.fill(X,y+font.lineHeight/2,X+font.width(label),y+font.lineHeight/2+1,HudLayout.tint(labelColor));
                y += display.step();
            }
        } finally { HudLayout.pop(g,old); }
    }

    private static HudEditTarget.Bounds visibleBounds() {
        return visibleBounds(live);
    }

    private static HudEditTarget.Bounds visibleBounds(Display display) {
        var o = options();
        if (display == null || !shown(o)) return null;
        return new HudEditTarget.Bounds(Math.round(X*o.scale()+o.x()),Math.round(Y*o.scale()+o.y()),
            Math.round(display.width()*o.scale()),Math.round(display.bounds().height()*o.scale()));
    }

    static boolean contains(double x, double y) {
        var bounds = visibleBounds();
        return bounds != null && bounds.hit(x,y);
    }

    public static boolean isVisibleInInventory() { return ProfitTracker.visible() && visibleBounds(inventory) != null; }

    private enum Option {
        PRICE("Price Source"), SORT("Price Sorting"),
        NUMBER("Value Format"), DISPLAY("Display Type"), ITEMS("Manage Tracked Items");

        private final String label;
        Option(String label) { this.label=label; }

        String value() {
            return UiText.tr(switch (this) {
                case PRICE -> ConfigManager.miningProfitNpcPrices ? "NPC" : "Bazaar / AH";
                case SORT -> ConfigManager.miningProfitAscending ? "Ascending" : "Descending";
                case NUMBER -> ConfigManager.miningProfitFullValues ? "Full" : "Short";
                case DISPLAY -> ConfigManager.miningProfitCompactRows ? "Compact" : "Aligned";
                case ITEMS -> "Open";
            });
        }

        void toggle(Minecraft client, Screen parent) {
            switch (this) {
                case PRICE -> ConfigManager.miningProfitNpcPrices = !ConfigManager.miningProfitNpcPrices;
                case SORT -> ConfigManager.miningProfitAscending = !ConfigManager.miningProfitAscending;
                case NUMBER -> ConfigManager.miningProfitFullValues = !ConfigManager.miningProfitFullValues;
                case DISPLAY -> ConfigManager.miningProfitCompactRows = !ConfigManager.miningProfitCompactRows;
                case ITEMS -> {
                    client.execute(() -> ClientUiAccess.setScreen(client,new ProfitTrackerScreen(parent)));
                    return;
                }
            }
            ProfitTracker.displayChanged();
        }
    }

    public static final class InventoryControls {
        private static final Option[] OPTIONS = Option.values();
        private final Minecraft client;
        private final Screen parent;
        private HudEditTarget.Bounds panel;
        private Display drawnDisplay;
        private HudLayout.Options drawnOptions;
        private boolean leftPressed, rightPressed;

        public InventoryControls(Screen parent) {
            this.client=Minecraft.getInstance(); this.parent=parent;
        }

        public void draw(GuiGraphicsExtractor g, int x, int y) {
            var display=inventory;
            var hud = ProfitTracker.visible() ? visibleBounds(display) : null;
            drawnDisplay=hud==null ? null : display;
            if (hud == null) { panel=null; return; }
            drawnOptions=options();
            g.nextStratum();
            if (!hud.hit(x,y) && !(panel != null && panel.hit(x,y))) {
                panel=null;
                ProfitTrackerHud.draw(g,display,drawnOptions);
                return;
            }

            int width = parent.width, height = parent.height;
            var font = client.font;
            int step = font.lineHeight+4, panelHeight = OPTIONS.length*step+6;
            int panelWidth = 0;
            for (var option : OPTIONS) panelWidth = Math.max(panelWidth,font.width(UiText.tr(option.label)+" ["+option.value()+"]"));
            panelWidth = Math.min(width,Math.max(panelWidth+10,panel == null ? 0 : panel.width()));
            int left = Math.clamp(hud.x(),0,width-panelWidth);
            int below = hud.y()+hud.height();
            int top = below+panelHeight <= height || height-below >= hud.y() ? below : hud.y()-panelHeight;
            top = Math.clamp(top,0,Math.max(0,height-panelHeight));
            panel = new HudEditTarget.Bounds(left,top,panelWidth,panelHeight);
            int hovered=panel.hit(x,y) ? -1 : itemIndex(display,drawnOptions,x,y);
            ProfitTrackerHud.draw(g,display,drawnOptions,hovered);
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
            if (hovered>=0) {
                var line=display.lines().get(hovered);
                g.setTooltipForNextFrame(font,List.of(
                    UiText.component(line.hidden() ? "Left click to show item" : "Left click to hide item").getVisualOrderText(),
                    UiText.component("Right click or Ctrl + click to remove from this session").getVisualOrderText()),
                    DefaultTooltipPositioner.INSTANCE,x,y,true);
            }
        }

        public boolean click(MouseButtonEvent event) {
            boolean left=event.button()==ClientInput.MOUSE_LEFT;
            boolean right=event.button()==ClientInput.MOUSE_RIGHT;
            var display=drawnDisplay;
            if ((!left && !right) || display==null || !ProfitTracker.visible() || visibleBounds(inventory)==null) return false;
            double x=event.x(), y=event.y();
            if (panel!=null && panel.hit(x,y)) {
                if (left && y>=panel.y()+3) {
                    int row=((int)y-panel.y()-3)/(client.font.lineHeight+4);
                    if (row<OPTIONS.length) OPTIONS[row].toggle(client,parent);
                }
            } else {
                int index=itemIndex(display,drawnOptions,x,y);
                if (index<0) return false;
                String id=display.lines().get(index).itemId();
                if (right || event.hasControlDown()) ProfitTracker.remove(id);
                else {
                    if (!hiddenItems.add(id)) hiddenItems.remove(id);
                    ProfitTracker.refreshHud();
                }
            }
            if (left) leftPressed=true;
            else rightPressed=true;
            return true;
        }

        public boolean dragging(int button) {
            return button==ClientInput.MOUSE_LEFT ? leftPressed : button==ClientInput.MOUSE_RIGHT && rightPressed;
        }

        public boolean release(int button) {
            boolean handled=dragging(button);
            if (button==ClientInput.MOUSE_LEFT) leftPressed=false;
            if (button==ClientInput.MOUSE_RIGHT) rightPressed=false;
            return handled;
        }
    }

    private static int itemIndex(Display display,HudLayout.Options options,double x,double y) {
        double localX=(x-options.x())/options.scale()-X;
        double localY=(y-options.y())/options.scale()-Y;
        if (localX<0 || localX>=display.width() || localY<display.step()) return -1;
        int index=(int)(localY/display.step())-1;
        return index<display.lines().size() && display.lines().get(index).itemId()!=null ? index : -1;
    }
}
