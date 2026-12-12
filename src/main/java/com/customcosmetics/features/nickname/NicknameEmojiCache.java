// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.nickname;

import java.io.IOException;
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

final class NicknameEmojiCache {
    static final String VERSION = "17.0.3";
    private static final int MAX_BYTES = 8192;
    private static final URI BASE = URI.create("https://cc.toryhi.com/emoji/" + VERSION + "/");
    private static final class Network {
        private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    private NicknameEmojiCache() {}

    static byte[] load(Path directory, NicknameEmoji.Image image) throws IOException, InterruptedException {
        return load(directory, image, BASE);
    }

    static byte[] load(Path directory, NicknameEmoji.Image image, URI base) throws IOException, InterruptedException {
        String name = image.key() + ".png";
        try (var input = NicknameEmojiCache.class.getResourceAsStream("/assets/customcosmetics/emoji/" + name)) {
            if (input != null) return input.readAllBytes();
        }
        Path cached = directory.resolve(name);
        try (var input = Files.newInputStream(cached)) {
            byte[] data = input.readNBytes(MAX_BYTES + 1);
            if (valid(data, image)) return data;
        } catch (IOException ignored) {
            // A missing or unreadable cache entry can be fetched again.
        }
        var request = HttpRequest.newBuilder(base.resolve(name)).timeout(Duration.ofSeconds(8))
            .header("User-Agent", "CustomSkyBlock-NicknameEmoji").GET().build();
        var response = Network.CLIENT.send(request, info -> HttpResponse.BodySubscribers.limiting(
            HttpResponse.BodySubscribers.ofByteArray(), MAX_BYTES));
        byte[] data = response.body();
        if (response.statusCode() != 200 || !valid(data, image)) {
            throw new IOException("Emoji response failed validation (HTTP " + response.statusCode() + ")");
        }
        try {
            save(directory, cached, data);
        } catch (IOException ignored) {
            // Display this session even when the cache directory cannot be written.
        }
        return data;
    }

    private static boolean valid(byte[] data, NicknameEmoji.Image image) {
        if (data.length > MAX_BYTES) return false;
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data)).equals(image.sha256());
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException(error);
        }
    }

    private static void save(Path directory, Path cached, byte[] data) throws IOException {
        Files.createDirectories(directory);
        var temporary = Files.createTempFile(directory, "emoji-", ".tmp");
        try {
            Files.write(temporary, data);
            try {
                Files.move(temporary, cached, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporary, cached, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
