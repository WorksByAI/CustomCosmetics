// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import com.customcosmetics.config.ConfigManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.util.Util;

final class GameplayToggleToast implements Toast {
    private static final int MARGIN = 6;
    private static final int PADDING = 10;
    private static final int HEIGHT = 30;
    private static final int DISPLAY_MS = 1100;
    private static final int ENTER_MS = 140;

    private final String module;
    private final int width;
    private final UiMotion reveal = new UiMotion(0);
    private boolean enabled;
    private boolean refreshed = true;
    private long showUntil;
    private Visibility visibility = Visibility.SHOW;

    private GameplayToggleToast(Font font, String module, boolean enabled) {
        this.module = module;
        this.enabled = enabled;
        width = Math.clamp(font.width(module) + PADDING * 2, 108, 216);
    }

    static void show(Minecraft client, String module, boolean enabled) {
        if (!ConfigManager.gameplayToggleNotifications) return;
        var manager = client.gui.toastManager();
        var existing = manager.getToast(GameplayToggleToast.class, module);
        if (existing == null) {
            manager.addToast(new GameplayToggleToast(client.font, module, enabled));
        } else {
            existing.enabled = enabled;
            existing.refreshed = true;
        }
    }

    @Override public Object getToken() { return module; }
    @Override public Visibility getWantedVisibility() { return visibility; }
    @Override public int width() { return width; }
    @Override public int height() { return HEIGHT; }

    @Override
    public float xPos(int screenWidth, float visiblePortion) {
        return screenWidth - cardWidth(screenWidth) - MARGIN;
    }

    @Override
    public float yPos(int firstSlot) {
        return -Toast.super.yPos(firstSlot) - HEIGHT - MARGIN;
    }

    @Override
    public void update(ToastManager manager, long visibleTime) {
        if (!ConfigManager.gameplayToggleNotifications) {
            visibility = Visibility.HIDE;
            return;
        }
        long now = Util.getMillis();
        if (refreshed) {
            long hold = Math.max(1, Math.round(DISPLAY_MS * manager.getNotificationDisplayTimeMultiplier()));
            showUntil = now + hold + (ConfigManager.uiAnimationsEnabled ? ENTER_MS : 0);
            refreshed = false;
        }
        visibility = now < showUntil ? Visibility.SHOW : Visibility.HIDE;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, Font font, long visibleTime) {
        if (!ConfigManager.gameplayToggleNotifications) return;
        int cardWidth = cardWidth(graphics.guiWidth());
        if (cardWidth <= PADDING * 2) return;
        float amount = reveal.value(visibility == Visibility.SHOW ? 1 : 0, ConfigManager.uiAnimationsEnabled);
        if (amount <= .02f) return;
        int y = graphics.guiHeight();
        var palette = UiTheme.palette();
        int backgroundOpacity = "light".equals(ConfigManager.uiThemeMode) ? 168 : 146;
        int offset = Math.round((1 - amount) * 14);
        PinkUi.outline(graphics, offset, y, cardWidth, HEIGHT, 7,
            PinkUi.alpha(palette.border(), Math.round(104 * amount)),
            PinkUi.alpha(palette.surface(), Math.round(backgroundOpacity * amount)));
        PinkUi.rounded(graphics, offset + 4, y + 7, 2, HEIGHT - 14, 1,
            PinkUi.alpha(palette.accent(), Math.round(240 * amount)));
        PinkUi.text(graphics, font, module, offset + PADDING, y + 5,
            PinkUi.alpha(palette.text(), Math.round(255 * amount)), cardWidth - PADDING * 2);
        PinkUi.text(graphics, font, enabled ? "Enabled" : "Disabled", offset + PADDING, y + 17,
            PinkUi.alpha(enabled ? PinkUi.mix(palette.text(), palette.accent(), .3) : palette.muted(),
                Math.round(255 * amount)), cardWidth - PADDING * 2);
    }

    private int cardWidth(int screenWidth) {
        return Math.min(width, screenWidth - MARGIN * 2);
    }
}
