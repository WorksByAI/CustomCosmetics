// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import com.customcosmetics.client.ModErrors;
import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.gui.HudLayoutEditor;
import com.customcosmetics.gui.UiFonts;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import static com.customcosmetics.features.hud.HudLayout.Element.PERFORMANCE_FPS;
import static com.customcosmetics.features.hud.HudLayout.Element.PERFORMANCE_PING;
import static com.customcosmetics.features.hud.HudLayout.Element.PERFORMANCE_TPS;

public final class PerformanceHud {
    private static final int X = 6, Y = 6, STEP = 19, PAD = 4;
    private static final long UPDATE_NANOS = 250_000_000L;
    private static final HudLayout.Element[] ELEMENTS = {PERFORMANCE_FPS, PERFORMANCE_TPS, PERFORMANCE_PING};
    private static final PerformanceHudText.Metric[] METRICS = PerformanceHudText.Metric.values();
    private static final Display[] display = new Display[ELEMENTS.length];
    private static Font sampledGameFont, sampledClickGuiFont;
    private static int sampledFontMask;
    private static long sampledRevision;
    private static long sampledAt;
    private static boolean sampled;

    private record Style(String prefix, String suffix, String format, String bracket, int labelColor, int valueColor,
                         int backgroundColor, float textOpacity, float backgroundOpacity, boolean shadow) {}
    private record Display(PerformanceHudText.Line line, Style style, int beforeWidth, int valueWidth, int width, int height) {}

    private PerformanceHud() {}

