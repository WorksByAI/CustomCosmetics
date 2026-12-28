// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.accessories;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;

import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;

import static com.customcosmetics.features.accessories.AccessoryGeometry.Bounds;

/**
 * Continuous bending for flexible surfaces. A cubic displacement starts with zero
 * slope at the pinned end. Shared vertices get identical offsets even across colours
 * and UV seams. The stock model parts stay immutable for deferred draws.
 */
record AccessoryFlex(float ax, float ay, float az, float start,
                     float x2, float y2, float z2, float x3, float y3, float z3, boolean mirrored) {
    private static final Map<ModelPart, ModelPart.Polygon[]> SURFACES = new WeakHashMap<>();

    // The axis and start are normalized to [0,1]. Both displacements are transverse,
    // so the shear has determinant 1 and its inverse transpose is inexpensive.
    private static AccessoryFlex bend(float x, float y, float z, float start,
                                      double tipX, double tipY, double tipZ,
                                      double arcX, double arcY, double arcZ) {
        return new AccessoryFlex(x, y, z, start,
            (float) (tipX + 4 * arcX), (float) (tipY + 4 * arcY), (float) (tipZ + 4 * arcZ),
            (float) (-4 * arcX), (float) (-4 * arcY), (float) (-4 * arcZ), false);
    }

    static AccessoryFlex forStyle(String slot, AccessoryCatalog.Style style, Bounds b,
                                   AccessoryMotion motion, double speed, int side) {
        double t = motion.time(), walk = motion.stride(), sway = motion.sway();
        switch (slot) {
            case "wings" -> {
                if (speed == 0 || style.id().equals("mechanical") || style.id().equals("clockwork")) return null;
                boolean insect = switch (style.id()) {
                    case "butterfly", "pixie", "moth", "moonlace" -> true;
                    default -> false;
                };
                double phase = wingPhase(style, t, speed);
                double span = b.maxX() * (1 - .62 * motion.flight());
                double lag = Math.sin(phase - 1.16), lead = Math.sin(phase - .42);
                double down = insect ? .047 : .13;
                double sweep = insect ? .17 : .086;
                return bend(1 / b.maxX(), 0, 0, 0, 0, span * down * lag,
                    span * sweep * (.68 + Math.cos(phase - .95)), 0, span * down * .42 * lead,
                    span * sweep * .36 * Math.cos(phase - .32));
            }
            case "tail" -> {
                if (style.id().equals("rabbit")) return null;
                float inverse = 1 / (b.maxZ() - b.minZ());
                double phase = t * (.112 + (style.id().equals("cat") ? .016 : 0));
                double length = b.maxZ() - b.minZ();
                double wave = Math.sin(phase - 1.3) + .31 * Math.sin(t * .059);
                return bend(0, 0, inverse, b.minZ() * inverse,
                    length * (.27 * wave + .16 * sway - .14 * motion.turn()),
                    length * (.14 * Math.sin(phase * 1.42) - .2 * walk), 0,
                    length * .14 * Math.sin(phase), length * .07 * Math.cos(phase), 0);
            }
            case "ears" -> {
                if (style.kind().equals("horns")) return null;
                double twitch = motion.earTwitch(side);
                if (AccessoryHeadLayout.sideEars(style)) {
                    return bend(1 / Math.max(1, b.maxX()), 0, 0, 0, 0,
                        .16 * motion.breath() + .42 * twitch, .42 * walk, 0, 0, 0);
                }
                double length = Math.max(1, -b.minY());
                double trail = .028 * Math.sin(t * .14 + side * .5) + .063 * twitch;
                return bend(0, (float) (-1 / length), 0, 0, length * trail, 0,
                    length * (.085 * walk - .047 * sway * side), 0, 0, .025 * length * motion.breath());
            }
            case "hair" -> {
                if (b.maxY() <= -4) return null;
                float inv = 1 / (b.maxY() + 4);
                return bend(0, inv, 0, -4 * inv, .58 * Math.sin(t * .084) - .93 * sway + motion.turn(),
                    0, .47 + walk * 1.7 + .4 * motion.breath(), .33 * motion.breath(), 0, .23 * walk);
            }
            case "neck" -> {
                float inv = 1 / Math.max(1, b.maxY() - 1.4f);
                double length = Math.max(1, b.maxY() - 1.4);
                return bend(0, inv, 0, 1.4f * inv, length * (.076 * Math.sin(t * .094) - .12 * sway),
                    0, -length * (.035 + .16 * walk + .03 * motion.breath()), .18 * motion.breath(), 0, 0);
            }
            case "hat", "head" -> {
                float root = slot.equals("hat") ? -2.4f : -8.4f;
                if (b.minY() >= root - 1 || style.id().equals("top") || style.id().equals("red_mushroom")) return null;
                float inv = 1 / (b.minY() - root);
                return bend(0, inv, 0, root * inv, (.044 * motion.breath() - .084 * sway) / inv,
                    0, -(.022 * Math.sin(t * .125) + .073 * walk) / inv, 0, 0, 0);
            }
            case "face" -> {
                if (!style.id().equals("monocle")) return null;
                return bend(0, .28f, 0, -.5f, .31 * motion.breath() + .48 * sway, 0, -.35 * walk, 0, 0, 0);
            }
            case "pet", "shoulder" -> {
                if (style.kind().equals("slime") || style.kind().equals("end_crystal")) return null;
                if (style.id().equals("cat") || style.id().equals("mooncat")) {
                    float inv = 1 / (b.maxZ() - 1.9f);
                    return bend(0, 0, inv, 1.9f * inv, .84 * Math.sin(t * .16), .38 * motion.breath(), 0,
                        .29 * Math.sin(t * .16 + .8), 0, 0);
                }
                // Mirror the bend at the spine. The face, feet and wing roots stay still.
                boolean bee = style.id().equals("bee");
                boolean owl = style.id().equals("owl") || style.id().equals("snowowl");
                double flap = Math.sin(t * (bee ? 1.32 : owl ? .26 : .34));
                if (owl && slot.equals("shoulder")) flap *= .28 + .72 * AccessoryMotion.pulse(t * .059, .5);
                double stroke = flap * (bee ? .82 : owl ? .64 : 1.12);
                float start = bee ? 2.15f : 2.42f;
                float inv = 1 / (Math.max(b.maxX(), bee ? 3.85f : 3.7f) - start);
                return new AccessoryFlex(inv, 0, 0, start * inv, 0, (float) stroke, 0, 0, 0, 0, true);
            }
            default -> { return null; }
        }
    }

    static double wingPhase(AccessoryCatalog.Style style, double time, double speed) {
        double frequency = switch (style.id()) {
            case "butterfly", "pixie", "moth", "moonlace" -> .205;
            case "ender_dragon", "dragon", "emberdrake" -> .084;
            case "elytra", "crystal", "astralglass" -> .068;
            default -> .113;
        };
        return time * frequency * speed;
    }

    static AccessoryFlex hem(AccessoryMotion m, int side) {
        return bend(0, .2f, 0, .1f, side * (.14 + .23 * m.bounce()), 0,
            .11 * m.breath() + .46 * m.stride() - .24 * side * m.sway(), 0, 0, .1 * m.stride());
    }

    float weight(float x, float y, float z) {
        return Math.clamp((mirrored ? Math.abs(x) : x) * ax + y * ay + z * az - start, 0, 1);
    }

    static void submit(SubmitNodeCollector queue, PoseStack pose, ModelPart part, RenderType type,
                       int light, int argb, AccessoryFlex bend) {
        var faces = SURFACES.computeIfAbsent(part, AccessoryFlex::surfaces);
        queue.submitCustomGeometry(pose, type, (matrix, buffer) -> {
            if (bend == null) drawRigid(faces, matrix, buffer, light, argb);
            else bend.draw(faces, matrix, buffer, light, argb);
        });
    }

    private static void drawRigid(ModelPart.Polygon[] faces, PoseStack.Pose pose, VertexConsumer out,
                                  int light, int color) {
        for (var face : faces) {
            var n = face.normal();
            for (var v : face.vertices()) {
                out.addVertex(pose, v.x() / 16, v.y() / 16, v.z() / 16).setColor(color).setUv(v.u(), v.v())
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, n.x(), n.y(), n.z());
            }
        }
    }

    private static ModelPart.Polygon[] surfaces(ModelPart part) {
        var result = new ArrayList<ModelPart.Polygon>();
        part.visit(new PoseStack(), (pose, path, index, cube) -> {
            for (var face : cube.polygons) {
                // The last cube of an irregular mesh may contain padding faces.
                var first = face.vertices()[0];
                var next = face.vertices()[1];
                if (first.x() == next.x() && first.y() == next.y() && first.z() == next.z()) continue;
                result.add(face);
            }
        });
        return result.toArray(ModelPart.Polygon[]::new);
    }

    private void draw(ModelPart.Polygon[] faces, PoseStack.Pose pose, VertexConsumer out, int light, int color) {
        for (var face : faces) {
            var n = face.normal();
            float nx = n.x(), ny = n.y(), nz = n.z();
            float d2 = 2 * (x2 * nx + y2 * ny + z2 * nz);
            float d3 = 3 * (x3 * nx + y3 * ny + z3 * nz);
            for (var v : face.vertices()) {
                float t = weight(v.x(), v.y(), v.z());
                float u = t * t;
                float x = v.x() + u * (x2 + t * x3);
                float y = v.y() + u * (y2 + t * y3);
                float z = v.z() + u * (z2 + t * z3);
                float dn = t * (d2 + t * d3);
                float normalX = nx - (mirrored ? Math.copySign(ax, v.x()) : ax) * dn, normalY = ny - ay * dn, normalZ = nz - az * dn;
                float inv = (float) (1 / Math.sqrt(normalX * normalX + normalY * normalY + normalZ * normalZ));
                out.addVertex(pose, x / 16, y / 16, z / 16).setColor(color).setUv(v.u(), v.v())
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                    .setNormal(pose, normalX * inv, normalY * inv, normalZ * inv);
            }
        }
    }
}
