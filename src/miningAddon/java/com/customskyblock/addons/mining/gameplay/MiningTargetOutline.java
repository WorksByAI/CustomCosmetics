// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.gameplay;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;

import java.util.function.Predicate;

final class MiningTargetOutline {
    private static final long ATTEMPT_VISIBLE_NS = 140_000_000L;
    private static final Source[] SOURCES = Source.values();
    private static final LongOpenHashSet VISIBLE = new LongOpenHashSet();
    private static final LongOpenHashSet BATCH_VISIBLE = new LongOpenHashSet();
    private static final int OUTER_EDGE_ALPHA = 48;
    private static final int INNER_EDGE_ALPHA = 142;

    private MiningTargetOutline() {}

    static void register() {
        LevelRenderEvents.BEFORE_GIZMOS.register(context -> render(Minecraft.getInstance()));
    }

    enum Source {
        POWDER(config -> config.powderNuker),
        SOFT(config -> config.softBlockNuker),
        CRYSTAL(config -> CrystalMiner.active());

        private final Predicate<AddonConfig> enabled;
        private final Long2LongOpenHashMap attempted = new Long2LongOpenHashMap();
        private final LongOpenHashSet batch = new LongOpenHashSet();
        private ClientLevel level;
        private BlockPos target;

        Source(Predicate<AddonConfig> enabled) {
            this.enabled = enabled;
        }

        void beginTick(ClientLevel current) {
            target = null;
            batch.clear();
            var config = AddonConfig.INSTANCE;
            if (level != current || !config.miningTargetOutline || !enabled.test(config)) {
                attempted.clear();
            } else if (!attempted.isEmpty()) {
                long now = System.nanoTime();
                attempted.values().removeIf(deadline -> deadline <= now);
            }
            level = current;
        }

        void select(BlockPos position) {
            if (AddonConfig.INSTANCE.miningTargetOutline) target = position.immutable();
        }

        void attempted(BlockPos position) {
            if (AddonConfig.INSTANCE.miningTargetOutline) {
                attempted.put(position.asLong(), System.nanoTime() + ATTEMPT_VISIBLE_NS);
            }
        }

        void selectBatch(BlockPos position) {
            if (AddonConfig.INSTANCE.miningTargetOutline) batch.add(position.asLong());
        }

        int batchSize() {
            return batch.size();
        }
    }

    private static void render(Minecraft client) {
        var config = AddonConfig.INSTANCE;
        if (!config.miningTargetOutline || client.level == null || client.player == null) return;

        VISIBLE.clear();
        BATCH_VISIBLE.clear();
        long now = System.nanoTime();
        for (var source : SOURCES) {
            if (source.level != client.level || !source.enabled.test(config)) continue;
            BATCH_VISIBLE.addAll(source.batch);
            if (source.target != null) VISIBLE.add(source.target.asLong());
            if (source.target == null) {
                var entries = source.attempted.long2LongEntrySet().fastIterator();
                while (entries.hasNext()) {
                    var entry = entries.next();
                    if (entry.getLongValue() > now) VISIBLE.add(entry.getLongKey());
                }
            }
        }
        if (VISIBLE.isEmpty() && BATCH_VISIBLE.isEmpty()) return;

        int rgb = config.miningTargetOutlineColor & 0xFFFFFF;
        float width = (float) config.miningOutlineWidth();
        // Feather the gizmo edges in screen pixels while retaining its normal depth test.
        var outer = GizmoStyle.stroke(OUTER_EDGE_ALPHA << 24 | rgb, width + 0.8f);
        var inner = GizmoStyle.stroke(INNER_EDGE_ALPHA << 24 | rgb, width);
        var core = GizmoStyle.stroke(0xFF000000 | rgb, Math.max(0.25f, width - 0.8f));
        Vec3 camera = client.gameRenderer.mainCamera().position();
        var batch = BATCH_VISIBLE.iterator();
        while (batch.hasNext()) {
            var position = BlockPos.of(batch.nextLong());
            if (!client.level.isEmptyBlock(position)) draw(client, config, camera, position, outer, inner, core);
        }

        BlockPos nearest = null;
        double distance = Double.POSITIVE_INFINITY;
        var positions = VISIBLE.iterator();
        while (positions.hasNext()) {
            var position = BlockPos.of(positions.nextLong());
            if (client.level.isEmptyBlock(position) || BATCH_VISIBLE.contains(position.asLong())) continue;
            double nextDistance = camera.distanceToSqr(Vec3.atCenterOf(position));
            if (nextDistance < distance) {
                nearest = position;
                distance = nextDistance;
            }
        }
        if (nearest != null) draw(client, config, camera, nearest, outer, inner, core);
    }

    private static void draw(Minecraft client, AddonConfig config, Vec3 camera, BlockPos drawPosition,
                             GizmoStyle outer, GizmoStyle inner, GizmoStyle core) {
        var shape = config.miningTargetShape == AddonConfig.MiningTargetShape.COLLISION
            ? MiningAim.collisionShape(client, client.player, drawPosition) : Shapes.block();
        Vec3 center = Vec3.atCenterOf(drawPosition);
        shape.forAllEdges((x1, y1, z1, x2, y2, z2) -> {
            var start = new Vec3(drawPosition.getX() + x1, drawPosition.getY() + y1, drawPosition.getZ() + z1);
            var end = new Vec3(drawPosition.getX() + x2, drawPosition.getY() + y2, drawPosition.getZ() + z2);
            // Hide edges behind another face of the target even when its block material is transparent.
            var middle = start.lerp(end, 0.5);
            var hit = shape.clip(camera, middle.add(middle.subtract(camera).normalize().scale(0.01)), drawPosition);
            if (hit != null && !hit.isInside() && hit.getLocation().distanceToSqr(camera) + 0.01 < middle.distanceToSqr(camera)) return;
            // Keep the wire outside the block face so it does not compete for the same depth samples.
            start = start.add(start.subtract(center).scale(0.004));
            end = end.add(end.subtract(center).scale(0.004));
            Gizmos.line(start, end, outer.stroke(), outer.strokeWidth());
            Gizmos.line(start, end, inner.stroke(), inner.strokeWidth());
            Gizmos.line(start, end, core.stroke(), core.strokeWidth());
        });
    }
}
