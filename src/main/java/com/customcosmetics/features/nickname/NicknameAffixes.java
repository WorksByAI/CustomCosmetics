// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.nickname;

import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.config.NicknameLimit;
import com.google.gson.JsonObject;
import java.util.Locale;

public record NicknameAffixes(String prefix, String suffix, Integer prefixColor, Integer suffixColor) {
    public static final NicknameAffixes EMPTY = new NicknameAffixes("", "", null, null);

    public NicknameAffixes {
        prefix = NicknameLimit.limitPrefix(prefix);
        suffix = NicknameLimit.limitPrefix(suffix);
        prefixColor = prefixColor == null || prefix.isEmpty() ? null : prefixColor & 0xFFFFFF;
        suffixColor = suffixColor == null || suffix.isEmpty() ? null : suffixColor & 0xFFFFFF;
    }

    public static NicknameAffixes local() {
        return new NicknameAffixes(ConfigManager.nickTweaksPrefix, ConfigManager.nickTweaksSuffix,
            parseColor(ConfigManager.nickTweaksPrefixColor), parseColor(ConfigManager.nickTweaksSuffixColor));
    }

    public static NicknameAffixes decode(JsonObject json) {
        return new NicknameAffixes(read(json, "prefix"), read(json, "suffix"),
            parseColor(read(json, "prefixColor")), parseColor(read(json, "suffixColor")));
    }

    public void encode(JsonObject json) {
        if (!prefix.isEmpty()) json.addProperty("prefix", prefix);
        if (!suffix.isEmpty()) json.addProperty("suffix", suffix);
        if (prefixColor != null) json.addProperty("prefixColor", hex(prefixColor));
        if (suffixColor != null) json.addProperty("suffixColor", hex(suffixColor));
    }

    public static String normalizeColor(String raw) {
        Integer rgb = parseColor(raw);
        return rgb == null ? "" : hex(rgb);
    }

    private static String hex(int rgb) {
        return String.format(Locale.ROOT, "#%06X", rgb);
    }

    private static Integer parseColor(String raw) {
        if (raw == null || !raw.matches("#?[0-9a-fA-F]{6}")) return null;
        return Integer.parseInt(raw.startsWith("#") ? raw.substring(1) : raw, 16);
    }

    private static String read(JsonObject json, String key) {
        var value = json == null ? null : json.get(key);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() ? value.getAsString() : "";
    }
}
