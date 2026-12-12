// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import com.customcosmetics.compatibility.ClientInput;
import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.features.shortcuts.CsbKeybinds;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

final class KeyboardOverviewScreen extends ThemedScreen {
    private static final int MAX_VISIBLE = 3;
    private static final int CONFLICT = 0xFFE46C6C;
    private static final boolean SEPARATE_SCANCODES = Arrays.stream(InputConstants.Type.values())
        .anyMatch(type -> type.name().equals("SCANCODE"));
    private final Screen parent;
    private final List<Cell> keyboard = new ArrayList<>();
    private final Map<InputConstants.Key, List<KeyMapping>> bindings = new HashMap<>();
    private List<KeyMapping> csbBindings = List.of();
    private Set<KeyMapping> debugShortcuts = Set.of();
    private Cell selected;
    private KeyMapping recording;
    private OptionDropdown assign;
    private int page;
    private int x, y, panelWidth, panelHeight, boardX, boardY, detailsY;
    private float unit;

    KeyboardOverviewScreen(Screen parent) {
        super(Component.literal("Keyboard & Mouse"));
        this.parent = parent;
    }

    @Override protected void init() {
        font = UiFonts.get(minecraft.font);
        panelWidth = Math.min(920, width - 12);
        unit = Math.min(34, (panelWidth - 24) / 25.8f);
        panelHeight = Math.round(7 * unit) + 129;
        if (panelHeight > height - 8) {
            unit = Math.max(3, (height - 137) / 7f);
            panelHeight = Math.round(7 * unit) + 129;
        }
        x = (width - panelWidth) / 2;
        y = Math.max(4, (height - panelHeight) / 2);
        boardX = (width - Math.round(25.8f * unit)) / 2;
        boardY = y + 35;
        detailsY = boardY + Math.round(unit * 7) + 8;
        if (keyboard.isEmpty()) createLayout();
        csbBindings = CsbKeybinds.allMappings();
        var debugKeys = new LinkedHashSet<>(Arrays.asList(minecraft.options.debugKeys));
        debugKeys.remove(minecraft.options.keyDebugModifier);
        debugKeys.remove(minecraft.options.keyDebugOverlay);
        debugShortcuts = Set.copyOf(debugKeys);
        bindings.clear();
        var mappings = new LinkedHashSet<>(Arrays.asList(minecraft.options.keyMappings));
        mappings.addAll(csbBindings);
        for (KeyMapping mapping : mappings) {
            var key = KeyMappingHelper.getBoundKeyOf(mapping);
            if (!key.equals(InputConstants.UNKNOWN)) bindings.computeIfAbsent(key, ignored -> new ArrayList<>()).add(mapping);
        }

        List<KeyMapping> current = actions(selected);
        assign = null;
        if (selected != null && recording == null) {
            List<KeyMapping> available = mappings.stream().filter(mapping -> !current.contains(mapping))
                .sorted(java.util.Comparator.comparing(KeyboardOverviewScreen::actionName, String.CASE_INSENSITIVE_ORDER))
                .toList();
            int menuWidth = Math.min(234, (panelWidth - 96) / 2);
            assign = new OptionDropdown(x + panelWidth - 79 - menuWidth, detailsY + 5, menuWidth, "Assign Action",
                id -> rebind(available.get(Integer.parseInt(id)), selected.key()));
            assign.preferAvailableSpace();
            assign.setOptions(java.util.stream.IntStream.range(0, available.size()).mapToObj(i -> {
                KeyMapping mapping = available.get(i);
                String oldKey = mapping.isUnbound() ? "" : " · " + mapping.getTranslatedKeyMessage().getString();
                return new OptionDropdown.Option(Integer.toString(i), bindingName(mapping) + oldKey);
            }).toList());
            addRenderableWidget(assign);
        }
        page = Math.min(page, Math.max(0, (current.size() - 1) / MAX_VISIBLE));
        int start = page * MAX_VISIBLE;
        for (int i = start; i < Math.min(start + MAX_VISIBLE, current.size()); i++) {
            KeyMapping mapping = current.get(i);
            int rowY = detailsY + 30 + (i - start) * 18;
            var edit = new PinkUi.Action(x + panelWidth - 134, rowY, 62, 17, "Rebind", false, () -> {
                recording = mapping;
                rebuildWidgets();
            });
            var clear = new PinkUi.Action(x + panelWidth - 67, rowY, 55, 17, "Clear", false,
                () -> rebind(mapping, InputConstants.UNKNOWN));
            edit.active = clear.active = recording == null;
            addRenderableWidget(edit);
            addRenderableWidget(clear);
        }
        if (current.size() > MAX_VISIBLE) {
            var prev = new PinkUi.Action(x + panelWidth - 71, detailsY + 8, 24, 17, "‹", false,
                () -> { page--; rebuildWidgets(); });
            var next = new PinkUi.Action(x + panelWidth - 42, detailsY + 8, 24, 17, "›", false,
                () -> { page++; rebuildWidgets(); });
            prev.active = recording == null && page > 0;
            next.active = recording == null && start + MAX_VISIBLE < current.size();
            addRenderableWidget(prev);
            addRenderableWidget(next);
        }
        var done = new PinkUi.Action(x + panelWidth - 65, y + 8, 53, 20, "Done", false, this::onClose);
        done.active = recording == null;
        addRenderableWidget(done);
    }

