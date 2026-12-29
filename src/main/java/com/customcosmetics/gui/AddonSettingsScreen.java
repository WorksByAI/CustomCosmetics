// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import com.customcosmetics.compatibility.ClientInput;
import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.gameplay.AddonSettings;
import com.customcosmetics.features.gameplay.CheatingAddon;
import com.customcosmetics.features.pack.TextColorOverrides;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static com.customcosmetics.gui.PinkUi.*;

public final class AddonSettingsScreen extends ThemedScreen.English {
    private static final int COLUMN_GAP = 16;
    private static final int MIN_COLUMN_WIDTH = 214;
    private final Screen parent;
    private final List<AddonSettings.Category> categories;
    private final Runnable save;
    private final List<Row> rows = new ArrayList<>();
    private StudioLayout layout;
    private int category, contentX, contentWidth, top, bottom, scroll, heightUsed, grab = -1;
    private boolean dirty;
    private KeyMapping capture;
    private AddonSettings.Entry<?> requestedGroup;

    private record Row(int y, int x, int width, int height, String label, AbstractWidget widget, boolean mutedLabel) {
        Row(int y, int x, int width, int height, String label, AbstractWidget widget) {
            this(y, x, width, height, label, widget, widget == null);
        }
    }

    public static Screen open(Screen parent, CheatingAddon addon) {
        var categories = addon.categories();
        return categories.isEmpty() ? parent : new AddonSettingsScreen(parent,addon.name(),categories,addon::saveSettings);
    }

    AddonSettingsScreen(Screen parent, String title, List<AddonSettings.Category> categories, Runnable save) {
        super(Component.literal(title));
        this.parent = parent;
        this.categories = categories;
        this.save = save;
    }

    void revealGroup(String name) {
        for (int i = 0; i < categories.size(); i++) {
            var candidate = categories.get(i);
            if (candidate.label.getString().equalsIgnoreCase(name)) category = i;
            if (expandGroup(candidate.entries(), name)) {
                category = i;
                return;
            }
        }
    }

    private boolean expandGroup(List<AddonSettings.Entry<?>> entries, String name) {
        for (var entry : entries) {
            if (entry.kind != AddonSettings.Kind.GROUP) continue;
            if (entry.label.getString().equalsIgnoreCase(name)) requestedGroup = entry;
            else if (!expandGroup(entry.children, name)) continue;
            entry.expanded = true;
            return true;
        }
        return false;
    }

    @Override protected void init() {
        layout = StudioLayout.of(width,height,ConfigManager.uiGlassTheme);
        contentX = layout.contentX() + 7;
        contentWidth = Math.max(30,layout.contentWidth() - 22);
        top = layout.y() + 44;
        bottom = layout.y() + layout.height() - 12;
        heightUsed = 0;
        capture = null;
        rows.clear();
        int right = layout.x() + layout.width();
        addRenderableWidget(new Action(right - 34,layout.y() + 12,22,20,"‹",false,this::onClose));
        int step = Math.clamp((bottom - top)/categories.size(),12,25);
        for (int i = 0; i < categories.size(); i++) {
            int index = i;
            String label = categories.get(i).label.getString();
            addRenderableWidget(new Action(layout.x()+8,top+i*step,layout.sidebarWidth()-15,step-2,label,false,() -> {
                category = index;
                scroll = 0;
                rebuildWidgets();
            }).leftAligned().selected(() -> index == category));
        }
        heightUsed = addEntries(categories.get(category).entries(), contentX, contentWidth, 0);
        updateScroll(scroll);
    }

    private int addEntries(List<AddonSettings.Entry<?>> entries, int x, int width, int used) {
        if (width < 2 * MIN_COLUMN_WIDTH + COLUMN_GAP) {
            for (var entry : entries) used = addEntry(entry, x, width, used);
            return used;
        }
        int leftWidth = (width - COLUMN_GAP) / 2;
        int rightWidth = width - COLUMN_GAP - leftWidth;
        int rightX = x + leftWidth + COLUMN_GAP;
        for (int i = 0; i < entries.size();) {
            var entry = entries.get(i++);
            if (entry.fullWidth || i == entries.size() || entries.get(i).fullWidth) {
                used = addEntry(entry, x, width, used);
            } else {
                int left = addEntry(entry, x, leftWidth, used);
                int right = addEntry(entries.get(i++), rightX, rightWidth, used);
                used = Math.max(left, right);
            }
        }
        return used;
    }

