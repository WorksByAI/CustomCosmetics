// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import java.util.Locale;

final class PerformanceHudText {
    enum Metric {
        FPS("#fps"), TPS("#tps"), PING("#pingms");

        final String format;
        Metric(String format) { this.format = format; }
    }

    record Line(String before, String value, String after) {}

    private static final String MISSING = "—";
    private static final String[] TPS_FORMATS = {"%.0f", "%.1f", "%.2f", "%.3f"};

    private PerformanceHudText() {}

    static Line format(Metric metric, double number, String prefix, String suffix,
                       String template, String bracket) {
        return format(metric, number, prefix, suffix, template, bracket, 1, true);
    }

    static Line format(Metric metric, double number, String prefix, String suffix,
                       String template, String bracket, int decimals, boolean trailingZeros) {
        boolean known = Double.isFinite(number) && number >= 0;
        String value = !known ? MISSING : switch (metric) {
            case FPS, PING -> Long.toString(Math.round(number));
            case TPS -> tpsNumber(number, decimals, trailingZeros);
        };
        String format = safe(template, 48);
        if (format.isBlank()) format = metric.format;
        String content = switch (metric) {
            case FPS -> format.replace("#fps", value);
            case TPS -> format.replace("#tps", value);
            case PING -> format.replace("#pingms", known ? value + " ms" : value).replace("#ping", value);
        };
        return line(prefix, suffix, bracket, content);
    }

    static Line cps(int left, int right, String prefix, String suffix, String template, String bracket) {
        String format = safe(template, 48);
        if (format.isBlank()) format = "#left | #right";
        String lmb = Integer.toString(left);
        return line(prefix, suffix, bracket, format.replace("#left", lmb).replace("#cps", lmb)
            .replace("#right", Integer.toString(right)).replace("#total", Integer.toString(left + right)));
    }

    private static Line line(String prefix, String suffix, String bracket, String content) {
        String before = safe(prefix, 32), after = safe(suffix, 32);
        if (bracket != null) switch (bracket) {
            case "square" -> { before = "[" + before; after += "]"; }
            case "round" -> { before = "(" + before; after += ")"; }
            case "curly" -> { before = "{" + before; after += "}"; }
            case "angle" -> { before = "<" + before; after += ">"; }
            default -> {}
        }
        return new Line(before, content, after);
    }

    private static String tpsNumber(double number, int decimals, boolean trailingZeros) {
        int precision = Math.clamp(decimals, 0, TPS_FORMATS.length - 1);
        String formatted = String.format(Locale.ROOT, TPS_FORMATS[precision], number);
        if (trailingZeros || precision == 0) return formatted;
        int dot = formatted.indexOf('.');
        int end = formatted.length();
        while (end > dot + 1 && formatted.charAt(end - 1) == '0') end--;
        return formatted.substring(0, end == dot + 1 ? dot : end);
    }

    private static String safe(String text, int max) {
        if (text == null) return "";
        var clean = new StringBuilder(Math.min(max, text.length()));
        for (int i = 0; i < text.length() && i < max;) {
            int cp = text.codePointAt(i);
            i += Character.charCount(cp);
            if (i <= max && cp != 0xa7 && !Character.isISOControl(cp)
                    && Character.getType(cp) != Character.SURROGATE) clean.appendCodePoint(cp);
        }
        return clean.toString();
    }

    static int argb(int rgb, float opacity, float overall) {
        return (Math.round(255 * unit(opacity) * unit(overall)) << 24) | (rgb & 0xffffff);
    }

    private static float unit(float value) {
        return Float.isFinite(value) ? Math.max(0, Math.min(1, value)) : 1;
    }

    static int fontMask(boolean fps, boolean tps, boolean ping) {
        return (fps ? 1 : 0) | (tps ? 2 : 0) | (ping ? 4 : 0);
    }

    static <T> T font(int mask, int index, T game, T clickGui) {
        return (mask & (1 << index)) != 0 ? clickGui : game;
    }
}
