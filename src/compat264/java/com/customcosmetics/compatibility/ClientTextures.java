// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.compatibility;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

/** Render-thread uploads. The 26.4 external provider borrows an already uploaded texture across reloads. */
public final class ClientTextures {
    private static final Map<Identifier, TextureResources> owned = new HashMap<>();

    static {
        // A crop screen may still be open when the client shuts down.
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            for (var id : owned.keySet().toArray(Identifier[]::new)) release(id);
        });
    }

    private ClientTextures() {}

    public static void register(Identifier id, String label, NativeImage pixels) {
        TextureResources texture;
        try (pixels) {
            texture = TextureResources.from2dImage(() -> label, pixels);
        }
        try {
            Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(texture));
        } catch (RuntimeException | Error failure) {
            texture.close();
            throw failure;
        }
        var previous = owned.put(id, texture);
        if (previous != null) previous.close();
    }

    public static void release(Identifier id) {
        var texture = owned.remove(id);
        if (texture == null) return;
        try {
            Minecraft.getInstance().getTextureManager().release(id);
        } finally {
            texture.close();
        }
    }
}