    private void createLayout() {
        row(0, 0, key("escape", "Esc"), gap(.55f), key("f1", "F1"), key("f2", "F2"), key("f3", "F3"), key("f4", "F4"),
            gap(.35f), key("f5", "F5"), key("f6", "F6"), key("f7", "F7"), key("f8", "F8"),
            gap(.35f), key("f9", "F9"), key("f10", "F10"), key("f11", "F11"), key("f12", "F12"));
        row(0, 1.35f, letters("`1234567890-="), key("backspace", "Back", 2));
        row(0, 2.35f, key("tab", "Tab", 1.5f), letters("QWERTYUIOP[]"), key("backslash", "\\", 1.5f));
        row(0, 3.35f, key("caps.lock", "Caps", 1.75f), letters("ASDFGHJKL;'"), key("enter", "Enter", 2.25f));
        row(0, 4.35f, key("left.shift", "Shift", 2.25f), letters("ZXCVBNM,./"), key("right.shift", "Shift", 2.75f));
        row(0, 5.35f, key("left.control", "Ctrl", 1.25f), key("left.win", "Super", 1.25f), key("left.alt", "Alt", 1.25f),
            key("space", "Space", 6.25f), key("right.alt", "Alt", 1.25f), key("right.win", "Super", 1.25f), key("menu", "Menu", 1.25f), key("right.control", "Ctrl", 1.25f));
        row(15.4f, 0, key("print.screen", "PS"), key("scroll.lock", "SL"), key("pause", "Pse"));
        row(15.4f, 1.35f, key("insert", "Ins"), key("home", "Hm"), key("page.up", "Pg↑"));
        row(15.4f, 2.35f, key("delete", "Del"), key("end", "End"), key("page.down", "Pg↓"));
        row(16.4f, 4.35f, key("up", "↑"));
        row(15.4f, 5.35f, key("left", "←"), key("down", "↓"), key("right", "→"));
        row(18.75f, 1.35f, key("num.lock", "NL"), key("keypad.divide", "/"), key("keypad.multiply", "×"), key("keypad.subtract", "-"));
        row(18.75f, 2.35f, key("keypad.7", "7"), key("keypad.8", "8"), key("keypad.9", "9"));
        row(18.75f, 3.35f, key("keypad.4", "4"), key("keypad.5", "5"), key("keypad.6", "6"));
        row(18.75f, 4.35f, key("keypad.1", "1"), key("keypad.2", "2"), key("keypad.3", "3"));
        row(18.75f, 5.35f, key("keypad.0", "0", 2), key("keypad.period", "."));
        addCell(21.75f, 2.35f, key("keypad.add", "+"), 2);
        addCell(21.75f, 4.35f, key("keypad.enter", "↵"), 2);
        List<String> mouse = List.of("left", "right", "middle", "4", "5", "6", "7", "8");
        for (int i = 0; i < mouse.size(); i++) {
            int column = i % 2;
            float row = 1.35f + (i / 2);
            addCell(23.15f + column * 1.3f, row,
                new KeySpec(InputConstants.getKey("key.mouse." + mouse.get(i)), "M" + (i + 1), 1.3f), 1);
        }
    }

    private static KeySpec key(String name, String label) { return key(name, label, 1); }

    private static KeySpec key(String name, String label, float width) {
        if (name.equals("keypad.period") && SEPARATE_SCANCODES) name = "keypad.decimal";
        return new KeySpec(InputConstants.getKey("key.keyboard." + name), label, width);
    }

    private static KeySpec gap(float width) { return new KeySpec(null, "", width); }

