// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.motionblur;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class BlurSettingsFileTest {
    @TempDir Path config;

    @Test void importsUpstreamOnceAndKeepsTheOriginalUntouched() throws Exception {
        Path own = config.resolve("customcosmetics");
        Path foreign = config.resolve("naturalmotionblur.json");
        String original = """
            {"blurAlgorithm":"FRAME_BLENDING","motionBlurStrength":1.6,"recordingOverlayTargetFPS":90}
            """;
        Files.writeString(foreign, original);
        var loaded = BlurSettingsFile.load(own);
        assertEquals(BlurSettings.BlurAlgorithm.FRAME_BLENDING, loaded.blurAlgorithm);
        assertEquals(90, loaded.recordingOverlayTargetFPS);
        assertTrue(Files.isRegularFile(own.resolve("motionblur.json")));
        loaded.motionBlurStrength = 0.7f;
        BlurSettingsFile.save(own, loaded);
        assertEquals(0.7f, BlurSettingsFile.load(own).motionBlurStrength);
        assertEquals(original, Files.readString(foreign));
    }

    @Test void readsLegacyCsbFieldsWithoutCreatingAnUpstreamFile() throws Exception {
        Path own = Files.createDirectory(config.resolve("customcosmetics"));
        Files.writeString(own.resolve("config.json"), """
            {"settings":{"motionBlurEnabled":true,"motionBlurWeighted":true,"motionBlurStrength":9}}
            """);
        var loaded = BlurSettingsFile.load(own);
        assertTrue(loaded.enabled);
        assertEquals(BlurSettings.BlurProfile.WEIGHTED, loaded.blurProfile);
        assertEquals(2f, loaded.motionBlurStrength);
        assertTrue(Files.isRegularFile(own.resolve("motionblur.json")));
        assertFalse(Files.exists(config.resolve("naturalmotionblur.json")));
    }
}
