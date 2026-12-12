// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import com.customcosmetics.compatibility.ClientInput;
import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.hud.*;
import com.customcosmetics.features.hud.HudEditTarget.Bounds;
import com.customcosmetics.features.hud.HudLayout.Element;
import java.util.*;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class HudLayoutEditor extends ThemedScreen implements HudManagerPreview {
    private record ModuleSupport(Supplier<List<HudEditTarget>> entries, Function<Screen,Screen> styleEditor) {}
    private static ModuleSupport moduleSupport;

    public static void installModuleSupport(Supplier<List<HudEditTarget>> targets,Function<Screen,Screen> styleEditor) {
        moduleSupport = new ModuleSupport(targets,styleEditor);
    }
    private static final int TOOL_HEIGHT = 29;
    private static final int TOOL_MARGIN = 10;
    private static final int TOOL_GAP = 5;
    private final List<PinkUi.Action> toolItems = new ArrayList<>();
    private boolean toolsOpen;
    private int toolbarX, toolbarWidth, menuWidth;
    private final Screen parent;
    private boolean modules;
    private List<HudEditTarget> general = List.of(), moduleTargets = List.of();
    private final Set<HudEditTarget> selected = new LinkedHashSet<>();
    private final Map<HudEditTarget,Bounds> origins = new LinkedHashMap<>();
    private HudEditTarget anchor, namedSelection;
    private MouseButtonEvent overlappingPress;
    private boolean overlappingDoubleClick;
    private boolean selecting, additive;
    private double startX,startY,pointerX,pointerY;

    public HudLayoutEditor(Screen parent) { this(parent,false); }
    public HudLayoutEditor(Screen parent,boolean modules) {
        super(UiText.component("HUD Manager"));
        this.parent = parent;
        this.modules = modules;
    }

    @Override protected void init() {
        selected.clear(); origins.clear(); anchor = namedSelection = null; selecting = false; overlappingPress = null;
        var mining = new LayoutTarget(Element.MINING_PROFIT);
        var common = new ArrayList<HudEditTarget>();
        if (HudLayout.available()) for (var element:Element.values()) {
            if (element != Element.MINING_PROFIT) common.add(new LayoutTarget(element));
        }
        common.add(mining);
        general = List.copyOf(common);
        var support = moduleSupport;
        var moduleEntries = new ArrayList<HudEditTarget>();
        if (support != null) moduleEntries.addAll(support.entries().get());
        moduleEntries.add(mining);
        moduleTargets = List.copyOf(moduleEntries);

        toolItems.clear();
        toolsOpen = false;
        toolbarWidth = Math.min(180, width - 20);
        toolbarX = (width - toolbarWidth) / 2;
        menuWidth = Math.min(154, toolbarWidth);
        int doneWidth = 62;
        addRenderableWidget(new PinkUi.Action(toolbarX, TOOL_MARGIN, toolbarWidth - doneWidth - TOOL_GAP, TOOL_HEIGHT,
            "HUD Tools", false, () -> setToolsOpen(!toolsOpen)).filled().selected(() -> toolsOpen));
        addRenderableWidget(new PinkUi.Action(toolbarX + toolbarWidth - doneWidth, TOOL_MARGIN, doneWidth, TOOL_HEIGHT,
            "Done", true, this::onClose).filled());
        addTool("5 px Grid", () -> {
            ConfigManager.hudLayoutGrid = !ConfigManager.hudLayoutGrid;
            ConfigManager.requestSave();
        }).selected(() -> ConfigManager.hudLayoutGrid);
        addTool("Next HUD", this::nextHud);
        addTool("Module HUDs", () -> {
            finishHudDrag();
            selected.clear();
            namedSelection = null;
            modules = !modules;
        }).selected(() -> modules);
        if (support != null) {
            addTool("Module List Style", () -> {
                modules = true;
                ClientUiAccess.setScreen(minecraft, support.styleEditor().apply(this));
            }).rawLabel();
        }
        addTool("Reset HUD", () -> {
            for (var target : selected) { target.reset(); target.save(); }
            ConfigManager.requestSave();
        });
        setToolsOpen(false);
    }

    private PinkUi.Action addTool(String title, Runnable callback) {
        int y = TOOL_MARGIN + TOOL_HEIGHT + 11 + toolItems.size() * (TOOL_HEIGHT - 3);
        var item = addRenderableWidget(new PinkUi.Action(toolbarX, y, menuWidth, TOOL_HEIGHT - 4, title, false, () -> {
            setToolsOpen(false);
            callback.run();
        }).leftAligned().filled());
        toolItems.add(item);
        return item;
    }

    private void setToolsOpen(boolean open) {
        toolsOpen = open;
        for (var item : toolItems) {
            item.visible = open;
            item.active = open;
        }
        if (!open && toolItems.contains(getFocused())) setFocused(null);
    }

    @Override public boolean previewsModuleHuds() { return modules; }
    private List<HudEditTarget> targets() { return modules ? moduleTargets : general; }
    private void nextHud() {
        var available = targets().stream().filter(HudEditTarget::enabled).toList();
        if (available.isEmpty()) return;
        namedSelection = available.get((available.indexOf(namedSelection)+1)%available.size());
        selected.clear(); selected.add(namedSelection);
    }
    @Override public void extractBackground(GuiGraphicsExtractor g,int x,int y,float d) {
        if (minecraft.level == null) super.extractBackground(g,x,y,d);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int x,int y,float d) {
        drawPreview(g,x,y);
        g.nextStratum();
        PinkUi.outline(g, toolbarX - 4, TOOL_MARGIN - 4, toolbarWidth + 8, TOOL_HEIGHT + 8, 8, PinkUi.BORDER, PinkUi.PANEL);
        if (toolsOpen) {
            var last = toolItems.getLast();
            int menuTop = toolItems.getFirst().getY() - 5;
            PinkUi.outline(g, toolbarX - 4, menuTop, menuWidth + 8, last.getBottom() + 5 - menuTop, 8, PinkUi.BORDER, PinkUi.PANEL);
        }
        g.nextStratum();
        super.extractRenderState(g,x,y,d);
        if (anchor==null && overlappingPress==null && !selecting && getChildAt(x, y).isEmpty()) {
            var hovered=hit(x,y);
            if (hovered!=null) showHudTooltip(g,hovered,x,y);
        }
    }

    private void showHudTooltip(GuiGraphicsExtractor g,HudEditTarget target,int x,int y) {
        int maxWidth=Math.max(1,Math.min(240,width-16));
        boolean shared = target instanceof LayoutTarget;
        var lines=new ArrayList<>(font.split(Component.literal(UiText.display(target.name(), !shared)),maxWidth));
        var position=bounds(target);
        String details=String.format(Locale.ROOT,"X: %d  Y: %d  ·  %s %.2f×",
            position.x(),position.y(),UiText.display("Scale", !shared),target.scale());
        lines.addAll(font.split(Component.literal(details).withStyle(ChatFormatting.GRAY),maxWidth));
        g.setTooltipForNextFrame(font,lines,DefaultTooltipPositioner.INSTANCE,x,y,true);
    }
    void drawPreview(GuiGraphicsExtractor g,int x,int y) {
        if (ConfigManager.hudLayoutGrid) HudGrid.draw(g);
        g.nextStratum();
        HudEditTarget hovered = anchor == null ? hit(x,y) : anchor;
        for (var entry : targets()) {
            if (!entry.enabled()) continue;
            if (entry.hasPreview()) entry.draw(g);
            else drawHandle(g,entry,entry==hovered || selected.contains(entry));
        }
        for (var entry : selected) if (entry.enabled()) outline(g,bounds(entry));
        if (hovered!=null && !selected.contains(hovered)) outline(g,bounds(hovered));
        if (selecting) {
            int l=(int)Math.min(startX,pointerX), t=(int)Math.min(startY,pointerY);
            int r=(int)Math.max(startX,pointerX), b=(int)Math.max(startY,pointerY);
            if (r>l && b>t) PinkUi.outline(g,l,t,r-l,b-t,0,PinkUi.PINK,0x337E9BCF);
        }
    }
    private void drawHandle(GuiGraphicsExtractor g,HudEditTarget entry,boolean highlighted) {
        var b=bounds(entry);
        PinkUi.outline(g,b.x(),b.y(),b.width(),b.height(),3,highlighted ? PinkUi.PINK : 0xAAA9B7CE,0xA0222937);
        PinkUi.text(g,font,UiText.display(entry.name(), !(entry instanceof LayoutTarget)),b.x()+4,b.y()+4,0xFFF4F7FC,b.width()-8);
    }
    private void outline(GuiGraphicsExtractor g,Bounds b) {
        PinkUi.outline(g,b.x()-2,b.y()-2,b.width()+4,b.height()+4,0,PinkUi.PINK,0);
    }
    private Bounds bounds(HudEditTarget entry) { return entry.bounds(width,height); }
    private HudEditTarget hit(double x,double y) {
        if (namedSelection != null && namedSelection.enabled() && bounds(namedSelection).hit(x,y)) return namedSelection;
        var targets=targets();
        for (int i=targets.size()-1;i>=0;i--) {
            var entry=targets.get(i);
            if (entry.enabled() && bounds(entry).hit(x,y)) return entry;
        }
        return null;
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean twice) {
        if (toolsOpen && getChildAt(e.x(), e.y()).isEmpty()) setToolsOpen(false);
        if (e.button()==ClientInput.MOUSE_LEFT && getChildAt(e.x(),e.y()).isPresent() && hit(e.x(),e.y())!=null) {
            overlappingPress=e;
            overlappingDoubleClick=twice;
            return true;
        }
        return super.mouseClicked(e,twice) || beginHudDrag(e);
    }
    boolean beginHudDrag(MouseButtonEvent e) {
        if (e.button()!=ClientInput.MOUSE_LEFT) return false;
        startX=pointerX=e.x(); startY=pointerY=e.y();
        var entry=hit(startX,startY);
        additive=e.hasShiftDown();
        if (entry==null) {
            namedSelection=null;
            if (!additive) selected.clear();
            selecting=true;
            return true;
        }
        if (additive && selected.remove(entry)) { namedSelection=null; return true; }
        if (!additive && !selected.contains(entry)) selected.clear();
        namedSelection=anchor=entry;
        selected.add(entry);
        origins.clear();
        for (var target:selected) if (target.enabled()) origins.put(target,bounds(target));
        return true;
    }
    @Override public boolean mouseDragged(MouseButtonEvent e,double dx,double dy) {
        return (e.button()==ClientInput.MOUSE_LEFT && continueGesture(e.x(),e.y())) || super.mouseDragged(e,dx,dy);
    }

    @Override public void mouseMoved(double x,double y) {
        if (!continueGesture(x,y)) super.mouseMoved(x,y);
    }

    private boolean continueGesture(double x,double y) {
        if (overlappingPress!=null) {
            var press=overlappingPress;
            if (Math.abs(x-press.x())<2 && Math.abs(y-press.y())<2) return true;
            overlappingPress=null;
            beginHudDrag(press);
        }
        return moveGesture(x,y);
    }
    boolean dragHud(MouseButtonEvent e) {
        return e.button()==ClientInput.MOUSE_LEFT && moveGesture(e.x(),e.y());
    }
    private boolean moveGesture(double x,double y) {
        if (!selecting && anchor==null) return false;
        if (x==pointerX && y==pointerY) return true;
        pointerX=x; pointerY=y;
        if (selecting) return true;
        int dx=(int)Math.round(x-startX), dy=(int)Math.round(y-startY);
        Bounds base=origins.get(anchor);
        if (ConfigManager.hudLayoutGrid) {
            dx=HudGrid.snap(base.x()+dx)-base.x();
            dy=HudGrid.snap(base.y()+dy)-base.y();
        }
        int minX=-width,maxX=width,minY=-height,maxY=height;
        for (var b:origins.values()) {
            minX=Math.max(minX,-b.x()); minY=Math.max(minY,-b.y());
            maxX=Math.min(maxX,Math.max(0,width-b.width()-b.x()));
            maxY=Math.min(maxY,Math.max(0,height-b.height()-b.y()));
        }
        final int moveX=Math.clamp(dx,minX,maxX), moveY=Math.clamp(dy,minY,maxY);
        origins.forEach((entry,b)->entry.move(b.x()+moveX,b.y()+moveY,width,height));
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical) {
        return scaleHudAt(x,y,vertical) || super.mouseScrolled(x,y,horizontal,vertical);
    }
    boolean scaleHudAt(double x,double y,double vertical) {
        var entry=anchor==null ? hit(x,y) : anchor;
        if (entry==null || vertical==0) return false;
        entry.scale(vertical); entry.save(); ConfigManager.requestSave();
        return true;
    }
    @Override public boolean mouseReleased(MouseButtonEvent e) {
        if (overlappingPress!=null && e.button()==ClientInput.MOUSE_LEFT) {
            var press=overlappingPress;
            overlappingPress=null;
            if (getChildAt(press.x(),press.y()).equals(getChildAt(e.x(),e.y()))) {
                super.mouseClicked(press,overlappingDoubleClick);
                super.mouseReleased(e);
            }
            return true;
        }
        return endHudDrag(e) || super.mouseReleased(e);
    }
    boolean endHudDrag(MouseButtonEvent e) {
        if (e.button()!=ClientInput.MOUSE_LEFT) return false;
        if (selecting) {
            double l=Math.min(startX,e.x()),r=Math.max(startX,e.x()),t=Math.min(startY,e.y()),b=Math.max(startY,e.y());
            if (l<r && t<b) for (var item:targets()) {
                if (!item.enabled()) continue;
                var box=bounds(item);
                if (box.x()<r && box.x()+box.width()>l && box.y()<b && box.y()+box.height()>t) selected.add(item);
            }
            selecting=false;
            return true;
        }
        if (anchor==null) return false;
        moveGesture(e.x(),e.y());
        finishHudDrag(); return true;
    }
    void finishHudDrag() {
        overlappingPress=null;
        selecting=false;
        if (anchor==null) return;
        anchor=null;
        origins.keySet().forEach(HudEditTarget::save);
        origins.clear();
        ConfigManager.requestSave();
    }
    @Override public void removed() { finishHudDrag(); super.removed(); }
    @Override public void onClose() { finishHudDrag(); ClientUiAccess.setScreen(minecraft,parent); }
    @Override public boolean isPauseScreen() { return false; }

    private final class LayoutTarget implements HudEditTarget {
        private final Element element;
        LayoutTarget(Element element) { this.element=element; }
        public String name() { return element.label; }
        public boolean enabled() { return element==Element.MINING_PROFIT || HudLayout.options(element).visible(); }
        public float scale() { return HudLayout.options(element).scale(); }
        public boolean hasPreview() { return element==Element.MINING_PROFIT; }
        public void draw(GuiGraphicsExtractor g) {
            var position=bounds(width,height);
            ProfitTrackerHud.drawPreview(g,position.x(),position.y());
        }
        private Bounds base(int width,int height) {
            if (element==Element.MINING_PROFIT) return ProfitTrackerHud.previewBounds();
            int w=Math.min(width,Math.max(58,font.width(UiText.tr(name()))+12)), h=font.lineHeight+9;
            int x=switch(element) {
                case DEBUG -> 0;
                case TOOLTIP -> 6;
                case EFFECTS, SCOREBOARD, SUBTITLES, TOAST -> width-w-6;
                default -> width/2-w/2;
            };
            int y=switch(element) {
                case DEBUG -> 0; case EFFECTS -> 6; case BOSS_BAR -> 12; case TAB -> 36; case TOAST -> 42;
                case TITLE -> height/2-38; case SCOREBOARD, CROSSHAIR -> height/2-h/2; case TOOLTIP -> height/2+24;
                case ACTION_BAR -> height-75; case ITEM_NAME -> height-53; default -> height-25;
            };
            return new Bounds(x,y,w,h);
        }
        public Bounds bounds(int width,int height) {
            var b=base(width,height); var o=HudLayout.options(element);
            int w=Math.round(b.width()*(hasPreview()?o.scale():1)),h=Math.round(b.height()*(hasPreview()?o.scale():1));
            return new Bounds(Math.clamp(Math.round(b.x()*o.scale()+o.x()),0,Math.max(0,width-w)),
                Math.clamp(Math.round(b.y()*o.scale()+o.y()),0,Math.max(0,height-h)),w,h);
        }
        public void move(int x,int y,int width,int height) {
            var b=base(width,height); var o=HudLayout.options(element);
            HudLayout.set(element,new HudLayout.Options(o.visible(),o.scale(),o.opacity(),x-b.x()*o.scale(),y-b.y()*o.scale()));
        }
        public void scale(double scroll) {
            var o=HudLayout.options(element);
            var b=bounds(width,height);
            HudLayout.set(element,new HudLayout.Options(o.visible(),o.scale()+(float)Math.signum(scroll)*.1f,o.opacity(),o.x(),o.y()));
            move(b.x(),b.y(),width,height);
        }
        public void reset() { HudLayout.set(element,HudLayout.Options.DEFAULT); }
    }
}
