// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.compatibility;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Render-thread uploads. On 26.2 and 26.3 the texture manager owns the image and GPU handle. */
public final class ClientTextures {
    private ClientTextures() {}

    public static void register(Identifier id, String label, NativeImage pixels) {
        DynamicTexture texture;
        try {
            texture = new DynamicTexture(() -> label, pixels);
        } catch (RuntimeException | Error failure) {
            pixels.close();
            throw failure;
        }
        try {
            Minecraft.getInstance().getTextureManager().register(id, texture);
        } catch (RuntimeException | Error failure) {
            texture.close();
            throw failure;
        }
    }

    public static void release(Identifier id) {
        Minecraft.getInstance().getTextureManager().release(id);
    }
}
