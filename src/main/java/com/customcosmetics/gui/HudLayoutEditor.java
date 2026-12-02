// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import com.customcosmetics.compatibility.ClientInput;
import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.hud.HudLayout;
import com.customcosmetics.features.hud.HudLayout.Element;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;

final class HudLayoutEditor extends ThemedScreen {
    private static final Element[] ELEMENTS = Element.values();
    private final Screen parent;
    private Drag drag;

    private record Handle(int x, int y, int baseX, int baseY, int width, int height) {
        boolean contains(double mouseX, double mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    private record Drag(Element element, double grabX, double grabY) {}

    HudLayoutEditor(Screen parent) {
        super(UiText.component("Edit HUD Positions"));
        this.parent = parent;
    }

    @Override protected void init() {
        drag = null;
        addRenderableWidget(new PinkUi.Action(8, height - 30, 86, 22, "Done", true, this::onClose));
        addRenderableWidget(new PinkUi.Action(8, height - 56, 86, 22, "5 px Grid", false, () -> {
            ConfigManager.hudLayoutGrid = !ConfigManager.hudLayoutGrid;
            ConfigManager.requestSave();
        }).selected(() -> ConfigManager.hudLayoutGrid));
    }

    @Override public void extractBackground(GuiGraphicsExtractor graphics, int x, int y, float delta) {
        if (minecraft.level == null) super.extractBackground(graphics, x, y, delta);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int x, int y, float delta) {
        if (ConfigManager.hudLayoutGrid) HudGrid.draw(graphics);
        graphics.nextStratum();
        Element active = drag == null ? hit(x, y) : drag.element();
        for (Element element : ELEMENTS) {
            if (element != active && visible(element)) drawHandle(graphics, element, false);
        }
        if (active != null) drawHandle(graphics, active, true);
        graphics.nextStratum();
        super.extractRenderState(graphics, x, y, delta);
    }

    private void drawHandle(GuiGraphicsExtractor graphics, Element element, boolean active) {
        Handle h = handle(element);
        String label = UiText.tr(element.label);
        if (active) label += String.format(java.util.Locale.ROOT, "  %.2f×", HudLayout.options(element).scale());
        PinkUi.outline(graphics, h.x(), h.y(), h.width(), h.height(), 3, active ? PinkUi.PINK : 0xAAA9B7CE,
            active ? 0xD5222937 : 0x8A222937);
        PinkUi.text(graphics, font, label, h.x() + 4, h.y() + (h.height() - font.lineHeight) / 2,
            0xFFF4F7FC, h.width() - 8);
    }

    private static boolean visible(Element element) {
        var options = HudLayout.options(element);
        return options.visible() && options.opacity() > 0;
    }

    private Element hit(double x, double y) {
        for (int i = ELEMENTS.length - 1; i >= 0; i--) {
            Element element = ELEMENTS[i];
            if (visible(element) && handle(element).contains(x, y)) return element;
        }
        return null;
    }

    private Handle handle(Element element) {
        var options = HudLayout.options(element);
        int w = Math.min(width, Math.max(58, font.width(UiText.tr(element.label) + "  3.00×") + 12));
        int h = font.lineHeight + 9;
        int middle = width / 2 - w / 2, right = width - w - 6;
        // An element without live content still gets a handle near its normal HUD anchor.
        int x = switch (element) {
            case DEBUG, TOOLTIP -> 6;
            case EFFECTS, SCOREBOARD, SUBTITLES, TOAST -> right;
            default -> middle;
        };
        int y = switch (element) {
            case DEBUG, EFFECTS -> 6;
            case BOSS_BAR -> 12;
            case TAB -> 36;
            case TOAST -> 42;
            case TITLE -> height / 2 - 38;
            case SCOREBOARD, CROSSHAIR -> height / 2 - h / 2;
            case TOOLTIP -> height / 2 + 24;
            case ACTION_BAR -> height - 75;
            case ITEM_NAME -> height - 53;
            case HOTBAR, SUBTITLES -> height - 25;
        };
        // Scale applies about the origin in the live HUD. Keep off-screen handles
        // reachable at the edge so the user can bring them back into view.
        int baseX = Math.round(x * options.scale()), baseY = Math.round(y * options.scale());
        return new Handle(Math.clamp(Math.round(baseX + options.x()), 0, Math.max(0, width - w)),
            Math.clamp(Math.round(baseY + options.y()), 0, Math.max(0, height - h)), baseX, baseY, w, h);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        if (event.button() != ClientInput.MOUSE_LEFT) return false;
        Element element = hit(event.x(), event.y());
        if (element == null) return false;
        Handle h = handle(element);
        drag = new Drag(element, event.x() - h.x(), event.y() - h.y());
        return true;
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (drag == null || event.button() != ClientInput.MOUSE_LEFT) return super.mouseDragged(event, dx, dy);
        Handle h = handle(drag.element());
        var options = HudLayout.options(drag.element());
        float x = offset(event.x() - drag.grabX(), h.baseX(), width - h.width());
        float y = offset(event.y() - drag.grabY(), h.baseY(), height - h.height());
        HudLayout.set(drag.element(), new HudLayout.Options(options.visible(), options.scale(), options.opacity(), x, y));
        return true;
    }

    private static float offset(double position, int base, int limit) {
        double delta = position - base;
        if (ConfigManager.hudLayoutGrid) delta = HudGrid.snap(delta);
        return (float) Math.clamp(delta, -base, Math.max(0, limit) - base);
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (drag == null || event.button() != ClientInput.MOUSE_LEFT) return super.mouseReleased(event);
        drag = null;
        ConfigManager.requestSave();
        return true;
    }

    @Override public void onClose() {
        ClientUiAccess.setScreen(minecraft, parent);
    }

    @Override public void removed() {
        ConfigManager.requestSave();
    }

    @Override public boolean isPauseScreen() {
        return false;
    }
}
