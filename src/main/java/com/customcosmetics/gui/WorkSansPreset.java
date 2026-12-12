// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import net.fabricmc.loader.api.FabricLoader;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;

final class WorkSansPreset {
    private static final String SHA256 = "66775a785e60e8fb44f7ff700a5bd79945b61b881e34a2ec7b9b0b823eab2ad6";
    private static final int LENGTH = 2_840_596;
    private static final String VERSION = SHA256.substring(0, 16);
    private static final URI DOWNLOAD = URI.create("https://cc.toryhi.com/fonts/work-sans-shusong/" + VERSION + "/regular.ttf");
    private static byte[] loaded;
    private static long retryAfterNanos;

    private WorkSansPreset() {}

    static synchronized InputStream open() throws IOException {
        if (loaded == null) {
            var file = FabricLoader.getInstance().getConfigDir()
                .resolve("customcosmetics/cache/fonts").resolve(VERSION).resolve("regular.ttf");
            try (var stream = Files.newInputStream(file)) {
                byte[] cached = stream.readNBytes(LENGTH + 1);
                if (valid(cached)) loaded = cached;
            } catch (IOException ignored) {
                // The first use may need to fetch the preset.
            }
            if (loaded == null) {
                if (retryAfterNanos != 0 && System.nanoTime() - retryAfterNanos < 0) throw new IOException("Font download will retry shortly");
                try {
                    loaded = download();
                } catch (IOException error) {
                    retryAfterNanos = System.nanoTime() + Duration.ofSeconds(5).toNanos();
                    throw error;
                }
                try {
                    save(file);
                } catch (IOException ignored) {
                    // Keep the font available for this session.
                }
            }
        }
        return new ByteArrayInputStream(loaded);
    }

    private static byte[] download() throws IOException {
        var request = HttpRequest.newBuilder(DOWNLOAD).timeout(Duration.ofSeconds(15))
            .header("User-Agent", "CustomSkyBlock-Font").GET().build();
        try (var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
            var response = client.send(request, info -> HttpResponse.BodySubscribers.limiting(
                HttpResponse.BodySubscribers.ofByteArray(), LENGTH));
            if (response.statusCode() != 200 || !valid(response.body())) throw new IOException("Preset font failed verification");
            return response.body();
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IOException("Preset font download interrupted", error);
        }
    }

    private static boolean valid(byte[] data) {
        if (data.length != LENGTH) return false;
        try {
            return SHA256.equals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data)));
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException(error);
        }
    }

    private static void save(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        Path temporary = Files.createTempFile(file.getParent(), "regular-", ".tmp");
        try {
            Files.write(temporary, loaded);
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