    public static void init() {
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> reset());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> reset());
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (ConfigManager.performanceTpsEnabled) PerformanceMetrics.onIntegratedTick(server);
        });
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
            Identifier.fromNamespaceAndPath("customcosmetics", "performance_hud"),
            (graphics, ticks) -> {
                var client = Minecraft.getInstance();
                if (client.player != null && !client.gui.hud.isHidden()
                        && !(ClientUiAccess.screen(client) instanceof HudLayoutEditor)
                        && (ConfigManager.performanceFpsEnabled || ConfigManager.performanceTpsEnabled || ConfigManager.performancePingEnabled)) {
                    ModErrors.run(ModErrors.Key.PERFORMANCE_HUD, () -> extract(graphics));
                }
            });
    }

    private static void reset() {
        PerformanceMetrics.reset();
        sampled = false;
        sampledGameFont = sampledClickGuiFont = null;
        java.util.Arrays.fill(display, null);
    }

    public static boolean isMetric(HudLayout.Element element) {
        return element == PERFORMANCE_FPS || element == PERFORMANCE_TPS || element == PERFORMANCE_PING;
    }

    private static int index(HudLayout.Element element) {
        return switch (element) {
            case PERFORMANCE_FPS -> 0;
            case PERFORMANCE_TPS -> 1;
            case PERFORMANCE_PING -> 2;
            default -> throw new IllegalArgumentException("Not a performance HUD element: " + element);
        };
    }

    private static boolean enabled(HudLayout.Element element) {
        return switch (element) {
            case PERFORMANCE_FPS -> ConfigManager.performanceFpsEnabled;
            case PERFORMANCE_TPS -> ConfigManager.performanceTpsEnabled;
            case PERFORMANCE_PING -> ConfigManager.performancePingEnabled;
            default -> false;
        };
    }

    private static Style style(HudLayout.Element element) {
        return switch (element) {
            case PERFORMANCE_FPS -> new Style(ConfigManager.performanceFpsPrefix, ConfigManager.performanceFpsSuffix,
                ConfigManager.performanceFpsFormat, ConfigManager.performanceFpsBracket, ConfigManager.performanceFpsLabelColor,
                ConfigManager.performanceFpsValueColor, ConfigManager.performanceFpsBackgroundColor, ConfigManager.performanceFpsTextOpacity,
                ConfigManager.performanceFpsBackgroundOpacity, ConfigManager.performanceFpsShadow);
            case PERFORMANCE_TPS -> new Style(ConfigManager.performanceTpsPrefix, ConfigManager.performanceTpsSuffix,
                ConfigManager.performanceTpsFormat, ConfigManager.performanceTpsBracket, ConfigManager.performanceTpsLabelColor,
                ConfigManager.performanceTpsValueColor, ConfigManager.performanceTpsBackgroundColor, ConfigManager.performanceTpsTextOpacity,
                ConfigManager.performanceTpsBackgroundOpacity, ConfigManager.performanceTpsShadow);
            case PERFORMANCE_PING -> new Style(ConfigManager.performancePingPrefix, ConfigManager.performancePingSuffix,
                ConfigManager.performancePingFormat, ConfigManager.performancePingBracket, ConfigManager.performancePingLabelColor,
                ConfigManager.performancePingValueColor, ConfigManager.performancePingBackgroundColor, ConfigManager.performancePingTextOpacity,
                ConfigManager.performancePingBackgroundOpacity, ConfigManager.performancePingShadow);
            default -> throw new IllegalArgumentException("Not a performance HUD element: " + element);
        };
    }

    private static Display measure(HudLayout.Element element, Font font, double value) {
        var metric = METRICS[index(element)];
        var style = style(element);
        int precision = ConfigManager.performanceTpsDecimals;
        boolean trailingZeros = ConfigManager.performanceTpsTrailingZeros;
        var line = PerformanceHudText.format(metric, value, style.prefix, style.suffix, style.format,
            style.bracket, precision, trailingZeros);
        var sizing = PerformanceHudText.format(metric, metric == PerformanceHudText.Metric.TPS ? 999.999 : 9999,
            style.prefix, style.suffix, style.format, style.bracket, precision, true);
        int before = font.width(line.before()), middle = font.width(line.value());
        int baseline = font.width(sizing.before()) + font.width(sizing.value()) + font.width(sizing.after());
        int width = PAD * 2 + Math.max(before + middle + font.width(line.after()), baseline);
        return new Display(line, style, before, middle, width, UiFonts.lineHeight(font) + PAD * 2);
    }

    private static int fontMask() {
        return PerformanceHudText.fontMask(ConfigManager.performanceFpsFollowClickGuiFont,
            ConfigManager.performanceTpsFollowClickGuiFont, ConfigManager.performancePingFollowClickGuiFont);
    }

    private static Font previewFont(HudLayout.Element element) {
        var game = Minecraft.getInstance().font;
        int mask = fontMask();
        int index = index(element);
        return (mask & (1 << index)) != 0 ? UiFonts.get(game) : game;
    }

    private static void extract(GuiGraphicsExtractor g) {
        var gameFont = Minecraft.getInstance().font;
        int mask = fontMask();
        var clickGuiFont = mask != 0 ? UiFonts.get(gameFont) : gameFont;
        var revision = UiFonts.gameLayoutRevision();
        long now = System.nanoTime();
        if (!sampled || now - sampledAt >= UPDATE_NANOS || gameFont != sampledGameFont
                || clickGuiFont != sampledClickGuiFont || mask != sampledFontMask || revision != sampledRevision) {
            var values = PerformanceMetrics.sample();
            display[0] = ConfigManager.performanceFpsEnabled ? measure(PERFORMANCE_FPS, PerformanceHudText.font(mask, 0, gameFont, clickGuiFont), values.fps()) : null;
            display[1] = ConfigManager.performanceTpsEnabled
                ? measure(PERFORMANCE_TPS, PerformanceHudText.font(mask, 1, gameFont, clickGuiFont), values.tps()) : null;
            display[2] = ConfigManager.performancePingEnabled ? measure(PERFORMANCE_PING, PerformanceHudText.font(mask, 2, gameFont, clickGuiFont), values.ping()) : null;
            sampled = true;
            sampledAt = now;
            sampledGameFont = gameFont;
            sampledClickGuiFont = clickGuiFont;
            sampledFontMask = mask;
            sampledRevision = revision;
        }
        for (int i = 0; i < ELEMENTS.length; i++) {
            var element = ELEMENTS[i];
            if (!enabled(element)) continue;
            var data = display[i];
            var o = HudLayout.options(element);
            if (data == null || !o.visible() || o.opacity() <= 0) continue;
            int x = HudViewport.position(X, o.x(), o.scale(), g.guiWidth(), Math.round(data.width * o.scale()));
            int y = HudViewport.position(Y + i * STEP, o.y(), o.scale(), g.guiHeight(), Math.round(data.height * o.scale()));
            var font = PerformanceHudText.font(mask, i, gameFont, clickGuiFont);
            draw(g, font, data, x, y, o.scale(), o.opacity());
        }
    }

    private static Display example(HudLayout.Element element, Font font) {
        return switch (element) {
            case PERFORMANCE_FPS -> measure(element, font, 144);
            case PERFORMANCE_TPS -> measure(element, font, 19.8);
            case PERFORMANCE_PING -> measure(element, font, 42);
            default -> throw new IllegalArgumentException("Not a performance HUD element: " + element);
        };
    }

    public static HudEditTarget.Bounds previewBounds(HudLayout.Element element, int width, int height) {
        var box = example(element, previewFont(element));
        return new HudEditTarget.Bounds(X, Y + index(element) * STEP, box.width, box.height);
    }

    public static void drawPreview(GuiGraphicsExtractor g, HudLayout.Element element, int x, int y) {
        var o = HudLayout.options(element);
        var font = previewFont(element);
        draw(g, font, example(element, font), x, y, o.scale(), o.opacity());
    }

    private static void draw(GuiGraphicsExtractor g, Font font, Display box, int x, int y, float scale, float opacity) {
        var style = box.style;
        int background = PerformanceHudText.argb(style.backgroundColor, style.backgroundOpacity, opacity);
        int label = PerformanceHudText.argb(style.labelColor, style.textOpacity, opacity);
        int value = PerformanceHudText.argb(style.valueColor, style.textOpacity, opacity);
        var pose = g.pose();
        pose.pushMatrix();
        try {
            pose.translate(x, y).scale(scale, scale);
            if ((background >>> 24) != 0) g.fill(0, 0, box.width, box.height, background);
            if ((label >>> 24) != 0) {
                g.text(font, box.line.before(), PAD, PAD, label, style.shadow);
                g.text(font, box.line.after(), PAD + box.beforeWidth + box.valueWidth, PAD, label, style.shadow);
            }
            if ((value >>> 24) != 0)
                g.text(font, box.line.value(), PAD + box.beforeWidth, PAD, value, style.shadow);
        } finally {
            pose.popMatrix();
        }
    }
}
