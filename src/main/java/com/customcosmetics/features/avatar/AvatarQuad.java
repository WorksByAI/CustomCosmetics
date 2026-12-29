// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.avatar;

import com.customcosmetics.config.ConfigManager.AvatarPosition;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;

/** Both vanilla and sharing labels are centered, spanning textLeft to -textLeft. */
record AvatarQuad(float left, float top, float right, float bottom) implements SubmitNodeCollector.CustomGeometryRenderer {
    static AvatarQuad place(int percent, AvatarPosition position, float textLeft) {
        float half = 7f * percent / 100f;
        float edge = -textLeft + 3f;
        // Center on the eight-pixel glyph row. Grow away from the name on either side.
        return switch (position) {
            case ABOVE -> new AvatarQuad(-half, -3f - 2 * half, half, -3f);
            case LEFT -> new AvatarQuad(-edge - 2 * half, 4f - half, -edge, 4f + half);
            case RIGHT -> new AvatarQuad(edge, 4f - half, edge + 2 * half, 4f + half);
        };
    }

    @Override public void render(PoseStack.Pose matrix, VertexConsumer vertices) {
        var p = matrix.pose();
        vertices.addVertex(p, left,  top,    0).setColor(-1).setUv(0, 0).setLight(0xF000F0);
        vertices.addVertex(p, left,  bottom, 0).setColor(-1).setUv(0, 1).setLight(0xF000F0);
        vertices.addVertex(p, right, bottom, 0).setColor(-1).setUv(1, 1).setLight(0xF000F0);
        vertices.addVertex(p, right, top,    0).setColor(-1).setUv(1, 0).setLight(0xF000F0);
    }
}
