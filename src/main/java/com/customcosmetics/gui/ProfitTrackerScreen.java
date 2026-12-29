// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import com.customcosmetics.compatibility.ClientInput;
import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.hud.ProfitCatalog;
import com.customcosmetics.features.hud.ProfitTracker;
import com.customcosmetics.features.hud.ProfitTracker.Row;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.util.FormattedCharSequence;

public final class ProfitTrackerScreen extends ThemedScreen {
    private static final int ROW_HEIGHT = 22;
    private static final ProfitCatalog.Category[] ACTIVITIES = ProfitCatalog.Category.values();
    private static final String ACTIVITY_HINT = "Select one or more activities. Leave all unchecked to track everything.";
    private record RowControls(PinkUi.Action track, PinkUi.Action delete) {}
    private record ActivitySwitch(String label, PinkUi.Toggle toggle, float scale) {}

    private final Screen parent;
    private final List<AbstractWidget> itemControls = new ArrayList<>();
    private final List<ActivitySwitch> activitySwitches = new ArrayList<>();
    private PinkUi.Action allActivities;
    private PinkUi.Toggle exclusiveDrops;
    private List<FormattedCharSequence> activityHint = List.of();
    private int hintY;
    private final List<RowControls> rowControls = new ArrayList<>();
    private List<Row> rows = List.of();
    private String search = "";
    private boolean session = true, categories, confirmReset, draggingScrollbar;
    private int left, top, panelWidth, offset, scrollbarGrabOffset, catalogRevision;
    private double scrollbarPointerY;
    private long marketRevision;

    public ProfitTrackerScreen(Screen parent) {
        this(parent, false);
    }

    public ProfitTrackerScreen(Screen parent, boolean activities) {
        super(UiText.component("Profit Tracker"));
        this.parent = parent;
        categories = activities;
    }

    @Override protected void init() {
        itemControls.clear();
        activitySwitches.clear();
        rowControls.clear();
        draggingScrollbar = false;
        panelWidth = Math.min(580, width - 14);
        left = (width - panelWidth) / 2;
        top = 8;
        var query = addRenderableWidget(new PinkUi.Field(font,left+8,top+48,panelWidth-16,"Search items…",22));
        itemControls.add(query);
        query.setMaxLength(80);
        query.setHint(UiText.component("Search items…"));
        query.setValue(search);
        query.setResponder(value -> { search = value; offset = 0; refresh(); });
        int nav = (panelWidth - 20) / 3;
        addRenderableWidget(new PinkUi.Action(left+8,top+23,nav,20,"Session Drops",false,
            () -> { categories=false; session=true; offset=0; refresh(); }).selected(() -> !categories && session));
        addRenderableWidget(new PinkUi.Action(left+10+nav,top+23,nav,20,"All Items",false,
            () -> { categories=false; session=false; offset=0; refresh(); }).selected(() -> !categories && !session));
        addRenderableWidget(new PinkUi.Action(left+12+2*nav,top+23,nav,20,"Activities",false,
            () -> { categories=true; confirmReset=false; offset=0; refresh(); }).selected(() -> categories));
        int doneWidth=Math.max(58,font.width(UiText.tr("Done"))+20);
        int resetWidth=font.width(UiText.tr("Reset"))+22;
        int resetX=left+panelWidth-14-doneWidth-resetWidth;
        itemControls.add(addRenderableWidget(new PinkUi.Action(resetX,height-33,resetWidth,22,"Reset",false,
            () -> {
                if (confirmReset) { ProfitTracker.reset(); confirmReset = false; offset = 0; refresh(); }
                else confirmReset = true;
            }).selected(() -> confirmReset)));
        addRenderableWidget(new PinkUi.Action(left+panelWidth-8-doneWidth,height-33,doneWidth,22,"Done",true,this::onClose));

        addActivities(nav);
        itemControls.add(addRenderableWidget(new PinkUi.Action(left+8,top+73,nav,20,"Track All",false,
            () -> ProfitTracker.trackAll(true))));
        itemControls.add(addRenderableWidget(new PinkUi.Action(left+10+nav,top+73,nav,20,"Track None",false,
            () -> ProfitTracker.trackAll(false))));
        int slots = (listBottom()-listTop())/ROW_HEIGHT;
        for (int i=0; i<slots; i++) {
            int slot=i, y=listTop()+i*ROW_HEIGHT;
            var track=addRenderableWidget(new PinkUi.Action(left+panelWidth-131,y,56,19,"Track",false,
                () -> ProfitTracker.toggle(rows.get(offset+slot).item().id()))
                .selected(() -> ProfitTracker.tracked(rows.get(offset+slot).item().id())));
            var delete=addRenderableWidget(new PinkUi.Action(left+panelWidth-72,y,53,19,"Delete",false,() -> {
                ProfitTracker.remove(rows.get(offset+slot).item().id());
                refresh();
            }));
            rowControls.add(new RowControls(track,delete));
        }
        refresh();
    }

