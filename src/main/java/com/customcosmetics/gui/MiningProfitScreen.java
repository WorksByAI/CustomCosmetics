// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.features.hud.MiningProfit;
import com.customcosmetics.features.hud.MiningProfit.Row;
import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;

public final class MiningProfitScreen extends ThemedScreen {
    private final Screen parent;
    private final List<AbstractWidget> rowControls = new ArrayList<>();
    private List<Row> rows = List.of();
    private String search = "";
    private boolean session = true, confirmReset;
    private int left, top, panelWidth, visibleRows, page;

    public MiningProfitScreen(Screen parent) {
        super(UiText.component("Mining Profit"));
        this.parent = parent;
    }

    @Override protected void init() {
        rowControls.clear();
        panelWidth = Math.min(580, width - 14);
        left = (width - panelWidth) / 2;
        top = 8;
        visibleRows = Math.max(1, (height - 121) / 22);
        var query = addRenderableWidget(new PinkUi.Field(font,left+8,top+23,panelWidth-16,"Search items…",22));
        query.setMaxLength(80);
        query.setHint(UiText.component("Search items…"));
        query.setValue(search);
        query.setResponder(value -> { search = value; page = 0; refresh(); });
        int nav = (panelWidth - 22) / 4;
        addRenderableWidget(new PinkUi.Action(left+8,top+48,nav,20,"Session Drops",false,
            () -> { session = true; page = 0; refresh(); }).selected(() -> session));
        addRenderableWidget(new PinkUi.Action(left+10+nav,top+48,nav,20,"All Items",false,
            () -> { session = false; page = 0; refresh(); }).selected(() -> !session));
        addRenderableWidget(new PinkUi.Action(left+12+2*nav,top+48,nav,20,"Track All",false,
            () -> { MiningProfit.trackAll(true); refresh(); }));
        addRenderableWidget(new PinkUi.Action(left+14+3*nav,top+48,nav,20,"Track None",false,
            () -> { MiningProfit.trackAll(false); refresh(); }));
        addRenderableWidget(new PinkUi.Action(left+8,height-33,56,22,"‹",false,() -> turn(-1)));
        addRenderableWidget(new PinkUi.Action(left+68,height-33,56,22,"›",false,() -> turn(1)));
        addRenderableWidget(new PinkUi.Action(left+panelWidth-146,height-33,75,22,"Reset Session",false,
            () -> {
                if (confirmReset) { MiningProfit.reset(); confirmReset = false; page = 0; refresh(); }
                else confirmReset = true;
            }).selected(() -> confirmReset));
        addRenderableWidget(new PinkUi.Action(left+panelWidth-66,height-33,58,22,"Done",true,this::onClose));
        refresh();
    }

    private void refresh() {
        rowControls.forEach(this::removeWidget);
        rowControls.clear();
        String needle = search.strip().toLowerCase(Locale.ROOT);
        rows = MiningProfit.rows(session).stream()
            .filter(row -> row.item().name().toLowerCase(Locale.ROOT).contains(needle)
                || row.item().id().toLowerCase(Locale.ROOT).contains(needle))
            .sorted(session ? Comparator.comparingDouble(Row::value).reversed().thenComparing(row -> row.item().name())
                : Comparator.comparing(row -> row.item().name(), String.CASE_INSENSITIVE_ORDER))
            .toList();
        page = Math.clamp(page,0,lastPage());
        for (int i = 0; i < visibleRows && page*visibleRows+i < rows.size(); i++) {
            Row row = rows.get(page*visibleRows+i);
            int y = top+73+i*22;
            String id = row.item().id();
            rowControls.add(addRenderableWidget(new PinkUi.Action(left+panelWidth-120,y,56,19,"Track",false,
                () -> { MiningProfit.toggle(id); refresh(); }).selected(() -> MiningProfit.tracked(id))));
            if (row.quantity() > 0) rowControls.add(addRenderableWidget(new PinkUi.Action(left+panelWidth-61,y,53,19,"Delete",false,
                () -> { MiningProfit.remove(id); refresh(); })));
        }
    }

    private int lastPage() { return Math.max(0,(rows.size()-1)/visibleRows); }
    private void turn(int direction) { page = Math.clamp(page+direction,0,lastPage()); refresh(); }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics,int x,int y,float delta) {
        PinkUi.outline(graphics,left,top,panelWidth,height-2*top,8,PinkUi.BORDER,PinkUi.PANEL);
        PinkUi.text(graphics,font,UiText.tr("Mining Profit"),left+10,top+9,PinkUi.TEXT,panelWidth-20);
        if (rows.isEmpty()) PinkUi.text(graphics,font,UiText.tr("No matching items"),left+10,top+81,PinkUi.DIM,panelWidth-20);
        for (int i = 0; i < visibleRows && page*visibleRows+i < rows.size(); i++) {
            Row row = rows.get(page*visibleRows+i);
            String text = row.item().name();
            if (row.quantity()>0) text += " ×" + MiningProfit.compact(row.quantity())
                + " · " + (row.priced() ? MiningProfit.compact(row.value()) : UiText.tr("Unpriced"));
            PinkUi.text(graphics,font,text,left+10,top+78+i*22,PinkUi.TEXT,panelWidth-137);
        }
        String footer = confirmReset ? UiText.tr("Click Reset Session again") : (page+1)+"/"+(lastPage()+1);
        PinkUi.text(graphics,font,footer,left+129,height-26,PinkUi.DIM,Math.max(0,panelWidth-279));
        super.extractRenderState(graphics,x,y,delta);
    }

    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical) {
        if (vertical == 0 || y < top+70 || y >= height-33) return super.mouseScrolled(x,y,horizontal,vertical);
        turn(vertical > 0 ? -1 : 1);
        return true;
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { ClientUiAccess.setScreen(minecraft,parent); }
}
