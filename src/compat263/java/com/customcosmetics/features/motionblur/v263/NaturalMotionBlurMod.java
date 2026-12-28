// SPDX-License-Identifier: LGPL-3.0-only
package com.customcosmetics.features.motionblur.v263;

import com.customcosmetics.features.motionblur.v263.recording.RecordingShaderManager;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

public final class NaturalMotionBlurMod implements net.fabricmc.api.ClientModInitializer {
    public static final String ID = "csb_motionblur_263";

    @Override public void onInitializeClient() {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(ShaderManager::invalidate));
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            // Free frame history and UBOs while Minecraft's graphics device is still alive.
            ShaderManager.invalidate();
            RecordingShaderManager.destroyOnRenderThread();
        });
        Runtime.getRuntime().addShutdownHook(new Thread(RecordingShaderManager::destroyFromAnyThread,
            "csb-spout-cleanup"));
    }
}
