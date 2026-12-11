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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.function.Predicate;

final class MiningTargetOutline {
    private static final long ATTEMPT_VISIBLE_NS = 140_000_000L;
    private static final Source[] SOURCES = Source.values();
    private static final LongOpenHashSet VISIBLE = new LongOpenHashSet();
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
        private ClientLevel level;
        private BlockPos target;

        Source(Predicate<AddonConfig> enabled) {
            this.enabled = enabled;
        }

        void beginTick(ClientLevel current) {
            target = null;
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
    }

    private static void render(Minecraft client) {
        var config = AddonConfig.INSTANCE;
        if (!config.miningTargetOutline || client.level == null || client.player == null) return;

        VISIBLE.clear();
        long now = System.nanoTime();
        for (var source : SOURCES) {
            if (source.level != client.level || !source.enabled.test(config)) continue;
            if (source.target != null) VISIBLE.add(source.target.asLong());
            if (source.target == null) {
                var entries = source.attempted.long2LongEntrySet().fastIterator();
                while (entries.hasNext()) {
                    var entry = entries.next();
                    if (entry.getLongValue() > now) VISIBLE.add(entry.getLongKey());
                }
            }
        }
        if (VISIBLE.isEmpty()) return;

        int rgb = config.miningTargetOutlineColor & 0xFFFFFF;
        float width = (float) config.miningOutlineWidth();
        // Feather the gizmo edges in screen pixels while retaining its normal depth test.
        var outer = GizmoStyle.stroke(OUTER_EDGE_ALPHA << 24 | rgb, width + 0.8f);
        var inner = GizmoStyle.stroke(INNER_EDGE_ALPHA << 24 | rgb, width);
        var core = GizmoStyle.stroke(0xFF000000 | rgb, Math.max(0.25f, width - 0.8f));
        var positions = VISIBLE.iterator();
        while (positions.hasNext()) {
            var position = BlockPos.of(positions.nextLong());
            if (client.level.isEmptyBlock(position)) continue;
            if (config.miningTargetShape == AddonConfig.MiningTargetShape.COLLISION) {
                var shape = MiningAim.collisionShape(client, client.player, position);
                shape.forAllEdges((x1, y1, z1, x2, y2, z2) -> {
                    var start = new Vec3(position.getX() + x1, position.getY() + y1, position.getZ() + z1);
                    var end = new Vec3(position.getX() + x2, position.getY() + y2, position.getZ() + z2);
                    Gizmos.line(start, end, outer.stroke(), outer.strokeWidth());
                    Gizmos.line(start, end, inner.stroke(), inner.strokeWidth());
                    Gizmos.line(start, end, core.stroke(), core.strokeWidth());
                });
            } else {
                var bounds = new AABB(position).inflate(0.002);
                Gizmos.cuboid(bounds, outer);
                Gizmos.cuboid(bounds, inner);
                Gizmos.cuboid(bounds, core);
            }
        }
    }
}
