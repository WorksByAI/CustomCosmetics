// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.accessories;

import com.customcosmetics.compatibility.MiniMeRenderAccess;
import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Matrix4f;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.player.PlayerModelType;

/** An independent seated player model. No entity, world lookup or recursive player render. */
public final class MiniMePet {
    public static final String ID = "mini_me";
    // Shorten the seated figure by three quarters of a model pixel without flattening skin pixels.
    static final float BODY_SCALE = 15f / 16;
    static final float HEAD_SCALE = 2f / BODY_SCALE;
    static final double HIPS = 12.0 / 16;
    static final double SEAT = 14.0 / 16;
    private static final PlayerModel[] MODELS = new PlayerModel[4];

    private MiniMePet() {}

    public static boolean selected(AccessoryCatalog.Style style) {
        return style.kind().equals(ID);
    }

    // Base Smol People scale. The tray and the full-size head keep this reference size.
    public static double scale(double size) {
        return .5 * Math.clamp(size, .5, 2);
    }

    public record Mount(double x, double y, double z, double scale) {}

    static Mount mount(double size, String side, double clearance, AccessoryMotion motion) {
        double scale = scale(size);
        double sign = "left".equals(side) ? 1 : -1;
        // Reserve the diagonal of the hat layer through the idle glance, not only half a skull.
        double x = clearance + .79 * scale + .045 + .02 * Math.sin(motion.time() * .059);
        return new Mount(sign * x, motion.shoulderBob() - SEAT * scale,
            -.16 - .024 * motion.sway(), scale);
    }

    private static PlayerModel model(boolean narrow, boolean left) {
        int index = (narrow ? 2 : 0) + (left ? 1 : 0);
        if (MODELS[index] == null) MODELS[index] = new Companion(narrow, left);
        return MODELS[index];
    }

    /** Vanilla sets poses at draw time. Apply our joints after each reset, never to the wearer. */
    private static final class Companion extends PlayerModel {
        private final boolean left;

        Companion(boolean narrow, boolean left) {
            super(LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, narrow), 64, 64)
                .bakeRoot(), narrow);
            this.left = left;
        }

        @Override public void setupAnim(AvatarRenderState state) {
            super.setupAnim(state);
            double t = state.ageInTicks;
            float glance = (float) AccessoryMotion.pulse(t * .039, .48);
            float wave = (float) AccessoryMotion.pulse(t * .042 + 2.3, .76);
            int side = left ? 1 : -1;
            head.xScale = head.yScale = head.zScale = HEAD_SCALE;
            head.y -= .66f;
            head.yRot += side * (.38f * glance - .10f);
            head.xRot += (float) (.055 * Math.sin(t * .117) + .09 * glance);
            head.zRot = side * (.08f * glance + .05f * wave);
            // Palms beside the thighs; only the outside arm waves.
            leftArm.xRot = rightArm.xRot = -.26f;
            leftArm.zRot = -.12f;
            rightArm.zRot = .12f;
            var hand = left ? leftArm : rightArm;
            hand.xRot -= .52f * wave;
            hand.zRot -= side * wave * (float) (1.83 + .25 * Math.sin(t * .63));
            // Hips remain two pixels above the tray while the feet swing past its front lip.
            float kick = (float) (.14 * Math.sin(t * .16) + .05 * Math.sin(t * .255));
            seatedLeg(leftLeg, -1.04f + kick, -.09f);
            seatedLeg(rightLeg, -1.04f - kick, .09f);
        }

        private static void seatedLeg(ModelPart leg, float pitch, float yaw) {
            // Tuck the upper thigh into the hips along the swing axis. Keep the shoes and pants unscaled.
            float inset = 1.25f;
            leg.y -= inset * (float) Math.cos(pitch);
            leg.z = -1.25f - inset * (float) Math.sin(pitch);
            leg.xRot = pitch;
            leg.yRot = yaw;
            leg.zRot = 0;
        }
    }

    public static AvatarRenderState snapshot(AvatarRenderState owner) {
        var mini = new AvatarRenderState();
        mini.id = Integer.MIN_VALUE;
        mini.skin = owner.skin;
        mini.ageInTicks = owner.ageInTicks + (owner.id & 255) * .91f;
        mini.isPassenger = true;
        mini.speedValue = 1;
        mini.yRot = Math.clamp(owner.yRot * .42f, -23, 23);
        mini.xRot = Math.clamp(owner.xRot * .32f, -12, 10);
        mini.showHat = owner.showHat;
        mini.showJacket = owner.showJacket;
        mini.showLeftPants = owner.showLeftPants;
        mini.showRightPants = owner.showRightPants;
        mini.showLeftSleeve = owner.showLeftSleeve;
        mini.showRightSleeve = owner.showRightSleeve;
        return mini;
    }

    static void submit(SubmitNodeCollector queue, PoseStack pose, int light, AvatarRenderState owner,
                       AccessoriesSettings.Part part, double clearance, AccessoryMotion motion) {
        if (owner.skin == null || owner.skin.body() == null) return;
        var mini = snapshot(owner);
        var mount = mount(part.scale(), part.side(), clearance, motion);
        boolean left = mount.x() > 0;
        float scale = (float) mount.scale();
        pose.translate(mount.x(), mount.y() + SEAT * scale, mount.z());
        pose.mulPose(new Matrix4f().rotationZ((float) (.034 * motion.breath() + .047 * motion.sway()))
            .rotateY((left ? 1 : -1) * .13f));
        pose.scale(scale, scale, scale);
        pose.translate(0, -SEAT, 0);
        MiniMeTray.submit(queue, pose, light, part);
        // Scale uniformly about the hip joint so the seated pose stays attached to the tray.
        pose.translate(0, HIPS * (1 - BODY_SCALE), 0);
        pose.scale(BODY_SCALE, BODY_SCALE, BODY_SCALE);
        MiniMeRenderAccess.submit(queue, model(owner.skin.model() == PlayerModelType.SLIM, left),
            mini, pose, owner.skin.body().texturePath(), light, OverlayTexture.NO_OVERLAY);
    }
}
