// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.accessories;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

import static com.customcosmetics.features.accessories.AccessoryGeometry.Bounds;

/** The outer renderer already applies entity and Player Size scales. Measure only local pixels here. */
public final class AccessoryModelFit {
    private static final Map<ModelPart, Bounds> CACHE = Collections.synchronizedMap(new WeakHashMap<>());

    private AccessoryModelFit() {}

    public static Bounds bounds(ModelPart part) {
        return CACHE.computeIfAbsent(part, AccessoryModelFit::measure);
    }

    private static Bounds measure(ModelPart part) {
        float[] a = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE,
            -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        part.visit(new PoseStack(), (pose, path, index, cube) -> {
            if (!path.isEmpty()) return; // no sleeves, hat or other child geometry
            for (var face : cube.polygons) for (var v : face.vertices()) {
                a[0] = Math.min(a[0], v.x());
                a[1] = Math.min(a[1], v.y());
                a[2] = Math.min(a[2], v.z());
                a[3] = Math.max(a[3], v.x());
                a[4] = Math.max(a[4], v.y());
                a[5] = Math.max(a[5], v.z());
            }
        });
        if (a[0] != Float.MAX_VALUE) return new Bounds(a[0], a[1], a[2], a[3], a[4], a[5]);
        return new Bounds(-2, -2, -2, 2, 10, 2);
    }

    static void head(PoseStack pose, ModelPart bone) {
        var b = bounds(bone);
        bone.translateAndRotate(pose);
        pose.translate((b.minX() + b.maxX()) / 32, b.maxY() / 16, (b.minZ() + b.maxZ()) / 32);
        pose.scale((b.maxX() - b.minX()) / 8, (b.maxY() - b.minY()) / 8, (b.maxZ() - b.minZ()) / 8);
    }

    /** Shoulder accessories follow the shoulder pivot but stay upright when an arm swings. */
    static void shoulder(PoseStack pose, ModelPart arm) {
        pose.translate(arm.x / 16, (arm.y + bounds(arm).minY() * arm.yScale) / 16, arm.z / 16);
    }

    static double shoulderEdge(ModelPart arm) {
        var b = bounds(arm);
        double edge = arm.x < 0 ? -b.minX() : b.maxX();
        return (Math.abs(arm.x) + edge * arm.xScale) / 16;
    }

    static double headEdge(PlayerModel model, double halfWidth) {
        var head = model.head;
        var b = bounds(head);
        double w = (b.maxX() - b.minX()) / 8 * head.xScale;
        double d = (b.maxZ() - b.minZ()) / 8 * head.zScale;
        // Use the swept outline of a turning head so the pet never darts sideways with the camera.
        return Math.abs(head.x / 16) + halfWidth * Math.hypot(w, d);
    }

    public static void garment(PoseStack pose, ModelPart bone, double size, double armor,
                        double width, double height, double depth, double pivotY) {
        var fit = AccessoryPlacement.garment(bounds(bone), size, armor, width, height, depth, pivotY, width == 4.8);
        bone.translateAndRotate(pose);
        pose.translate(fit.centerX(), fit.centerY(), fit.centerZ());
        pose.scale((float) fit.x(), (float) fit.y(), (float) fit.z());
        pose.translate(0, -fit.originY(), 0);
    }
}