    @SuppressWarnings("unchecked")
    private int addEntry(AddonSettings.Entry<?> entry, int x, int available, int used) {
        int right = x + available;
        int y = top + used;
        String label = entry.label.getString();
        int valueWidth = Math.min(160,available/2);
        AbstractWidget widget = null;
        int rowHeight = 25;
        switch (entry.kind) {
            case NOTE -> rowHeight = 20;
            case GROUP -> {
                if (entry == requestedGroup) {
                    scroll = used;
                    requestedGroup = null;
                }
                widget = new Action(x,y,available,22,(entry.expanded ? "▾ " : "› ") + label,false,() -> {
                    entry.expanded = !entry.expanded;
                    rebuildWidgets();
                }).leftAligned();
                label = "";
            }
            case TOGGLE -> {
                var toggle = (AddonSettings.Entry<Boolean>)entry;
                widget = new Toggle(x,y,label,() -> toggle.value,() -> update(toggle,!toggle.value)).rowWidth(available);
                available -= 38;
            }
            case INTEGER, LONG, DECIMAL_TENTHS, DECIMAL_THOUSANDTHS -> {
                boolean precise = entry.kind == AddonSettings.Kind.DECIMAL_THOUSANDTHS;
                boolean decimal = precise || entry.kind == AddonSettings.Kind.DECIMAL_TENTHS;
                if (!decimal && (entry.min < 0 || entry.max > 100_000)) {
                    widget = field(right-valueWidth,y,valueWidth,label,entry.text().getString(),text -> {
                        try {
                            long value = Long.parseLong(text);
                            if (value >= entry.min && value <= entry.max) updateNumber(entry,value);
                        } catch (NumberFormatException ignored) { }
                    });
                    available -= valueWidth + 6;
                } else {
                    double units = precise ? 1000 : decimal ? 10 : 1;
                    double step = 1 / units;
                    var controls = sliderInput(font, x, y, available, label, ((Number)entry.value).doubleValue(),
                        entry.min / units, entry.max / units, step, precise ? value -> String.format(java.util.Locale.ROOT, "%.3f", value)
                            : decimal ? AddonSettingsScreen::decimalText
                            : value -> Long.toString(Math.round(value)), value -> {
                            if (decimal) update((AddonSettings.Entry<Double>)entry, Math.round(value * units) / units);
                            else updateNumber(entry, Math.round(value));
                        }, text -> text.matches(precise ? "[0-9]+([.,][0-9]{0,3})?"
                            : decimal ? "[0-9]{1,2}([.,][0-9]?)?" : "[0-9]+"));
                    var input = controls.field();
                    addWidget(input);
                    rows.add(new Row(y + 5, input.getX(), input.getWidth(), 21, "", input));
                    widget = controls.slider().showValue(value -> entry.text().getString());
                    label = "";
                    rowHeight = 34;
                }
            }
            case TEXT -> {
                var text = (AddonSettings.Entry<String>)entry;
                widget = field(right-valueWidth,y,valueWidth,label,text.value,value -> update(text,value));
                available -= valueWidth + 6;
            }
            case COLOR -> {
                return used + addColor((AddonSettings.Entry<Integer>)entry, x, y, available);
            }
            case ENUM -> {
                Action choice = new Action(right-valueWidth,y,valueWidth,22,entry.text().getString(),false,() -> {
                    entry.cycle();
                    dirty = true;
                    rebuildWidgets();
                });
                widget = choice;
                available -= valueWidth + 6;
            }
            case KEY -> {
                var key = (KeyMapping)entry.value;
                widget = new Action(right-valueWidth,y,valueWidth,22,keyLabel(InputConstants.getKey(key.saveString())),false,
                    () -> capture = key).selected(() -> capture == key);
                available -= valueWidth + 6;
            }
            case ACTION -> {
                widget = new Action(x,y,available,22,label,false,(Runnable)entry.value).leftAligned();
                label = "";
            }
        }
        if (widget != null) {
            if (entry.tooltip.length > 0) widget.setTooltip(Tooltip.create(entry.tooltip[0]));
            addWidget(widget);
        }
        rows.add(new Row(y,x,available,rowHeight,label,widget));
        used += rowHeight;
        if (entry.kind == AddonSettings.Kind.GROUP && entry.expanded) {
            used = addEntries(entry.children, x + 8, available - 16, used);
        }
        return used;
    }

