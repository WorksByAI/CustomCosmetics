// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.motionblur;

import com.customcosmetics.client.CustomCosmeticsClient;
import com.customcosmetics.gui.CosmeticsScreen;
import com.customcosmetics.config.CosmeticsConfigDir;
import com.customcosmetics.utils.MessageUtils;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.FloatArgumentType;
import java.io.IOException;
import java.nio.file.Path;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;

public final class MotionBlurPort {
    private static final FabricLoader LOADER = FabricLoader.getInstance();
    private static final Path CONFIG_DIR = CosmeticsConfigDir.getCosmeticsConfigDir();
    private static BlurSettings config = new BlurSettings();
    private static long saveAt;

    private MotionBlurPort() {}

    public static BlurSettings getConfig() { return config; }

    public static void updateSettings(Consumer<BlurSettings> update) {
        update.accept(config);
        saveAt = System.currentTimeMillis() + 750;
    }

    public static void flushPendingSave() {
        if (saveAt != 0) save();
    }

    public static void resetSettings() {
        config = new BlurSettings();
        save();
    }

    public static boolean integrated() {
        return !LOADER.isModLoaded("naturalmotionblur") && !LOADER.isModLoaded("vulkanmod")
            && !IntegratedClientPorts.baityProvidesMotionBlur();
    }

    public static void init() {
        if (!integrated()) return;
        load();
        IntegratedClientPorts.launch("motionblur", "NaturalMotionBlurMod");
        var key = KeyMappingHelper.registerKeyMapping(new KeyMapping("Toggle Motion Blur",
            InputConstants.UNKNOWN.getValue(), KeyMapping.Category.MISC));
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> flushPendingSave());
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            if (saveAt != 0 && System.currentTimeMillis() >= saveAt) save();
            while (key.consumeClick()) {
                config.enabled = !config.enabled;
                save();
            }
        });
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registry) -> {
            for (String command : new String[]{"motionblur", "mb"}) dispatcher.register(ClientCommands.literal(command)
                .executes(context -> {
                    CustomCosmeticsClient.requestGui(CosmeticsScreen.Page.MOTION_BLUR);
                    return 1;
                })
                .then(ClientCommands.argument("strength", FloatArgumentType.floatArg(0, 2))
                    .executes(context -> {
                        config.motionBlurStrength = FloatArgumentType.getFloat(context, "strength");
                        save();
                        context.getSource().sendFeedback(MessageUtils.createMessageWithPrefix("Motion blur strength set to " + config.motionBlurStrength));
                        return 1;
                    })));
        });
    }

    private static void load() {
        try {
            config = BlurSettingsFile.load(CONFIG_DIR);
        } catch (IOException | RuntimeException failure) {
            CustomCosmeticsClient.LOGGER.warn("Could not read motion blur settings", failure);
        }
    }

    public static void save() {
        try {
            BlurSettingsFile.save(CONFIG_DIR, config);
            saveAt = 0;
        } catch (IOException failure) {
            saveAt = System.currentTimeMillis() + 30_000;
            CustomCosmeticsClient.LOGGER.warn("Could not save motion blur settings", failure);
        }
    }
}