    private void addActivities(int nav) {
        int x = left + 8, y = top + 48, available = panelWidth - 16;
        int allWidth = Math.max(nav, font.width(UiText.tr("All Activities")) + 16);
        int switchWidth = font.width(UiText.tr("Exclusive Drops Only")) + 40;
        boolean stacked = allWidth + 10 + switchWidth > available && height >= 205;
        allWidth = stacked ? available : Math.min(allWidth, available / 2);
        allActivities = addRenderableWidget(new PinkUi.Action(x, y, allWidth, 20, "All Activities", false, () -> {
            ProfitTracker.allCategories();
            refresh();
        }).filled().selected(() -> !ProfitTracker.filteringActivities()));
        allActivities.setTooltip(Tooltip.create(UiText.guiComponent(ACTIVITY_HINT)));
        int offsetX = stacked ? 0 : allWidth + 10;
        if (stacked) y += 23;
        exclusiveDrops = activitySwitch(x + offsetX, y + 1, available - offsetX, "Exclusive Drops Only",
            () -> ProfitTracker.filteringActivities() && ConfigManager.profitTrackerExclusiveDrops,
            () -> ProfitTracker.exclusiveDrops(!ConfigManager.profitTrackerExclusiveDrops));
        exclusiveDrops.setTooltip(Tooltip.create(UiText.guiComponent("Exclude items shared by multiple activities.")));

        int gridY = y + 25;
        int room = height - 38 - gridY;
        int labelWidth = 0;
        for (var activity : ACTIVITIES) labelWidth = Math.max(labelWidth, font.width(UiText.tr(activity.label)));
        int columns = nav < labelWidth + 44 && room >= 20 * Math.ceilDiv(ACTIVITIES.length, 2) ? 2 : 3;
        int lines = Math.ceilDiv(ACTIVITIES.length, columns);
        int step = Math.clamp(room / lines, 19, 28);
        int stride = (available + 8) / columns;
        for (int i = 0; i < ACTIVITIES.length; i++) {
            var activity = ACTIVITIES[i];
            activitySwitch(x + stride * (i % columns), gridY + step * (i / columns), stride - 8, activity.label,
                () -> ConfigManager.profitTrackerCategories.contains(activity), () -> {
                    ProfitTracker.toggleCategory(activity);
                    refresh();
                });
        }
        hintY = gridY + lines * step + 2;
        var hint = font.split(UiText.guiComponent(ACTIVITY_HINT), available - 4);
        activityHint = hintY + hint.size() * UiFonts.lineHeight(font) <= height - 38 ? hint : List.of();
    }

    private PinkUi.Toggle activitySwitch(int x, int y, int width, String label, BooleanSupplier value, Runnable change) {
        var toggle = addRenderableWidget(new PinkUi.Toggle(x, y, label, value, change).rowWidth(width));
        String text = UiText.tr(label);
        float scale = Math.min(1f, Math.max(1, width - 39) / (float) Math.max(1, font.width(text)));
        activitySwitches.add(new ActivitySwitch(text, toggle, scale));
        return toggle;
    }

    private void refresh() {
        catalogRevision=ProfitTracker.catalogRevision();
        marketRevision=ProfitTracker.marketRevision();
        itemControls.forEach(widget -> show(widget,!categories));
        show(allActivities, categories);
        for (var option : activitySwitches) show(option.toggle(), categories);
        exclusiveDrops.active = categories && ProfitTracker.filteringActivities();
        if (categories) {
            draggingScrollbar = false;
            rows = List.of();
            setOffset(0);
            return;
        }
        String needle = search.strip().toLowerCase(Locale.ROOT);
        rows = ProfitTracker.rows(session).stream()
            .filter(row -> row.item().name().toLowerCase(Locale.ROOT).contains(needle)
                || row.item().id().toLowerCase(Locale.ROOT).contains(needle))
            .sorted(session ? Comparator.comparingDouble(Row::value).reversed().thenComparing(row -> row.item().name())
                : Comparator.comparing(row -> row.item().name(), String.CASE_INSENSITIVE_ORDER))
            .toList();
        setOffset(offset);
    }

    @Override public void tick() {
        super.tick();
        if (catalogRevision!=ProfitTracker.catalogRevision() || marketRevision!=ProfitTracker.marketRevision()) refresh();
    }

    private void setOffset(int value) {
        offset = Math.clamp(value,0,maxOffset());
        for (int i=0; i<rowControls.size(); i++) {
            var controls=rowControls.get(i);
            boolean present=offset+i<rows.size();
            show(controls.track(),present);
            show(controls.delete(),present && rows.get(offset+i).quantity()>0);
        }
    }

    private static void show(AbstractWidget widget,boolean visible) {
        widget.visible=visible;
        widget.active=visible;
    }

