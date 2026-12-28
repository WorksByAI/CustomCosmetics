// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.accessories;

import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Matrix4f;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

import static com.customcosmetics.features.accessories.AccessoryGeometry.Bounds;
import static com.customcosmetics.features.accessories.AccessoryPlacement.*;

/** Poses one wearer's equipment. Coordinates are local to a bone, in blocks unless explicitly in pixels. */
record AccessoryRig(PlayerModel model, AvatarRenderState state, AccessoriesSettings settings,
                    AccessoryMotion motion, Matrix4f rotation) {
    private static Bounds geometry(AccessoryCatalog.Style style) { return AccessoryMeshes.get(style).bounds(); }
    private ModelPart arm(int side) { return side < 0 ? model.rightArm : model.leftArm; }
    private ModelPart leg(int side) { return side < 0 ? model.rightLeg : model.leftLeg; }
    private double chestArmor() { return state.chestEquipment.isEmpty() ? 0 : 1.05; }
    private double legArmor() { return state.legsEquipment.isEmpty() ? 0 : .5; }
    private boolean helmet() { return !state.headEquipment.isEmpty(); }
    boolean nearby() { return state.distanceToCameraSq < 32 * 32; }

    private double skinRear() {
        return (AccessoryModelFit.bounds(model.body).maxZ() + .4 + chestArmor()) / 16;
    }

    private static void scale(PoseStack pose, double size) {
        pose.scale((float) size, (float) size, (float) size);
    }

    private void pitch(PoseStack pose, double angle) { pose.mulPose(rotation.rotationX((float) angle)); }
    private void yaw(PoseStack pose, double angle) { pose.mulPose(rotation.rotationY((float) angle)); }
    private void roll(PoseStack pose, double angle) { pose.mulPose(rotation.rotationZ((float) angle)); }

    /** Seat, backpack and wings all use the shoulder blades, independent of their visual scale. */
    Wing wing(PoseStack pose, AccessoryCatalog.Style style, Bounds b, AccessoriesSettings.Part part, int side) {
        model.body.translateAndRotate(pose);
        var body = AccessoryModelFit.bounds(model.body);
        double rear = wingRear(settings, skinRear(), AccessoryRig::geometry);
        double phase = AccessoryFlex.wingPhase(style, motion.time(), 1);
        var hinge = AccessoryPlacement.wing(b, part.scale(), 0, phase, part.speed(), side);
        double x = hinge.x() * (body.maxX() - body.minX()) / 8;
        pose.translate(x, (body.minY() + (body.maxY() - body.minY()) * .20) / 16, rear - .0125);
        return new Wing(x, Math.max(.045, hinge.z() + .0125), hinge.yaw(), hinge.lift());
    }

    void spread(PoseStack pose, Wing hinge, AccessoryCatalog.Style style, AccessoriesSettings.Part part, int side) {
        double lift = switch (style.id()) {
            case "elytra", "clockwork", "mechanical", "astralglass", "crystal" -> .33;
            case "butterfly", "moth", "moonlace", "pixie" -> .48;
            default -> 1;
        };
        pose.translate(0, 0, hinge.z());
        roll(pose, hinge.lift() * lift * (1 - .7 * motion.flight()));
        yaw(pose, hinge.yaw() - (part.speed() == 0 ? 0 : side * (.13 * motion.stride() + .19 * motion.flight())));
        float size = (float) part.scale();
        pose.scale(side * size, size, size);
    }

    void sleeve(PoseStack pose, int side, double size) {
        AccessoryModelFit.garment(pose, arm(side), size, chestArmor(), 4.8, 12.8, 4.8, 4);
    }

    void skirt(PoseStack pose, int side, double size) {
        AccessoryModelFit.garment(pose, leg(side), size, legArmor(), 4.8, 12.8, 5.2, 6);
    }

    void attach(PoseStack pose, String slot, AccessoryCatalog.Style style, Bounds b,
                AccessoriesSettings.Part part, int side, int index) {
        double size = size(slot, part);
        switch (slot) {
            case "halo", "ears", "hat", "hair", "head", "face" -> headwear(pose, slot, style, side, part);
            case "outfit" -> AccessoryModelFit.garment(pose, model.body, size, chestArmor(), 8.8, 12.8, 5.2, 6);
            case "arms" -> {
                var coat = settings.part("outfit");
                double padding = coat.enabled() ? Math.max(size, coat.scale()) : size;
                sleeve(pose, side, padding);
            }
            case "feet" -> {
                // Align the sole to the boot or outer skin, even when cuffs grow wider.
                double armor = state.feetEquipment.isEmpty() ? legArmor() : 1.05;
                var pants = settings.part("pants");
                double padding = pants.enabled() ? Math.max(size, pants.scale()) : size;
                AccessoryModelFit.garment(pose, leg(side), padding, armor, 4.8, 12.8, 4.8, 6);
                pose.translate(0, (12.25 + armor * .64 - b.maxY()) / 16, 0);
            }
            case "pants" -> AccessoryModelFit.garment(pose, leg(side), size, legArmor(), 4.8, 12.8, 4.8, 6);
            case "shoulder" -> shoulder(pose, style, b, size);
            case "pet" -> pet(pose, style, part, b, size);
            case "particles" -> particles(pose, index, size);
            case "tail", "back" -> back(pose, slot, style, b, size);
            case "neck" -> collar(pose, b, size);
            default -> throw new IllegalArgumentException("Unknown equipment slot " + slot);
        }
    }

    private void headwear(PoseStack pose, String slot, AccessoryCatalog.Style style,
                          int side, AccessoriesSettings.Part part) {
        AccessoryModelFit.head(pose, model.head);
        boolean helmet = helmet();
        switch (slot) {
            case "halo" -> {
                double height = AccessoryHeadLayout.haloHeight(settings, helmet, AccessoryRig::geometry);
                pose.translate(.02 * motion.sway(), -height + .024 * motion.breath() - .027 * motion.bounce(), 0);
                roll(pose, .046 * Math.sin(motion.time() * .063) - .034 * motion.sway());
                yaw(pose, style.id().equals("ring") || style.id().equals("double") ?
                    motion.time() * .018 : .17 * Math.sin(motion.time() * .053));
                scale(pose, part.scale());
            }
            case "ears" -> {
                double x = AccessoryHeadLayout.earX(settings, helmet, AccessoryRig::geometry);
                double y = AccessoryHeadLayout.earHeight(settings, helmet, AccessoryRig::geometry);
                pose.translate(side * x, -y, -.04);
                boolean hard = style.kind().equals("horns");
                double flick = hard ? 0 : motion.earTwitch(side);
                double tilt = hard ? 0 : .044 * motion.breath() + .076 * motion.bounce() + .22 * flick;
                roll(pose, side * (.13 + tilt));
                if (!hard) pitch(pose, -.22 * motion.stride() - .34 * motion.flight() + .12 * flick);
                float size = (float) part.scale();
                pose.scale(side * size, size, size);
            }
            case "hat" -> {
                pose.translate(0, -AccessoryHeadLayout.hatHeight(settings, helmet, AccessoryRig::geometry), 0);
                scale(pose, AccessoryHeadLayout.hatScale(settings, helmet, AccessoryRig::geometry));
            }
            case "face" -> {
                // Resize about the bridge of the nose. Shrinking glasses must not bury them in the skull.
                double size = part.scale();
                double depth = helmet ? 1.26 : 1.12;
                pose.translate(0, -3.0 / 16, -4.4 * depth / 16);
                pose.scale((float) (size * depth), (float) size, (float) (Math.max(1, size) * depth));
                pose.translate(0, 3.0 / 16, 4.4 / 16);
            }
            default -> {
                pose.translate(0, -.25, 0);
                scale(pose, AccessoryHeadLayout.shellScale(slot, part, helmet));
                pose.translate(0, .25, 0);
            }
        }
    }

    private double headEdge() {
        double half = AccessoryHeadLayout.halfWidth(settings, helmet(), AccessoryRig::geometry);
        return AccessoryModelFit.headEdge(model, half);
    }

    private void shoulder(PoseStack pose, AccessoryCatalog.Style style, Bounds b, double size) {
        ModelPart arm = model.rightArm;
        AccessoryModelFit.shoulder(pose, arm);
        double scale = size * .8;
        // Fit the feet and torso, not the tips of the spread wings.
        double half = Math.min(2.25, b.maxX()) * scale / 16;
        double edge = Math.max(AccessoryModelFit.shoulderEdge(arm) - .113, headEdge() * .71 + half);
        pose.translate(-edge - arm.x / 16, -(.26 + chestArmor()) / 16, .01);
        double bounce = .05 * motion.breath() + .075 * motion.bounce();
        roll(pose, .044 * motion.sway() - .036 * motion.breath());
        pitch(pose, .04 * motion.breath() + .082 * AccessoryMotion.pulse(motion.time() * .072, .76));
        yaw(pose, .19 * motion.turn() + .15 * Math.sin(motion.time() * .055));
        if (style.kind().equals("slime")) {
            double squash = bounce + .15 * AccessoryMotion.pulse(motion.time() * .14, .73);
            pose.scale((float) (1 + squash * .5), (float) (1 - squash), (float) (1 + squash * .5));
        } else {
            pose.scale(1, (float) (1 + .55 * bounce), 1);
        }
        scale(pose, scale);
        pose.translate(0, -b.maxY() / 16, 0);
    }

    /** Return the remaining horizontal distance from the moving shoulder pivot. */
    double petAnchor(PoseStack pose, AccessoriesSettings.Part part) {
        boolean left = part.side().equals("left");
        ModelPart arm = left ? model.leftArm : model.rightArm;
        AccessoryModelFit.shoulder(pose, arm);
        double edge = Math.max(headEdge(), AccessoryModelFit.shoulderEdge(arm) + chestArmor() / 16);
        var buddy = settings.part("shoulder");
        if (!left && buddy.enabled()) {
            var bounds = geometry(AccessoryCatalog.style("shoulder", buddy.style()));
            edge = Math.max(edge, .86 * headEdge() + (bounds.maxX() - bounds.minX()) * .8 * buddy.scale() / 16);
        }
        return edge - Math.abs(arm.x) / 16;
    }

    private void pet(PoseStack pose, AccessoryCatalog.Style style, AccessoriesSettings.Part part, Bounds b, double size) {
        double clearance = petAnchor(pose, part);
        int side = part.side().equals("left") ? 1 : -1;
        double radius = Math.max(-b.minX(), b.maxX()) * size / 16;
        double x = clearance + radius + .12 + .043 * Math.sin(motion.time() * .069);
        pose.translate(side * x, motion.shoulderBob() * 1.9 - b.maxY() * size / 16, -.17 - .046 * motion.sway());
        if (style.kind().equals("end_crystal")) {
            yaw(pose, motion.time() * .012);
        } else {
            double look = AccessoryMotion.pulse(motion.time() * .047, .52);
            yaw(pose, side * (.18 + .53 * look) + .27 * motion.turn());
            pitch(pose, .075 * Math.sin(motion.time() * .13) - .1 * motion.stride());
            roll(pose, side * .11 * look - .08 * motion.sway());
        }
        scale(pose, size);
    }

    void crystal(PoseStack pose, boolean cage) {
        pose.translate(0, .033 * motion.breath(), 0);
        yaw(pose, motion.time() * (cage ? -.045 : .084));
        roll(pose, cage ? .34 * motion.breath() : .53 * Math.sin(motion.time() * .058));
    }

    private void particles(PoseStack pose, int index, double size) {
        var b = AccessoryModelFit.bounds(model.body);
        double t = motion.time();
        double angle = t * .031 + index * Math.PI / 3;
        double radial = .86 + .12 * Math.cos(t * .075 + index * 2.3) + .12 * size;
        double rise = .23 + .22 * Math.sin(t * .054 + index * 1.4);
        double soles = (model.rightLeg.y + AccessoryModelFit.bounds(model.rightLeg).maxY()) / 16;
        pose.translate((model.body.x + (b.maxX() + b.minX()) / 2) / 16 + Math.cos(angle) * radial,
            soles - rise - .08 * motion.bounce(), Math.sin(angle) * radial);
        yaw(pose, -angle + .34 * Math.sin(t * .072 + index));
        roll(pose, Math.sin(2 * angle) * .4);
        scale(pose, size * (.88 + .2 * Math.sin(t * .16 + index * 1.87)));
    }

    private void back(PoseStack pose, String slot, AccessoryCatalog.Style style, Bounds b, double size) {
        model.body.translateAndRotate(pose);
        var body = AccessoryModelFit.bounds(model.body);
        double center = (body.minX() + body.maxX()) / 32;
        if (slot.equals("tail")) {
            // Anchor the root just inside the waistband. Using the outermost pocket
            // of a backpack here would leave a visible gap under the pack in profile.
            double rear = Math.max(AccessoryPlacement.rear(settings, skinRear(), AccessoryRig::geometry),
                (body.maxZ() + .4 + legArmor()) / 16);
            double y = (body.minY() + (body.maxY() - body.minY()) * .91) / 16;
            pose.translate(center, y, rear - .025);
            roll(pose, .11 * motion.sway());
            pitch(pose, .075 * motion.breath() + .09 * motion.stride());
            yaw(pose, .122 * Math.sin(motion.time() * .112) - .093 * motion.turn());
            scale(pose, size * (style.id().equals("rabbit") ? 1 + .085 * motion.breath() : 1));
            pose.translate(0, -10.0 / 16, -b.minZ() / 16);
        } else {
            double rear = AccessoryPlacement.rear(settings, skinRear(), AccessoryRig::geometry);
            double centerY = (body.minY() + body.maxY()) / 32;
            pose.translate(center, centerY - .026 * motion.bounce(), backOffset(b, size, rear));
            roll(pose, -.045 * motion.sway() + .012 * motion.breath());
            scale(pose, size);
            pose.translate(0, -6.0 / 16, 0);
        }
    }

    private void collar(PoseStack pose, Bounds b, double size) {
        model.body.translateAndRotate(pose);
        var body = AccessoryModelFit.bounds(model.body);
        double front = (-body.minZ() + .4 + chestArmor()) / 16;
        var outfit = settings.part("outfit");
        if (outfit.enabled()) {
            var coat = geometry(AccessoryCatalog.style("outfit", outfit.style()));
            front = Math.max(front, -coat.minZ() * outfitScale(settings, skinRear()) / 16);
        }
        pose.translate((body.minX() + body.maxX()) / 32, body.minY() / 16, 0);
        if (b.maxZ() <= 1) {
            pose.translate(0, pivot(1, size), -front - .006 - Math.min(-2, b.maxZ()) * size / 16);
            scale(pose, size);
        } else {
            double width = body.maxX() - body.minX() + 1 + chestArmor() * 2 + Math.max(0, size - 1) * .65;
            double rear = AccessoryPlacement.rear(settings, skinRear(), AccessoryRig::geometry);
            pose.scale((float) (width / (b.maxX() - b.minX())), (float) (.65 + .35 * size),
                (float) (Math.max(rear, front) * 16 + .2) / b.maxZ());
        }
    }
}
