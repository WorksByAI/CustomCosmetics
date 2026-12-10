// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.ToIntFunction;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class PowderReturnPath {
    private static final int SEARCH_RADIUS = 96;
    private static final int SEARCH_LIMIT = 12_000;
    private static final int NODES_PER_TICK = 240;
    private static final int[][] NEIGHBORS = {
        {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}
    };
    private static final double EPSILON = 1.0E-5;

    private final Set<Stand> reached = new HashSet<>();
    private final Set<Edge> failedEdges = new HashSet<>();
    private final ArrayDeque<Edge> route = new ArrayDeque<>();
    private Search search;
    private int retryAt;
    private int noRouteSince = -1;

    Edge next(ClientLevel level, LocalPlayer player, ToIntFunction<BlockPos> crowdCost) {
        if (!route.isEmpty()) {
            return route.getFirst();
        }
        if (!player.onGround() || player.tickCount < retryAt) {
            return null;
        }
        if (search == null) {
            var start = new Stand(player.getBlockX(), player.getY(), player.getBlockZ());
            reached.add(start);
            search = new Search(level, player, start, PowderRecovery.exitHint(), crowdCost);
        }
        if (!search.advance()) {
            return null;
        }
        Node end = search.goal != null ? search.goal : search.frontier;
        search = null;
        if (end == null) {
            retryAt = player.tickCount + 12;
            if (noRouteSince < 0) {
                noRouteSince = player.tickCount;
            } else if (player.tickCount - noRouteSince >= 100) {
                PowderRecovery.noReturnPath(player);
            }
            return null;
        }
        noRouteSince = -1;
        for (Node node = end; node.previous() != null; node = node.previous()) {
            route.addFirst(new Edge(node.previous().stand(), node.stand()));
        }
        return route.getFirst();
    }

    void reached() {
        reached.add(route.removeFirst().to());
    }

    static boolean needsEdgeBrake(ClientLevel level, LocalPlayer player, Vec3 motion) {
        if (!player.onGround() || motion.horizontalDistanceSqr() < 0.04 * 0.04) {
            return false;
        }
        double x = player.getX();
        double y = player.getY();
        double z = player.getZ();
        if (hasLandingBelow(level, player, x + motion.x, y, z + motion.z)) {
            return false;
        }
        Vec3 travel = Entity.collideBoundingBox(player, motion, player.getBoundingBox(), level, List.of());
        return travel.horizontalDistanceSqr() >= 0.04 * 0.04
            && (travel.equals(motion) || !hasLandingBelow(level, player, x + travel.x, y, z + travel.z));
    }

    private static boolean hasLandingBelow(ClientLevel level, LocalPlayer player, double x, double y, double z) {
        AABB feet = new AABB(x - 0.12, y - 1.01, z - 0.12, x + 0.12, y + 0.01, z + 0.12);
        return level.getBlockCollisions(player, feet).iterator().hasNext();
    }

    void reject(Edge edge) {
        failedEdges.add(edge);
        interrupt();
    }

    void interrupt() {
        search = null;
        route.clear();
        retryAt = 0;
    }

    void reset() {
        interrupt();
        reached.clear();
        failedEdges.clear();
        noRouteSince = -1;
    }

    boolean clear(ClientLevel level, LocalPlayer player, Edge edge) {
        return clearEdge(level, player, edge.from(), edge.to());
    }

    private static boolean clearEdge(ClientLevel level, LocalPlayer player, Stand from, Stand to) {
        double upper = Math.max(from.y(), to.y());
        AABB sweep = from.box(player, upper).minmax(to.box(player, upper));
        return clearBody(level, player, sweep) && (upper == to.y() || clearBody(level, player, to.box(player, to.y())));
    }

    private static boolean clearBody(ClientLevel level, LocalPlayer player, AABB box) {
        AABB body = box.deflate(EPSILON);
        if (level.getBlockCollisions(player, body).iterator().hasNext()) {
            return false;
        }
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(body.minX, body.minY, body.minZ),
                BlockPos.containing(body.maxX, body.maxY, body.maxZ))) {
            if (!level.hasChunkAt(pos) || PowderAutoWalk.isHazard(level.getBlockState(pos))) {
                return false;
            }
        }
        return true;
    }

    record Stand(int x, double y, int z) {
        BlockPos block() {
            return new BlockPos(x, Mth.floor(y), z);
        }

        AABB box(LocalPlayer player, double height) {
            double radius = player.getBbWidth() * 0.5;
            return new AABB(x + 0.5 - radius, height, z + 0.5 - radius,
                x + 0.5 + radius, height + player.getBbHeight(), z + 0.5 + radius);
        }
    }

    record Edge(Stand from, Stand to) {}

    private record Node(Stand stand, Node previous, int cost, double estimate) {}

    private final class Search {
        private final ClientLevel level;
        private final LocalPlayer player;
        private final Stand start;
        private final BlockPos exit;
        private final ToIntFunction<BlockPos> crowdCost;
        private final Map<BlockPos, List<Stand>> surfaces = new HashMap<>();
        private final Map<Stand, Integer> costs = new HashMap<>();
        private final Map<Stand, Integer> edgeCosts = new HashMap<>();
        private final PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingDouble(Node::estimate));
        private int expanded;
        private Node goal;
        private Node frontier;

        Search(ClientLevel level, LocalPlayer player, Stand start, BlockPos exit, ToIntFunction<BlockPos> crowdCost) {
            this.level = level;
            this.player = player;
            this.start = start;
            this.exit = exit;
            this.crowdCost = crowdCost;
            offer(start, null, 0);
        }

        boolean advance() {
            for (int budget = NODES_PER_TICK; budget > 0 && expanded < SEARCH_LIMIT && !open.isEmpty(); budget--) {
                Node node = open.remove();
                Stand here = node.stand();
                if (node.cost() != costs.get(here)) {
                    continue;
                }
                expanded++;
                if (node.previous() != null) {
                    if (PowderRecovery.returnRouteGoal(here.block()) && !reached.contains(here)) {
                        goal = node;
                        return true;
                    }
                    if (!reached.contains(here) && (frontier == null || frontierScore(node) < frontierScore(frontier))) {
                        frontier = node;
                    }
                }

                for (int[] neighbor : NEIGHBORS) {
                    int dx = neighbor[0];
                    int dz = neighbor[1];
                    boolean diagonal = dx != 0 && dz != 0;
                    BlockPos column = here.block().offset(dx, 0, dz);
                    if (column.distSqr(start.block()) > SEARCH_RADIUS * SEARCH_RADIUS || !level.hasChunkAt(column)) {
                        continue;
                    }
                    for (Stand candidate : surfaces.computeIfAbsent(column, this::readSurfaces)) {
                        double rise = candidate.y() - here.y();
                        if (Math.abs(rise) > 1.0 + EPSILON || failedEdges.contains(new Edge(here, candidate))
                            || diagonal && (Math.abs(rise) > EPSILON
                                || !hasCornerSupport(here, dx, dz))) {
                            continue;
                        }
                        int cost = node.cost() + (diagonal ? 3 : 2) + crowdCost.applyAsInt(candidate.block())
                            + edgeCosts.computeIfAbsent(candidate, this::edgeCost);
                        if (node.previous() != null) {
                            Stand previous = node.previous().stand();
                            if (dx != here.x() - previous.x() || dz != here.z() - previous.z()) {
                                cost += 3;
                            }
                        }
                        if (rise > player.maxUpStep()) {
                            cost += 5;
                        } else if (rise < 0) {
                            cost += 3;
                        }
                        var support = level.getBlockState(BlockPos.containing(candidate.x(), candidate.y() - EPSILON, candidate.z()));
                        if (support.getBlock() instanceof StainedGlassBlock || support.is(Blocks.GLASS)) {
                            cost += 20;
                        }
                        if (cost < costs.getOrDefault(candidate, Integer.MAX_VALUE) && clearEdge(level, player, here, candidate)) {
                            offer(candidate, node, cost);
                        }
                    }
                }
            }
            return expanded >= SEARCH_LIMIT || open.isEmpty();
        }

        private boolean hasCornerSupport(Stand stand, int dx, int dz) {
            for (BlockPos side : List.of(stand.block().offset(dx, 0, 0), stand.block().offset(0, 0, dz))) {
                if (!level.hasChunkAt(side) || surfaces.computeIfAbsent(side, this::readSurfaces).stream()
                    .noneMatch(surface -> Math.abs(surface.y() - stand.y()) <= EPSILON)) {
                    return false;
                }
            }
            return true;
        }

        private int edgeCost(Stand stand) {
            double x = stand.x() + 0.5;
            double z = stand.z() + 0.5;
            int cost = 0;
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                int dx = direction.getStepX();
                int dz = direction.getStepZ();
                if (!hasLandingBelow(level, player, x + dx, stand.y(), z + dz)) {
                    cost += 6;
                } else if (!hasLandingBelow(level, player, x + 1.65 * dx, stand.y(), z + 1.65 * dz)) {
                    cost += 2;
                }
            }
            return cost;
        }

        private List<Stand> readSurfaces(BlockPos column) {
            List<Stand> result = new ArrayList<>(2);
            double radius = player.getBbWidth() * 0.5;
            for (int dy = -2; dy <= 1; dy++) {
                BlockPos pos = column.offset(0, dy, 0);
                var state = level.getBlockState(pos);
                if (state.isAir() || state.is(Blocks.MAGMA_BLOCK) || PowderAutoWalk.isHazard(state)) {
                    continue;
                }
                double top = 0.0;
                for (AABB part : state.getCollisionShape(level, pos).toAabbs()) {
                    if (part.maxY <= 1.0 && part.maxX > 0.5 - radius && part.minX < 0.5 + radius
                        && part.maxZ > 0.5 - radius && part.minZ < 0.5 + radius) {
                        top = Math.max(top, part.maxY);
                    }
                }
                if (top > 0.0 && pos.getY() + top >= 65.0) {
                    result.add(new Stand(pos.getX(), pos.getY() + top, pos.getZ()));
                }
            }
            return result;
        }

        private void offer(Stand stand, Node previous, int cost) {
            costs.put(stand, cost);
            open.add(new Node(stand, previous, cost, cost + 2.0 * remaining(stand)));
        }

        private double remaining(Stand stand) {
            int dx = Math.abs(stand.x() - exit.getX());
            int dz = Math.abs(stand.z() - exit.getZ());
            return Math.max(dx, dz) + 0.5 * Math.min(dx, dz) + 1.5 * Math.abs(stand.y() - exit.getY());
        }

        private double frontierScore(Node node) {
            return remaining(node.stand()) + 0.12 * node.cost();
        }
    }
}
