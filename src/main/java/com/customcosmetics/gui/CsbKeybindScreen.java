// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import com.customcosmetics.compatibility.ClientInput;
import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.features.shortcuts.CsbKeybinds;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

final class CsbKeybindScreen extends ThemedScreen {
    private final Screen parent;
    private final List<KeyMapping> mappings;
    private KeyMapping recording;
    private int x, y, panelWidth, panelHeight;

    CsbKeybindScreen(Screen parent, String title, String... names) {
        super(Component.literal(title));
        this.parent = parent;
        mappings = CsbKeybinds.mappings(names);
    }

    @Override protected void init() {
        font = UiFonts.get(minecraft.font);
        panelWidth = Math.min(390, width - 20);
        panelHeight = 84 + mappings.size() * 32;
        x = (width - panelWidth) / 2;
        y = Math.max(8, (height - panelHeight) / 2);
        int row = y + 36;
        for (var mapping : mappings) {
            String current = mapping.isUnbound() ? UiText.tr("Unassigned") : mapping.getTranslatedKeyMessage().getString();
            String label = recording == mapping ? UiText.tr("Press a key or mouse button…") : current;
            addRenderableWidget(new PinkUi.Action(x + panelWidth - 166, row, 100, 25, label, false, () -> {
                recording = mapping;
                rebuildWidgets();
            }).rawLabel());
            var clear = new PinkUi.Action(x + panelWidth - 62, row, 50, 25, "Clear", false, () -> {
                CsbKeybinds.bind(mapping, InputConstants.UNKNOWN);
                rebuildWidgets();
            });
            clear.active = !mapping.isUnbound() && recording == null;
            addRenderableWidget(clear);
            row += 32;
        }
        addRenderableWidget(new PinkUi.Action(x + panelWidth - 90, y + panelHeight - 35, 78, 24, "Done", false, this::onClose));
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        ClickGuiChrome.drawPanel(g, x, y, panelWidth, panelHeight, 8);
        UiFonts.drawTitle(g, getTitle().getString(), x + 12, y + 12, PinkUi.TEXT, panelWidth - 24);
        int row = y + 36;
        for (var mapping : mappings) {
            PinkUi.text(g, font, Component.translatable(mapping.getName()).getString(), x + 12, row + 8,
                PinkUi.TEXT, panelWidth - 184);
            row += 32;
        }
        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (recording == null) return super.keyPressed(event);
        if (event.key() != ClientInput.ESCAPE) {
            var key = InputConstants.getKey(event);
            if (key.equals(InputConstants.UNKNOWN)) return true;
            CsbKeybinds.bind(recording, key);
        }
        recording = null;
        rebuildWidgets();
        return true;
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (recording == null) return super.mouseClicked(event, doubleClick);
        CsbKeybinds.bind(recording, InputConstants.Type.MOUSE.getOrCreate(event.button()));
        recording = null;
        rebuildWidgets();
        return true;
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { ClientUiAccess.setScreen(minecraft, parent); }
}
