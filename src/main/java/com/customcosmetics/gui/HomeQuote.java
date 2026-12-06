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
    private static boolean pending, failed;
    enum ButtonState {
        READY("Refresh Quote", true), LOADING("Refreshing…", false), COOLDOWN("Refresh Quote", false),
        OFFLINE("Refresh (Offline)", false), RETRY("Retry Quote", true);
        final String label;
        final boolean enabled;
        ButtonState(String label, boolean enabled) { this.label = label; this.enabled = enabled; }
    }
    private HomeQuote() {}
    static String current() { return quote; }
    static boolean due(long now, long previous, boolean manual) {
        return previous == 0 || now - previous >= (manual ? MANUAL_DELAY : AUTO_DELAY);
    }
    private static final long MANUAL_DELAY = Duration.ofSeconds(2).toNanos(), AUTO_DELAY = Duration.ofMinutes(5).toNanos();
    static synchronized ButtonState buttonState() {
        if (!RemoteAccess.online()) return ButtonState.OFFLINE;
        if (pending) return ButtonState.LOADING;
        if (!due(System.nanoTime(), lastAttempt, true)) return ButtonState.COOLDOWN;
        return failed ? ButtonState.RETRY : ButtonState.READY;
    }
    static synchronized void refresh(boolean manual) {
        if (!RemoteAccess.online() || pending) return;
        long now = System.nanoTime();
        if (!due(now, lastAttempt, manual)) return;
        lastAttempt = now;
        pending = true;
        long session = RemoteAccess.generation();
        Thread.ofVirtual().name("csb-home-quote").start(() -> {
            boolean received = false;
            try {
                if (!RemoteAccess.current(session)) return;
                var connection = RemoteAccess.manage((HttpURLConnection) ENDPOINT.toURL().openConnection());
                try {
                    connection.setConnectTimeout(3000);
                    connection.setReadTimeout(3000);
                    connection.setInstanceFollowRedirects(false);
                    connection.setUseCaches(false);
                    connection.setRequestProperty("Accept", "application/json");
                    if (connection.getResponseCode() != 200) return;
                    try (var input = connection.getInputStream()) {
                        byte[] data = input.readNBytes(MAX_BYTES + 1);
                        if (data.length > MAX_BYTES) return;
                        String fresh = parse(new String(data, StandardCharsets.UTF_8));
                        if (fresh != null && RemoteAccess.current(session)) { quote = fresh; received = true; }
                    }
                } finally { connection.disconnect(); }
            } catch (IOException | RuntimeException unavailable) {
                // Preserve the previous quote or the localized offline fallback.
            } finally { synchronized (HomeQuote.class) { failed = !received; pending = false; } }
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