    private static KeySpec[] letters(String values) {
        return values.chars().mapToObj(code -> {
            String name = switch (code) {
                case 0x60 -> "grave.accent";
                case '-' -> "minus";
                case '=' -> "equal";
                case '[' -> "left.bracket";
                case ']' -> "right.bracket";
                case ';' -> "semicolon";
                case '\'' -> "apostrophe";
                case ',' -> "comma";
                case '.' -> "period";
                case '/' -> "slash";
                default -> Character.toString(Character.toLowerCase(code));
            };
            var key = InputConstants.getKey("key.keyboard." + name);
            String display = key.getDisplayName().getString();
            String label = display.codePointCount(0, display.length()) == 1 ? display : Character.toString(code);
            return new KeySpec(key, label.toUpperCase(Locale.ROOT), 1);
        }).toArray(KeySpec[]::new);
    }

    private void row(float left, float top, KeySpec... specs) {
        for (KeySpec spec : specs) {
            if (spec.key() != null) addCell(left, top, spec, 1);
            left += spec.width();
        }
    }

    private void row(float left, float top, KeySpec first, KeySpec[] middle, KeySpec... last) {
        row(left, top, first);
        row(left + first.width(), top, middle);
        row(left + first.width() + middle.length, top, last);
    }

    private void row(float left, float top, KeySpec[] first, KeySpec last) {
        row(left, top, first);
        row(left + first.length, top, last);
    }

    private void addCell(float left, float top, KeySpec spec, float height) {
        var key = spec.key();
        var scan = SEPARATE_SCANCODES && key.getType() != InputConstants.Type.MOUSE ? LegacyScancodes.of(key) : null;
        keyboard.add(new Cell(left, top, spec.width(), height, key, scan, spec.label()));
    }

    private static class LegacyScancodes {
        static InputConstants.Key of(InputConstants.Key key) {
            int scancode = org.lwjgl.glfw.GLFW.glfwGetKeyScancode(key.getValue());
            return scancode < 0 ? null : InputConstants.getKey("scancode." + scancode);
        }
    }

    private List<KeyMapping> actions(Cell cell) {
        if (cell == null) return List.of();
        List<KeyMapping> primary = bindings.getOrDefault(cell.key(), List.of());
        if (cell.scancode() == null) return primary;
        List<KeyMapping> scan = bindings.get(cell.scancode());
        if (scan == null) return primary;
        var combined = new ArrayList<>(primary);
        combined.addAll(scan);
        return combined;
    }

    private int left(Cell c) { return boardX + Math.round(c.x() * unit); }
    private int top(Cell c) { return boardY + Math.round(c.y() * unit); }
    private int right(Cell c) { return boardX + Math.round((c.x() + c.width()) * unit) - 2; }
    private int bottom(Cell c) { return boardY + Math.round((c.y() + c.height()) * unit) - 2; }

    private Cell cellAt(double mx, double my) {
        for (Cell cell : keyboard) {
            if (mx >= left(cell) && mx < right(cell) && my >= top(cell) && my < bottom(cell)) return cell;
        }
        return null;
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        ClickGuiChrome.drawPanel(g, x, y, panelWidth, panelHeight, 9);
        UiFonts.drawTitle(g, getTitle().getString(), x + 12, y + 12, PinkUi.TEXT, panelWidth - 85);
        Cell hover = cellAt(mouseX, mouseY);
        for (Cell cell : keyboard) {
            List<KeyMapping> actions = actions(cell);
            boolean used = !actions.isEmpty() || cell.reserved() != null;
            int color = conflicts(cell, actions) ? CONFLICT : used ? PinkUi.PINK : PinkUi.MUTED;
            int fillAlpha = cell == hover || cell == selected ? 115 : used ? 75 : 32;
            int borderAlpha = cell == hover || cell == selected ? 255 : used ? 185 : 80;
            int w = right(cell) - left(cell), h = bottom(cell) - top(cell);
            PinkUi.outline(g, left(cell), top(cell), w, h, 4,
                (color & 0xFFFFFF) | borderAlpha << 24, (color & 0xFFFFFF) | fillAlpha << 24);
            int labelWidth = font.width(cell.label());
            if (labelWidth <= w - 2 && h >= 8) {
                g.text(font, cell.label(), left(cell) + (w - labelWidth) / 2, top(cell) + (h - 8) / 2, PinkUi.TEXT, false);
            }
        }
        if (unit >= 13) {
            PinkUi.uiText(g, font, "Mouse", boardX + Math.round(23.15f * unit), boardY + 3,
                PinkUi.MUTED, Math.round(2.6f * unit));
        }
        String status = hover == null ? UiText.tr("Select a key to inspect or change its bindings.") : describe(hover);
        int legendY = detailsY - 13;
        legend(g, "In use", x + 12, legendY, PinkUi.PINK);
        legend(g, "Conflict", x + 76, legendY, CONFLICT);
        legend(g, "Free", x + 143, legendY, PinkUi.MUTED);
        PinkUi.text(g, font, status, x + 195, legendY, PinkUi.TEXT, panelWidth - 206);
        if (recording != null) {
            PinkUi.uiText(g, font, "Press a key or mouse button…", x + 12, detailsY + 12, PinkUi.PINK, panelWidth - 24);
        } else if (selected != null) {
            int width = assign == null ? panelWidth - 105 : assign.getX() - x - 22;
            PinkUi.text(g, font, describe(selected), x + 12, detailsY + 12, PinkUi.TEXT, width);
        }
        var current = actions(selected);
        int start = page * MAX_VISIBLE;
        for (int i = start; i < Math.min(start + MAX_VISIBLE, current.size()); i++) {
            PinkUi.text(g, font, bindingName(current.get(i)), x + 12, detailsY + 35 + (i - start) * 18, PinkUi.TEXT, panelWidth - 151);
        }
        super.extractRenderState(g, mouseX, mouseY, delta);
        if (assign != null) assign.drawMenu(g, mouseX, mouseY, y + 32, y + panelHeight - 4);
    }

