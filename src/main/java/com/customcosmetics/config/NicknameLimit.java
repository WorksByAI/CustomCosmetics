package com.customcosmetics.config;

/** Raw text limit: Minecraft color and format codes count toward the total. */
public final class NicknameLimit {
    public static final int MAX_LENGTH = 30;
    private static final int MAX_AFFIX_GRAPHEMES = 8;
    private static final int MAX_AFFIX_CODE_POINTS = 64;
    public static final int MAX_AFFIX_INPUT_LENGTH = MAX_AFFIX_CODE_POINTS * 2;
    private static final java.util.regex.Pattern GRAPHEME = java.util.regex.Pattern.compile("\\X");

    public static String limitPrefix(String value) {
        if (value == null) return "";
        StringBuilder clean = new StringBuilder();
        value.strip().codePoints().filter(cp -> !Character.isISOControl(cp)
            && (cp < Character.MIN_SURROGATE || cp > Character.MAX_SURROGATE)
            && (Character.getType(cp) != Character.FORMAT || cp == 0x200D || isEmojiTag(cp))
            && cp != 0x00A7 && cp != 0x2028 && cp != 0x2029)
            .forEach(clean::appendCodePoint);
        var clusters = GRAPHEME.matcher(clean);
        int end = 0, codepoints = 0;
        for (int i = 0; i < MAX_AFFIX_GRAPHEMES && clusters.find(); i++) {
            codepoints += clean.codePointCount(clusters.start(), clusters.end());
            if (codepoints > MAX_AFFIX_CODE_POINTS) break;
            end = clusters.end();
        }
        return clean.substring(0, end).strip();
    }

    public static boolean isEmojiTag(int codepoint) {
        return codepoint >= 0xE0020 && codepoint <= 0xE007F;
    }

    private NicknameLimit() {}
    public static String limit(String value) {
        if (value == null) return "";
        int end = Math.min(value.length(), MAX_LENGTH);
        if (end > 0 && Character.isHighSurrogate(value.charAt(end - 1))) end--;
        return value.substring(0, end);
    }
}
