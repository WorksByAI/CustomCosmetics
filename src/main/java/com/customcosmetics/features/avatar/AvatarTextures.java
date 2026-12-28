// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.avatar;

import com.mojang.blaze3d.platform.NativeImage;
import java.awt.image.BufferedImage;
import com.customcosmetics.compatibility.ClientTextures;
import net.minecraft.resources.Identifier;

public final class AvatarTextures {
    private AvatarTextures() {}

    /** Convert off the render thread, then transfer ownership to the client texture uploader. */
    public static NativeImage pixels(BufferedImage source) {
        int width = source.getWidth(), height = source.getHeight();
        var pixels = new NativeImage(width, height, false);
        try {
            var row = new int[width];
            for (int y = 0; y < height; y++) {
                source.getRGB(0, y, width, 1, row, 0, width);
                for (int x = 0; x < width; x++) pixels.setPixel(x, y, row[x]);
            }
            return pixels;
        } catch (RuntimeException | Error error) {
            pixels.close();
            throw error;
        }
    }

    public static Identifier register(String key, NativeImage pixels) {
        var id = Identifier.fromNamespaceAndPath("customcosmetics", "avatar/" + key);
        ClientTextures.register(id, "CustomSkyBlock avatar", pixels);
        return id;
    }

    public static void release(Identifier id) {
        if (id != null) ClientTextures.release(id);
    }
}
