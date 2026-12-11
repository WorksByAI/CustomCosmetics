// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.gameplay;

import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.config.CosmeticsConfigDir;
import com.customcosmetics.features.party.PartyDisplayRange;
import com.customcosmetics.features.party.PartyNametagScale;
import com.customcosmetics.features.party.PartyTracer;
import com.customcosmetics.features.party.SharingNametag;
import com.customcosmetics.utils.NickRenderUtils;
import com.google.gson.Gson;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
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
        return world==level && ids.contains(entityId)
            && GameplayModule.PLAYER_NAMETAG.enabled();
    }

    public static boolean usesVanillaNearby(Minecraft client, int entityId) {
        if (!GameplayModule.PLAYER_NAMETAG.enabled() || ConfigManager.playerNametagHideDistance <= 0
            || client.player == null || client.level == null) return false;
        return client.level.getEntity(entityId) instanceof AbstractClientPlayer candidate
            && candidate != client.player && !PartyDisplayRange.nametagVisible(
                ConfigManager.playerNametagHideDistance, candidate.distanceToSqr(client.player));
    }

    static void render(LevelRenderContext context) {
        var client = Minecraft.getInstance();
        if (nearby.isEmpty() || client.level != level || client.player == null
            || !GameplayModule.PLAYER_NAMETAG.enabled() || !ConfigManager.playerNametagTracer) return;
        var camera = context.levelState().cameraRenderState;
        var queue = context.submitNodeCollector();
        float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double limit = Math.max(8, camera.depthFar * .5);
        int color = 0xFF000000 | (ConfigManager.playerNametagTracerColor & 0xFFFFFF);
        for (var player : nearby) {
            if (player.isRemoved() || !player.isAlive()) continue;
            var relative = player.getPosition(partial).subtract(camera.pos).add(0, player.getBbHeight() * .5, 0);
            PartyTracer.submit(queue, camera, relative, limit, color);
        }
    }

    static void drawLabels(GuiGraphicsExtractor graphics) {
        var client = Minecraft.getInstance();
        if (ids.isEmpty() || client.level != level || client.player == null || client.gui.hud.isHidden()
            || !GameplayModule.PLAYER_NAMETAG.enabled()) return;
        var camera = client.gameRenderer.gameRenderState().levelRenderState.cameraRenderState;
        if (camera.pos == null || camera.projectionMatrix == null || camera.viewRotationMatrix == null) return;
        var projection = new Matrix4f(camera.projectionMatrix).mul(camera.viewRotationMatrix);
        var clip = new Vector4f();
        var font = client.font;
        float partial = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        boolean vanilla = ConfigManager.playerNametagVanillaStyle;
        int alpha = Math.round(Math.clamp(ConfigManager.playerNametagBackgroundOpacity,0,100) * 255 / 100f);
        int background = ConfigManager.playerNametagBackground ?
            (alpha<<24) | (ConfigManager.playerNametagBackgroundColor & 0xFFFFFF) : 0;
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
            String account = player.getGameProfile().name();
            var name = vanilla ? SharingNametag.label(client,player.getUUID(),account) : Component.literal(account);
            var label = name.copy();
            if (ConfigManager.playerNametagDistance) {
                label.append(Component.literal("  "+Math.round(distance)+"m").withStyle(ChatFormatting.AQUA));
            }
            var replaced = NickRenderUtils.handleFormattedText(label);
            var text = replaced instanceof Component component ? component : label;
            int width = font.width(text);
            if (x + width * scale < 0 || x - width * scale > graphics.guiWidth()
                || y + font.lineHeight * scale < 0 || y > graphics.guiHeight()) continue;
            boolean shadow = ConfigManager.playerNametagShadow;
            var visualText = text.getVisualOrderText();
            if (!shadow) visualText = NickRenderUtils.withoutShadow(visualText);
            // GUI text composites shadow and foreground in order, independent of world translucent sorting.
            var pose = graphics.pose();
            pose.pushMatrix();
            pose.translate(x - width * scale * .5f, y);
            pose.scale(scale);
            if ((background >>> 24) != 0) graphics.fill(-1, -1, width + 1, font.lineHeight, background);
            graphics.text(font, visualText, 0, 0, 0xFFFFFFFF, shadow);
            pose.popMatrix();
        }
    }

    static float nameScale(double distance, double renderDistance, boolean custom, int percent) {
        double size = custom ? Math.clamp(percent, 50, 600) / 100.0
            : .65 + .75 * Math.sqrt(Math.clamp(distance / 256.0, 0, 1));
        return PartyNametagScale.scale("fixed", 1, distance, renderDistance) * (float)size;
    }
}
