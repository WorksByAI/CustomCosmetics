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
    private record ModuleSupport(Supplier<List<HudEditTarget>> entries, HudEditTarget moduleList,
                                 Function<Screen,Screen> styleEditor) {}
    private static ModuleSupport moduleSupport;

    public static void installModuleSupport(Supplier<List<HudEditTarget>> targets, HudEditTarget moduleList,
                                            Function<Screen,Screen> styleEditor) {
        moduleSupport = new ModuleSupport(targets, moduleList, styleEditor);
    }
    private static final int TOOL_HEIGHT = 23;
    private static final int TOOL_WIDTH = 138;
    private static final int TOOL_MARGIN = 10;
    private static final int TOOL_GAP = 5;
    private static final int HANDLE_WIDTH = 16;
    private static final int MENU_GAP = 12;
    private static final int MENU_ROW = 24;
    private record ToolbarPosition(double x, double y) {}
    private static ToolbarPosition lastToolbarPosition = new ToolbarPosition(0, .65);
    private final List<PinkUi.Action> toolItems = new ArrayList<>();
    private PinkUi.Action toolsButton, doneButton;
    private boolean toolsOpen;
    private int toolbarX, toolbarY, toolbarWidth;
    private ToolbarPosition toolbarGrab;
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
        toolbarGrab = null;
        var mining = new LayoutTarget(Element.MINING_PROFIT);
        var common = new ArrayList<HudEditTarget>();
        for (var element:Element.values()) {
            if (element != Element.MINING_PROFIT
                    && (HudLayout.available() || PerformanceHud.isMetric(element) || element==Element.PAPER_DOLL))
                common.add(new LayoutTarget(element));
        }
        common.add(mining);
        var support = moduleSupport;
        var moduleEntries = new ArrayList<HudEditTarget>();
        if (support != null) moduleEntries.addAll(support.entries().get());
        moduleEntries.add(mining);
        // Keep the visible list on top in both modes so drawing and reverse-order hit testing agree.
        if (support != null) {
            common.add(support.moduleList());
            moduleEntries.add(support.moduleList());
        }
        general = List.copyOf(common);
        moduleTargets = List.copyOf(moduleEntries);

        toolItems.clear();
        toolsOpen = false;
        toolbarWidth = Math.min(TOOL_WIDTH, width - TOOL_MARGIN * 2);
        int doneWidth = 45;
        toolsButton = addRenderableWidget(new PinkUi.Action(0, 0, toolbarWidth - doneWidth - HANDLE_WIDTH - TOOL_GAP, TOOL_HEIGHT,
            "HUD Tools", false, () -> setToolsOpen(!toolsOpen)).filled().selected(() -> toolsOpen));
        doneButton = addRenderableWidget(new PinkUi.Action(0, 0, doneWidth, TOOL_HEIGHT,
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
        positionToolbar(TOOL_MARGIN + (int)Math.round(lastToolbarPosition.x() * toolbarTravelX()),
            TOOL_MARGIN + (int)Math.round(lastToolbarPosition.y() * toolbarTravelY()));
        setToolsOpen(false);
    }

    private PinkUi.Action addTool(String title, Runnable callback) {
        var item = addRenderableWidget(new PinkUi.Action(0, 0, toolbarWidth, MENU_ROW - 2, title, false, () -> {
            setToolsOpen(false);
            callback.run();
        }).leftAligned().filled());
        toolItems.add(item);
        return item;
    }

    private int toolbarTravelX() { return Math.max(0, width - toolbarWidth - 2 * TOOL_MARGIN); }
    private int toolbarTravelY() { return Math.max(0, height - TOOL_HEIGHT - 2 * TOOL_MARGIN); }

    private void positionToolbar(int x, int y) {
        toolbarX = Math.clamp(x, TOOL_MARGIN, TOOL_MARGIN + toolbarTravelX());
        toolbarY = Math.clamp(y, TOOL_MARGIN, TOOL_MARGIN + toolbarTravelY());
        toolsButton.setX(toolbarX + HANDLE_WIDTH);
        toolsButton.setY(toolbarY);
        doneButton.setX(toolbarX + toolbarWidth - doneButton.getWidth());
        doneButton.setY(toolbarY);

        int above = toolbarY - TOOL_MARGIN - MENU_GAP;
        int below = height - toolbarY - TOOL_HEIGHT - TOOL_MARGIN - MENU_GAP;
        boolean opensAbove = below < MENU_ROW * toolItems.size() && above > below;
        int row = Math.clamp((opensAbove ? above : below) / toolItems.size(), 3, MENU_ROW);
        int firstY = opensAbove ? toolbarY - MENU_GAP - row * toolItems.size() : toolbarY + TOOL_HEIGHT + MENU_GAP;
        for (int i = 0; i < toolItems.size(); i++) {
            var item = toolItems.get(i);
            item.setX(toolbarX);
            item.setY(firstY + i * row);
            item.setHeight(row - 2);
        }
    }

    private boolean toolbarHandleAt(double x, double y) {
        return x >= toolbarX && x < toolbarX + HANDLE_WIDTH && y >= toolbarY && y < toolbarY + TOOL_HEIGHT;
    }

    private void moveToolbar(double x, double y) {
        positionToolbar((int)Math.round(x - toolbarGrab.x()), (int)Math.round(y - toolbarGrab.y()));
        lastToolbarPosition = new ToolbarPosition((double)(toolbarX - TOOL_MARGIN) / Math.max(1, toolbarTravelX()),
            (double)(toolbarY - TOOL_MARGIN) / Math.max(1, toolbarTravelY()));
    }

    private void setToolsOpen(boolean open) {
        toolsOpen = open;
        for (var item : toolItems) {
            item.visible = open;
            item.active = open;
        }
        if (!open && toolItems.contains(getFocused())) setFocused(null);
    }

    @Override public boolean previewsModuleList() { return moduleSupport != null; }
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
        if (anchor != null || selecting) return;
        g.nextStratum();
        PinkUi.outline(g, toolbarX - 4, toolbarY - 4, toolbarWidth + 8, TOOL_HEIGHT + 8, 8, PinkUi.BORDER, PinkUi.PANEL);
        boolean handleHovered = toolbarHandleAt(x, y);
        int gripColor = handleHovered || toolbarGrab != null ? PinkUi.TEXT : PinkUi.MUTED;
        for (int row = 0; row < 3; row++) {
            int top = toolbarY + (TOOL_HEIGHT - 10) / 2 + row * 4;
            g.fill(toolbarX + 4, top, toolbarX + 6, top + 2, gripColor);
            g.fill(toolbarX + 9, top, toolbarX + 11, top + 2, gripColor);
        }
        if (toolsOpen) {
            var last = toolItems.getLast();
            int menuTop = toolItems.getFirst().getY() - 5;
            PinkUi.outline(g, toolbarX - 4, menuTop, toolbarWidth + 8, last.getBottom() + 5 - menuTop, 8, PinkUi.BORDER, PinkUi.PANEL);
        }
        g.nextStratum();
        super.extractRenderState(g,x,y,d);
        if (toolbarGrab == null && !handleHovered && overlappingPress==null && getChildAt(x, y).isEmpty()) {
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
        if (e.button() == ClientInput.MOUSE_LEFT && toolbarHandleAt(e.x(), e.y())) {
            setToolsOpen(false);
            toolbarGrab = new ToolbarPosition(e.x() - toolbarX, e.y() - toolbarY);
            return true;
        }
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
        if (e.button() == ClientInput.MOUSE_LEFT && toolbarGrab != null) {
            moveToolbar(e.x(), e.y());
            return true;
        }
        return (e.button()==ClientInput.MOUSE_LEFT && continueGesture(e.x(),e.y())) || super.mouseDragged(e,dx,dy);
    }

    @Override public void mouseMoved(double x,double y) {
        if (toolbarGrab != null) {
            moveToolbar(x, y);
            return;
        }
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
        int minX=Integer.MIN_VALUE,maxX=Integer.MAX_VALUE,minY=Integer.MIN_VALUE,maxY=Integer.MAX_VALUE;
        for (var b:origins.values()) {
            minX=Math.max(minX,HudViewport.minDelta(b.x(),width,b.width()));
            minY=Math.max(minY,HudViewport.minDelta(b.y(),height,b.height()));
            maxX=Math.min(maxX,HudViewport.maxDelta(b.x(),width,b.width()));
            maxY=Math.min(maxY,HudViewport.maxDelta(b.y(),height,b.height()));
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
        if (e.button() == ClientInput.MOUSE_LEFT && toolbarGrab != null) {
            moveToolbar(e.x(), e.y());
            toolbarGrab = null;
            return true;
        }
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
        public boolean enabled() { return hasPreview() || HudLayout.options(element).visible(); }
        public float scale() { return HudLayout.options(element).scale(); }
        public boolean hasPreview() {
            return element==Element.MINING_PROFIT || element==Element.PAPER_DOLL || PerformanceHud.isMetric(element);
        }
        public void draw(GuiGraphicsExtractor g) {
            var position=bounds(width,height);
            if (PerformanceHud.isMetric(element)) PerformanceHud.drawPreview(g,element,position.x(),position.y());
            else if (element==Element.PAPER_DOLL) PaperDollHud.drawPreview(g,position.x(),position.y());
            else ProfitTrackerHud.drawPreview(g,position.x(),position.y());
        }
        private Bounds base(int width,int height) {
            if (PerformanceHud.isMetric(element)) return PerformanceHud.previewBounds(element,width,height);
            if (element==Element.PAPER_DOLL) return PaperDollHud.previewBounds(width,height);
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
            return new Bounds(HudViewport.position(b.x(),o.x(),o.scale(),width,w),
                HudViewport.position(b.y(),o.y(),o.scale(),height,h),w,h);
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
