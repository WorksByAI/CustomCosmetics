// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

/** Padding policy for an owned, linearly filtered font atlas. */
public final class LocalFontAtlasPadding {
    private LocalFontAtlasPadding() {}

    public static boolean needsClear(String activeBackendName, boolean colored) {
        return !colored && "Vulkan".equals(activeBackendName);
    }
}
