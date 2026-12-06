// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.gameplay;

import com.customcosmetics.client.CustomCosmeticsClient;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.Screen;

public final class NaturalMotionBlurIntegration {
    private static final String MOD_ID = "naturalmotionblur";
    private static final String CONFIG_CLASS = "net.natural.motionblur.config.ConfigManager";

    public static boolean available() {
        return FabricLoader.getInstance().isModLoaded(MOD_ID);
    }

    public static Screen open(Screen parent) {
        try {
            return (Screen) Class.forName(CONFIG_CLASS).getMethod("createConfigScreen", Screen.class).invoke(null, parent);
        } catch (ReflectiveOperationException | LinkageError error) {
            CustomCosmeticsClient.LOGGER.warn("Could not open Natural Motion Blur configuration", error);
            return parent;
        }
    }
}
