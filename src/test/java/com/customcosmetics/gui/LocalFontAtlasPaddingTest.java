// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class LocalFontAtlasPaddingTest {
    @Test
    void clearsGrayscaleAtlasesOnVulkan() {
        assertTrue(LocalFontAtlasPadding.needsClear("Vulkan", false));
    }

    @Test
    void doesNotUploadLuminancePixelsToColoredAtlases() {
        assertFalse(LocalFontAtlasPadding.needsClear("Vulkan", true));
    }

    @Test
    void preservesOpenGlAndUnknownBackends() {
        assertFalse(LocalFontAtlasPadding.needsClear("OpenGL", false));
        assertFalse(LocalFontAtlasPadding.needsClear(null, false));
        assertFalse(LocalFontAtlasPadding.needsClear("Vulkan (unverified)", false));
    }
}
