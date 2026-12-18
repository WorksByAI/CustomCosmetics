// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import com.customcosmetics.client.ModErrors;
import com.customcosmetics.compatibility.CapePreviewSwing;
import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.gui.HudLayoutEditor;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class PaperDollHud {
    private static final int WIDTH = 54, HEIGHT = 76;
    private static final PaperDollMotion MOTION = new PaperDollMotion();
    private static LocalPlayer observedPlayer;

    private PaperDollHud() {}

    public static void init() {
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            observedPlayer = null;
            MOTION.reset();
        });
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
            Identifier.fromNamespaceAndPath("customcosmetics", "paper_doll"), (g, ticks) -> {
                if (ConfigManager.paperDollEnabled) {
                    ModErrors.run(ModErrors.Key.PAPER_DOLL, () -> drawLive(g, ticks.getGameTimeDeltaPartialTick(false)));
                } else if (observedPlayer != null) {
                    observedPlayer = null;
                    MOTION.reset();
                }
            });
    }

    private static void drawLive(GuiGraphicsExtractor g, float tickDelta) {
        var client = Minecraft.getInstance();
        var player = client.player;
        if (player != observedPlayer) {
            observedPlayer = player;
            MOTION.reset();
        }
        if (!ConfigManager.paperDollEnabled || player == null || client.level == null || client.gui.hud.isHidden()
                || ClientUiAccess.screen(client) instanceof HudLayoutEditor) {
            MOTION.reset();
            return;
        }
        var o = HudLayout.options(HudLayout.Element.PAPER_DOLL);
        if (!o.visible() || o.opacity() <= 0) {
            MOTION.reset();
            return;
        }
        var bounds = previewBounds(g.guiWidth(), g.guiHeight());
        int width = Math.max(1, Math.round(bounds.width() * o.scale()));
        int height = Math.max(1, Math.round(bounds.height() * o.scale()));
        int x = HudViewport.position(bounds.x(), o.x(), o.scale(), g.guiWidth(), width);
        int y = HudViewport.position(bounds.y(), o.y(), o.scale(), g.guiHeight(), height);
        draw(g, client, player, x, y, width, height, tickDelta, false);
    }

    public static HudEditTarget.Bounds previewBounds(int width, int height) {
        return new HudEditTarget.Bounds(PaperDollMotion.anchor(width, WIDTH, .10f),
            PaperDollMotion.anchor(height, HEIGHT, .35f), WIDTH, HEIGHT);
    }

    public static void drawPreview(GuiGraphicsExtractor g, int x, int y) {
        var client = Minecraft.getInstance();
        if (client.player == null || !ModErrors.active(ModErrors.Key.PAPER_DOLL)) return;
        var o = HudLayout.options(HudLayout.Element.PAPER_DOLL);
        ModErrors.run(ModErrors.Key.PAPER_DOLL, () -> draw(g, client, client.player, x, y,
            Math.max(1, Math.round(WIDTH * o.scale())), Math.max(1, Math.round(HEIGHT * o.scale())), 1, true));
    }

    private static void draw(GuiGraphicsExtractor g, Minecraft client, LocalPlayer player,
                             int x, int y, int width, int height, float tickDelta, boolean preview) {
        var renderer = client.getEntityRenderDispatcher().getRenderer(player);
        if (!(snapshot(renderer, player, tickDelta) instanceof AvatarRenderState avatar)) return;
        // This is an independently allocated render snapshot, not the running player.
        avatar.nameTag = avatar.scoreText = null;
        avatar.nameTagAttachment = null;
        avatar.lightCoords = LightCoordsUtil.pack(15, 15);
        avatar.outlineColor = 0;
        avatar.shadowPieces.clear();
        avatar.bodyRot = 0;
        if (!ConfigManager.paperDollLivePose) {
            standing(avatar);
        } else {
            avatar.xRot = PaperDollMotion.headAngle(avatar.xRot, ConfigManager.paperDollHeadPitchRange, 50);
            if (ConfigManager.paperDollHeadRestore && !preview) {
                avatar.yRot = MOTION.observe(player.getYRot(), System.nanoTime(),
                    ConfigManager.paperDollHeadYawRange, ConfigManager.paperDollHeadRestoreSpeed);
            } else {
                if (!preview) MOTION.reset();
                avatar.yRot = PaperDollMotion.headAngle(avatar.yRot, ConfigManager.paperDollHeadYawRange, 30);
            }
        }
        if (ConfigManager.paperDollHideArmor) {
            avatar.headEquipment = avatar.chestEquipment = avatar.legsEquipment = avatar.feetEquipment = ItemStack.EMPTY;
            avatar.wornHeadType = null;
            avatar.wornHeadProfile = null;
            avatar.headItem.clear();
        }

        float facing = PaperDollMotion.facing(ConfigManager.paperDollFacingAngle);
        var rotation = new Quaternionf().rotationZ((float)Math.PI)
            .rotateY((float)Math.toRadians(180 + facing));
        float frame = Math.min(width / 1.7f, height / 2.5f);
        float modelHeight = avatar.boundingBoxHeight;
        if (!Float.isFinite(modelHeight) || modelHeight < .3f) modelHeight = 1.8f;
        // Keep sprinting, crawling and elytra silhouettes inside the same editor hitbox.
        var center = new Vector3f(0, modelHeight * .5f + .0625f, 0);
        g.enableScissor(Math.max(0, x), Math.max(0, y),
            Math.min(g.guiWidth(), x + width), Math.min(g.guiHeight(), y + height));
        try {
            g.entity(avatar, frame, center, rotation, null, x, y, x + width, y + height);
        } finally {
            g.disableScissor();
        }
    }

    private static <S extends EntityRenderState> S snapshot(EntityRenderer<? super LocalPlayer, S> renderer,
                                                            LocalPlayer player, float partialTick) {
        S state = renderer.createRenderState();
        // Like the inventory preview, no world shadow collection is needed for a GUI avatar.
        renderer.extractRenderState(player, state, partialTick);
        return state;
    }

    private static void standing(AvatarRenderState state) {
        state.pose = Pose.STANDING;
        state.xRot = state.yRot = 0;
        state.boundingBoxHeight = 1.8f;
        state.walkAnimationSpeed = state.walkAnimationPos = 0;
        state.swimAmount = state.capeFlap = state.capeLean = state.capeLean2 = 0;
        state.isCrouching = state.isFallFlying = state.isVisuallySwimming = state.isPassenger = false;
        state.isUsingItem = state.isAutoSpinAttack = false;
        state.rightArmPose = state.leftArmPose = HumanoidModel.ArmPose.EMPTY;
        CapePreviewSwing.clear(state);
    }
}
