// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import com.customcosmetics.compatibility.ClientInput;
import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.text.TextReplacements;
import com.customcosmetics.gui.ProfitTrackerScreen;
import com.customcosmetics.gui.ScrollBarLayout;
import com.customcosmetics.gui.UiFonts;
import com.customcosmetics.gui.UiText;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.PreeditEvent;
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
        boolean csb$miningProfitDragging(MouseButtonEvent event);
        boolean csb$profitScroll(double x,double y,double vertical);
        boolean csb$profitKey(KeyEvent event);
        boolean csb$profitCharacter(CharacterEvent event);
        boolean csb$profitPreedit(PreeditEvent event);
    }
    private static final int X = 8, Y = 48, MAX_WIDTH = 252, GAP = 9;
    private static final int ITEMS_SHOWN = 5;
    static final String PURSE_ROW="$purse";
    private static final int GRAY = 0xFFAAAAAA, GOLD = 0xFFFFAA00, YELLOW = 0xFFFFFF55, GREEN = 0xFF55FF55;
    private static final int AQUA = 0xFF55FFFF, RED = 0xFFFF5555;
    private record Line(String label, String value, int labelColor, int valueColor, String itemId, String status,
                        int quantityLength,int nameColor) {
        Line(String label, String value, int labelColor, int valueColor) {
            this(label,value,labelColor,valueColor,null,"",0,labelColor);
        }
        Line(String label, String value, int labelColor, int valueColor, String status) {
            this(label,value,labelColor,valueColor,null,status,0,labelColor);
        }
        boolean hidden() { return itemId!=null && hiddenItems.contains(itemId); }
        int valueWidth(Font font) { return font.width(value)+font.width(status); }
    }
    private record PositionedLine(Line line, String label, String quantity, String name,
                                  int labelWidth,int nameX,int valueX,int statusX) {}
    private record Display(Component title, List<PositionedLine> lines, int width, int step, boolean aligned, Font font,
                           long fontRevision,long textRevision) {
        HudEditTarget.Bounds bounds() { return new HudEditTarget.Bounds(X,Y,width,step*(lines.size()+1)); }
    }
    private record Preview(Font font, int language, boolean fullItems, boolean fullTotals,
                           boolean compactQuantities, boolean compactRows, Display display) {}
    private static final HashSet<String> hiddenItems = new HashSet<>();
    private static Display live, inventory;
    private static List<ProfitTracker.Row> inventoryRows = List.of();
    private static List<Line> inventorySummary = List.of();
    private static Preview preview;
    private static double pausedRate=Double.NaN;

    private ProfitTrackerHud() {}
    static void clear() {
        live=inventory=null;
        inventoryRows=List.of();
        inventorySummary=List.of();
        clearPausedRate();
    }
    static void reset() { hiddenItems.clear(); clear(); }
    static void forget(String id) { hiddenItems.remove(id); }
    static void clearPausedRate() { pausedRate=Double.NaN; }

    static void update(List<ProfitTracker.Row> items,long elapsed,long minimumElapsed,boolean idle,boolean npcPrices,double purse) {
        if (items.isEmpty() && purse==0) { clear(); return; }
        var byValue = Comparator.comparingDouble(ProfitTracker.Row::value);
        if (!ConfigManager.miningProfitAscending) byValue = byValue.reversed();
        items.sort(byValue.thenComparing(row -> row.item().name()));
        double total = purse+items.stream().mapToDouble(ProfitTracker.Row::value).sum();
        if (!idle) clearPausedRate();
        double rate=Double.NaN;
        if (elapsed>=minimumElapsed) {
            rate=idle && Double.isFinite(pausedRate) ? pausedRate : total*3_600_000/elapsed;
            if (idle) pausedRate=rate;
        }
        if (!inventoryRows.equals(items)) inventoryRows=List.copyOf(items);
        inventorySummary=summary(total,rate,elapsed,idle,npcPrices && !items.isEmpty(),purse);
        inventory=layout(items.isEmpty() ? inventorySummary : itemLines(items,0));
        if (hiddenItems.isEmpty()) live=inventory;
        else {
            var shown=items.stream().filter(row -> !hiddenItems.contains(row.item().id())).limit(ITEMS_SHOWN).toList();
            var lines=shown.isEmpty() ? inventorySummary : itemLines(shown,0);
            live=layout(lines.stream().filter(line->!line.hidden()).toList());
        }
    }

    private static List<Line> itemLines(List<ProfitTracker.Row> rows,int offset) {
        var lines=new ArrayList<Line>(ITEMS_SHOWN+inventorySummary.size());
        for (var row : rows.subList(offset,Math.min(offset+ITEMS_SHOWN,rows.size()))) {
            String quantity=ProfitTracker.displayQuantity(row.quantity())+"x ";
            lines.add(new Line(quantity+row.item().name(),row.priced() ? ProfitTracker.displayItemValue(row.value()) : UiText.tr("Unpriced"),
                GRAY,row.priced() ? GOLD : GRAY,row.item().id(),"",quantity.length(),ProfitCatalog.rarityColor(row.item().id(),GRAY)));
        }
        if (rows.isEmpty()) lines.add(new Line(UiText.tr("No matching items"),"",GRAY,GRAY));
        lines.addAll(inventorySummary);
        return lines;
    }

    private static List<Line> summary(double total,double rate,long elapsed,boolean paused,boolean npcPrices,double purse) {
        var lines=new ArrayList<Line>(5);
        if (purse!=0) lines.add(new Line(UiText.tr("Purse Change"),(purse>0 ? "+" : "")+coins(purse),
            YELLOW,purse<0 ? RED : GREEN,PURSE_ROW,"",0,YELLOW));
        lines.add(new Line(UiText.tr("Session Profit"),coins(total),YELLOW,total<0 ? RED : GREEN));
        if (Double.isFinite(rate)) lines.add(new Line(UiText.tr("Profit Per Hour"),coins(rate),YELLOW,rate<0 ? RED : GOLD));
        if (npcPrices) lines.add(new Line(UiText.tr("Price Source"),UiText.tr("NPC"),GRAY,YELLOW));
        lines.add(new Line(UiText.tr("Total Uptime"),formatUptime(elapsed),YELLOW,AQUA,
            paused ? " "+UiText.tr("(Paused)") : ""));
        return List.copyOf(lines);
    }

    private static String coins(double amount) {
        return ProfitTracker.displayTotalValue(amount)+" "+UiText.tr("coins");
    }

    static String formatUptime(long elapsed) {
        long seconds=elapsed/1_000;
        long hours=seconds/3_600, minutes=seconds/60%60;
        if (hours>0) return String.format(Locale.ROOT,UiText.tr("%dh %dm %ds"),hours,minutes,seconds%60);
        if (minutes>0) return String.format(Locale.ROOT,UiText.tr("%dm %ds"),minutes,seconds%60);
        return String.format(Locale.ROOT,UiText.tr("%ds"),seconds);
    }

    private static Display layout(List<Line> lines) {
        var font = Minecraft.getInstance().font;
        boolean aligned = !ConfigManager.miningProfitCompactRows;
        var title = UiText.component("Profit Tracker").withStyle(ChatFormatting.BOLD);
        int width = font.width(title);
        for (var line : lines) width = Math.max(width,font.width(line.label()) + GAP + line.valueWidth(font));
        int displayWidth=Math.min(MAX_WIDTH,width);
        var positioned=new ArrayList<PositionedLine>(lines.size());
        for (var line : lines) positioned.add(position(line,font,displayWidth,aligned));
        return new Display(title,List.copyOf(positioned),displayWidth,font.lineHeight+2,aligned,font,
            UiFonts.gameLayoutRevision(),TextReplacements.layoutRevision());
    }

    private static PositionedLine position(Line line,Font font,int width,boolean aligned) {
        int statusWidth=font.width(line.status());
        int valueWidth=font.width(line.value())+statusWidth;
        String label=font.plainSubstrByWidth(line.label(),Math.max(0,width-GAP-valueWidth));
        int labelWidth=font.width(label);
        int valueX=X+(aligned ? width-valueWidth : labelWidth+GAP);
        int end=Math.min(line.quantityLength(),label.length());
        String quantity=label.substring(0,end);
        return new PositionedLine(line,label,quantity,label.substring(end),labelWidth,
            X+font.width(quantity),valueX,valueX+valueWidth-statusWidth);
    }

    private static Display preview() {
        if (live != null) return live;
        var font = Minecraft.getInstance().font;
        int language = UiText.revision();
        boolean fullItems=ConfigManager.miningProfitFullValues, fullTotals=ConfigManager.profitTrackerFullTotals;
        boolean compactQuantities=ConfigManager.profitTrackerCompactQuantities, compactRows=ConfigManager.miningProfitCompactRows;
        if (preview == null || preview.font() != font || preview.language() != language
                || preview.fullItems()!=fullItems || preview.fullTotals()!=fullTotals
                || preview.compactQuantities()!=compactQuantities || preview.compactRows()!=compactRows
                || preview.display().fontRevision()!=UiFonts.gameLayoutRevision()
                || preview.display().textRevision()!=TextReplacements.layoutRevision()) {
            var lines=new ArrayList<Line>();
            lines.add(new Line(ProfitTracker.displayQuantity(1_248)+"x Mithril",ProfitTracker.displayItemValue(98_000),GRAY,GOLD));
            lines.add(new Line("48x Titanium",ProfitTracker.displayItemValue(36_000),GRAY,GOLD));
            lines.addAll(summary(134_000,760_000,635_000,false,false,0));
            preview=new Preview(font,language,fullItems,fullTotals,compactQuantities,compactRows,layout(lines));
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
            long now=System.currentTimeMillis();
            boolean layoutChanged=font!=display.font() || display.fontRevision()!=UiFonts.gameLayoutRevision()
                || display.textRevision()!=TextReplacements.layoutRevision();
            for (int i=0; i<display.lines().size(); i++) {
                var positioned=display.lines().get(i);
                var line=positioned.line();
                if (layoutChanged) positioned=position(line,font,display.width(),display.aligned());
                String label=positioned.label();
                int valueX=positioned.valueX(), statusX=positioned.statusX();
                if (rowBackground) g.fill(X-3,y-1,X+display.width()+3,y+display.step()-1,backgroundColor);
                if (i==hovered) g.fill(X-2,y-1,X+display.width()+2,y+display.step()-1,HudLayout.tint(0x46FFFFFF));
                if (strong) {
                    int shadowColor = HudLayout.tint(0xD0000000);
                    g.text(font,label,X+1,y+1,shadowColor,false);
                    g.text(font,line.value(),valueX+1,y+1,shadowColor,false);
                    if (!line.status().isEmpty()) g.text(font,line.status(),statusX+1,y+1,shadowColor,false);
                }
                boolean hidden=line.hidden();
                boolean item=line.quantityLength()>0;
                boolean recent=!hidden && item && ProfitTracker.recentlyGained(line.itemId(),now);
                int labelColor=hidden ? 0xFF808080 : line.labelColor();
                int valueColor=hidden ? 0xFF808080 : recent && line.valueColor()==GOLD ? GREEN : line.valueColor();
                if (item && !hidden) {
                    g.text(font,positioned.quantity(),X,y,HudLayout.tint(recent ? GREEN : labelColor),shadow);
                    g.text(font,positioned.name(),positioned.nameX(),y,HudLayout.tint(line.nameColor()),shadow);
                } else g.text(font,label,X,y,HudLayout.tint(labelColor),shadow);
                g.text(font,line.value(),valueX,y,HudLayout.tint(valueColor),shadow);
                if (!line.status().isEmpty()) g.text(font,line.status(),statusX,y,HudLayout.tint(RED),shadow);
                if (hidden && !label.isEmpty()) g.fill(X,y+font.lineHeight/2,X+positioned.labelWidth(),y+font.lineHeight/2+1,HudLayout.tint(labelColor));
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
        DISPLAY("Display Type"), ITEMS("Manage Tracked Items"), RESET("Reset");

        private final String label;
        Option(String label) { this.label=label; }

        String label(boolean confirmReset) { return UiText.tr(this==RESET && confirmReset ? "Confirm Reset" : label); }

        String value() {
            return UiText.tr(switch (this) {
                case PRICE -> ConfigManager.miningProfitNpcPrices ? "NPC" : ProfitTracker.bazaarPriceLabel();
                case SORT -> ConfigManager.miningProfitAscending ? "Ascending" : "Descending";
                case DISPLAY -> ConfigManager.miningProfitCompactRows ? "Compact" : "Aligned";
                case ITEMS -> "Open";
                case RESET -> "";
            });
        }

        void toggle(Minecraft client, Screen parent) {
            switch (this) {
                case PRICE -> ConfigManager.miningProfitNpcPrices = !ConfigManager.miningProfitNpcPrices;
                case SORT -> ConfigManager.miningProfitAscending = !ConfigManager.miningProfitAscending;
                case DISPLAY -> ConfigManager.miningProfitCompactRows = !ConfigManager.miningProfitCompactRows;
                case ITEMS -> {
                    client.execute(() -> ClientUiAccess.setScreen(client,new ProfitTrackerScreen(parent)));
                    return;
                }
                case RESET -> {
                    ProfitTracker.reset();
                    return;
                }
            }
            ProfitTracker.displayChanged();
        }
    }

    public static final class InventoryControls {
        private static final Option[] OPTIONS = Option.values();
        private static final int SEARCH_AREA = 35;
        private static final int CLEAR_WIDTH = 17;
        private final Minecraft client;
        private final Screen parent;
        private final EditBox search;
        private final Button clearSearch;
        private List<ProfitTracker.Row> source, results = List.of();
        private Display currentDisplay;
        private Display observedInventory;
        private int offset;
        private HudEditTarget.Bounds panel;
        private Display drawnDisplay;
        private HudLayout.Options drawnOptions;
        private boolean leftPressed, rightPressed, confirmReset;
        private HudEditTarget.Bounds pauseButton;
        private HudEditTarget.Bounds scrollTrack;
        private boolean draggingScrollbar;
        private int scrollbarGrabOffset;

        public InventoryControls(Screen parent) {
            this.client=Minecraft.getInstance(); this.parent=parent;
            search=new EditBox(client.font,8,8,140,17,UiText.component("Search items…"));
            search.setHint(UiText.component("Search items…"));
            search.setMaxLength(80);
            search.setResponder(value -> {
                offset=0;
                source=null;
            });
            clearSearch=Button.builder(Component.literal("×"),button -> {
                search.setValue("");
                parent.setFocused(search);
            }).bounds(0,0,CLEAR_WIDTH,17).tooltip(Tooltip.create(UiText.component("Clear Search"))).build();
        }

        public void draw(GuiGraphicsExtractor g, int x, int y) {
            refreshResults();
            var display=currentDisplay;
            var hud = ProfitTracker.visible() ? visibleBounds(display) : null;
            drawnDisplay=hud==null ? null : display;
            scrollTrack=null;
            pauseButton=null;
            if (hud == null) { panel=null; draggingScrollbar=false; confirmReset=false; unfocusSearch(); return; }
            drawnOptions=options();
            if (results.size()>ITEMS_SHOWN) {
                int rowHeight=Math.max(1,Math.round(display.step()*drawnOptions.scale()));
                int xTrack=Math.min(parent.width-7,hud.x()+hud.width()+3);
                scrollTrack=new HudEditTarget.Bounds(xTrack,hud.y()+rowHeight,5,rowHeight*ITEMS_SHOWN);
            } else draggingScrollbar=false;
            g.nextStratum();
            boolean overScrollbar=scrollTrack!=null && scrollTrack.hit(x,y);
            if (!hud.hit(x,y) && !overScrollbar && !draggingScrollbar && !(panel != null && panel.hit(x,y)) && !search.isFocused()) {
                panel=null;
                confirmReset=false;
                ProfitTrackerHud.draw(g,display,drawnOptions);
                drawScrollbar(g,false);
                return;
            }

            int width = parent.width, height = parent.height;
            var font = client.font;
            int step = font.lineHeight+4, panelHeight = SEARCH_AREA+OPTIONS.length*step+3;
            int pauseWidth = Math.max(font.width(UiText.tr("Pause")),font.width(UiText.tr("Resume")))+12;
            int panelWidth = 0;
            for (var option : OPTIONS) {
                String choice=option.value();
                String label=option.label(confirmReset);
                int optionWidth=font.width(choice.isEmpty() ? label : label+" ["+choice+"]");
                if (option==Option.RESET) optionWidth+=pauseWidth+8;
                panelWidth=Math.max(panelWidth,optionWidth);
            }
            panelWidth = Math.min(width,Math.max(160,Math.max(panelWidth+10,panel == null ? 0 : panel.width())));
            int left = Math.clamp(hud.x(),0,width-panelWidth);
            int below = hud.y()+hud.height();
            int top = below+panelHeight <= height || height-below >= hud.y() ? below : hud.y()-panelHeight;
            top = Math.clamp(top,0,Math.max(0,height-panelHeight));
            panel = new HudEditTarget.Bounds(left,top,panelWidth,panelHeight);
            int hovered=panel.hit(x,y) || overScrollbar || draggingScrollbar ? -1 : itemIndex(display,drawnOptions,x,y);
            ProfitTrackerHud.draw(g,display,drawnOptions,hovered);
            g.fill(left,top,left+panelWidth,top+panelHeight,0xB0141210);
            search.setX(left+5);
            search.setY(top+4);
            search.setWidth(Math.max(1,panelWidth-13-CLEAR_WIDTH));
            search.extractRenderState(g,x,y,0);
            clearSearch.active=!search.getValue().isEmpty();
            clearSearch.setX(left+panelWidth-5-CLEAR_WIDTH);
            clearSearch.setY(top+4);
            clearSearch.extractRenderState(g,x,y,0);
            if (!results.isEmpty()) {
                String range=(offset+1)+"–"+Math.min(results.size(),offset+ITEMS_SHOWN)+" / "+results.size();
                g.text(font,range,left+5,top+23,GRAY,true);
            }
            for (int i=0; i<OPTIONS.length; i++) {
                var option = OPTIONS[i];
                int rowY = top+SEARCH_AREA+i*step;
                String choice = option.value();
                int rowRight=left+panelWidth-1;
                if (option==Option.RESET) {
                    int buttonWidth=Math.min(pauseWidth,panelWidth/2);
                    int buttonLeft=rowRight-buttonWidth-3;
                    pauseButton=new HudEditTarget.Bounds(buttonLeft,rowY,buttonWidth,step);
                    boolean hot=pauseButton.hit(x,y);
                    String text=UiText.tr(ProfitTracker.manuallyPaused() ? "Resume" : "Pause");
                    text=font.plainSubstrByWidth(text,Math.max(0,buttonWidth-4));
                    g.fill(buttonLeft,rowY,buttonLeft+buttonWidth,rowY+step,hot ? 0x36FFFFFF : 0x1FFFFFFF);
                    g.text(font,text,buttonLeft+(buttonWidth-font.width(text))/2,rowY+2,hot ? 0xFFFFFFFF : GRAY,true);
                    rowRight=buttonLeft-3;
                }
                String label = font.plainSubstrByWidth(option.label(confirmReset),
                    Math.max(0,rowRight-left-12-(choice.isEmpty() ? 0 : font.width("["+choice+"]"))));
                boolean hot = x >= left && x < rowRight && y >= rowY && y < rowY+step;
                if (hot) g.fill(left+1,rowY,rowRight,rowY+step,0x36FFFFFF);
                g.text(font,label,left+5,rowY+2,hot ? 0xFFFFFFFF : GRAY,true);
                if (choice.isEmpty()) continue;
                int at = left+8+font.width(label);
                g.text(font,"[",at,rowY+2,GREEN,true);
                at += font.width("[");
                g.text(font,choice,at,rowY+2,YELLOW,true);
                g.text(font,"]",at+font.width(choice),rowY+2,GREEN,true);
            }
            drawScrollbar(g,overScrollbar || draggingScrollbar);
            if (hovered>=0) {
                var line=display.lines().get(hovered).line();
                boolean purse=PURSE_ROW.equals(line.itemId());
                g.setTooltipForNextFrame(font,List.of(
                    UiText.component(purse
                        ? line.hidden() ? "Left click to show purse change" : "Left click to hide purse change"
                        : line.hidden() ? "Left click to show item" : "Left click to hide item").getVisualOrderText(),
                    UiText.component(purse ? "Right click or Ctrl + click to clear purse change"
                        : "Right click or Ctrl + click to remove from this session").getVisualOrderText()),
                    DefaultTooltipPositioner.INSTANCE,x,y,true);
            }
        }

        public boolean click(MouseButtonEvent event) {
            boolean left=event.button()==ClientInput.MOUSE_LEFT;
            boolean right=event.button()==ClientInput.MOUSE_RIGHT;
            var display=drawnDisplay;
            if ((!left && !right) || display==null || !ProfitTracker.visible() || visibleBounds(inventory)==null) return false;
            double x=event.x(), y=event.y();
            if (left && scrollTrack!=null && scrollTrack.hit(x,y)) {
                var bar=scrollbar();
                int thumb=bar.thumbStart(offset);
                scrollbarGrabOffset=y>=thumb && y<thumb+bar.thumbLength() ? (int)y-thumb : bar.thumbLength()/2;
                draggingScrollbar=true;
                leftPressed=true;
                setOffset(bar.offsetAtPointer(y,scrollbarGrabOffset));
                return true;
            }
            if (left && panel!=null && search.isMouseOver(x,y)) {
                confirmReset=false;
                parent.setFocused(search);
                search.mouseClicked(event,false);
                leftPressed=true;
                return true;
            }
            unfocusSearch();
            if (panel!=null && panel.hit(x,y)) {
                if (left && clearSearch.isMouseOver(x,y)) {
                    confirmReset=false;
                    clearSearch.mouseClicked(event,false);
                } else if (left && pauseButton!=null && pauseButton.hit(x,y)) {
                    confirmReset=false;
                    ProfitTracker.togglePause();
                } else if (left && y>=panel.y()+SEARCH_AREA) {
                    int row=((int)y-panel.y()-SEARCH_AREA)/(client.font.lineHeight+4);
                    if (row<OPTIONS.length && (OPTIONS[row]!=Option.RESET || pauseButton==null || x<pauseButton.x()-3)) {
                        var option=OPTIONS[row];
                        if (option==Option.RESET && !confirmReset) confirmReset=true;
                        else {
                            confirmReset=false;
                            option.toggle(client,parent);
                        }
                    }
                }
            } else {
                confirmReset=false;
                int index=itemIndex(display,drawnOptions,x,y);
                if (index<0) return false;
                String id=display.lines().get(index).line().itemId();
                if (right || event.hasControlDown()) {
                    if (PURSE_ROW.equals(id)) ProfitTracker.removePurse();
                    else ProfitTracker.remove(id);
                }
                else {
                    if (!hiddenItems.add(id)) hiddenItems.remove(id);
                    ProfitTracker.refreshHud();
                }
            }
            if (left) leftPressed=true;
            else rightPressed=true;
            return true;
        }

        public boolean scroll(double x,double y,double vertical) {
            if (vertical==0 || !ProfitTracker.visible() || drawnDisplay==null) return false;
            var hud=visibleBounds(drawnDisplay);
            if (hud==null || (!hud.hit(x,y) && (panel==null || !panel.hit(x,y))
                    && (scrollTrack==null || !scrollTrack.hit(x,y)))) return false;
            refreshResults();
            if (results.size()<=ITEMS_SHOWN) return false;
            setOffset(offset-(int)Math.signum(vertical));
            return true;
        }

        public boolean key(KeyEvent event) {
            if (parent.getFocused()!=search || !search.isFocused()) return false;
            if (event.key()==ClientInput.ESCAPE || event.key()==ClientInput.ENTER || event.key()==ClientInput.NUMPAD_ENTER)
                unfocusSearch();
            else search.keyPressed(event);
            return true;
        }

        public boolean character(CharacterEvent event) {
            return parent.getFocused()==search && search.charTyped(event);
        }

        public boolean preedit(PreeditEvent event) {
            return parent.getFocused()==search && search.preeditUpdated(event);
        }

        private void unfocusSearch() {
            if (parent.getFocused()==search) parent.setFocused(null);
        }

        private void refreshResults() {
            if (source!=inventoryRows) {
                source=inventoryRows;
                String query=search.getValue().strip().toLowerCase(Locale.ROOT);
                results=query.isEmpty() ? source : source.stream().filter(row ->
                    row.item().name().toLowerCase(Locale.ROOT).contains(query)
                        || row.item().id().toLowerCase(Locale.ROOT).contains(query)).toList();
                offset=Math.clamp(offset,0,Math.max(0,results.size()-ITEMS_SHOWN));
            } else if (observedInventory==inventory) return;
            observedInventory=inventory;
            layoutResults();
        }

        private void layoutResults() {
            currentDisplay=inventory==null ? null : offset==0 && results==source ? inventory : layout(itemLines(results,offset));
        }

        private ScrollBarLayout scrollbar() {
            return ScrollBarLayout.of(scrollTrack.y(),scrollTrack.height(),ITEMS_SHOWN,results.size(),results.size()-ITEMS_SHOWN);
        }

        private void drawScrollbar(GuiGraphicsExtractor g,boolean active) {
            var track=scrollTrack;
            if (track==null) return;
            var bar=scrollbar();
            int thumb=bar.thumbStart(offset);
            g.fill(track.x(),track.y(),track.x()+track.width(),track.y()+track.height(),0xB0141210);
            g.fill(track.x(),thumb,track.x()+track.width(),thumb+bar.thumbLength(),active ? 0xFFF2E3FF : 0xFFB8A3DD);
        }

        private void setOffset(int next) {
            next=Math.clamp(next,0,Math.max(0,results.size()-ITEMS_SHOWN));
            if (offset==next) return;
            offset=next;
            layoutResults();
        }

        public boolean drag(MouseButtonEvent event) {
            if (event.button()==ClientInput.MOUSE_LEFT && draggingScrollbar && scrollTrack!=null)
                setOffset(scrollbar().offsetAtPointer(event.y(),scrollbarGrabOffset));
            return dragging(event.button());
        }

        public boolean dragging(int button) {
            return button==ClientInput.MOUSE_LEFT ? leftPressed : button==ClientInput.MOUSE_RIGHT && rightPressed;
        }

        public boolean release(int button) {
            boolean handled=dragging(button);
            if (button==ClientInput.MOUSE_LEFT) {
                leftPressed=false;
                draggingScrollbar=false;
            }
            if (button==ClientInput.MOUSE_RIGHT) rightPressed=false;
            return handled;
        }
    }

    private static int itemIndex(Display display,HudLayout.Options options,double x,double y) {
        double localX=(x-options.x())/options.scale()-X;
        double localY=(y-options.y())/options.scale()-Y;
        if (localX<0 || localX>=display.width() || localY<display.step()) return -1;
        int index=(int)(localY/display.step())-1;
        return index<display.lines().size() && display.lines().get(index).line().itemId()!=null ? index : -1;
    }
}
