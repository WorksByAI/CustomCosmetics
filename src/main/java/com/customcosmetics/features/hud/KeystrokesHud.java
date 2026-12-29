// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.gui.UiFonts;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.locale.Language;

import static com.customcosmetics.features.hud.HudLayout.Element.PERFORMANCE_KEYSTROKES;
import static com.customcosmetics.features.hud.PerformanceChroma.*;
import static com.customcosmetics.features.hud.PerformanceHudText.argb;

/** A compact keyboard, two physical mouse buttons and the player's jump binding. */
final class KeystrokesHud {
    private static final int KEY = 22, GAP = 2, STEP = KEY + GAP, BAR = 13;
    static final int WIDTH = 3 * KEY + 2 * GAP;
    private static final int MOUSE = (WIDTH - GAP) / 2;
    private static final KeyLabel UP = new KeyLabel(), DOWN = new KeyLabel(), LEFT = new KeyLabel(),
        RIGHT = new KeyLabel(), JUMP = new KeyLabel();
    private static final String[] COUNTS = new String[101];
    static {
        for (int n = 0; n < COUNTS.length; n++) COUNTS[n] = n + " CPS";
    }

    private KeystrokesHud() {}

    private static final class KeyLabel {
        private String binding, label;
        private Language language;

        String text(KeyMapping key) {
            String current = key.saveString();
            if (!current.equals(binding) || language != Language.getInstance()) {
                binding = current;
                language = Language.getInstance();
                label = key.isUnbound() ? "—" : key.getTranslatedKeyMessage().getString().toUpperCase(Locale.ROOT);
            }
            return label;
        }
    }

    static int height(boolean movement, boolean mouse, boolean jump) {
        return Math.max(0, (movement ? STEP * 2 : 0) + (mouse ? STEP : 0) + (jump ? BAR + GAP : 0) - GAP);
    }

    static HudEditTarget.Bounds bounds(int screenHeight) {
        int h = height(ConfigManager.performanceKeystrokesMovement, ConfigManager.performanceKeystrokesMouse,
            ConfigManager.performanceKeystrokesJump);
        // Stay above the editor toolbar and the chat input. Hiding rows keeps the top tile fixed.
        int top = Math.round((screenHeight - height(true, true, true)) * .40f);
        return new HudEditTarget.Bounds(6, Math.max(6, top), WIDTH, h);
    }

    static void drawLive(GuiGraphicsExtractor g, boolean focused, boolean lmb, boolean rmb, int left, int right) {
        var o = HudLayout.options(PERFORMANCE_KEYSTROKES);
        if (!o.visible() || o.opacity() <= 0) return;
        var box = bounds(g.guiHeight());
        if (box.height() == 0) return;
        int x = HudViewport.position(box.x(), o.x(), o.scale(), g.guiWidth(), Math.round(box.width() * o.scale()));
        int y = HudViewport.position(box.y(), o.y(), o.scale(), g.guiHeight(), Math.round(box.height() * o.scale()));
        draw(g, x, y, o.scale(), o.opacity(), false, focused, lmb, rmb, left, right);
    }

    static void drawPreview(GuiGraphicsExtractor g, int x, int y, float scale, float opacity) {
        draw(g, x, y, scale, opacity, true, false, true, false, 8, 3);
    }

