// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.avatar;

import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.sync.AvatarSync;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.UUID;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/** Use Minecraft's textured, lightmapped quads on both graphics backends. */
public final class AvatarBillboards {
    // Minecraft copies the submitted pose. Reuse its scratch matrices while a player stays visible.
    private static final class Label {
        final PoseStack pose = new PoseStack();
        Identifier texture;
        boolean replaced;
    }
    private static final HashMap<UUID, Label> vanilla = new HashMap<>();
    private static CameraRenderState view;
    private static final org.joml.Matrix4f orientation = new org.joml.Matrix4f();

    private AvatarBillboards() {}

    /** Capture vanilla's final pose, including score, player scale and special name offsets. */
    public static void vanilla(UUID owner, PoseStack pose, Vec3 attachment, CameraRenderState camera, int line) {
        if (!ConfigManager.avatarNametag || owner == null || attachment == null) return;
        var texture = AvatarSync.texture(owner);
        if (texture == null) return;
        if (view != camera) {
            if (view != null) vanilla.clear();
            view = camera;
            orientation.rotation(camera.orientation);
        }
        var entry = vanilla.computeIfAbsent(owner, ignored -> new Label());
        entry.texture = texture;
        entry.replaced = false;
        var label = entry.pose;
        label.setIdentity();
        label.mulPose(pose.last().pose());
        label.translate(attachment.x, attachment.y + .5, attachment.z);
        label.mulPose(orientation);
        label.scale(.025f, -.025f, .025f);
        label.translate(0, line, 0);
    }

    /** A visible sharing label takes precedence over a duplicate vanilla label in this frame. */
    public static void shared(UUID owner, boolean party, PoseStack pose, SubmitNodeCollector queue) {
        if (!(party ? ConfigManager.avatarParty : ConfigManager.avatarLocation)) return;
        var texture = AvatarSync.texture(owner);
        if (texture == null) return;
        var label = vanilla.get(owner);
        if (label != null) label.replaced = true;
        submit(pose, queue, texture, true);
    }

    public static void finish(CameraRenderState camera, SubmitNodeCollector queue) {
        if (camera != view) {
            if (!vanilla.isEmpty()) vanilla.clear();
            view = null;
            return;
        }
        for (var labels = vanilla.values().iterator(); labels.hasNext(); ) {
            var label = labels.next();
            if (label.texture == null) labels.remove();
            else {
                if (!label.replaced) submit(label.pose, queue, label.texture, false);
                label.texture = null;
            }
        }
        view = null;
    }

    private static void submit(PoseStack pose, SubmitNodeCollector queue, Identifier texture, boolean through) {
        var type = through ? RenderTypes.textSeeThrough(texture) : RenderTypes.text(texture);
        // Keep the bottom edge three label pixels above the name at every local zoom level.
        float half = 7f * ConfigManager.avatarSizePercent / 100f;
        float bottom = -3f, top = bottom - 2 * half;
        queue.submitCustomGeometry(pose, type, (matrix, vertices) -> {
            var p = matrix.pose();
            vertices.addVertex(p, -half, top,    0).setColor(-1).setUv(0, 0).setLight(0xF000F0);
            vertices.addVertex(p, -half, bottom, 0).setColor(-1).setUv(0, 1).setLight(0xF000F0);
            vertices.addVertex(p,  half, bottom, 0).setColor(-1).setUv(1, 1).setLight(0xF000F0);
            vertices.addVertex(p,  half, top,    0).setColor(-1).setUv(1, 0).setLight(0xF000F0);
        });
    }
}
