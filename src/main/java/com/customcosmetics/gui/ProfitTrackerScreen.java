// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.hud.ProfitCatalog;
import com.customcosmetics.features.hud.ProfitTracker;
import com.customcosmetics.features.hud.ProfitTracker.Row;
import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;

public final class ProfitTrackerScreen extends ThemedScreen {
    private final Screen parent;
    private final List<AbstractWidget> rowControls = new ArrayList<>();
    private List<Row> rows = List.of();
    private String search = "";
    private boolean session = true, categories, confirmReset;
    private int left, top, panelWidth, visibleRows, page;

    public ProfitTrackerScreen(Screen parent) {
        super(UiText.component("Profit Tracker"));
        this.parent = parent;
    }

    @Override protected void init() {
        rowControls.clear();
        panelWidth = Math.min(580, width - 14);
        left = (width - panelWidth) / 2;
        top = 8;
        visibleRows = Math.max(1, (height - 143) / 22);
        var query = addRenderableWidget(new PinkUi.Field(font,left+8,top+23,panelWidth-16,"Search items…",22));
        query.setMaxLength(80);
        query.setHint(UiText.component("Search items…"));
        query.setValue(search);
        query.setResponder(value -> { search = value; page = 0; refresh(); });
        int nav = (panelWidth - 20) / 3;
        addRenderableWidget(new PinkUi.Action(left+8,top+48,nav,20,"Session Drops",false,
            () -> { categories=false; session=true; page=0; refresh(); }).selected(() -> !categories && session));
        addRenderableWidget(new PinkUi.Action(left+10+nav,top+48,nav,20,"All Items",false,
            () -> { categories=false; session=false; page=0; refresh(); }).selected(() -> !categories && !session));
        addRenderableWidget(new PinkUi.Action(left+12+2*nav,top+48,nav,20,"Categories",false,
            () -> { categories=true; page=0; refresh(); }).selected(() -> categories));
        int doneWidth=Math.max(58,font.width(UiText.tr("Done"))+20);
        int resetWidth=font.width(UiText.tr("Reset Session"))+22;
        int resetX=left+panelWidth-14-doneWidth-resetWidth;
        int arrowWidth=Math.clamp((resetX-left-24)/3,20,44);
        addRenderableWidget(new PinkUi.Action(left+8,height-33,arrowWidth,22,"‹",false,() -> turn(-1)));
        addRenderableWidget(new PinkUi.Action(left+12+arrowWidth,height-33,arrowWidth,22,"›",false,() -> turn(1)));
        addRenderableWidget(new PinkUi.Action(resetX,height-33,resetWidth,22,"Reset Session",false,
            () -> {
                if (confirmReset) { ProfitTracker.reset(); confirmReset = false; page = 0; refresh(); }
                else confirmReset = true;
            }).selected(() -> confirmReset));
        addRenderableWidget(new PinkUi.Action(left+panelWidth-8-doneWidth,height-33,doneWidth,22,"Done",true,this::onClose));
        refresh();
    }

    private void refresh() {
        rowControls.forEach(this::removeWidget);
        rowControls.clear();
        int buttonWidth=(panelWidth-20)/3;
        if (categories) {
            rowControls.add(addRenderableWidget(new PinkUi.Action(left+8,top+73,panelWidth-16,20,"All Categories",false,
                ProfitTracker::allCategories).selected(() -> ConfigManager.profitTrackerCategories.isEmpty())));
            var choices=ProfitCatalog.Category.values();
            for (int i=0; i<choices.length; i++) {
                var category=choices[i];
                rowControls.add(addRenderableWidget(new PinkUi.Action(left+8+(buttonWidth+2)*(i%3),top+98+23*(i/3),
                    buttonWidth,20,category.label,false,() -> ProfitTracker.toggleCategory(category))
                    .selected(() -> ConfigManager.profitTrackerCategories.contains(category))));
            }
            return;
        }
        rowControls.add(addRenderableWidget(new PinkUi.Action(left+8,top+73,buttonWidth,20,"Track All",false,
            () -> { ProfitTracker.trackAll(true); refresh(); })));
        rowControls.add(addRenderableWidget(new PinkUi.Action(left+10+buttonWidth,top+73,buttonWidth,20,"Track None",false,
            () -> { ProfitTracker.trackAll(false); refresh(); })));
        String needle = search.strip().toLowerCase(Locale.ROOT);
        rows = ProfitTracker.rows(session).stream()
            .filter(row -> ProfitTracker.matchesCategories(row.item()))
            .filter(row -> row.item().name().toLowerCase(Locale.ROOT).contains(needle)
                || row.item().id().toLowerCase(Locale.ROOT).contains(needle))
            .sorted(session ? Comparator.comparingDouble(Row::value).reversed().thenComparing(row -> row.item().name())
                : Comparator.comparing(row -> row.item().name(), String.CASE_INSENSITIVE_ORDER))
            .toList();
        page = Math.clamp(page,0,lastPage());
        for (int i = 0; i < visibleRows && page*visibleRows+i < rows.size(); i++) {
            Row row = rows.get(page*visibleRows+i);
            int y = top+98+i*22;
            String id = row.item().id();
            rowControls.add(addRenderableWidget(new PinkUi.Action(left+panelWidth-120,y,56,19,"Track",false,
                () -> { ProfitTracker.toggle(id); refresh(); }).selected(() -> ProfitTracker.tracked(id))));
            if (row.quantity() > 0) rowControls.add(addRenderableWidget(new PinkUi.Action(left+panelWidth-61,y,53,19,"Delete",false,
                () -> { ProfitTracker.remove(id); refresh(); })));
        }
    }

    private int lastPage() { return Math.max(0,(rows.size()-1)/visibleRows); }
    private void turn(int direction) { if (!categories) { page = Math.clamp(page+direction,0,lastPage()); refresh(); } }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics,int x,int y,float delta) {
        PinkUi.outline(graphics,left,top,panelWidth,height-2*top,8,PinkUi.BORDER,PinkUi.PANEL);
        PinkUi.text(graphics,font,UiText.tr("Profit Tracker"),left+10,top+9,PinkUi.TEXT,panelWidth-20);
        if (!categories && rows.isEmpty()) PinkUi.text(graphics,font,UiText.tr("No matching items"),left+10,top+104,PinkUi.DIM,panelWidth-20);
        for (int i = 0; !categories && i < visibleRows && page*visibleRows+i < rows.size(); i++) {
            Row row = rows.get(page*visibleRows+i);
            String text = row.item().name();
            if (row.quantity()>0) text += " ×" + ProfitTracker.compact(row.quantity())
                + " · " + (row.priced() ? ProfitTracker.compact(row.value()) : UiText.tr("Unpriced"));
            PinkUi.text(graphics,font,text,left+10,top+103+i*22,PinkUi.TEXT,panelWidth-137);
        }
        String footer = confirmReset ? UiText.tr("Click Reset Session again") : categories ? "" : (page+1)+"/"+(lastPage()+1);
        PinkUi.text(graphics,font,footer,left+105,height-26,PinkUi.DIM,Math.max(0,panelWidth-260));
        super.extractRenderState(graphics,x,y,delta);
    }

    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical) {
        if (categories || vertical == 0 || y < top+96 || y >= height-33) return super.mouseScrolled(x,y,horizontal,vertical);
        turn(vertical > 0 ? -1 : 1);
        return true;
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { ClientUiAccess.setScreen(minecraft,parent); }
}
