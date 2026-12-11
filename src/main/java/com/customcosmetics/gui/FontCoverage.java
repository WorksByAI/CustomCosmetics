// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import java.util.Arrays;

public final class FontCoverage {
    public static final int MAX_CUSTOM_LENGTH = 1024;

    private final String mode;
    private final int[] custom;

    FontCoverage(String mode, String characters) {
        this.mode = normalizeMode(mode);
        custom = this.mode.equals("custom")
            ? normalizeCharacters(characters).codePoints().distinct().sorted().toArray() : null;
    }

    public static String normalizeMode(String mode) {
        return switch (mode == null ? "" : mode) {
            case "chinese", "latin", "custom" -> mode;
            default -> "all";
        };
    }

    public static String normalizeCharacters(String characters) {
        if (characters == null) return "";
        if (characters.length() <= MAX_CUSTOM_LENGTH) return characters;
        int end = Character.isHighSurrogate(characters.charAt(MAX_CUSTOM_LENGTH - 1))
            ? MAX_CUSTOM_LENGTH - 1 : MAX_CUSTOM_LENGTH;
        return characters.substring(0, end);
    }

    boolean includes(int codepoint) {
        // Resource packs and SkyBlock use private-use glyphs as icons.
        if (Character.getType(codepoint) == Character.PRIVATE_USE) return false;
        return switch (mode) {
            case "chinese" -> chinese(codepoint);
            case "latin" -> (codepoint >= 0x20 && codepoint <= 0x7E)
                || Character.UnicodeScript.of(codepoint) == Character.UnicodeScript.LATIN;
            case "custom" -> Arrays.binarySearch(custom, codepoint) >= 0;
            default -> true;
        };
    }

    static boolean chinese(int codepoint) {
        if (codepoint < 0x2E80) return codepoint == 0x00B7;
        var script = Character.UnicodeScript.of(codepoint);
        return script == Character.UnicodeScript.HAN
            || script == Character.UnicodeScript.BOPOMOFO
            || (codepoint >= 0x3000 && codepoint <= 0x3030)
            || (codepoint >= 0xFF01 && codepoint <= 0xFF0F)
            || (codepoint >= 0xFF1A && codepoint <= 0xFF20)
            || (codepoint >= 0xFF3B && codepoint <= 0xFF40)
            || (codepoint >= 0xFF5B && codepoint <= 0xFF60);
    }
}
