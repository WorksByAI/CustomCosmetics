// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.nickname;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class NicknameEmojiCacheTest {
    @TempDir Path directory;

    @Test void validatesTheFirstDownloadAndReusesItWhenOffline() throws Exception {
        byte[] image = {1, 2, 3};
        var entry = new NicknameEmoji.Image("1f680", 0xf0000,
            HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(image)));
        var requests = new AtomicInteger();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/emoji/1f680.png", response -> {
            int request = requests.incrementAndGet();
            response.sendResponseHeaders(200, image.length);
            try (var output = response.getResponseBody()) {
                output.write(request == 1 ? new byte[]{3, 2, 1} : image);
            }
        });
        URI base = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/emoji/");
        server.start();
        try {
            assertThrows(java.io.IOException.class, () -> NicknameEmojiCache.load(directory, entry, base));
            assertFalse(Files.exists(directory.resolve("1f680.png")));
            assertArrayEquals(image, NicknameEmojiCache.load(directory, entry, base));
        } finally {
            server.stop(0);
        }
        assertArrayEquals(image, NicknameEmojiCache.load(directory, entry, base));
        assertEquals(2, requests.get());
    }
}
