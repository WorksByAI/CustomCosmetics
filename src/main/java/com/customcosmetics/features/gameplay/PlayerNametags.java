// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.gameplay;

import com.customcosmetics.client.ModErrors;

import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.config.CosmeticsConfigDir;
import com.customcosmetics.features.party.PartyDisplayRange;
import com.customcosmetics.features.party.PartyNametagScale;
import com.customcosmetics.features.party.PartyTracer;
import com.customcosmetics.features.party.SharingNametag;
import com.customcosmetics.gui.UiFonts;
import com.customcosmetics.utils.NickRenderUtils;
import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.HashSet;

public final class PlayerNametags {
    private record Legacy(Boolean playerNametag, Integer nametagRadius, Integer nametagScalePercent,
                          Boolean nametagHideNpc, Boolean nametagShowDistance,
                          Boolean nametagBackground) {}
    private static final int MAX_PLAYERS = 64;
    private static final List<AbstractClientPlayer> nearby = new ArrayList<>();
    private static final Set<Integer> ids = new HashSet<>();
    private static ClientLevel level;

    private PlayerNametags() {}

    static void migrate() {
        if (ConfigManager.playerNametagMigrated) return;
        var path = CosmeticsConfigDir.getCosmeticsConfigDir().resolve("addon.json");
        if (!Files.isRegularFile(path)) return;
        try (var reader = Files.newBufferedReader(path)) {
            var old = new Gson().fromJson(reader,Legacy.class);
            if (old == null || old.playerNametag() == null) return;
            if (old.nametagRadius()!=null) ConfigManager.playerNametagRange = Math.clamp(old.nametagRadius(),16,256);
            if (old.nametagScalePercent()!=null) ConfigManager.playerNametagScale = Math.clamp(old.nametagScalePercent(),50,600);
            if (old.nametagHideNpc()!=null) ConfigManager.playerNametagHideNpc = old.nametagHideNpc();
            if (old.nametagShowDistance()!=null) ConfigManager.playerNametagDistance = old.nametagShowDistance();
            if (old.nametagBackground()!=null) ConfigManager.playerNametagBackground = old.nametagBackground();
            if (old.playerNametag()) {
                var modules = new HashSet<>(ConfigManager.gameplayModules);
                modules.add(GameplayModule.PLAYER_NAMETAG.name());
                ConfigManager.gameplayModules = Set.copyOf(modules);
            }
            ConfigManager.playerNametagMigrated = true;
            ConfigManager.requestSave();
        } catch (java.io.IOException | RuntimeException error) {
            LoggerFactory.getLogger("CustomSkyBlock/PlayerNametags").debug("Could not migrate addon nametag settings",error);
        }
    }

    static void tick(Minecraft client) {
        nearby.clear();
        ids.clear();
        level = client.level;
        if (!GameplayModule.PLAYER_NAMETAG.enabled() || client.player == null || level == null) return;
        var player = client.player;
        int range = Math.clamp(ConfigManager.playerNametagRange,16,256);
        double rangeSq = (double)range * range;
        var connection = client.getConnection();
        for (var candidate : level.players()) {
            if (candidate == player || candidate.isRemoved() || !candidate.isAlive()
                || candidate.isInvisibleTo(player) || GameplayFeatures.hidePlayer(candidate)
                || candidate.getGameProfile().name().isBlank()) continue;
            double distanceSq = candidate.distanceToSqr(player);
            if (distanceSq > rangeSq) continue;
            if (ConfigManager.playerNametagHideNpc && connection != null
                && (connection.getPlayerInfo(candidate.getUUID()) == null
                    || !client.hasSingleplayerServer() && candidate.getUUID().version() != 4)) continue;
            if (!ConfigManager.playerNametagTracer
                && !PartyDisplayRange.nametagVisible(ConfigManager.playerNametagHideDistance, distanceSq)) continue;
            nearby.add(candidate);
        }
        if (nearby.size()>MAX_PLAYERS) {
            nearby.sort(Comparator.comparingDouble(candidate -> candidate.distanceToSqr(player)));
            nearby.subList(MAX_PLAYERS,nearby.size()).clear();
        }
        for (var candidate : nearby) {
            if (PartyDisplayRange.nametagVisible(ConfigManager.playerNametagHideDistance, candidate.distanceToSqr(player)))
                ids.add(candidate.getId());
        }
    }

    public static boolean replaces(ClientLevel world, int entityId) {
        return ModErrors.active(ModErrors.Key.NAMETAG) && world==level && ids.contains(entityId)
            && GameplayModule.PLAYER_NAMETAG.enabled();
    }

