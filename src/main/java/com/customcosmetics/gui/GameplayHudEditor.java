// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import com.customcosmetics.compatibility.ClientInput;
import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.gameplay.EnabledModulesHud;
import com.customcosmetics.features.gameplay.GameplayFeatures;
import com.customcosmetics.features.gameplay.GameplayModule;
import com.customcosmetics.features.gameplay.DungeonIntegration;
import com.customcosmetics.features.gameplay.dungeonapi.DungeonMenu;
import java.util.BitSet;
import java.util.Locale;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public final class GameplayHudEditor extends ThemedScreen implements DungeonMenu.HollowsPreview {
    private final Screen parent;
    private static final int HOLLOWS_MAP = 3;
    private static final int HUD_COUNT = 4;
    private DungeonMenu dungeonMenu;
    private DungeonMenu.HollowsHud hollowsHud;
    private final BitSet selected = new BitSet(HUD_COUNT);
    private final int[] originX = new int[HUD_COUNT], originY = new int[HUD_COUNT];
    private int dragAnchor = -1;
    private boolean selecting;
    private boolean additiveSelection;
    private double startX, startY, pointerX, pointerY;

    GameplayHudEditor(Screen parent) {
        super(Component.literal("HUD Editor"));
        this.parent = parent;
    }

    @Override public boolean previewsHollowsMap() { return hollowsHud != null && hollowsHud.enabled(); }

    @Override protected void init() {
        dungeonMenu = DungeonIntegration.menu();
        hollowsHud = dungeonMenu == null ? null : dungeonMenu.hollowsHud();
        addRenderableWidget(new PinkUi.Action(width / 2 - 128, 8, 160, 22, "Module List Style", false, () -> ClientUiAccess.setScreen(minecraft, new CheatingConfigScreen(this, true))));
        var grid = addRenderableWidget(new PinkUi.Action(width / 2 + 38, 8, 90, 22, "5 px Grid", false, () -> {
            ConfigManager.hudLayoutGrid = !ConfigManager.hudLayoutGrid;
            ConfigManager.requestSave();
        }).selected(() -> ConfigManager.hudLayoutGrid));
        grid.setTooltip(Tooltip.create(Component.literal("Drag on empty space to select HUDs. Shift-click adds or removes a HUD.")));
        addRenderableWidget(new PinkUi.Action(width / 2 - 80, height - 32, 76, 22, "Reset", false, () -> {
            ConfigManager.f7HudX = .02f;
            ConfigManager.f7HudY = .08f;
            ConfigManager.trevorHudX = .02f;
            ConfigManager.trevorHudY = .26f;
            ConfigManager.enabledModulesX = .8f; ConfigManager.enabledModulesY = .05f; ConfigManager.enabledModulesScale = 1;
            ConfigManager.gameplayHudScales = new float[0];
            if (hollowsHud != null) {
                hollowsHud.reset();
                dungeonMenu.save();
            }
            ConfigManager.requestSave();
        }));
        addRenderableWidget(new PinkUi.Action(width / 2 + 4, height - 32, 76, 22, "Done", true, this::onClose));
    }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int x, int y, float delta) {
        drawPreview(graphics, x, y);
        super.extractRenderState(graphics, x, y, delta);
    }

    void drawPreview(GuiGraphicsExtractor graphics, int x, int y) {
        if (ConfigManager.hudLayoutGrid) {
            HudGrid.draw(graphics);
            graphics.nextStratum();
        }
        if (previewsHollowsMap()) {
            hollowsHud.drawPreview(graphics);
            graphics.nextStratum();
        }
        GameplayFeatures.drawHud(graphics, true);
        for (int id = selected.nextSetBit(0); id >= 0; id = selected.nextSetBit(id + 1)) {
            if (hudEnabled(id)) {
                PinkUi.outline(graphics, hudX(id) - 2, hudY(id) - 2, hudWidth(id) + 4, hudHeight(id) + 4, 0, PinkUi.PINK, 0);
            }
        }
        if (selecting) {
            int left = (int) Math.min(startX, pointerX), top = (int) Math.min(startY, pointerY);
            int right = (int) Math.max(startX, pointerX), bottom = (int) Math.max(startY, pointerY);
            if (right > left && bottom > top) {
                PinkUi.outline(graphics, left, top, right - left, bottom - top, 0, PinkUi.PINK, 0x337E9BCF);
            }
        }
        int hovered = dragAnchor >= 0 && hudEnabled(dragAnchor) ? dragAnchor : hudAt(x, y);
        if (hovered >= 0) drawHoverLabel(graphics, hovered);
    }

    @Override public void extractBackground(GuiGraphicsExtractor graphics, int x, int y, float delta) {
        if (minecraft.level == null) super.extractBackground(graphics, x, y, delta);
    }

    private void drawHoverLabel(GuiGraphicsExtractor graphics, int hovered) {
        String name = UiText.tr(switch (hovered) {
            case 0 -> GameplayModule.F7_TIMER.label;
            case 1 -> GameplayModule.TREVOR_HELPER.label;
            case HOLLOWS_MAP -> "Crystal Hollows Map";
            default -> EnabledModulesHud.TITLE;
        });
        float scale = switch (hovered) {
            case HOLLOWS_MAP -> hollowsHud.scale();
            case 2 -> EnabledModulesHud.scale();
            default -> GameplayFeatures.hudScale(hovered);
        };
        String label = String.format(Locale.ROOT, "%s  %.1f×", name, scale);
        int left = hudX(hovered), top = hudY(hovered), previewWidth = hudWidth(hovered), previewHeight = hudHeight(hovered);
        int screenWidth = graphics.guiWidth(), screenHeight = graphics.guiHeight();
        int labelWidth = Math.min(screenWidth - 4, font.width(label) + 12);
        int labelHeight = font.lineHeight + 7;
        int labelX = Math.clamp(left + (previewWidth - labelWidth) / 2, 2, Math.max(2, screenWidth - labelWidth - 2));
        int labelY = top - labelHeight - 5;
        if (labelY < 2) labelY = Math.min(screenHeight - labelHeight - 2, top + previewHeight + 5);
        PinkUi.outline(graphics, left - 2, top - 2, previewWidth + 4, previewHeight + 4, 0, PinkUi.PINK, 0);
        PinkUi.outline(graphics, labelX, labelY, labelWidth, labelHeight, 4, PinkUi.BORDER, PinkUi.PANEL);
        PinkUi.text(graphics, font, label, labelX + 6, labelY + 4, PinkUi.TEXT, labelWidth - 12);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return super.mouseClicked(event, doubleClick) || beginHudDrag(event);
    }

    boolean beginHudDrag(MouseButtonEvent event) {
        if (event.button() != ClientInput.MOUSE_LEFT) return false;
        startX = pointerX = event.x();
        startY = pointerY = event.y();
        int hit = hudAt(startX, startY);
        boolean additive = event.hasShiftDown();
        if (hit < 0) {
            if (!additive) selected.clear();
            selecting = true;
            additiveSelection = additive;
            return true;
        }
        if (additive && selected.get(hit)) {
            selected.clear(hit);
            return true;
        }
        if (!additive && !selected.get(hit)) selected.clear();
        selected.set(hit);
        dragAnchor = hit;
        for (int id = 0; id < HUD_COUNT; id++) {
            if (!hudEnabled(id)) selected.clear(id);
            if (selected.get(id)) {
                originX[id] = hudX(id);
                originY[id] = hudY(id);
            }
        }
        return true;
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        return scaleHudAt(x, y, vertical) || super.mouseScrolled(x, y, horizontal, vertical);
    }

    boolean scaleHudAt(double x, double y, double vertical) {
        if (vertical == 0) return false;
        int id = dragAnchor >= 0 && hudEnabled(dragAnchor) ? dragAnchor : hudAt(x, y);
        if (id == HOLLOWS_MAP) {
            hollowsHud.setScale(Math.clamp(Math.round((hollowsHud.scale() + Math.signum(vertical) * .1) * 10) / 10f, .3f, 5f));
            dungeonMenu.save();
            return true;
        }
        if (id == 2) {
            ConfigManager.enabledModulesScale = Math.clamp(Math.round((EnabledModulesHud.scale() + Math.signum(vertical) * .1) * 10) / 10f, .2f, 5f);
            ConfigManager.requestSave();
            return true;
        }
        if (id < 0) return false;
        GameplayFeatures.scaleHud(id, vertical);
        return true;
    }

    private int hudAt(double x, double y) {
        // Keep smaller HUDs selectable when they overlap the map preview.
        for (int id = HOLLOWS_MAP - 1; id >= 0; id--) {
            if (hudEnabled(id) && contains(id, x, y)) return id;
        }
        return hudEnabled(HOLLOWS_MAP) && contains(HOLLOWS_MAP, x, y) ? HOLLOWS_MAP : -1;
    }

    private boolean contains(int id, double x, double y) {
        int left = hudX(id), top = hudY(id);
        return x >= left - 2 && x < left + hudWidth(id) + 2 && y >= top - 2 && y < top + hudHeight(id) + 2;
    }
    private boolean hudEnabled(int id) {
        return id == HOLLOWS_MAP ? previewsHollowsMap() : GameplayFeatures.hudEnabled(id);
    }

    private int viewportWidth() { return minecraft.getWindow().getGuiScaledWidth(); }
    private int viewportHeight() { return minecraft.getWindow().getGuiScaledHeight(); }
    private DungeonMenu.HudBounds mapBounds() { return hollowsHud.bounds(viewportWidth(), viewportHeight()); }
    private int hudX(int id) {
        return switch (id) {
            case HOLLOWS_MAP -> mapBounds().x();
            case 2 -> EnabledModulesHud.x(viewportWidth());
            default -> GameplayFeatures.hudX(id,viewportWidth());
        };
    }
    private int hudY(int id) {
        return switch (id) {
            case HOLLOWS_MAP -> mapBounds().y();
            case 2 -> EnabledModulesHud.y(viewportHeight());
            default -> GameplayFeatures.hudY(id,viewportHeight());
        };
    }
    private int hudWidth(int id) {
        return switch (id) {
            case HOLLOWS_MAP -> mapBounds().size();
            case 2 -> EnabledModulesHud.width();
            default -> (int) Math.ceil(previewFont().width(GameplayFeatures.hudPreview(id)) * GameplayFeatures.hudScale(id));
        };
    }
    private int hudHeight(int id) {
        return switch (id) {
            case HOLLOWS_MAP -> mapBounds().size();
            case 2 -> EnabledModulesHud.height();
            default -> (int) Math.ceil(previewFont().lineHeight * GameplayFeatures.hudScale(id));
        };
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return dragHud(event) || super.mouseDragged(event, dx, dy);
    }

    boolean dragHud(MouseButtonEvent event) {
        if (event.button() != ClientInput.MOUSE_LEFT) return false;
        if (selecting) {
            pointerX = event.x();
            pointerY = event.y();
            return true;
        }
        if (dragAnchor < 0 || !hudEnabled(dragAnchor)) return false;
        int width = viewportWidth(), height = viewportHeight();
        double dx = event.x() - startX, dy = event.y() - startY;
        boolean grid = ConfigManager.hudLayoutGrid;
        if (grid) {
            dx = HudGrid.snap(originX[dragAnchor] + dx) - originX[dragAnchor];
            dy = HudGrid.snap(originY[dragAnchor] + dy) - originY[dragAnchor];
        }
        double minX = -width, maxX = width, minY = -height, maxY = height;
        for (int id = selected.nextSetBit(0); id >= 0; id = selected.nextSetBit(id + 1)) {
            if (!hudEnabled(id)) continue;
            int reservedWidth = id >= 2 ? hudWidth(id) : 100;
            int reservedHeight = id >= 2 ? hudHeight(id) : 22;
            double right = grid || id == HOLLOWS_MAP ? width - reservedWidth : width * .99;
            double bottom = grid || id == HOLLOWS_MAP ? height - reservedHeight : height * .95;
            minX = Math.max(minX, -originX[id]);
            minY = Math.max(minY, -originY[id]);
            maxX = Math.min(maxX, Math.max(originX[id], right) - originX[id]);
            maxY = Math.min(maxY, Math.max(originY[id], bottom) - originY[id]);
        }
        dx = Math.clamp(dx, minX, maxX);
        dy = Math.clamp(dy, minY, maxY);
        for (int id = selected.nextSetBit(0); id >= 0; id = selected.nextSetBit(id + 1)) {
            if (!hudEnabled(id)) continue;
            float x = (float) (originX[id] + dx) / width;
            float y = (float) (originY[id] + dy) / height;
            switch (id) {
                case 0 -> { ConfigManager.f7HudX = x; ConfigManager.f7HudY = y; }
                case 1 -> { ConfigManager.trevorHudX = x; ConfigManager.trevorHudY = y; }
                case 2 -> { ConfigManager.enabledModulesX = x; ConfigManager.enabledModulesY = y; }
                case HOLLOWS_MAP -> hollowsHud.move(x, y);
            }
        }
        return true;
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        return endHudDrag(event) || super.mouseReleased(event);
    }

    boolean endHudDrag(MouseButtonEvent event) {
        if (event.button() != ClientInput.MOUSE_LEFT) return false;
        if (selecting) {
            double left = Math.min(startX, event.x()), right = Math.max(startX, event.x());
            double top = Math.min(startY, event.y()), bottom = Math.max(startY, event.y());
            if (!additiveSelection) selected.clear();
            if (left < right && top < bottom) {
                for (int id = 0; id < HUD_COUNT; id++) {
                    if (!hudEnabled(id)) continue;
                    int x = hudX(id), y = hudY(id);
                    if (x < right && x + hudWidth(id) > left && y < bottom && y + hudHeight(id) > top) selected.set(id);
                }
            }
            selecting = false;
            return true;
        }
        if (dragAnchor < 0) return false;
        finishHudDrag();
        return true;
    }

    void finishHudDrag() {
        selecting = false;
        if (dragAnchor < 0) return;
        dragAnchor = -1;
        if (hollowsHud != null && selected.get(HOLLOWS_MAP)) dungeonMenu.save();
        ConfigManager.requestSave();
    }

    @Override public void removed() {
        finishHudDrag();
        super.removed();
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() {
        finishHudDrag();
        ConfigManager.requestSave();
        ClientUiAccess.setScreen(minecraft, parent);
    }
}
