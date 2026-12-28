// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.accessories;

import java.util.function.Function;
import static com.customcosmetics.features.accessories.AccessoryGeometry.Bounds;

/** Attachment points in the head bone's local frame. A brim and a hanging ear cup
 * have different contact points, even when their bounding boxes have the same height. */
public final class AccessoryHeadLayout {
    private AccessoryHeadLayout() {}

    static double shellScale(String slot, AccessoriesSettings.Part part, boolean helmet) {
        double outer = switch (slot) {
            case "head" -> helmet ? 1.18 : 1.04;
            case "hair" -> helmet ? 1.26 : 1.115;
            default -> helmet ? 1.26 : 1.12;
        };
        return outer * AccessoryPlacement.size(slot, part);
    }

    private static String shell(AccessoriesSettings s) {
        return s.part("head").enabled() ? "head" : s.part("hair").enabled() ? "hair" : null;
    }

    static double halfWidth(AccessoriesSettings s, boolean helmet, Function<AccessoryCatalog.Style, Bounds> geometry) {
        double half = helmet ? .32 : .28125;
        String slot = shell(s);
        if (slot == null) return half;
        var part = s.part(slot);
        var b = geometry.apply(AccessoryCatalog.style(slot, part.style()));
        return Math.max(half, Math.max(-b.minX(), b.maxX()) * shellScale(slot, part, helmet) / 16);
    }

    public static double baseHeight(AccessoriesSettings s, boolean helmet, Function<AccessoryCatalog.Style, Bounds> geometry) {
        double top = helmet ? .5625 : .50;
        String slot = shell(s);
        if (slot == null) return top;
        var part = s.part(slot);
        var b = geometry.apply(AccessoryCatalog.style(slot, part.style()));
        return Math.max(top, .25 - (b.minY() + 4) * shellScale(slot, part, helmet) / 16);
    }

    static double hatScale(AccessoriesSettings s, boolean helmet, Function<AccessoryCatalog.Style, Bounds> geometry) {
        var hat = s.part("hat");
        return switch (hat.style()) {
            case "headphones", "ushanka" -> Math.max(hat.scale(), halfWidth(s, helmet, geometry) * 16 / 4.1);
            default -> hat.scale();
        };
    }

    public static double hatHeight(AccessoriesSettings s, boolean helmet, Function<AccessoryCatalog.Style, Bounds> geometry) {
        var hat = s.part("hat");
        var b = geometry.apply(AccessoryCatalog.style("hat", hat.style()));
        double seat = switch (hat.style()) {
            case "headphones" -> -.24; // underside of the band, not the speaker
            case "ushanka" -> .34;
            case "cap", "roseberet" -> .35;
            default -> Math.min(.55, b.maxY()) - .08;
        };
        return baseHeight(s, helmet, geometry) + seat * hatScale(s, helmet, geometry) / 16;
    }

    static boolean sideEars(AccessoryCatalog.Style style) {
        return style.kind().equals("ears") && (style.variant() == 4 || style.variant() == 5);
    }

    public static double earHeight(AccessoriesSettings s, boolean helmet, Function<AccessoryCatalog.Style, Bounds> geometry) {
        var ear = s.ears();
        var style = AccessoryCatalog.style("ears", ear.style());
        if (sideEars(style)) return .25;
        var hat = s.part("hat");
        double seat = baseHeight(s, helmet, geometry);
        if (hat.enabled()) {
            // Ears emerge through the brim or the fabric. No hovering past the outer edge.
            double rise = switch (hat.style()) {
                case "beanie", "cap", "roseberet", "ushanka" -> 2.3;
                case "red_mushroom" -> 3.2;
                case "headphones", "flowers" -> .18;
                default -> .46;
            };
            seat = hatHeight(s, helmet, geometry) + rise * hatScale(s, helmet, geometry) / 16;
        }
        return seat + (Math.clamp(geometry.apply(style).maxY(), 0, 1) - .15) * ear.scale() / 16;
    }

    public static double earX(AccessoriesSettings s, Function<AccessoryCatalog.Style, Bounds> geometry) {
        return earX(s, false, geometry);
    }

    public static double earX(AccessoriesSettings s, boolean helmet, Function<AccessoryCatalog.Style, Bounds> geometry) {
        var style = AccessoryCatalog.style("ears", s.ears().style());
        double half = halfWidth(s, helmet, geometry);
        if (sideEars(style)) {
            var ear = AccessoryPlacement.rotated(geometry.apply(style), 0, 0, .13f);
            return half - (ear.minX() + .24) * s.ears().scale() / 16;
        }
        var hat = s.part("hat");
        double x = half * .68;
        if (!hat.enabled()) return x;
        var b = geometry.apply(AccessoryCatalog.style("hat", hat.style()));
        double width = Math.max(-b.minX(), b.maxX()) * hatScale(s, helmet, geometry) / 16;
        return Math.max(x, width * .72);
    }

    public static double haloHeight(AccessoriesSettings s, Function<AccessoryCatalog.Style, Bounds> geometry) {
        return haloHeight(s, false, geometry);
    }

    public static double haloHeight(AccessoriesSettings s, boolean helmet, Function<AccessoryCatalog.Style, Bounds> geometry) {
        double highest = highest(s, helmet, geometry);
        var halo = s.halo();
        var b = geometry.apply(AccessoryCatalog.style("halo", halo.style()));
        double bottom = (Math.max(0, b.maxY()) + .09 * Math.max(-b.minX(), b.maxX())) * halo.scale() / 16;
        return Math.max(.74, highest + .135 + bottom);
    }

    public static double highest(AccessoriesSettings s, boolean helmet, Function<AccessoryCatalog.Style, Bounds> geometry) {
        double highest = baseHeight(s, helmet, geometry);
        var hat = s.part("hat");
        if (hat.enabled()) {
            var b = geometry.apply(AccessoryCatalog.style("hat", hat.style()));
            highest = Math.max(highest, hatHeight(s, helmet, geometry) - b.minY() * hatScale(s, helmet, geometry) / 16);
        }
        if (s.ears().enabled()) {
            var b = geometry.apply(AccessoryCatalog.style("ears", s.ears().style()));
            // Include the full range of ear flicks, even at the largest size.
            double radius = Math.hypot(Math.max(-b.minX(), b.maxX()), Math.hypot(b.minY(), Math.max(-b.minZ(), b.maxZ())));
            highest = Math.max(highest, earHeight(s, helmet, geometry) + radius * s.ears().scale() / 16);
        }
        return highest;
    }
}
