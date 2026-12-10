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

    @Test void roundTripsIntegratedControlsAndRestartsWithSpoutOff() throws Exception {
        Path own = config.resolve("customcosmetics");
        var settings = new BlurSettings();
        settings.enabled = true;
        settings.refreshRateScaling = false;
        settings.motionBlurStrength = 1.4f;
        settings.blurAlgorithm = BlurSettings.BlurAlgorithm.HYBRID_BLENDING;
        settings.blurProfile = BlurSettings.BlurProfile.WEIGHTED;
        settings.recordingOverlayEnabled = true;
        settings.recordingOverlayTargetFPS = 144;
        BlurSettingsFile.save(own, settings);

        var loaded = BlurSettingsFile.load(own);
        assertTrue(loaded.enabled);
        assertFalse(loaded.refreshRateScaling);
        assertEquals(1.4f, loaded.motionBlurStrength);
        assertEquals(BlurSettings.BlurAlgorithm.HYBRID_BLENDING, loaded.blurAlgorithm);
        assertEquals(BlurSettings.BlurProfile.WEIGHTED, loaded.blurProfile);
        assertFalse(loaded.recordingOverlayEnabled);
        assertEquals(144, loaded.recordingOverlayTargetFPS);
        assertFalse(Files.exists(config.resolve("naturalmotionblur.json")));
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
