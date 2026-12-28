// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.sync;

import com.customcosmetics.features.avatar.AvatarImages;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.*;
import net.minecraft.client.Minecraft;

/** Authenticated review operations. Opening the editor never joins a session or uploads data. */
public final class AvatarApi {
    public record Status(String label, boolean removable) {}
    private AvatarApi() {}

    public static CompletableFuture<Status> status(boolean explicit) {
        if (explicit) return request("status", PresenceSync.authenticatedSession(), null, null);
        var session = PresenceSync.actionSession();
        return session == null ? CompletableFuture.completedFuture(null)
                : request("status", CompletableFuture.completedFuture(session), null, null);
    }

    public static CompletableFuture<Status> submit(BufferedImage image, AvatarImages.Crop crop) {
        return request("submit", PresenceSync.authenticatedSession(), image, crop);
    }

    public static CompletableFuture<Status> remove() {
        return request("remove", PresenceSync.authenticatedSession(), null, null);
    }

    private static CompletableFuture<Status> request(String action, CompletableFuture<PresenceAuthClient.Session> auth,
                                                      BufferedImage image, AvatarImages.Crop crop) {
        long generation = RemoteAccess.generation();
        long revision = AvatarSync.revision();
        String base = PresenceSync.serviceBaseUrl();
        var account = Minecraft.getInstance().getUser();
        return auth.thenApplyAsync(session -> {
            try {
                var body = new JsonObject();
                if (image != null) body.addProperty("png", Base64.getEncoder().encodeToString(AvatarImages.crop(image, crop)));
                if (!RemoteAccess.current(generation) || !PresenceSync.serviceBaseUrl().equals(base)
                        || !session.validFor(base, account.getProfileId(), account.getName())
                        || !account.getProfileId().equals(Minecraft.getInstance().getUser().getProfileId()))
                    throw new IOException("Avatar request cancelled.");
                var connection = PresenceSync.openActionConnection(base + "/avatars/" + action);
                try {
                    CapeRequestPolicy.configure(connection, image != null);
                    connection.setRequestProperty("Authorization", "Bearer " + session.token());
                    if (!action.equals("status")) {
                        byte[] data = body.toString().getBytes(StandardCharsets.UTF_8);
                        connection.setRequestMethod("POST");
                        connection.setDoOutput(true);
                        connection.setRequestProperty("Content-Type", "application/json");
                        connection.setFixedLengthStreamingMode(data.length);
                        try (var output = connection.getOutputStream()) { output.write(data); }
                    }
                    int code = connection.getResponseCode();
                    if (code != 200 && code != 202) throw new IOException(switch (code) {
                        case 403 -> "Uploads are blocked for this account.";
                        case 404 -> "This server does not support avatars.";
                        case 413 -> "Image must not exceed 3 MiB.";
                        case 429 -> "Too many requests. Try again later.";
                        default -> "Avatar request failed.";
                    });
                    try (var stream = connection.getInputStream()) {
                        var response = JsonParser.parseString(new String(stream.readNBytes(4096), StandardCharsets.UTF_8)).getAsJsonObject();
                        String state = response.get("status").getAsString();
                        String hash = response.get("approvedHash").isJsonNull() ? null : response.get("approvedHash").getAsString();
                        boolean approved = hash != null;
                        String label = switch (state) {
                            case "pending" -> "Pending review";
                            case "approved" -> "Approved";
                            case "rejected" -> approved ? "Rejected · previous avatar kept" : "Rejected";
                            default -> "Not submitted";
                        };
                        if (!action.equals("submit")) Minecraft.getInstance().execute(() -> {
                            if (RemoteAccess.current(generation) && PresenceSync.serviceBaseUrl().equals(base)
                                    && session.uuid().equals(Minecraft.getInstance().getUser().getProfileId())) {
                                if (action.equals("remove")) AvatarSync.removed(session.uuid());
                                else AvatarSync.status(session.uuid(), hash, revision);
                            }
                        });
                        return new Status(label, approved || state.equals("pending"));
                    }
                } finally { connection.disconnect(); }
            } catch (IOException e) {
                throw new CompletionException(e);
            } catch (Exception e) {
                throw new CompletionException(new IOException("Avatar request failed.", e));
            }
        });
    }

    public static String failure(Throwable error) {
        while (error instanceof CompletionException && error.getCause() != null) error = error.getCause();
        if (error instanceof java.net.SocketTimeoutException) return "Request timed out. Refresh the review status.";
        if (error.getMessage() == null) return "Avatar request failed.";
        return switch (error.getMessage()) {
            case "Uploads are blocked for this account.", "This server does not support avatars.",
                 "Image must not exceed 3 MiB.", "Too many requests. Try again later.", "Choose a PNG or JPEG image.",
                 "Invalid image dimensions.", "Select a local image file.", "Avatar request cancelled." -> error.getMessage();
            default -> "Avatar request failed.";
        };
    }
}
