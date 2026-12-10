// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import com.customcosmetics.compatibility.ClientInput;
import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.gameplay.AddonSettings;
import com.customcosmetics.features.gameplay.CheatingAddon;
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

public final class AddonSettingsScreen extends ThemedScreen {
    private final Screen parent;
    private final List<AddonSettings.Category> categories;
    private final Runnable save;
    private final List<Row> rows = new ArrayList<>();
    private StudioLayout layout;
    private int category, contentX, contentWidth, top, bottom, scroll, heightUsed, grab = -1;
    private boolean dirty;
    private KeyMapping capture;

    private record Row(int y, int x, int width, int height, String label, AbstractWidget widget) {}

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
        categories.get(category).entries().forEach(entry -> addEntry(entry,0));
        updateScroll(scroll);
    }

    @SuppressWarnings("unchecked")
    private void addEntry(AddonSettings.Entry<?> entry, int indent) {
        int x = contentX + indent;
        int available = contentWidth - indent;
        int right = x + available;
        int y = top + heightUsed;
        String label = entry.label.getString();
        int valueWidth = Math.min(160,available/2);
        AbstractWidget widget = null;
        int rowHeight = 25;
        switch (entry.kind) {
            case NOTE -> rowHeight = 20;
            case GROUP -> {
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
            case INTEGER, LONG -> {
                if (entry.min < 0 || entry.max > 100_000) {
                    widget = field(right-valueWidth,y,valueWidth,label,entry.text().getString(),text -> {
                        try {
                            long value=Long.parseLong(text);
                            if (value>=entry.min && value<=entry.max) updateNumber(entry,value);
                        } catch (NumberFormatException ignored) { }
                    });
                    available -= valueWidth + 6;
                } else {
                    widget = new Slider(x,y,available,label,((Number)entry.value).longValue(),entry.min,entry.max,1,
                        value -> updateNumber(entry,Math.round(value))).showValue(value -> entry.text().getString());
                    label = "";
                    rowHeight = 34;
                }
            }
            case DECIMAL_TENTHS -> {
                var decimal = (AddonSettings.Entry<Double>) entry;
                double min = entry.min / 10.0, max = entry.max / 10.0;
                int fieldWidth = Math.min(58, available / 3);
                int fieldX = right - fieldWidth;
                var input = new Field(font, fieldX, y + 5, fieldWidth, label, 21);
                input.setMaxLength(4);
                input.setFilter(text -> text.matches("[0-9]{0,2}([.,][0-9]?)?"));
                input.setValue(decimalText(decimal.value));
                var slider = new Slider(x, y, available - fieldWidth - 8, label, decimal.value, min, max, 0.1, actual -> {
                    double rounded = Math.round(actual * 10) / 10.0;
                    if (rounded != decimal.value) update(decimal, rounded);
                    if (!input.isFocused()) input.setValue(decimalText(rounded));
                }).showValue(AddonSettingsScreen::decimalText);
                input.setResponder(text -> {
                    try {
                        double value = Double.parseDouble(text.replace(',', '.'));
                        if (value >= min && value <= max && value != decimal.value) {
                            update(decimal, value);
                            slider.setActual(value);
                        }
                    } catch (NumberFormatException ignored) { }
                });
                addWidget(input);
                rows.add(new Row(y + 5, fieldX, fieldWidth, 21, "", input));
                widget = slider;
                label = "";
                rowHeight = 34;
            }
            case TEXT -> {
                var text = (AddonSettings.Entry<String>)entry;
                widget = field(right-valueWidth,y,valueWidth,label,text.value,value -> update(text,value));
                available -= valueWidth + 6;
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
                widget = new Action(right-valueWidth,y,valueWidth,22,key.getTranslatedKeyMessage().getString(),false,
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
        heightUsed += rowHeight;
        if (entry.kind == AddonSettings.Kind.GROUP && entry.expanded) {
            entry.children.forEach(child -> addEntry(child,indent+9));
        }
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
        ClickGuiChrome.draw(g,layout.x(),layout.y(),layout.width(),layout.height(),layout.sidebarWidth(),false);
        int titleX = layout.x() + 12, titleY = layout.y() + 19;
        UiFonts.drawTitle(g,getTitle().getString(),titleX,titleY,TEXT,layout.sidebarWidth()-20);
        UiFonts.drawTitle(g,categories.get(category).label.getString(),contentX,titleY,TEXT,contentWidth-23);
        super.extractRenderState(g,mx,my,delta);
        g.nextStratum();
        g.enableScissor(contentX,top,contentX+contentWidth+8,bottom);
        for (var row : rows) {
            int y = row.y()-scroll;
            if (y + row.height() <= top || y >= bottom) continue;
            if (!row.label().isEmpty()) text(g,font,row.label(),row.x()+2,y+6,row.widget()==null ? MUTED : TEXT,row.width()-4);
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
        capture.setKey(key);
        capture=null;
        KeyMapping.resetMapping();
        minecraft.options.save();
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
