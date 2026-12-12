package com.customcosmetics.features.nickname;

import com.customcosmetics.config.NicknameLimit;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** Shapes a nickname affix into bitmap emoji and ordinary font glyphs. */
public final class NicknameEmoji {
    private static final Pattern GRAPHEME = Pattern.compile("\\X");
    private static final int FIRST_BITMAP = 0xF0000;
    private static final Style BITMAP_STYLE = Style.EMPTY.withColor(0xFFFFFF)
        .withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("customcosmetics", "nickname_emoji")))
        .withShadowColor(0);

    private NicknameEmoji() {}

    record Image(String key, int glyph, String sha256) {}

    private static final class Catalog {
        private static final Map<String, Image> GLYPHS = loadGlyphs();
        private static final Map<Integer, Image> IMAGES = GLYPHS.values().stream()
            .collect(Collectors.toUnmodifiableMap(Image::glyph, image -> image));
    }

    static Image image(int codepoint) {
        return Catalog.IMAGES.get(codepoint);
    }

    public static boolean isBitmap(int codepoint) {
        return codepoint >= FIRST_BITMAP && Catalog.IMAGES.containsKey(codepoint);
    }

    public static Style bitmapStyle() {
        return BITMAP_STYLE;
    }

    public static String shape(String text) {
        if (text.isEmpty()) return text;
        var result = new StringBuilder(text.length());
        var clusters = GRAPHEME.matcher(text);
        while (clusters.find()) {
            String cluster = clusters.group();
            int first = cluster.codePointAt(0);
            boolean emoji = cluster.indexOf('\uFE0E') < 0 && (Character.isEmojiPresentation(first)
                || cluster.indexOf('\uFE0F') >= 0 || cluster.indexOf('\u200D') >= 0 || cluster.indexOf('\u20E3') >= 0);
            Image glyph = emoji ? Catalog.GLYPHS.get(cluster.codePoints().filter(cp -> cp != 0xFE0F)
                .mapToObj(Integer::toHexString).collect(Collectors.joining("-"))) : null;
            if (glyph != null) result.appendCodePoint(glyph.glyph());
            else cluster.codePoints().filter(cp -> cp != 0x200D && cp != 0xFE0E && cp != 0xFE0F)
                .filter(cp -> !NicknameLimit.isEmojiTag(cp))
                .forEach(result::appendCodePoint);
        }
        return result.toString();
    }

    public static FormattedCharSequence formatField(String text) {
        String shaped = shape(text);
        return sink -> {
            for (int index = 0; index < shaped.length();) {
                int cp = shaped.codePointAt(index);
                if (!sink.accept(index, isBitmap(cp) ? BITMAP_STYLE : Style.EMPTY, cp)) return false;
                index += Character.charCount(cp);
            }
            return true;
        };
    }

    private static Map<String, Image> loadGlyphs() {
        String path = "/assets/customcosmetics/font/nickname-emoji.txt";
        try (InputStream stream = NicknameEmoji.class.getResourceAsStream(path)) {
            if (stream == null) return Map.of();
            var glyphs = new HashMap<String, Image>();
            try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                for (String line; (line = reader.readLine()) != null;) {
                    String[] fields = line.split(" ", 3);
                    glyphs.put(fields[0], new Image(fields[0], Integer.parseInt(fields[1], 16), fields[2]));
                }
            }
            return Map.copyOf(glyphs);
        } catch (IOException error) {
            throw new java.io.UncheckedIOException(error);
        }
    }
}