    private String describe(Cell cell) {
        var names = new ArrayList<String>();
        if (cell.reserved() != null) names.add(UiText.tr(cell.reserved()));
        actions(cell).forEach(mapping -> names.add(bindingName(mapping)));
        return cell.key().getDisplayName().getString() + " · "
            + (names.isEmpty() ? UiText.tr("Unassigned") : String.join(" / ", names));
    }

    private boolean conflicts(Cell cell, List<KeyMapping> actions) {
        int direct = cell.reserved() == null ? 0 : 1;
        int debug = 0;
        boolean remappedDebug = false;
        for (KeyMapping mapping : actions) {
            if (debugShortcuts.contains(mapping)) {
                // Keeping a default shortcut that shares a key with another default is intentional.
                debug++;
                remappedDebug |= !KeyMappingHelper.getBoundKeyOf(mapping).equals(mapping.getDefaultKey());
            } else if (mapping != minecraft.options.keyDebugModifier || !actions.contains(minecraft.options.keyDebugOverlay)) {
                direct++;
            }
        }
        return direct > 1 || remappedDebug && debug > 1;
    }

    private String bindingName(KeyMapping mapping) {
        String name = actionName(mapping);
        return debugShortcuts.contains(mapping) && !minecraft.options.keyDebugModifier.isUnbound()
            ? minecraft.options.keyDebugModifier.getTranslatedKeyMessage().getString() + " + " + name : name;
    }

    private void legend(GuiGraphicsExtractor g, String label, int x, int y, int color) {
        PinkUi.rounded(g, x, y + 2, 6, 6, 3, color);
        PinkUi.uiText(g, font, label, x + 10, y, PinkUi.TEXT, 50);
    }

    private static String actionName(KeyMapping mapping) {
        return Component.translatable(mapping.getName()).getString();
    }

    private void rebind(KeyMapping mapping, InputConstants.Key key) {
        if (csbBindings.contains(mapping)) {
            CsbKeybinds.bind(mapping, key);
        } else {
            mapping.setDown(false);
            while (mapping.consumeClick()) { }
            mapping.setKey(key);
            KeyMapping.resetMapping();
            minecraft.options.save();
        }
        recording = null;
        rebuildWidgets();
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (recording != null) {
            rebind(recording, InputConstants.Type.MOUSE.getOrCreate(event.button()));
            return true;
        }
        if (assign != null && assign.menuClick(event)) return true;
        if (event.button() == ClientInput.MOUSE_LEFT) {
            Cell clicked = cellAt(event.x(), event.y());
            if (clicked != null) {
                selected = clicked;
                page = 0;
                rebuildWidgets();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (recording == null) return (assign != null && assign.menuKey(event)) || super.keyPressed(event);
        if (event.key() == ClientInput.ESCAPE) {
            recording = null;
            rebuildWidgets();
        } else {
            var key = InputConstants.getKey(event);
            if (!key.equals(InputConstants.UNKNOWN)) rebind(recording, key);
        }
        return true;
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        return (assign != null && assign.menuScroll(x, y, vertical)) || super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { ClientUiAccess.setScreen(minecraft, parent); }

    private record KeySpec(InputConstants.Key key, String label, float width) {}
    private record Cell(float x, float y, float width, float height, InputConstants.Key key, InputConstants.Key scancode, String label) {
        String reserved() { return key.getName().equals("key.keyboard.escape") ? "Game Menu" : null; }
    }
}
