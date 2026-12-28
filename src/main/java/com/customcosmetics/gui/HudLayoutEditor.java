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
import net.minecraft.client.gui.GuiGraphicsExtractor;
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
    private static final int TOOL_HEIGHT = 48;
    private static final int TOOL_WIDTH = 278;
    private static final int TOOL_MARGIN = 9;
    private static final int HANDLE_WIDTH = 15;
    private static final int ROW = 22;
    private static final int GAP = 10;
    private record ToolbarPosition(double x, double y) {}
    private static ToolbarPosition lastToolbarPosition = new ToolbarPosition(0, .75);
    private PinkUi.Action generalButton, moduleButton, gridButton, doneButton, pickerButton;
    private PinkUi.Action minusButton, plusButton, visibilityButton, resetButton;
    private PinkUi.Action previousPage, nextPage, nextButton, styleButton;
    private final List<PinkUi.Action> rows = new ArrayList<>();
    private boolean pickerOpen;
    private int toolbarX, toolbarY, toolbarWidth, menuTop, menuHeight, page, pageSize;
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

        modules &= support != null;
        pickerOpen = false;
        toolbarWidth = Math.min(TOOL_WIDTH, width - 2 * TOOL_MARGIN);
        generalButton = action("General", () -> switchMode(false)).selected(() -> !modules);
        moduleButton = action("Modules", () -> switchMode(true)).selected(() -> modules);
        gridButton = action("Snap off", () -> {
            ConfigManager.hudLayoutGrid = !ConfigManager.hudLayoutGrid;
            ConfigManager.requestSave();
            updateDock();
        }).selected(() -> ConfigManager.hudLayoutGrid);
        doneButton = addRenderableWidget(new PinkUi.Action(0, 0, 0, ROW, "Done", true, this::onClose).filled());
        pickerButton = action("Select HUD", () -> setPickerOpen(!pickerOpen)).selected(() -> pickerOpen).rawLabel();
        minusButton = action("−", () -> resizeSelected(-1));
        plusButton = action("+", () -> resizeSelected(1));
        visibilityButton = action("Hide", this::toggleVisibility);
        resetButton = action("Reset", () -> {
            for (var item : selected) {
                item.reset();
                item.save();
            }
            ConfigManager.requestSave();
            updateDock();
        });

        rows.clear();
        for (int i = 0; i < 6; i++) {
            int offset = i;
            rows.add(action("", () -> choose(entryAt(offset))).leftAligned().rawLabel()
                .selected(() -> selected.contains(entryAt(offset))));
        }
        nextButton = action("Next HUD", this::nextHud);
        styleButton = action("Module List Style", () -> {
            if (support != null) ClientUiAccess.setScreen(minecraft, support.styleEditor().apply(this));
        });
        previousPage = action("‹", () -> showPage(page - 1));
        nextPage = action("›", () -> showPage(page + 1));
        positionToolbar(TOOL_MARGIN + (int) Math.round(lastToolbarPosition.x() * toolbarTravelX()),
            TOOL_MARGIN + (int) Math.round(lastToolbarPosition.y() * toolbarTravelY()));
    }

    private PinkUi.Action action(String text, Runnable callback) {
        return addRenderableWidget(new PinkUi.Action(0, 0, 0, ROW, text, false, callback).filled());
    }

    private static void place(PinkUi.Action item, int x, int y, int width, boolean visible) {
        item.setX(x);
        item.setY(y);
        item.setWidth(Math.max(1, width));
        item.active = visible;
        item.visible = visible;
    }

    private static void label(PinkUi.Action item, String text) {
        if (!text.equals(item.getMessage().getString())) item.setMessage(Component.literal(text));
    }

    private int toolbarTravelX() { return Math.max(0, width - toolbarWidth - 2 * TOOL_MARGIN); }
    private int toolbarTravelY() { return Math.max(0, height - TOOL_HEIGHT - 2 * TOOL_MARGIN); }

    private void positionToolbar(int x, int y) {
        toolbarX = Math.clamp(x, TOOL_MARGIN, TOOL_MARGIN + toolbarTravelX());
        toolbarY = Math.clamp(y, TOOL_MARGIN, TOOL_MARGIN + toolbarTravelY());
        int left = toolbarX + HANDLE_WIDTH;
        int right = toolbarX + toolbarWidth;
        int modeWidth = (toolbarWidth - HANDLE_WIDTH - 122) / 2;
        place(generalButton, left, toolbarY, modeWidth, moduleSupport != null);
        place(moduleButton, left + modeWidth, toolbarY, modeWidth, moduleSupport != null);
        place(gridButton, right - 116, toolbarY, 65, true);
        place(doneButton, right - 49, toolbarY, 49, true);
        updateDock();
    }

    private boolean toolbarHandleAt(double x, double y) {
        return x >= toolbarX && x < toolbarX + HANDLE_WIDTH && y >= toolbarY && y < toolbarY + TOOL_HEIGHT;
    }

    private void moveToolbar(double x, double y) {
        positionToolbar((int) Math.round(x - toolbarGrab.x()), (int) Math.round(y - toolbarGrab.y()));
        lastToolbarPosition = new ToolbarPosition((double) (toolbarX - TOOL_MARGIN) / Math.max(1, toolbarTravelX()),
            (double) (toolbarY - TOOL_MARGIN) / Math.max(1, toolbarTravelY()));
    }

    private String name(HudEditTarget target) {
        return UiText.display(target.name(), !(target instanceof LayoutTarget));
    }

    private HudEditTarget single() {
        return selected.size() == 1 ? selected.iterator().next() : null;
    }

    private void switchMode(boolean showModules) {
        if (modules == showModules) return;
        finishHudDrag();
        selected.clear();
        namedSelection = null;
        modules = showModules;
        setPickerOpen(false);
    }

    private void choose(HudEditTarget entry) {
        selected.clear();
        namedSelection = entry;
        if (entry != null) selected.add(entry);
        setPickerOpen(false);
    }

    private void toggleVisibility() {
        if (!(single() instanceof LayoutTarget target)) return;
        var o = HudLayout.options(target.element);
        HudLayout.set(target.element, new HudLayout.Options(!o.visible(), o.scale(), o.opacity(), o.x(), o.y()));
        ConfigManager.requestSave();
        updateDock();
    }

    private void resizeSelected(double step) {
        for (var item : selected) {
            item.scale(step);
            item.save();
        }
        ConfigManager.requestSave();
    }

    private void updateDock() {
        label(gridButton, ConfigManager.hudLayoutGrid ? "Snap on" : "Snap off");
        int y = toolbarY + TOOL_HEIGHT - ROW, right = toolbarX + toolbarWidth;
        boolean editing = !selected.isEmpty();
        var target = single();
        boolean visibility = target instanceof LayoutTarget;
        String text = target != null ? name(target) : editing ? selected.size() + " " + UiText.tr("selected") : UiText.tr("Select HUD");
        int sizeX = right - (visibility ? 174 : 134);
        int pickWidth = editing ? sizeX - toolbarX - 3 : 87;
        place(pickerButton, toolbarX, y, pickWidth, true);
        String suffix = pickerOpen ? "  ▴" : "  ▾";
        if (font.width(text + suffix) > pickWidth - 12) {
            text = font.plainSubstrByWidth(text, Math.max(0, pickWidth - font.width(suffix + "…") - 12)) + "…";
        }
        pickerButton.displayAs(text + suffix);
        place(minusButton, sizeX, y, 23, editing);
        place(plusButton, sizeX + 60, y, 23, editing);
        place(visibilityButton, right - 90, y, 43, visibility);
        if (visibility) label(visibilityButton, target.enabled() ? "Hide" : "Show");
        place(resetButton, right - 47, y, 47, editing);
        if (!pickerOpen) {
            for (var item : rows) place(item, 0, 0, 1, false);
            for (var item : List.of(previousPage, nextPage, nextButton, styleButton)) place(item, 0, 0, 1, false);
        }
    }

    private HudEditTarget entryAt(int row) {
        int i = page * pageSize + row;
        return i < targets().size() ? targets().get(i) : null;
    }

    private void setPickerOpen(boolean open) {
        pickerOpen = open;
        updateDock();
        if (open) {
            int above = toolbarY - TOOL_MARGIN - GAP;
            int below = height - toolbarY - TOOL_HEIGHT - TOOL_MARGIN - GAP;
            int capacity = Math.clamp(Math.max(above, below) / ROW - 1, 1, rows.size());
            // Balance short last pages and omit empty rows for a small group.
            int count = Math.max(1, targets().size());
            pageSize = Math.ceilDiv(count, Math.ceilDiv(count, capacity));
            menuHeight = (pageSize + 1) * ROW;
            menuTop = above > below ? toolbarY - GAP - menuHeight : toolbarY + TOOL_HEIGHT + GAP;
            showPage(single() == null ? 0 : Math.max(0, targets().indexOf(single())) / pageSize);
        } else if (getFocused() instanceof PinkUi.Action action && !action.visible) {
            setFocused(null);
        }
    }

    private void showPage(int number) {
        int last = Math.max(0, (targets().size() - 1) / pageSize);
        page = Math.clamp(number, 0, last);
        for (int i = 0; i < rows.size(); i++) {
            var item = rows.get(i);
            var target = entryAt(i);
            place(item, toolbarX, menuTop + i * ROW, toolbarWidth, i < pageSize && target != null);
            if (item.visible) {
                boolean enabled = target.enabled();
                boolean layout = target instanceof LayoutTarget;
                String state = enabled ? "" : "  ·  " + UiText.tr(layout ? "Hidden" : "Module off");
                label(item, name(target) + state);
                item.active = enabled || layout;
            }
        }
        int y = menuTop + menuHeight - ROW, right = toolbarX + toolbarWidth;
        place(nextButton, toolbarX, y, 75, true);
        place(styleButton, toolbarX + 75, y, toolbarWidth - 152, moduleSupport != null && modules);
        place(previousPage, right - 74, y, 22, last > 0);
        place(nextPage, right - 22, y, 22, last > 0);
        previousPage.active = page > 0;
        nextPage.active = page < last;
    }

    @Override public boolean previewsModuleList() { return moduleSupport != null; }
    @Override public boolean previewsModuleHuds() { return modules; }
    private List<HudEditTarget> targets() { return modules ? moduleTargets : general; }

    private void nextHud() {
        var available = targets().stream().filter(HudEditTarget::enabled).toList();
        if (available.isEmpty()) return;
        int current = namedSelection == null ? -1 : available.indexOf(namedSelection);
        choose(available.get((current + 1) % available.size()));
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int x, int y, float d) {
        if (minecraft.level == null) super.extractBackground(g, x, y, d);
    }

    private boolean overPicker(double x, double y) {
        return pickerOpen && x >= toolbarX - 4 && x < toolbarX + toolbarWidth + 4
            && y >= menuTop - 4 && y < menuTop + menuHeight + 4;
    }

    private boolean overDock(double x, double y) {
        return overPicker(x, y) || (x >= toolbarX - 4 && x < toolbarX + toolbarWidth + 4
            && y >= toolbarY - 4 && y < toolbarY + TOOL_HEIGHT + 4);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int x, int y, float d) {
        boolean covered = overDock(x, y) || toolbarGrab != null;
        drawPreview(g, covered ? Integer.MIN_VALUE : x, covered ? Integer.MIN_VALUE : y);
        if (anchor != null || selecting) return;
        g.nextStratum();
        PinkUi.outline(g, toolbarX - 4, toolbarY - 4, toolbarWidth + 8, TOOL_HEIGHT + 8, 8, PinkUi.BORDER, PinkUi.PANEL);
        int grip = toolbarHandleAt(x, y) || toolbarGrab != null ? PinkUi.TEXT : PinkUi.MUTED;
        for (int row = 0; row < 3; row++) {
            int top = toolbarY + 6 + row * 4;
            g.fill(toolbarX + 3, top, toolbarX + 5, top + 2, grip);
            g.fill(toolbarX + 8, top, toolbarX + 10, top + 2, grip);
        }
        if (moduleSupport == null) {
            PinkUi.text(g, font, UiText.tr("HUD Manager"), toolbarX + 21, toolbarY + 7, PinkUi.TEXT, toolbarWidth - 142);
        }
        int bottom = toolbarY + TOOL_HEIGHT - 15;
        if (selected.isEmpty()) {
            String hint = UiText.tr("Drag to move · Scroll to resize");
            PinkUi.text(g, font, hint, toolbarX + 93, bottom, PinkUi.MUTED, toolbarWidth - 95);
        } else {
            String value = single() == null ? "×" + selected.size() : Math.round(single().scale() * 100) + "%";
            int center = minusButton.getX() + 42;
            PinkUi.text(g, font, value, center - font.width(value) / 2, bottom, PinkUi.TEXT, 36);
        }
        if (pickerOpen) {
            PinkUi.outline(g, toolbarX - 4, menuTop - 4, toolbarWidth + 8, menuHeight + 8, 8, PinkUi.BORDER, PinkUi.PANEL);
            if (previousPage.visible) {
                String count = (page + 1) + " / " + Math.ceilDiv(targets().size(), pageSize);
                PinkUi.text(g, font, count, previousPage.getX() + 37 - font.width(count) / 2,
                    previousPage.getY() + 7, PinkUi.TEXT, 32);
            }
        }
        g.nextStratum();
        super.extractRenderState(g, x, y, d);
        if (moduleSupport != null) {
            var tab = modules ? moduleButton : generalButton;
            PinkUi.rounded(g, tab.getX() + 9, tab.getBottom() - 2, tab.getWidth() - 18, 2, 1, PinkUi.PINK);
        }
    }

    private void badge(GuiGraphicsExtractor g, HudEditTarget item) {
        var b = bounds(item);
        String text = anchor == null ? name(item) + "  ·  " + Math.round(item.scale() * 100) + "%"
            : b.x() + ", " + b.y();
        int w = Math.min(width - 4, font.width(text) + 12);
        int x = Math.clamp(b.x() + (b.width() - w) / 2, 2, width - w - 2);
        int y = b.y() > 23 ? b.y() - 21 : Math.min(height - 17, b.y() + b.height() + 5);
        PinkUi.rounded(g, x, y, w, 16, 4, 0xE6242932);
        PinkUi.text(g, font, text, x + 6, y + 4, 0xFFF6F8FC, w - 12);
    }

    void drawPreview(GuiGraphicsExtractor g,int x,int y) {
        if (ConfigManager.hudLayoutGrid && anchor != null) HudGrid.draw(g);
        g.nextStratum();
        HudEditTarget hovered = anchor == null ? hit(x,y) : anchor;
        // Prefer the focused HUD or a real preview over coincident placeholders. A
        // covered element remains selectable by name without moving anything else.
        var stack = new ArrayList<HudEditTarget>();
        var boxes = new ArrayList<Bounds>();
        HudEditTarget active = hovered != null ? hovered : single();
        if (active != null && active.enabled()) {
            stack.add(active);
            boxes.add(bounds(active));
        }
        var available = targets();
        for (int pass = 0; pass < 2; pass++) {
            for (int i = available.size() - 1; i >= 0; i--) {
                var entry = available.get(i);
                if (entry == active || entry.hasPreview() != (pass == 0) || !entry.enabled()) continue;
                var box = bounds(entry);
                if (overlaps(box, boxes)) continue;
                stack.add(entry);
                boxes.add(box);
            }
        }
        for (int i = stack.size() - 1; i >= 0; i--) {
            var entry = stack.get(i);
            if (entry.hasPreview()) entry.draw(g);
            else drawHandle(g, entry, boxes.get(i), entry == hovered || selected.contains(entry));
        }
        for (var entry : selected) if (entry.enabled()) outline(g,bounds(entry));
        if (hovered!=null && !selected.contains(hovered)) outline(g,bounds(hovered));
        if (hovered != null && (anchor != null || hovered.hasPreview()) && !selecting) badge(g, hovered);
        if (selecting) {
            int l=(int)Math.min(startX,pointerX), t=(int)Math.min(startY,pointerY);
            int r=(int)Math.max(startX,pointerX), b=(int)Math.max(startY,pointerY);
            if (r>l && b>t) PinkUi.outline(g,l,t,r-l,b-t,0,PinkUi.PINK,0x337E9BCF);
        }
    }
    private static boolean overlaps(Bounds b, List<Bounds> boxes) {
        for (var a : boxes) {
            int w = Math.min(a.x() + a.width(), b.x() + b.width()) - Math.max(a.x(), b.x());
            int h = Math.min(a.y() + a.height(), b.y() + b.height()) - Math.max(a.y(), b.y());
            if (w > 0 && h > 0 && w * h * 3 > Math.min(a.width() * a.height(), b.width() * b.height())) return true;
        }
        return false;
    }

    private void drawHandle(GuiGraphicsExtractor g, HudEditTarget entry, Bounds b, boolean highlighted) {
        if (highlighted) PinkUi.outline(g, b.x(), b.y(), b.width(), b.height(), 4, PinkUi.PINK, 0xDB222937);
        else PinkUi.rounded(g, b.x(), b.y(), b.width(), b.height(), 4, 0x9E222937);
        PinkUi.text(g,font,name(entry),b.x()+4,b.y()+4,0xFFF4F7FC,b.width()-8);
    }
    private void outline(GuiGraphicsExtractor g,Bounds b) {
        PinkUi.outline(g,b.x()-2,b.y()-2,b.width()+4,b.height()+4,0,PinkUi.PINK,0);
    }
    private Bounds bounds(HudEditTarget entry) { return entry.bounds(width,height); }
    private HudEditTarget hit(double x,double y) {
        if (namedSelection != null && namedSelection.enabled() && bounds(namedSelection).hit(x,y)) return namedSelection;
        var targets = targets();
        for (int pass = 0; pass < 2; pass++) {
            for (int i = targets.size() - 1; i >= 0; i--) {
                var entry = targets.get(i);
                if (entry.hasPreview() == (pass == 0) && entry.enabled() && bounds(entry).hit(x,y)) return entry;
            }
        }
        return null;
    }
    @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (pickerOpen && event.key() == ClientInput.ESCAPE) {
            setPickerOpen(false);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
        if (e.button() == ClientInput.MOUSE_LEFT && toolbarHandleAt(e.x(), e.y())) {
            setPickerOpen(false);
            toolbarGrab = new ToolbarPosition(e.x() - toolbarX, e.y() - toolbarY);
            return true;
        }
        if (overPicker(e.x(), e.y())) {
            super.mouseClicked(e, twice);
            return true;
        }
        if (pickerOpen && !pickerButton.isMouseOver(e.x(), e.y())) setPickerOpen(false);
        if (e.button() == ClientInput.MOUSE_LEFT && overDock(e.x(), e.y())) {
            // A click acts on the dock; a drag can still pick up a HUD underneath it.
            if (hit(e.x(), e.y()) != null) {
                overlappingPress = e;
                overlappingDoubleClick = twice;
            } else {
                super.mouseClicked(e, twice);
            }
            return true;
        }
        return super.mouseClicked(e, twice) || beginHudDrag(e);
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
        if (additive && selected.remove(entry)) { namedSelection=null; updateDock(); return true; }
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
        if (overPicker(x, y)) {
            showPage(page - (int) Math.signum(vertical));
            return true;
        }
        if (overDock(x, y)) return true;
        return scaleHudAt(x,y,vertical) || super.mouseScrolled(x,y,horizontal,vertical);
    }
    boolean scaleHudAt(double x,double y,double vertical) {
        var entry=anchor==null ? hit(x,y) : anchor;
        if (entry==null || vertical==0) return false;
        if (!selected.contains(entry)) choose(entry);
        resizeSelected(vertical);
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
            updateDock();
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
        updateDock();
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
        public boolean enabled() { return HudLayout.options(element).visible(); }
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