    private int addColor(AddonSettings.Entry<Integer> entry, int x, int y, int width) {
        String label = entry.label.getString();
        int buttonWidth = 36;
        int hexWidth = 76;
        int right = x + width;
        boolean stacked = UiFonts.get(font).width(label) + hexWidth + buttonWidth + 16 > width;
        int controlsY = stacked ? y + 16 : y;
        rows.add(new Row(y, x, stacked ? width : width - hexWidth - buttonWidth - 12, 20, label, null, false));
        var hex = new Field(font, right - hexWidth - buttonWidth - 4, controlsY, hexWidth, label + " HEX", 21);
        hex.setMaxLength(7);
        hex.setValue(TextColorOverrides.hex(entry.value));
        var picker = new ColorPicker(x + 4, controlsY + 27, width - 8, 62, entry.value,
            rgb -> hex.setValue(TextColorOverrides.hex(rgb)));
        hex.setResponder(text -> {
            Integer rgb = text.matches("#?[0-9a-fA-F]{6}") ? TextColorOverrides.parse(text) : null;
            hex.invalid(rgb == null);
            if (rgb == null) return;
            if (rgb != picker.rgb()) picker.setColor(rgb);
            update(entry, rgb);
        });
        var button = new Action(right - buttonWidth, controlsY, buttonWidth, 22, "Color palette", false, () -> {
            entry.expanded = !entry.expanded;
            rebuildWidgets();
        }) {
            @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float dt) {
                super.extractWidgetRenderState(g, mx, my, dt);
                rounded(g, getX() + 6, getY() + 7, 8, 8, 2, 0xFF000000 | entry.value);
            }
        };
        button.displayAs(entry.expanded ? "▴" : "▾");
        button.setTooltip(Tooltip.create(Component.literal("Color palette")));
        addColorWidget(hex);
        addColorWidget(button);
        if (entry.expanded) addColorWidget(picker);
        return controlsY - y + (entry.expanded ? 95 : 25);
    }

    private void addColorWidget(AbstractWidget widget) {
        addWidget(widget);
        rows.add(new Row(widget.getY(), widget.getX(), widget.getWidth(), widget.getHeight(), "", widget));
    }

    private static String decimalText(double value) {
        return String.format(java.util.Locale.ROOT, "%.1f", value);
    }

    private Field field(int x, int y, int width, String label, String initial, Consumer<String> setter) {
        var field = new Field(font,x,y,width,label,21);
        field.setMaxLength(4096);
        field.setValue(initial);
        field.setResponder(setter);
        return field;
    }

    private <T> void update(AddonSettings.Entry<T> entry, T value) {
        entry.update(value);
        dirty = true;
    }

    @SuppressWarnings("unchecked")
    private void updateNumber(AddonSettings.Entry<?> entry, long value) {
        if (entry.kind == AddonSettings.Kind.LONG) update((AddonSettings.Entry<Long>)entry,value);
        else update((AddonSettings.Entry<Integer>)entry,(int)value);
    }

    private int maxScroll() { return Math.max(0,heightUsed - (bottom-top)); }
    private ScrollBarLayout scrollbar() { return ScrollBarLayout.of(top,bottom-top,bottom-top,heightUsed,maxScroll()); }

    private void updateScroll(int offset) {
        scroll = Math.clamp(offset,0,maxScroll());
        for (var row : rows) {
            if (row.widget() == null) continue;
            int y = row.y() - scroll;
            row.widget().setY(y);
            row.widget().visible = y >= top && y + row.widget().getHeight() <= bottom;
            if (!row.widget().visible && getFocused() == row.widget()) setFocused(null);
        }
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta) {
        ClickGuiChrome.drawPanel(g,layout.x(),layout.y(),layout.width(),layout.height(),9);
        int titleX = layout.x() + 12, titleY = layout.y() + 19;
        var titleFont = UiFonts.get(font);
        String title = getTitle().getString();
        float scale = Math.min(1.4f, (layout.sidebarWidth() - 24f) / Math.max(1, titleFont.width(title)));
        g.pose().pushMatrix();
        g.pose().translate(titleX, titleY - 2);
        g.pose().scale(scale, scale);
        text(g, titleFont, title, 0, 0, TEXT, titleFont.width(title) + 1);
        g.pose().popMatrix();
        UiFonts.drawTitle(g,categories.get(category).label.getString(),contentX,titleY,TEXT,contentWidth-23);
        super.extractRenderState(g,mx,my,delta);
        g.nextStratum();
        g.enableScissor(contentX,top,contentX+contentWidth+8,bottom);
        for (var row : rows) {
            int y = row.y()-scroll;
            if (y + row.height() <= top || y >= bottom) continue;
            if (!row.label().isEmpty()) text(g,font,row.label(),row.x()+2,y+6,row.mutedLabel() ? MUTED : TEXT,row.width()-4);
            if (row.widget()!=null && row.widget().visible) row.widget().extractRenderState(g,mx,my,delta);
        }
        if (maxScroll()>0) {
            var bar = scrollbar();
            rounded(g,contentX+contentWidth+4,top,3,bottom-top,1,BORDER);
            rounded(g,contentX+contentWidth+4,bar.thumbStart(scroll),3,bar.thumbLength(),1,PINK);
        }
        g.disableScissor();
    }

    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical) {
        if (x>=contentX && x<contentX+contentWidth+9 && y>=top && y<bottom && vertical!=0 && maxScroll()>0) {
            updateScroll(scroll - (int)Math.signum(vertical)*69);
            return true;
        }
        return super.mouseScrolled(x,y,horizontal,vertical);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event,boolean doubleClick) {
        if (capture!=null && event.button()!=ClientInput.MOUSE_LEFT) {
            finishBinding(InputConstants.Type.MOUSE.getOrCreate(event.button()));
            return true;
        }
        if (event.button()==ClientInput.MOUSE_LEFT && event.x()>=contentX+contentWidth+1
            && event.x()<contentX+contentWidth+10 && event.y()>=top && event.y()<bottom && maxScroll()>0) {
            var bar=scrollbar();
            int thumb=bar.thumbStart(scroll);
            grab=event.y()>=thumb && event.y()<thumb+bar.thumbLength() ? (int)event.y()-thumb : bar.thumbLength()/2;
            updateScroll(bar.offsetAtPointer(event.y(),grab));
            return true;
        }
        return super.mouseClicked(event,doubleClick);
    }

    @Override public boolean mouseDragged(MouseButtonEvent event,double dx,double dy) {
        if (grab>=0) {
            updateScroll(scrollbar().offsetAtPointer(event.y(),grab));
            return true;
        }
        return super.mouseDragged(event,dx,dy);
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (grab>=0) { grab=-1; return true; }
        return super.mouseReleased(event);
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (capture==null) return super.keyPressed(event);
        finishBinding(event.key()==ClientInput.ESCAPE ? InputConstants.UNKNOWN : InputConstants.getKey(event));
        return true;
    }

    private void finishBinding(InputConstants.Key key) {
        com.customcosmetics.features.shortcuts.CsbKeybinds.bind(capture, key);
        capture = null;
        rebuildWidgets();
    }

    @Override public void removed() {
        if (dirty) {
            save.run();
            dirty=false;
        }
        super.removed();
    }

    @Override public void onClose() { ClientUiAccess.setScreen(minecraft,parent); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean keepsHudVisible() { return true; }
}
