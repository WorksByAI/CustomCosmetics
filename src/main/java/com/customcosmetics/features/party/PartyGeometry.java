// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.party;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4fc;
/** Solid quads and small edge prisms avoid version-dependent line shader formats. */
public final class PartyGeometry{
    private PartyGeometry(){}
    // Each bit selects the high endpoint for X, Y or Z. Keep the six vanilla face windings.
    private static final int[] CORNERS = {
        0, 1, 3, 2,   5, 4, 6, 7,   4, 0, 2, 6,
        1, 5, 7, 3,   2, 3, 7, 6,   4, 5, 1, 0
    };

    public static void box(VertexConsumer v, Matrix4fc pose, double x0, double y0, double z0,
                           double x1, double y1, double z1, int color) {
        for (int corner : CORNERS) {
            float x = (float)((corner & 1) == 0 ? x0 : x1);
            float y = (float)((corner & 2) == 0 ? y0 : y1);
            float z = (float)((corner & 4) == 0 ? z0 : z1);
            v.addVertex(pose, x, y, z).setColor(color);
        }
    }

    public static void outline(VertexConsumer v, Matrix4fc pose, double x0, double y0, double z0,
                               double x1, double y1, double z1, double t, int color) {
        for (int i = 0; i < 4; i++) {
            double x = (i & 2) == 0 ? x0 : x1;
            double y = (i & 1) == 0 ? y0 : y1;
            box(v, pose, x-t, y-t, z0-t, x+t, y+t, z1+t, color);
        }
        for (int i = 0; i < 4; i++) {
            double x = (i & 2) == 0 ? x0 : x1;
            double z = (i & 1) == 0 ? z0 : z1;
            box(v, pose, x-t, y0-t, z-t, x+t, y1+t, z+t, color);
        }
        for (int i = 0; i < 4; i++) {
            double y = (i & 2) == 0 ? y0 : y1;
            double z = (i & 1) == 0 ? z0 : z1;
            box(v, pose, x0-t, y-t, z-t, x1+t, y+t, z+t, color);
        }
    }
}
