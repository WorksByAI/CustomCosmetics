// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import com.customcosmetics.client.ModErrors;
import com.customcosmetics.compatibility.ClientInput;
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

import static com.customcosmetics.features.hud.HudLayout.Element.*;

public final class PerformanceHud {
    private static final int X = 6, Y = 6, STEP = 19, PAD = 4;
    private static final int WIDTH = KeystrokesHud.WIDTH, HEIGHT = 17;
    private static final PerformanceRefresh FPS = new PerformanceRefresh(), TPS = new PerformanceRefresh(),
        PING = new PerformanceRefresh(), CPS = new PerformanceRefresh();
    private static final HudLayout.Element[] ELEMENTS = {PERFORMANCE_FPS, PERFORMANCE_TPS, PERFORMANCE_PING, PERFORMANCE_CPS};
    private static final ClickTracker CLICKS = new ClickTracker();
    private static int lastLeft, lastRight;
    private static final PerformanceHudText.Metric[] METRICS = PerformanceHudText.Metric.values();
    private static final Display[] display = new Display[ELEMENTS.length];
    private static Font sampledGameFont, sampledClickGuiFont;
    private static int sampledFontMask;
    private static long sampledRevision;

    private record Style(String prefix, String suffix, String format, String bracket, int labelColor, int valueColor,
                         int backgroundColor, float textOpacity, float backgroundOpacity, boolean shadow) {}
    private record Display(PerformanceHudText.Line line, Style style, int beforeWidth, int valueWidth,
                           float textX, float textY, float textScale) {}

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
                boolean input = ConfigManager.performanceCpsEnabled || ConfigManager.performanceKeystrokesEnabled;
                boolean metrics = ConfigManager.performanceFpsEnabled || ConfigManager.performanceTpsEnabled || ConfigManager.performancePingEnabled;
                if (client.player == null || !(input || metrics)) return;
                boolean focused = input && acceptsInput(client);
                if (!focused) CLICKS.clear();
                if (!client.gui.hud.isHidden() && !(ClientUiAccess.screen(client) instanceof HudLayoutEditor)) {
                    ModErrors.run(ModErrors.Key.PERFORMANCE_HUD, () -> extract(graphics, metrics, focused));
                }
            });
    }

    private static boolean acceptsInput(Minecraft client) {
        return client.player != null && client.isWindowActive()
            && ClientUiAccess.screen(client) == null && !ClientUiAccess.hasOverlay(client);
    }

    /** A captured trigger is physically held, but its generated clicks are counted separately. */
    public static void mouse(long window, int button, int action, boolean captured) {
        if (button != ClientInput.MOUSE_LEFT && button != ClientInput.MOUSE_RIGHT) return;
        if (action != ClientInput.PRESS && action != ClientInput.RELEASE) return;
        var client = Minecraft.getInstance();
        if (window != client.getWindow().handle()) return;
        if (!acceptsInput(client)) {
            CLICKS.clear();
            return;
        }
        CLICKS.update(button == ClientInput.MOUSE_RIGHT, action == ClientInput.PRESS, captured, System.nanoTime());
    }

    public static void recordAutomaticClick(Minecraft client, boolean rightButton) {
        if ((ConfigManager.performanceCpsEnabled || ConfigManager.performanceKeystrokesEnabled) && acceptsInput(client))
            CLICKS.automaticClick(rightButton, System.nanoTime());
    }

    private static void reset() {
        PerformanceMetrics.reset();
        CLICKS.clear();
        sampledGameFont = sampledClickGuiFont = null;
        java.util.Arrays.fill(display, null);
    }

    public static boolean isMetric(HudLayout.Element element) {
        return element == PERFORMANCE_FPS || element == PERFORMANCE_TPS || element == PERFORMANCE_PING
            || element == PERFORMANCE_CPS || element == PERFORMANCE_KEYSTROKES;
    }

    private static int index(HudLayout.Element element) {
        return switch (element) {
            case PERFORMANCE_FPS -> 0;
            case PERFORMANCE_TPS -> 1;
            case PERFORMANCE_PING -> 2;
            case PERFORMANCE_CPS -> 3;
            default -> throw new IllegalArgumentException("Not a performance HUD element: " + element);
        };
    }

    private static boolean enabled(HudLayout.Element element) {
        return switch (element) {
            case PERFORMANCE_FPS -> ConfigManager.performanceFpsEnabled;
            case PERFORMANCE_TPS -> ConfigManager.performanceTpsEnabled;
            case PERFORMANCE_PING -> ConfigManager.performancePingEnabled;
            case PERFORMANCE_CPS -> ConfigManager.performanceCpsEnabled;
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
            case PERFORMANCE_CPS -> new Style(ConfigManager.performanceCpsPrefix, ConfigManager.performanceCpsSuffix,
                ConfigManager.performanceCpsFormat, ConfigManager.performanceCpsBracket, ConfigManager.performanceCpsLabelColor,
                ConfigManager.performanceCpsValueColor, ConfigManager.performanceCpsBackgroundColor, ConfigManager.performanceCpsTextOpacity,
                ConfigManager.performanceCpsBackgroundOpacity, ConfigManager.performanceCpsShadow);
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
        return measure(font, style, line);
    }

    private static Display measureCps(Font font, int left, int right) {
        var s = style(PERFORMANCE_CPS);
        return measure(font, s, PerformanceHudText.cps(left, right, s.prefix, s.suffix, s.format, s.bracket));
    }

    private static Display measure(Font font, Style style, PerformanceHudText.Line line) {
        int before = font.width(line.before()), middle = font.width(line.value());
        int w = before + middle + font.width(line.after()), h = UiFonts.lineHeight(font);
        float fit = Math.min(1f, Math.min((WIDTH - PAD * 2f) / Math.max(1, w), (HEIGHT - PAD * 2f) / Math.max(1, h)));
        return new Display(line, style, before, middle, (WIDTH - w * fit) / 2, (HEIGHT - h * fit) / 2, fit);
    }

    private static int fontMask() {
        return PerformanceHudText.fontMask(ConfigManager.performanceFpsFollowClickGuiFont,
            ConfigManager.performanceTpsFollowClickGuiFont, ConfigManager.performancePingFollowClickGuiFont)
            | (ConfigManager.performanceCpsFollowClickGuiFont ? 8 : 0);
    }

    private static Font previewFont(HudLayout.Element element) {
        var game = Minecraft.getInstance().font;
        int mask = fontMask();
        int index = index(element);
        return (mask & (1 << index)) != 0 ? UiFonts.get(game) : game;
    }

    private static void extract(GuiGraphicsExtractor g, boolean metrics, boolean focused) {
        var gameFont = Minecraft.getInstance().font;
        long now = System.nanoTime();
        int left = CLICKS.left(now), right = CLICKS.right(now);
        if (ConfigManager.performanceKeystrokesEnabled)
            KeystrokesHud.drawLive(g, focused, CLICKS.leftDown(now), CLICKS.rightDown(now), left, right);
        if (!metrics && !ConfigManager.performanceCpsEnabled) return;
        int mask = fontMask();
        var clickGuiFont = mask != 0 ? UiFonts.get(gameFont) : gameFont;
        var revision = UiFonts.gameLayoutRevision();
        boolean invalidate = gameFont != sampledGameFont
            || clickGuiFont != sampledClickGuiFont || mask != sampledFontMask || revision != sampledRevision;
        if (invalidate) {
            sampledGameFont = gameFont;
            sampledClickGuiFont = clickGuiFont;
            sampledFontMask = mask;
            sampledRevision = revision;
        }
        boolean fps = ConfigManager.performanceFpsEnabled && FPS.due(now, ConfigManager.performanceFpsUpdateMs, invalidate || display[0] == null);
        boolean tps = ConfigManager.performanceTpsEnabled && TPS.due(now, ConfigManager.performanceTpsUpdateMs, invalidate || display[1] == null);
        boolean ping = ConfigManager.performancePingEnabled && PING.due(now, ConfigManager.performancePingUpdateMs, invalidate || display[2] == null);
        if (fps || tps || ping) {
            var values = PerformanceMetrics.sample();
            if (fps) display[0] = measure(PERFORMANCE_FPS, PerformanceHudText.font(mask, 0, gameFont, clickGuiFont), values.fps());
            if (tps) display[1] = measure(PERFORMANCE_TPS, PerformanceHudText.font(mask, 1, gameFont, clickGuiFont), values.tps());
            if (ping) display[2] = measure(PERFORMANCE_PING, PerformanceHudText.font(mask, 2, gameFont, clickGuiFont), values.ping());
        }
        // Always show presses and expirations on the current frame.
        if (ConfigManager.performanceCpsEnabled && CPS.due(now, PerformanceRefresh.DEFAULT_MS,
                invalidate || display[3] == null || left != lastLeft || right != lastRight)) {
            display[3] = measureCps(PerformanceHudText.font(mask, 3, gameFont, clickGuiFont), left, right);
            lastLeft = left;
            lastRight = right;
        }
        for (int i = 0; i < ELEMENTS.length; i++) {
            var element = ELEMENTS[i];
            if (!enabled(element)) {
                display[i] = null;
                continue;
            }
            var data = display[i];
            var o = HudLayout.options(element);
            if (data == null || !o.visible() || o.opacity() <= 0) continue;
            int x = HudViewport.position(anchorX(element), o.x(), o.scale(), g.guiWidth(), Math.round(WIDTH * o.scale()));
            int y = HudViewport.position(anchorY(element), o.y(), o.scale(), g.guiHeight(), Math.round(HEIGHT * o.scale()));
            var font = PerformanceHudText.font(mask, i, gameFont, clickGuiFont);
            draw(g, element, font, data, x, y, o.scale(), o.opacity());
        }
    }

    private static Display example(HudLayout.Element element, Font font) {
        return switch (element) {
            case PERFORMANCE_FPS -> measure(element, font, 144);
            case PERFORMANCE_TPS -> measure(element, font, 19.8);
            case PERFORMANCE_PING -> measure(element, font, 42);
            case PERFORMANCE_CPS -> measureCps(font, 8, 3);
            default -> throw new IllegalArgumentException("Not a performance HUD element: " + element);
        };
    }

    private static int anchorX(HudLayout.Element element) { return element == PERFORMANCE_CPS ? X + 80 : X; }
    private static int anchorY(HudLayout.Element element) { return element == PERFORMANCE_CPS ? Y : Y + index(element) * STEP; }

    public static HudEditTarget.Bounds previewBounds(HudLayout.Element element, int width, int height) {
        if (element == PERFORMANCE_KEYSTROKES) return KeystrokesHud.bounds(height);
        return new HudEditTarget.Bounds(anchorX(element), anchorY(element), WIDTH, HEIGHT);
    }

    public static void drawPreview(GuiGraphicsExtractor g, HudLayout.Element element, int x, int y) {
        var o = HudLayout.options(element);
        if (element == PERFORMANCE_KEYSTROKES) {
            KeystrokesHud.drawPreview(g, x, y, o.scale(), o.opacity());
            return;
        }
        var font = previewFont(element);
        draw(g, element, font, example(element, font), x, y, o.scale(), o.opacity());
    }

    /** Fit the current style into a settings preview, independent of the in-game layout. */
    public static void drawSample(GuiGraphicsExtractor g, HudLayout.Element element, int x, int y, int width, int height) {
        if (width <= 0 || height <= 0) return;
        boolean keys = element == PERFORMANCE_KEYSTROKES;
        var font = keys ? null : previewFont(element);
        var box = keys ? null : example(element, font);
        int w = WIDTH;
        int h = keys ? KeystrokesHud.bounds(height).height() : HEIGHT;
        if (h == 0) return;
        float scale = Math.min(1.25f, Math.min((float) width / w, (float) height / h));
        int left = x + Math.round((width - w * scale) / 2);
        int top = y + Math.round((height - h * scale) / 2);
        if (keys) KeystrokesHud.drawPreview(g, left, top, scale, 1);
        else draw(g, element, font, box, left, top, scale, 1);
    }

    private static void draw(GuiGraphicsExtractor g, HudLayout.Element element, Font font, Display box,
                             int x, int y, float scale, float opacity) {
        var style = box.style;
        int background = PerformanceHudText.argb(PerformanceChroma.BACKGROUND.rgb(element, style.backgroundColor), style.backgroundOpacity, opacity);
        int label = PerformanceHudText.argb(PerformanceChroma.LABEL.rgb(element, style.labelColor), style.textOpacity, opacity);
        int value = PerformanceHudText.argb(PerformanceChroma.VALUE.rgb(element, style.valueColor), style.textOpacity, opacity);
        var pose = g.pose();
        pose.pushMatrix();
        try {
            pose.translate(x, y).scale(scale, scale);
            PerformanceBorder.get(element).draw(g, element, 0, 0, WIDTH, HEIGHT, background, opacity);
            pose.translate(box.textX, box.textY).scale(box.textScale, box.textScale);
            if ((label >>> 24) != 0) {
                g.text(font, box.line.before(), 0, 0, label, style.shadow);
                g.text(font, box.line.after(), box.beforeWidth + box.valueWidth, 0, label, style.shadow);
            }
            if ((value >>> 24) != 0)
                g.text(font, box.line.value(), box.beforeWidth, 0, value, style.shadow);
        } finally {
            pose.popMatrix();
        }
    }
}
