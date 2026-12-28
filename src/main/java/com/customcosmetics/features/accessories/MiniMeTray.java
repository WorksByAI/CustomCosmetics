// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.accessories;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;

import static com.customcosmetics.features.accessories.AccessoryGeometry.*;

/** A stepped lacquer tray with two open handles, a contrasting inlay and a small keel. */
final class MiniMeTray {
    private static final ModelPart DECK, RIM, SHADOW, STUDS;

    static {
        var deck = new Builder();
        var rim = new Builder();
        var shadow = new Builder();
        var studs = new Builder();
        float y = (float) MiniMePet.SEAT * 16;
        box(deck, 0, y + .55f, 2, 18, 1.1f, 7);
        box(rim, 0, y + 1.26f, 2, 18.16f, .38f, 7.16f);
        box(shadow, 0, y + 1.8f, 2, 16.8f, .73f, 6.4f);
        box(deck, 0, y + 2.22f, 2, 13, .27f, 5);
        box(rim, 0, y - .26f, 5.18f, 16, .55f, .68f);
        for (int side : new int[]{-1, 1}) {
            box(deck, side * 9.4f, y + .57f, 2, .86f, 1, 5);
            box(rim, side * 9.55f, y - 1.34f, 2, .76f, .55f, 4.8f);
            for (float z : new float[]{0, 4}) {
                box(rim, side * 9.55f, y - .39f, z, .68f, 2.08f, .68f);
                box(studs, side * 9.55f, y - 1.66f, z, .54f, .27f, .54f);
            }
            box(shadow, side * 6.15f, y + .55f, -1.52f, 2.8f, .45f, .2f);
            box(studs, side * 6.15f, y + .55f, -1.66f, .55f, .48f, .18f);
        }
        box(rim, 0, y + .55f, 5.51f, 3.3f, 1, .23f);
        box(shadow, 0, y + .55f, 5.68f, 2.5f, .62f, .15f);
        box(studs, 0, y + .55f, 5.79f, .6f, .65f, .18f);
        DECK = AccessoryModelBake.bake(deck);
        RIM = AccessoryModelBake.bake(rim);
        SHADOW = AccessoryModelBake.bake(shadow);
        STUDS = AccessoryModelBake.bake(studs);
    }

    private MiniMeTray() {}

    private static void box(Builder group, float x, float y, float z, float w, float h, float d) {
        var piece = new Builder();
        piece.box(w, h, d, .09f, 0);
        group.add(piece, new Point(x, y, z), 0, 0, 0);
    }

    static void submit(SubmitNodeCollector queue, PoseStack pose, int light, AccessoriesSettings.Part pet) {
        pose.pushPose();
        pose.translate(0, 0, 1.1 / 16);
        AccessoryLayer.trayPart(queue, pose, DECK, light, pet.color());
        AccessoryLayer.trayPart(queue, pose, RIM, light, pet.accent());
        AccessoryLayer.trayPart(queue, pose, SHADOW, light, 0x332639);
        AccessoryLayer.trayPart(queue, pose, STUDS, light, 0xfff4c6);
        pose.popPose();
    }
}
