/* Adapted from Baity FancyDmgSplashSettings, Copyright (C) 2025 raueyhs.
 * Modifications Copyright (C) 2026 CustomCosmetics contributors.
 * SPDX-License-Identifier: AGPL-3.0-or-later */
package com.customcosmetics.features.damage;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Strictly parses floating combat labels, never player names or health bars. */
public final class DamageText {
    private static final Pattern NUMBER = Pattern.compile("([✧✯]?)((?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)(?:\\.[0-9]+)?)([kKmMbBtTqQ]?)([✧✯]?)([⚔☄♞✷ﬗ✯]*)");
    private static final BigDecimal MAX_DAMAGE=new BigDecimal("1E18");
    private static final String UNITS = " KMBTQ";
    public record Hit(BigDecimal amount, boolean critical, String suffix) {}
    public record Glyph(String text, int color) {}
    private DamageText() {}

    public static Hit parse(String text) {
        if (text == null || text.isEmpty() || text.length() > 48) return null;
        char first = text.charAt(0);
        if (first != '✧' && first != '✯' && (first < '0' || first > '9')) return null;
        var match = NUMBER.matcher(text);
        if (!match.matches()) return null;
        int start = match.start(2), end = match.end(2);
        boolean critical = match.start(1) != match.end(1) || match.start(4) != match.end(4);
        int unit = match.start(3) == match.end(3) ? 0 : UNITS.indexOf(Character.toUpperCase(text.charAt(match.start(3))));
        // Fishing countdowns use bare decimals too. Only accept fractional values
        // when a combat marker or a damage unit distinguishes them from timers.
        int decimal = text.indexOf('.', start);
        if (decimal >= 0 && decimal < end && !critical && unit == 0 && match.start(5) == text.length()) return null;
        try {
            var amount = new BigDecimal(text.substring(start, end).replace(",", ""));
            if (unit != 0) amount = amount.scaleByPowerOfTen(unit * 3);
            if (amount.signum() <= 0 || amount.compareTo(MAX_DAMAGE) > 0) return null;
            return new Hit(amount, critical, match.group(5));
        } catch (NumberFormatException error) { return null; }
    }

    public static String number(BigDecimal amount, boolean compact, String separator) {
        if (compact) {
            int unit = 0;
            while (amount.compareTo(BigDecimal.valueOf(1000)) >= 0 && unit < 5) {
                amount = amount.movePointLeft(3); unit++;
            }
            amount = amount.setScale(1, RoundingMode.HALF_UP).stripTrailingZeros();
            if (amount.compareTo(BigDecimal.valueOf(1000)) >= 0 && unit < 5) { amount = amount.movePointLeft(3).stripTrailingZeros(); unit++; }
            return amount.toPlainString() + (unit == 0 ? "" : UNITS.charAt(unit));
        }
        String value = amount.stripTrailingZeros().toPlainString();
        char group = switch (separator == null ? "" : separator) {
            case "comma" -> ','; case "space" -> ' '; case "underscore" -> '_'; default -> 0;
        };
        int end = value.indexOf('.');
        if (end < 0) end = value.length();
        int digits = end - (value.charAt(0) == '-' ? 1 : 0);
        if (group == 0 || digits <= 3) return value;
        int first = end - ((digits - 1) / 3) * 3;
        var output = new StringBuilder(value.length() + (digits - 1) / 3).append(value, 0, first);
        for (int i = first; i < end; i += 3) output.append(group).append(value, i, i + 3);
        return output.append(value, end, value.length()).toString();
    }

    public static String symbol(String value) {
        if (value == null) return "✧";
        if (value.isEmpty()) return "";
        int code = value.codePointAt(0);
        return Character.isISOControl(code) || code == '§' || Character.isSurrogate((char) code) && code <= 0xFFFF
            ? "✧" : new String(Character.toChars(code));
    }

    public static List<Glyph> glyphs(Hit hit, boolean compact, String separator, String symbol, boolean styleNormal, int start, int end, int originalColor) {
        return glyphs(hit, compact, separator, symbol, styleNormal, start, end, originalColor, "gradient", 0, 1);
    }

    public static List<Glyph> glyphs(Hit hit, boolean compact, String separator, String symbol, boolean styleNormal,
                                   int start, int end, int originalColor, String colorMode, double seconds, double speed) {
        boolean styled = hit.critical() || styleNormal;
        boolean rainbow = "rainbow".equals(DamageColors.normalize(colorMode));
        int phase = rainbow && styled ? DamageColors.phase(seconds, speed) : 0;
        String numeric = number(hit.amount(), compact, separator);
        String marker = hit.critical() ? symbol(symbol) : "";
        String text = marker + numeric + marker + hit.suffix();
        int count = text.codePointCount(0, text.length());
        var result = new java.util.ArrayList<Glyph>(count);
        for (int i = 0, startIndex = 0; i < count; i++) {
            int endIndex = startIndex + Character.charCount(text.codePointAt(startIndex));
            result.add(new Glyph(text.substring(startIndex, endIndex), !styled ? originalColor & 0xFFFFFF
                : rainbow ? DamageColors.rgb(DamageColors.index(i, count, phase)) : blend(start, end, count == 1 ? 0 : (double) i / (count - 1))));
            startIndex = endIndex;
        }
        return List.copyOf(result);
    }

    public static int blend(int start, int end, double progress) {
        double t = Math.clamp(Double.isFinite(progress) ? progress : 0, 0, 1);
        int out = 0;
        for (int shift = 16; shift >= 0; shift -= 8) out |= (int) Math.round(((start >> shift) & 255) * (1-t) + ((end >> shift) & 255) * t) << shift;
        return out;
    }
}