    private static void draw(GuiGraphicsExtractor g, int x, int y, float scale, float opacity, boolean preview,
                             boolean focused, boolean lmb, boolean rmb, int left, int right) {
        var mc = Minecraft.getInstance();
        var keys = mc.options;
        var font = ConfigManager.performanceKeystrokesFollowClickGuiFont ? UiFonts.get(mc.font) : mc.font;
        var pose = g.pose();
        pose.pushMatrix();
        try {
            pose.translate(x, y).scale(scale, scale);
            int row = 0;
            if (ConfigManager.performanceKeystrokesMovement) {
                tile(g, font, STEP, 0, KEY, KEY, UP.text(keys.keyUp), preview || focused && keys.keyUp.isDown(), -1, opacity);
                tile(g, font, 0, STEP, KEY, KEY, LEFT.text(keys.keyLeft), focused && keys.keyLeft.isDown(), -1, opacity);
                tile(g, font, STEP, STEP, KEY, KEY, DOWN.text(keys.keyDown), focused && keys.keyDown.isDown(), -1, opacity);
                tile(g, font, 2 * STEP, STEP, KEY, KEY, RIGHT.text(keys.keyRight), focused && keys.keyRight.isDown(), -1, opacity);
                row += 2 * STEP;
            }
            if (ConfigManager.performanceKeystrokesMouse) {
                boolean cps = ConfigManager.performanceKeystrokesShowCps;
                tile(g, font, 0, row, MOUSE, KEY, "LMB", lmb, cps ? left : -1, opacity);
                tile(g, font, MOUSE + GAP, row, MOUSE, KEY, "RMB", rmb, cps ? right : -1, opacity);
                row += STEP;
            }
            if (ConfigManager.performanceKeystrokesJump) {
                String jump = "key.keyboard.space".equals(keys.keyJump.saveString()) ? null : JUMP.text(keys.keyJump);
                tile(g, font, 0, row, WIDTH, BAR, jump, focused && keys.keyJump.isDown(), -1, opacity);
            }
        } finally {
            pose.popMatrix();
        }
    }

    private static void tile(GuiGraphicsExtractor g, Font font, int x, int y, int w, int h, String label,
                             boolean pressed, int count, float opacity) {
        int background = pressed ? PRESSED_BACKGROUND.rgb(PERFORMANCE_KEYSTROKES, ConfigManager.performanceKeystrokesPressedColor)
            : BACKGROUND.rgb(PERFORMANCE_KEYSTROKES, ConfigManager.performanceKeystrokesBackgroundColor);
        int text = pressed ? PRESSED_TEXT.rgb(PERFORMANCE_KEYSTROKES, ConfigManager.performanceKeystrokesPressedTextColor)
            : TEXT.rgb(PERFORMANCE_KEYSTROKES, ConfigManager.performanceKeystrokesTextColor);
        int bg = argb(background, pressed ? ConfigManager.performanceKeystrokesPressedOpacity
            : ConfigManager.performanceKeystrokesBackgroundOpacity, opacity);
        int fg = argb(text, ConfigManager.performanceKeystrokesTextOpacity, opacity);
        var border = PerformanceBorder.get(PERFORMANCE_KEYSTROKES);
        border.draw(g, PERFORMANCE_KEYSTROKES, x, y, w, h, bg, opacity);
        if ((fg >>> 24) == 0) return;
        if (label == null) {
            g.fill(x + w / 4, y + h / 2 - 1, x + w - w / 4, y + h / 2 + 1, fg);
            return;
        }
        boolean shadow = ConfigManager.performanceKeystrokesShadow && !pressed;
        int inset = border.inset();
        int maxWidth = w - 2 * Math.max(2, inset + 1);
        int labelY = count < 0 ? h / 2 : 7;
        int maxHeight = textHeight(h, labelY, count < 0 ? h - 3 : 9, inset);
        centered(g, font, label, x + w / 2, y + labelY, maxWidth, maxHeight, fg, shadow);
        if (count >= 0) {
            String cps = count < COUNTS.length ? COUNTS[count] : count + " CPS";
            int countY = 16;
            centered(g, font, cps, x + w / 2, y + countY, maxWidth, textHeight(h, countY, 7, inset), fg, shadow);
        }
    }

    // Preserve the original row centers and reserve space for the text shadow at the nearer edge.
    static int textHeight(int tileHeight, int centerY, int limit, int inset) {
        return Math.min(limit, 2 * (Math.min(centerY, tileHeight - centerY) - inset) - 1);
    }

    private static void centered(GuiGraphicsExtractor g, Font font, String label, int x, int y,
                                 int maxWidth, int maxHeight, int color, boolean shadow) {
        int w = font.width(label), h = UiFonts.lineHeight(font);
        if (w <= 0 || h <= 0) return;
        float scale = Math.min(1f, Math.min((float) maxWidth / w, (float) maxHeight / h));
        if (scale == 1f) {
            g.text(font, label, x - w / 2, y - h / 2, color, shadow);
            return;
        }
        var pose = g.pose();
        pose.pushMatrix();
        try {
            pose.translate(x - scale * w / 2, y - scale * h / 2).scale(scale, scale);
            g.text(font, label, 0, 0, color, shadow);
        } finally {
            pose.popMatrix();
        }
    }
}
