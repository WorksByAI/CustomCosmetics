// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import com.customcosmetics.features.accessories.*;
import com.customcosmetics.features.playersize.PlayerSize;
import com.customcosmetics.features.smolpeople.SmolPlayers;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/** Camera bounds in world units, independent of the current animation phase. */
record EquipmentFrame(double center, double scale) {
    static EquipmentFrame fit(AvatarRenderState owner, WardrobeCamera camera, int width, int height) {
        var proportions = PlayerSize.settings(owner.id);
        return fit(((AccessoryRenderState) owner).customcosmetics$accessories(),
            SmolPlayers.shouldApplySmolTo(owner.id), !owner.headEquipment.isEmpty(),
            proportions.x(), proportions.y(), proportions.z(), camera, width, height);
    }

    static EquipmentFrame fit(AccessoriesSettings settings, boolean smol, boolean helmet,
                              double x, double y, double z, WardrobeCamera camera, int width, int height) {
        double body = smol ? .5 : 1;
        double shoulder = 1.5 * body;
        double top = shoulder + (helmet ? .59 : .54);
        double low = -.04 * body, radius = .59 * body, depth = .36 * body;
        for (var slot : AccessoryCatalog.slots()) {
            var part = settings.part(slot.id());
            if (!part.enabled() || AccessoryPlacement.covered(slot.id(), settings)) continue;
            var style = AccessoryCatalog.style(slot.id(), part.style());
            double s = part.scale() * body;
            double dx = Math.abs(part.offset().x()) * body;
            double dy = part.offset().y() * body;
            double dz = Math.abs(part.offset().z()) * body;
            if (MiniMePet.selected(style)) {
                top = Math.max(top, shoulder + 1.04 * s + dy);
                radius = Math.max(radius, .59 + .82 * s + dx);
                depth = Math.max(depth, .26 + .57 * s + dz);
                continue;
            }
            var b = bounds(style);
            double extent = Math.max(-b.minX(), b.maxX()) / 16;
            double high, bottom, side;
            switch (slot.id()) {
                case "wings" -> {
                    double hinge = shoulder - .15 * body;
                    high = hinge + (-b.minY() / 16 + extent * .30) * s;
                    bottom = hinge - (b.maxY() / 16 + extent * .30) * s;
                    side = .16 * body + extent * s;
                    depth = Math.max(depth, .35 * body + extent * .74 * s + dz);
                }
                case "hat", "head", "hair", "ears", "halo" -> {
                    // Smol People cancels the body scale on this bone only.
                    high = shoulder + (slot.id().equals("halo")
                        ? AccessoryHeadLayout.haloHeight(settings, helmet, EquipmentFrame::bounds) + .04 - b.minY() * part.scale() / 16
                        : AccessoryHeadLayout.highest(settings, helmet, EquipmentFrame::bounds));
                    bottom = shoulder - .4 * part.scale();
                    side = (.18 + extent) * part.scale();
                }
                case "shoulder", "pet" -> {
                    high = shoulder + (b.maxY() - b.minY()) * s / 16 + .12 * body;
                    bottom = shoulder - .25 * body;
                    side = .65 + extent * 2 * s;
                }
                case "particles" -> {
                    high = body;
                    bottom = -.21 * body;
                    side = 1.28 * body;
                }
                default -> {
                    high = shoulder + Math.max(0, -b.minY()) * s / 16;
                    bottom = -.04 * body;
                    side = .38 * body + extent * s;
                }
            }
            radius = Math.max(radius, side + dx);
            depth = Math.max(depth, Math.max(-b.minZ(), b.maxZ()) * s / 16 + dz);
            top = Math.max(top, high + dy);
            low = Math.min(low, bottom + dy);
        }
        double feetToTop = (top - low) * y;
        double wide = 2 * radius * x, deep = 2 * depth * z;
        double projectedWidth = PreviewModelFit.projectedWidth(wide, deep, camera.yaw());
        double projectedHeight = PreviewModelFit.projectedHeight(feetToTop, wide, deep, camera.yaw(), camera.pitch());
        // The avatar renderer applies its own 15/16 scale.
        return new EquipmentFrame((top + low) * y * .46875,
            PreviewModelFit.scale(width, height, projectedWidth, projectedHeight) / .9375 * camera.zoom());
    }

    private static AccessoryGeometry.Bounds bounds(AccessoryCatalog.Style style) {
        return AccessoryMeshes.get(style).bounds();
    }
}
