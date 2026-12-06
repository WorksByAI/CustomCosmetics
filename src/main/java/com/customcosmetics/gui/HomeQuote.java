// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import com.customcosmetics.sync.RemoteAccess;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/** Fetches when Home opens. Same-session visits share the last successful quote. */
final class HomeQuote {
    private static final URI ENDPOINT = URI.create("https://v1.hitokoto.cn/");
    private static final int MAX_BYTES = 8192;
    private static volatile String quote;
    private static long lastAttempt;
    private static boolean pending;
    private HomeQuote() {}
    static String current() { return quote; }
    static synchronized void refresh() {
        if (!RemoteAccess.online() || pending) return;
        long now = System.nanoTime();
        if (lastAttempt != 0 && now - lastAttempt < Duration.ofMinutes(5).toNanos()) return;
        lastAttempt = now;
        pending = true;
        long session = RemoteAccess.generation();
        Thread.ofVirtual().name("csb-home-quote").start(() -> {
            try {
                if (!RemoteAccess.current(session)) return;
                var connection = RemoteAccess.manage((HttpURLConnection) ENDPOINT.toURL().openConnection());
                try {
                    connection.setConnectTimeout(3000);
                    connection.setReadTimeout(3000);
                    connection.setInstanceFollowRedirects(false);
                    connection.setRequestProperty("Accept", "application/json");
                    if (connection.getResponseCode() != 200) return;
                    try (var input = connection.getInputStream()) {
                        byte[] data = input.readNBytes(MAX_BYTES + 1);
                        if (data.length > MAX_BYTES) return;
                        String fresh = parse(new String(data, StandardCharsets.UTF_8));
                        if (fresh != null && RemoteAccess.current(session)) quote = fresh;
                    }
                } finally { connection.disconnect(); }
            } catch (IOException | RuntimeException unavailable) {
                // Preserve the previous quote or the localized offline fallback.
            } finally { synchronized (HomeQuote.class) { pending = false; } }
        });
    }
    static String parse(String json) {
        var object = JsonParser.parseString(json);
        if (!object.isJsonObject()) return null;
        var value = object.getAsJsonObject().get("hitokoto");
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) return null;
        String text = value.getAsString().strip();
        if (text.isEmpty() || text.length() > 180 || text.codePoints().anyMatch(c -> Character.isISOControl(c)
            || Character.getType(c) == Character.FORMAT || c == '§' || c == 0x2028 || c == 0x2029)) return null;
        return text;
    }
}