    private int listTop() { return top+98; }
    private int listBottom() { return height-43; }
    private int maxOffset() { return Math.max(0,rows.size()-rowControls.size()); }
    private boolean scrollable() { return !rowControls.isEmpty() && maxOffset()>0; }
    private int scrollbarX() { return left+panelWidth-13; }
    private ScrollBarLayout scrollbar() {
        return ScrollBarLayout.of(listTop(),listBottom()-listTop(),rowControls.size(),rows.size(),maxOffset());
    }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics,int x,int y,float delta) {
        PinkUi.outline(graphics,left,top,panelWidth,height-2*top,8,PinkUi.BORDER,PinkUi.PANEL);
        PinkUi.text(graphics,font,UiText.tr("Profit Tracker"),left+10,top+9,PinkUi.TEXT,panelWidth-20);
        if (categories) {
            for (var option : activitySwitches) {
                var toggle = option.toggle();
                int color = toggle.active ? PinkUi.TEXT : PinkUi.DIM;
                int labelY = toggle.getY() + Math.round((toggle.getHeight() - 9 * option.scale()) / 2);
                if (option.scale() == 1f) graphics.text(font, option.label(), toggle.getX(), labelY, color, false);
                else UiFonts.drawTitle(graphics, option.label(), toggle.getX(), labelY + 2, color, toggle.getWidth() - 38, option.scale());
            }
            int lineY = hintY;
            for (var line : activityHint) {
                graphics.text(font, line, left + 10, lineY, PinkUi.DIM, false);
                lineY += UiFonts.lineHeight(font);
            }
        }
        if (!categories && rows.isEmpty()) PinkUi.text(graphics,font,UiText.tr("No matching items"),left+10,top+104,PinkUi.DIM,panelWidth-20);
        int end=Math.min(offset+rowControls.size(),rows.size());
        for (int i=offset; i<end; i++) {
            Row row = rows.get(i);
            String text = row.item().name();
            if (row.quantity()>0) text += " ×" + ProfitTracker.displayQuantity(row.quantity())
                + " · " + (row.priced() ? ProfitTracker.displayItemValue(row.value()) : UiText.tr("Unpriced"));
            PinkUi.text(graphics,font,text,left+10,listTop()+5+(i-offset)*ROW_HEIGHT,PinkUi.TEXT,panelWidth-148);
        }
        if (scrollable()) {
            var bar=scrollbar();
            PinkUi.rounded(graphics,scrollbarX(),listTop(),4,listBottom()-listTop(),2,PinkUi.BORDER);
            PinkUi.rounded(graphics,scrollbarX(),bar.thumbStart(offset),4,bar.thumbLength(),2,PinkUi.PINK);
        }
        String footer=confirmReset ? UiText.tr("Click Reset again")
            : end==offset ? "" : (offset+1)+"–"+end+" / "+rows.size();
        PinkUi.text(graphics,font,footer,left+10,height-26,PinkUi.DIM,Math.max(0,panelWidth-170));
        super.extractRenderState(graphics,x,y,delta);
    }

    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical) {
        if (scrollable() && vertical!=0 && x>=left && x<left+panelWidth && y>=listTop() && y<listBottom()) {
            setOffset(offset-(int)Math.signum(vertical)*3);
            return true;
        }
        return super.mouseScrolled(x,y,horizontal,vertical);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event,boolean doubleClick) {
        if (event.button()==ClientInput.MOUSE_LEFT && scrollable()
                && event.x()>=scrollbarX()-4 && event.x()<scrollbarX()+9
                && event.y()>=listTop() && event.y()<listBottom()) {
            var bar=scrollbar();
            int thumb=bar.thumbStart(offset);
            boolean onThumb=event.y()>=thumb && event.y()<thumb+bar.thumbLength();
            scrollbarGrabOffset=onThumb ? (int)event.y()-thumb : bar.thumbLength()/2;
            scrollbarPointerY=event.y();
            if (!onThumb) setOffset(bar.offsetAtPointer(event.y(),scrollbarGrabOffset));
            draggingScrollbar=true;
            return true;
        }
        return super.mouseClicked(event,doubleClick);
    }

    @Override public boolean mouseDragged(MouseButtonEvent event,double dx,double dy) {
        if (draggingScrollbar && event.button()==ClientInput.MOUSE_LEFT) {
            scrollTo(event.y());
            return true;
        }
        return super.mouseDragged(event,dx,dy);
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingScrollbar && event.button()==ClientInput.MOUSE_LEFT) {
            scrollTo(event.y());
            draggingScrollbar=false;
            return true;
        }
        return super.mouseReleased(event);
    }

    private void scrollTo(double y) {
        if (y==scrollbarPointerY) return;
        scrollbarPointerY=y;
        setOffset(scrollbar().offsetAtPointer(y,scrollbarGrabOffset));
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { ClientUiAccess.setScreen(minecraft,parent); }
}