    static void render(LevelRenderContext context) {
        var client = Minecraft.getInstance();
        if (nearby.isEmpty() || client.level != level || client.player == null
            || !GameplayModule.PLAYER_NAMETAG.enabled()) return;
        boolean worldLabels = !UiFonts.inGameActive();
        if (!worldLabels && !ConfigManager.playerNametagTracer) return;
        var camera = context.levelState().cameraRenderState;
        var queue = context.submitNodeCollector();
        float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double limit = Math.max(8, camera.depthFar * .5);
        int color = 0xFF000000 | (ConfigManager.playerNametagTracerColor & 0xFFFFFF);
        var view = camera.viewRotationMatrix;
        var billboard = worldLabels ? new Matrix4f(view).invert() : null;
        int background = background();
        for (var player : nearby) {
            if (player.isRemoved() || !player.isAlive()) continue;
            var relative = player.getPosition(partial).subtract(camera.pos);
            if (ConfigManager.playerNametagTracer) {
                PartyTracer.submit(queue, camera, relative.add(0, player.getBbHeight() * .5, 0), limit, color);
            }
            if (!worldLabels || !ids.contains(player.getId())) continue;
            Vec3 anchor = relative.add(0, player.getBbHeight() + .75, 0);
            double length = anchor.length();
            if (length > limit) anchor = anchor.scale(limit / length);
            double depth = -(view.m02() * anchor.x + view.m12() * anchor.y + view.m22() * anchor.z);
            if (depth <= .01) continue;
            double distance = Math.sqrt(player.distanceToSqr(client.player));
            var text = label(client, player, distance);
            var pose = new PoseStack();
            pose.translate(anchor.x, anchor.y, anchor.z);
            pose.mulPose(billboard);
            float scale = nameScale(distance, depth, ConfigManager.playerNametagCustomSize, ConfigManager.playerNametagScale);
            pose.scale(scale, -scale, scale);
            boolean shadow = ConfigManager.playerNametagShadow;
            var glyphs = text.getVisualOrderText();
            queue.submitText(pose, -client.font.width(text) / 2f, 0,
                shadow ? glyphs : NickRenderUtils.withoutShadow(glyphs), shadow, Font.DisplayMode.SEE_THROUGH,
                0xF000F0, 0xFFFFFFFF, background, 0);
        }
    }

    static void drawLabels(GuiGraphicsExtractor graphics) {
        var client = Minecraft.getInstance();
        if (ids.isEmpty() || client.level != level || client.player == null || client.gui.hud.isHidden()
            || !GameplayModule.PLAYER_NAMETAG.enabled() || !UiFonts.inGameActive()) return;
        var camera = client.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        if (camera.pos == null || camera.projectionMatrix == null || camera.viewRotationMatrix == null) return;
        var projection = new Matrix4f(camera.projectionMatrix).mul(camera.viewRotationMatrix);
        var clip = new Vector4f();
        var font = client.font;
        float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        int background = background();
        int lineHeight = UiFonts.lineHeight(font);
        for (var player : nearby) {
            if (!ids.contains(player.getId()) || player.isRemoved() || !player.isAlive()) continue;
            var relative = player.getPosition(partial).subtract(camera.pos).add(0, player.getBbHeight() + .75, 0);
            projection.transform(clip.set((float) relative.x, (float) relative.y, (float) relative.z, 1));
            if (!(clip.w > .01f)) continue;
            float x = (clip.x / clip.w + 1) * graphics.guiWidth() * .5f;
            float y = (1 - clip.y / clip.w) * graphics.guiHeight() * .5f;
            double distance = Math.sqrt(player.distanceToSqr(client.player));
            float scale = nameScale(distance, clip.w, ConfigManager.playerNametagCustomSize,
                ConfigManager.playerNametagScale) * camera.projectionMatrix.m11() * graphics.guiHeight() * .5f / clip.w;
            var text = label(client, player, distance);
            int width = font.width(text);
            if (x + width * scale < 0 || x - width * scale > graphics.guiWidth()
                || y + lineHeight * scale < 0 || y > graphics.guiHeight()) continue;
            boolean shadow = ConfigManager.playerNametagShadow;
            var visualText = text.getVisualOrderText();
            if (!shadow) visualText = NickRenderUtils.withoutShadow(visualText);
            // GUI text composites shadow and foreground in order, independent of world translucent sorting.
            var pose = graphics.pose();
            pose.pushMatrix();
            try {
                pose.translate(x - width * scale * .5f, y);
                pose.scale(scale);
                if ((background >>> 24) != 0) graphics.fill(-1, -1, width + 1, lineHeight, background);
                graphics.text(font, visualText, 0, 0, 0xFFFFFFFF, shadow);
            } finally {
                pose.popMatrix();
            }
        }
    }

    private static int background() {
        int alpha = Math.round(Math.clamp(ConfigManager.playerNametagBackgroundOpacity, 0, 100) * 255 / 100f);
        return ConfigManager.playerNametagBackground ? (alpha << 24) | (ConfigManager.playerNametagBackgroundColor & 0xFFFFFF) : 0;
    }

    private static Component label(Minecraft client, AbstractClientPlayer player, double distance) {
        String account = player.getGameProfile().name();
        var label = (ConfigManager.playerNametagVanillaStyle ? SharingNametag.label(client, player.getUUID(), account)
            : Component.literal(account)).copy();
        if (ConfigManager.playerNametagDistance) {
            label.append(Component.literal("  " + Math.round(distance) + "m").withStyle(ChatFormatting.AQUA));
        }
        var replaced = NickRenderUtils.handleFormattedText(label);
        return replaced instanceof Component component ? component : label;
    }

    static float nameScale(double distance, double renderDistance, boolean custom, int percent) {
        double size = custom ? Math.clamp(percent, 50, 600) / 100.0
            : .65 + .75 * Math.sqrt(Math.clamp(distance / 256.0, 0, 1));
        return PartyNametagScale.scale("fixed", 1, distance, renderDistance) * (float)size;
    }
}
