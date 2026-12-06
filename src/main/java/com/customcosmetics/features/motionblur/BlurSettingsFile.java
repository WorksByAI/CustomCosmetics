// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.motionblur;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

final class BlurSettingsFile {
    private static final String FILE = "motionblur.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private BlurSettingsFile() {}

    static BlurSettings load(Path directory) throws IOException {
        Path own = directory.resolve(FILE);
        Path source = Files.exists(own) ? own : directory.resolveSibling("naturalmotionblur.json");
        BlurSettings result;
        if (Files.isRegularFile(source)) {
            result = GSON.fromJson(Files.readString(source), BlurSettings.class);
            if (result == null) result = new BlurSettings();
        } else {
            result = new BlurSettings();
            Path legacy = directory.resolve("config.json");
            if (!Files.isRegularFile(legacy)) return result;
            var old = JsonParser.parseString(Files.readString(legacy)).getAsJsonObject().getAsJsonObject("settings");
            if (old == null || old.keySet().stream().noneMatch(k -> k.startsWith("motionBlur"))) return result;
            if (old.has("motionBlurEnabled")) result.enabled = old.get("motionBlurEnabled").getAsBoolean();
            if (old.has("motionBlurStrength")) result.motionBlurStrength = old.get("motionBlurStrength").getAsFloat();
            if (old.has("motionBlurRefreshRate")) result.refreshRateScaling = old.get("motionBlurRefreshRate").getAsBoolean();
            if (old.has("motionBlurWeighted") && old.get("motionBlurWeighted").getAsBoolean())
                result.blurProfile = BlurSettings.BlurProfile.WEIGHTED;
        }
        if (result.blurAlgorithm == null) result.blurAlgorithm = BlurSettings.BlurAlgorithm.VELOCITY_BASED;
        if (result.blurProfile == null) result.blurProfile = BlurSettings.BlurProfile.UNIFORM;
        result.recordingOverlayTargetFPS = Math.clamp(result.recordingOverlayTargetFPS, 24, 240);
        result.motionBlurStrength = Float.isFinite(result.motionBlurStrength) ? Math.clamp(result.motionBlurStrength, 0, 2) : 1;
        if (!source.equals(own)) save(directory, result);
        return result;
    }

    static void save(Path directory, BlurSettings settings) throws IOException {
        Files.createDirectories(directory);
        Path pending = Files.createTempFile(directory, "csb-motionblur-", ".tmp");
        try {
            Files.writeString(pending, GSON.toJson(settings));
            Path target = directory.resolve(FILE);
            try {
                Files.move(pending, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(pending, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(pending);
        }
    }
}
