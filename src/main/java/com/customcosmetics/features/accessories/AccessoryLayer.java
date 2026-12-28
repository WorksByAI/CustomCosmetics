// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.accessories;

import com.customcosmetics.compatibility.AccessoryRenderAccess;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/** Third-person attachments use the wearer's already posed bones and the stock entity pipelines. */
public final class AccessoryLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    // Sodium caches a cuboid at construction, before our irregular polygons replace
    // its faces. Submit the stored vertices directly so a blade never becomes its AABB.
    private static final boolean SODIUM = FabricLoader.getInstance().isModLoaded("sodium");
    private static final Identifier PIXEL = Identifier.fromNamespaceAndPath("customcosmetics", "textures/accessories/materials.png");
    private static final Identifier DETAILED = Identifier.fromNamespaceAndPath("customcosmetics", "textures/accessories/detailed-materials.png");

    private final org.joml.Matrix4f rotation = new org.joml.Matrix4f();

    public AccessoryLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    @Override public void submit(PoseStack pose, SubmitNodeCollector queue, int light,
                                 AvatarRenderState state, float yaw, float pitch) {
        var snapshot = (AccessoryRenderState) state;
        if (snapshot.customcosmetics$hideAccessories() || state.isInvisible) return;
        var settings = snapshot.customcosmetics$accessories();
        if (!settings.any()) return;
        var rig = new AccessoryRig(getParentModel(), state, settings, AccessoryMotion.of(state), rotation);
        for (var slot : AccessoryCatalog.slots()) {
            var part = settings.part(slot.id());
            if (!part.enabled() || AccessoryPlacement.covered(slot.id(), settings)) continue;
            var style = AccessoryCatalog.style(slot.id(), part.style());
            pose.pushPose();
            try {
                offset(pose, part);
                if (MiniMePet.selected(style)) {
                    double clearance = rig.petAnchor(pose, part);
                    MiniMePet.submit(queue, pose, light, state, part, clearance, rig.motion());
                } else {
                    draw(queue, pose, light, rig, slot.id(), style, part);
                }
            } finally {
                pose.popPose();
            }
        }
    }

    private static void draw(SubmitNodeCollector queue, PoseStack pose, int light, AccessoryRig rig,
                             String slot, AccessoryCatalog.Style style, AccessoriesSettings.Part part) {
        var mesh = AccessoryMeshes.get(style);
        var texture = style.collection() == AccessoryCatalog.Collection.DETAILED ? DETAILED : PIXEL;
        int copies = switch (slot) {
            case "wings", "ears", "arms", "feet", "pants" -> 2;
            case "particles" -> 6;
            default -> 1;
        };
        boolean glow = slot.equals("halo") || slot.equals("particles") || slot.equals("head") && style.variant() == 5;
        for (int copy = 0; copy < copies; copy++) {
            int side = copy == 0 ? -1 : 1;
            pose.pushPose();
            try {
                if (slot.equals("wings")) {
                    var mount = rig.wing(pose, style, mesh.bounds(), part, side);
                    pose.pushPose();
                    pose.scale(1, 1, (float) (mount.z() * 16));
                    part(queue, pose, GarmentMeshes.wingJoint(), light, part.accent(), false, PIXEL, null);
                    pose.popPose();
                    rig.spread(pose, mount, style, part, side);
                } else {
                    rig.attach(pose, slot, style, mesh.bounds(), part, side, copy);
                }
                var flex = rig.nearby() ? AccessoryFlex.forStyle(slot, style, mesh.bounds(), rig.motion(), part.speed(), side) : null;
                boolean crystal = style.kind().equals("end_crystal");
                if (crystal) {
                    pose.pushPose();
                    rig.crystal(pose, false);
                }
                part(queue, pose, mesh.primary(), light, part.color(), false, texture, flex);
                if (crystal) {
                    pose.popPose();
                    pose.pushPose();
                    rig.crystal(pose, true);
                }
                part(queue, pose, mesh.accent(), light, part.accent(), glow, texture, flex);
                if (crystal) pose.popPose();
                if (style.kind().equals("animal") || style.kind().equals("detailed_pet")) {
                    float blink = (float) AccessoryMotion.pulse(rig.motion().time() * .076 + side, .978);
                    if (blink > 0) {
                        double eyes = (style.kind().equals("animal") ? -2.8 : -2.7) / 16;
                        pose.translate(0, eyes, 0);
                        pose.scale(1, 1 - .90f * blink, 1);
                        pose.translate(0, -eyes, 0);
                    }
                }
                part(queue, pose, mesh.details(), light, 0x302D3B, false, texture, flex);
                if (crystal) rig.crystal(pose, false);
                part(queue, pose, mesh.highlights(), light, 0xFFF5FC, false, texture, flex);
            } finally {
                pose.popPose();
            }
        }
        if (mesh.sleeves() == null && mesh.skirt() == null) return;
        for (int side = -1; side <= 1; side += 2) {
            if (mesh.sleeves() != null) {
                pose.pushPose();
                rig.sleeve(pose, side, part.scale());
                part(queue, pose, mesh.sleeves(), light, part.color(), false, texture, null);
                part(queue, pose, mesh.cuffs(), light, part.accent(), false, texture, null);
                pose.popPose();
            }
            if (mesh.skirt() != null) {
                pose.pushPose();
                rig.skirt(pose, side, part.scale());
                var flex = rig.nearby() ? AccessoryFlex.hem(rig.motion(), side) : null;
                part(queue, pose, mesh.skirt(), light, part.color(), false, texture, flex);
                part(queue, pose, mesh.hem(), light, part.accent(), false, texture, flex);
                pose.popPose();
            }
        }
    }

    public static void offset(PoseStack pose, AccessoriesSettings.Part part) {
        var offset = part.offset();
        pose.translate(-offset.x(), -offset.y(), offset.z());
    }

    static void trayPart(SubmitNodeCollector queue, PoseStack pose, ModelPart part, int light, int color) {
        part(queue, pose, part, light, color, false, PIXEL, null);
    }

    private static void part(SubmitNodeCollector queue, PoseStack pose, ModelPart part, int light,
                             int color, boolean glow, Identifier texture, AccessoryFlex flex) {
        if (part == null) return;
        var type = glow ? RenderTypes.entityTranslucentEmissive(texture) : RenderTypes.entityCutout(texture);
        int tint = (glow ? 0xC0000000 : 0xFF000000) | color;
        int brightness = glow ? 0xF000F0 : light;
        if (flex != null || SODIUM) AccessoryFlex.submit(queue, pose, part, type, brightness, tint, flex);
        else AccessoryRenderAccess.submit(queue, part, pose, type, brightness, OverlayTexture.NO_OVERLAY, tint);
    }
}
