// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientUiAccess;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;

public final class PowderAutoWalk {
    private static final int SEARCH_RADIUS = 12;
    private static final int SEARCH_LIMIT = 512;
    private static final int DETOUR_RETRY_TICKS = 4;
    private static final int PLAN_INTERVAL_TICKS = 8;
    private static final int PLAYER_SCAN_INTERVAL = 4;
    private static final int PLAYER_SCAN_RANGE = 24;
    private static final double PLAYER_SPACING = 6.0;
    private static final int AVOID_STRAIGHT_COST = 18;
    private static final int BLOCKER_CONFIRM_TICKS = 10;
    private static final int BLOCKER_TIMEOUT_TICKS = 24;
    private static final int VISIT_MEMORY_TICKS = 160;
    private static final int COVERAGE_GAIN = 8;
    private static final int CHEST_BONUS = 4;
    private static final int STALL_TICKS = 36;
    private static final int STRAIGHT_STALL_TICKS = 14;
    private static final float MAX_TURN_STEP = 14.0F;
    private static final float TURN_ACCELERATION = 4.0F;
    private static final double SIDE_TOLERANCE = 0.16;
    private static final int MAX_DESCENT = 3;
    private static final int LAVA_SHORE_RADIUS = 7;

    private PowderWalkRegion region;
    private ArrayDeque<BlockPos> route;
    private BlockPos segmentStart;
    private final Map<BlockPos, Integer> blockedSteps = new HashMap<>();
    private int nextDetourAt;
    private int nextPlanAt;
    private final Map<BlockPos, Integer> visitedStands = new HashMap<>();
    private final PowderReturnPath returnPath = new PowderReturnPath();
    private BlockPos lastStand;
    private double bestProgress;
    private int stalledTicks;
    private float turnStep;
    private float yawFrom;
    private float yawTo;
    private boolean trackingYaw;
    private Direction exitHeading;
    private BlockPos descentOrigin;
    private BlockPos forwardObstruction;
    private BlockPos waitingForBlock;
    private BlockPos diggingPassage;
    private int blockedSince;
    private int attemptedSince = -1;
    private Vec3 straightOrigin;
    private int straightSince;
    private boolean recoveryWalk;
    private boolean escapingLava;
    private BlockPos lavaShore;
    private BlockPos stalledShore;
    private double bestShoreDistance;
    private int shoreProgressAt;
    private int nextShoreScanAt;
    private boolean jump;
    private boolean sneak;
    private List<Vec3> nearbyPlayers = List.of();
    private int nextPlayerScanAt;

    public static boolean canWalk(Minecraft client) {
        return canWalk(client, false);
    }

    private static boolean canWalk(Minecraft client, boolean leavingLava) {
        AddonConfig cfg = AddonConfig.INSTANCE;
        LocalPlayer player = client.player;
        ClientLevel level = client.level;
        if (cfg == null || !cfg.powderNuker || !cfg.powderAutoWalk || player == null || level == null) {
            return false;
        }
        boolean lava = PowderRecovery.escapingLava(player) || leavingLava && PowderRecovery.mayEscapeLava();
        if (PowderRecovery.blocksWalking() && !lava) {
            return false;
        }
        boolean returning = PowderRecovery.returning();
        PowderWalkRegion selected = returning || lava ? PowderWalkRegion.ANY : selectedRegion(cfg);
        return ClientUiAccess.screen(client) == null && client.gui.overlay() == null && !client.isPaused()
            && player.isAlive() && !player.isSpectator() && !player.isSleeping() && !player.isPassenger()
            && !player.getAbilities().flying && (!player.isInWater() || lava)
            && Region.isInWalkRegion(level, selected, player.position())
            && !CrystalMiner.active() && (returning || lava
                || !PowderDrillFuel.blocksWork() && PowderNuker.holdingTool(player, cfg));
    }

    private static PowderWalkRegion selectedRegion(AddonConfig cfg) {
        return cfg.powderWalkRegion == null ? PowderWalkRegion.ANY : cfg.powderWalkRegion;
    }

    public boolean shouldHoldForward(Minecraft client, boolean manual) {
        jump = false;
        sneak = false;
        boolean leavingLava = escapingLava && client.player != null && !client.player.onGround();
        if (!canWalk(client, leavingLava)) {
            reset();
            return false;
        }
        AddonConfig cfg = AddonConfig.INSTANCE;
        LocalPlayer player = client.player;
        ClientLevel level = client.level;

        boolean returning = PowderRecovery.returning();
        PowderWalkRegion selected = returning ? PowderWalkRegion.ANY : selectedRegion(cfg);
        if (Region.reportedWalkRegion() == selected && !selected.allows(player.getX(), player.getY(), player.getZ())) {
            selected = PowderWalkRegion.ANY;
        }
        if (region != selected || recoveryWalk != returning) {
            reset();
            region = selected;
            recoveryWalk = returning;
        }

        if (manual || PowderDefense.engaged()) {
            manualLook();
            return false;
        }

        if (player.isInLava() || leavingLava && PowderRecovery.mayEscapeLava()) {
            if (!escapingLava) {
                manualLook();
                escapingLava = true;
            }
            return swimToShore(level, player, selectedRegion(cfg));
        }
        if (escapingLava) {
            clearLavaEscape();
            resetProgress();
        }
        if (player.input.keyPresses.forward() && leaveIfPlayerBlocks(client, player, cfg)) {
            return false;
        }
        boolean moving = planMovement(client, player, level, cfg, returning);
        return moving && !leaveIfPlayerBlocks(client, player, cfg);
    }

    private boolean swimToShore(ClientLevel level, LocalPlayer player, PowderWalkRegion preferred) {
        yawFrom = yawTo = player.getYRot();
        jump = true;
        int tick = player.tickCount;
        if (lavaShore != null) {
            double distance = player.position().subtract(Vec3.atBottomCenterOf(lavaShore)).horizontalDistanceSqr();
            if (distance < bestShoreDistance - 0.05) {
                bestShoreDistance = distance;
                shoreProgressAt = tick;
            }
            if (tick - shoreProgressAt >= 20 || !canStand(level, lavaShore, PowderWalkRegion.ANY)) {
                stalledShore = lavaShore;
                lavaShore = null;
            }
        }
        if (lavaShore == null && tick >= nextShoreScanAt) {
            nextShoreScanAt = tick + 5;
            lavaShore = findLavaShore(level, player, preferred);
            bestShoreDistance = Double.POSITIVE_INFINITY;
            shoreProgressAt = tick;
        }
        if (lavaShore == null) {
            return false;
        }
        double dx = lavaShore.getX() + 0.5 - player.getX();
        double dz = lavaShore.getZ() + 0.5 - player.getZ();
        return turnToward(player, (float)(Math.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F) <= 24.0F;
    }

    private BlockPos findLavaShore(ClientLevel level, LocalPlayer player, PowderWalkRegion preferred) {
        BlockPos feet = player.blockPosition();
        BlockPos surface = feet;
        for (int height = 0; height < 6 && level.getFluidState(surface).is(FluidTags.LAVA); height++) {
            surface = surface.above();
        }
        BlockPos best = null;
        double bestCost = Double.POSITIVE_INFINITY;
        int radius = LAVA_SHORE_RADIUS;
        for (BlockPos candidate : BlockPos.betweenClosed(surface.offset(-radius, -1, -radius),
                surface.offset(radius, 1, radius))) {
            if (candidate.equals(stalledShore) || !canStand(level, candidate, PowderWalkRegion.ANY)) {
                continue;
            }
            Vec3 to = Vec3.atBottomCenterOf(candidate);
            double cost = player.position().subtract(to).horizontalDistanceSqr()
                + 2.0 * Math.abs(surface.getY() - candidate.getY()) + (preferred.allows(candidate) ? 0.0 : 6.0);
            if (cost >= bestCost) {
                continue;
            }
            double y = Math.max(surface.getY(), to.y) + 0.15;
            Vec3 from = new Vec3(player.getX(), y, player.getZ());
            Vec3 end = new Vec3(to.x, y, to.z);
            if (clearSwimLine(level, player, from, end)
                && clearSwimLine(level, player, from.add(0.0, 1.4, 0.0), end.add(0.0, 1.4, 0.0))) {
                best = candidate.immutable();
                bestCost = cost;
            }
        }
        return best;
    }

    private static boolean clearSwimLine(ClientLevel level, LocalPlayer player, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player))
            .getType() == HitResult.Type.MISS;
    }

    private void clearLavaEscape() {
        escapingLava = false;
        lavaShore = null;
        stalledShore = null;
        nextShoreScanAt = 0;
    }

    private boolean leaveIfPlayerBlocks(Minecraft client, LocalPlayer player, AddonConfig cfg) {
        if (!player.onGround() || !PowderRecovery.canLeaveForPlayer(cfg)) {
            return false;
        }
        Vec3 forward = Vec3.directionFromRotation(0.0F, player.getYRot());
        for (AbstractClientPlayer other : PlayerRadar.nearbyPlayers(client, 2.5, true)) {
            Vec3 delta = other.position().subtract(player.position());
            double ahead = delta.x * forward.x + delta.z * forward.z;
            double sideways = delta.x * forward.z - delta.z * forward.x;
            if (!other.isSpectator() && Math.abs(delta.y) < 1.5 && ahead >= 0.0 && ahead <= 1.25
                && Math.abs(sideways) <= 0.75) {
                PowderRecovery.leaveForPlayer(player, cfg, other.getUUID());
                return true;
            }
        }
        return false;
    }

    private boolean planMovement(Minecraft client, LocalPlayer player, ClientLevel level, AddonConfig cfg, boolean returning) {
        yawFrom = yawTo = player.getYRot();
        forwardObstruction = null;
        BlockPos feet = player.blockPosition();
        if (player.onGround() && !feet.equals(lastStand)) {
            visitedStands.put(feet, player.tickCount);
            lastStand = feet;
        }
        blockedSteps.values().removeIf(until -> player.tickCount >= until);
        refreshPlayers(client, player, cfg.powderAvoidPlayers);
        if (returning) {
            return followReturnPath(level, player);
        }
        if (route != null) {
            boolean moving = followDetour(player, level);
            if (route != null || moving) {
                return moving;
            }
        }
        if (diggingPassage != null && continuePassage(client, player, level, feet, cfg)) {
            return false;
        }
        if (exitHeading != null && turnToward(player, exitHeading.toYRot()) <= 0.01F) {
            exitHeading = null;
            turnStep = 0.0F;
        }

        boolean safeToAdvance = checkForward(player, level, cfg.nukesPerTick > 0);
        if (forwardObstruction != null) {
            straightOrigin = null;
            if (waitForBreak(player)) {
                return true;
            }
            PowderNuker.deferWalkBlock(forwardObstruction);
            forwardObstruction = null;
            safeToAdvance = false;
        } else {
            waitingForBlock = null;
            if (safeToAdvance && player.onGround() && !trackStraightProgress(player, feet)) {
                safeToAdvance = false;
            }
        }
        if (!player.onGround() || player.tickCount < (safeToAdvance ? nextPlanAt : nextDetourAt)) {
            return safeToAdvance;
        }

        nextPlanAt = player.tickCount + PLAN_INTERVAL_TICKS;
        nextDetourAt = player.tickCount + DETOUR_RETRY_TICKS;
        route = findRoute(player, level, cfg, feet, safeToAdvance);
        if (route == null) {
            if (!safeToAdvance) {
                if (cfg.nukesPerTick > 0 && !findDiggingPassage(client, player, level, feet, cfg)) {
                    tryDescend(client, feet);
                }
            }
            return safeToAdvance;
        }

        forwardObstruction = null;
        exitHeading = null;
        straightOrigin = null;
        segmentStart = feet;
        resetProgress();
        return followDetour(player, level);
    }

    private boolean findDiggingPassage(Minecraft client, LocalPlayer player, ClientLevel level, BlockPos feet,
                                       AddonConfig cfg) {
        Direction front = Direction.fromYRot(player.getYRot());
        for (Direction direction : List.of(front, front.getClockWise(), front.getCounterClockWise(), front.getOpposite())) {
            BlockPos stand = feet.relative(direction);
            if (canOpenPassage(level, stand) && passageBlocker(client, player, level, stand, cfg) != null) {
                diggingPassage = stand;
                return continuePassage(client, player, level, feet, cfg);
            }
        }
        return false;
    }

    private boolean continuePassage(Minecraft client, LocalPlayer player, ClientLevel level, BlockPos feet,
                                    AddonConfig cfg) {
        BlockPos stand = diggingPassage;
        if (cfg.nukesPerTick > 0 && stand.distManhattan(feet) == 1 && canOpenPassage(level, stand)) {
            double dx = stand.getX() + 0.5 - player.getX();
            double dz = stand.getZ() + 0.5 - player.getZ();
            BlockPos blocker = passageBlocker(client, player, level, stand, cfg);
            if (turnToward(player, (float)(Math.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F) > 14.0F) {
                return true;
            }
            if (blocker != null) {
                forwardObstruction = blocker;
                if (waitForBreak(player)) {
                    return true;
                }
                PowderNuker.deferWalkBlock(blocker);
                forwardObstruction = null;
            }
        }
        diggingPassage = null;
        waitingForBlock = null;
        straightOrigin = null;
        nextDetourAt = 0;
        return false;
    }

    private boolean canOpenPassage(ClientLevel level, BlockPos stand) {
        if (!region.allows(stand) || !region.allows(stand.above()) || !level.hasChunkAt(stand)
            || !hasSafeFloor(level, stand.below())) {
            return false;
        }
        for (BlockPos pos : List.of(stand, stand.above())) {
            BlockState state = level.getBlockState(pos);
            if (isHazard(state) || !isClear(level, pos) && !PowderNuker.isWalkMineable(level, pos, state)) {
                return false;
            }
        }
        return true;
    }

    private static BlockPos passageBlocker(Minecraft client, LocalPlayer player, ClientLevel level, BlockPos stand,
                                           AddonConfig cfg) {
        for (BlockPos pos : List.of(stand.above(), stand)) {
            if (!isClear(level, pos) && (!cfg.lineOfSightCheck || PowderNuker.hasLineOfSight(client, player, pos))) {
                return pos;
            }
        }
        return null;
    }

    private boolean followReturnPath(ClientLevel level, LocalPlayer player) {
        Vec3 velocity = player.getDeltaMovement();
        Vec3 drift = new Vec3(velocity.x * 1.85, 0.0, velocity.z * 1.85);
        sneak = PowderReturnPath.needsEdgeBrake(level, player, drift);
        for (var edge = returnPath.next(level, player, pos -> playerCost(pos, nearbyPlayers)); edge != null;
             edge = returnPath.next(level, player, pos -> playerCost(pos, nearbyPlayers))) {
            var from = edge.from();
            var to = edge.to();
            double length = Math.hypot(to.x() - from.x(), to.z() - from.z());
            double stepX = (to.x() - from.x()) / length;
            double stepZ = (to.z() - from.z()) / length;
            double dx = to.x() + 0.5 - player.getX();
            double dz = to.z() + 0.5 - player.getZ();
            double along = length - dx * stepX - dz * stepZ;
            double side = dz * stepX - dx * stepZ;
            if (along >= length - 0.27 && player.onGround()
                && player.getBlockX() == to.x() && player.getBlockZ() == to.z()) {
                if (Math.abs(player.getY() - to.y()) > 0.25) {
                    returnPath.reject(edge);
                    resetProgress();
                    return false;
                }
                returnPath.reached();
                resetProgress();
                continue;
            }
            if (along < -0.75 || along > length + 0.65 || Math.abs(side) > 0.8
                || Math.abs(player.getY() - to.y()) > 2.0 || !returnPath.clear(level, player, edge)
                || !stepMakingProgress(along)) {
                returnPath.reject(edge);
                resetProgress();
                return false;
            }
            if (along >= length - 0.05 && !player.onGround()) {
                return false;
            }

            float yawError = turnAlong(player, stepX, stepZ, side);
            boolean forward = yawError <= 14.0F;
            jump = forward && player.onGround() && to.y() - player.getY() > player.maxUpStep() + 0.01;
            if (player.onGround() && forward && !jump) {
                Vec3 heading = Vec3.directionFromRotation(0.0F, player.getYRot());
                double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
                sneak = PowderReturnPath.needsEdgeBrake(level, player, drift.add(heading.scale(speed)));
            } else if (jump) {
                sneak = false;
            }
            return forward;
        }
        return false;
    }

    public boolean shouldSneak() {
        return sneak;
    }

    private void refreshPlayers(Minecraft client, LocalPlayer player, boolean avoidPlayers) {
        if (!avoidPlayers) {
            nearbyPlayers = List.of();
            nextPlayerScanAt = 0;
            return;
        }
        if (player.tickCount < nextPlayerScanAt) {
            return;
        }
        nextPlayerScanAt = player.tickCount + PLAYER_SCAN_INTERVAL;
        List<Vec3> current = PlayerRadar.nearbyPlayers(client, PLAYER_SCAN_RANGE, true).stream()
            .filter(other -> !other.isSpectator()).map(AbstractClientPlayer::position).toList();
        if (route != null && player.onGround() && nearRouteCost(current) >= nearRouteCost(nearbyPlayers) + 8) {
            clearRoute();
            nextPlanAt = 0;
            nextDetourAt = 0;
        }
        nearbyPlayers = current;
    }

    private int nearRouteCost(List<Vec3> players) {
        int total = 0;
        int checked = 0;
        for (BlockPos step : route) {
            total += playerCost(step, players);
            if (++checked == 3) {
                break;
            }
        }
        return total;
    }

    private int straightPlayerCost(LocalPlayer player) {
        if (nearbyPlayers.isEmpty()) {
            return 0;
        }
        Vec3 direction = Vec3.directionFromRotation(0.0F, player.getYRot());
        int here = playerCost(player.getX(), player.getY(), player.getZ(), nearbyPlayers);
        int cost = 0;
        for (int step = 1; step <= 5; step++) {
            int ahead = playerCost(player.getX() + direction.x * step, player.getY(),
                player.getZ() + direction.z * step, nearbyPlayers);
            cost += Math.max(0, ahead - here);
        }
        return cost;
    }

    private static int playerCost(BlockPos pos, List<Vec3> players) {
        return playerCost(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, players);
    }

    private static int playerCost(double x, double y, double z, List<Vec3> players) {
        int cost = 0;
        for (Vec3 other : players) {
            double dx = other.x - x;
            double dz = other.z - z;
            double horizontalSq = dx * dx + dz * dz;
            if (Math.abs(other.y - y) <= 2.5 && horizontalSq < PLAYER_SPACING * PLAYER_SPACING) {
                cost += (int)Math.ceil(2.0 * (PLAYER_SPACING - Math.sqrt(horizontalSq)));
            }
        }
        return cost;
    }

    private boolean waitForBreak(LocalPlayer player) {
        if (!forwardObstruction.equals(waitingForBlock)) {
            waitingForBlock = forwardObstruction;
            blockedSince = player.tickCount;
            attemptedSince = -1;
        }
        if (attemptedSince == -1 && PowderNuker.hasPendingBreak(forwardObstruction)) {
            attemptedSince = player.tickCount;
        }
        return player.tickCount - blockedSince < BLOCKER_TIMEOUT_TICKS
            && (attemptedSince == -1 || player.tickCount - attemptedSince < BLOCKER_CONFIRM_TICKS);
    }

    private boolean trackStraightProgress(LocalPlayer player, BlockPos feet) {
        Vec3 pos = player.position();
        if (straightOrigin == null || pos.subtract(straightOrigin).horizontalDistanceSqr() > 0.12 * 0.12) {
            straightOrigin = pos;
            straightSince = player.tickCount;
        }
        if (player.tickCount - straightSince < STRAIGHT_STALL_TICKS) {
            return true;
        }
        blockedSteps.put(feet.relative(Direction.fromYRot(player.getYRot())), player.tickCount + 60);
        straightOrigin = null;
        return false;
    }

    private boolean checkForward(LocalPlayer player, ClientLevel level, boolean canMine) {
        Vec3 direction = Vec3.directionFromRotation(0.0F, player.getYRot());
        double distance = 0.55 + Math.min(player.getDeltaMovement().horizontalDistance(), 0.45);
        Vec3 offset = direction.scale(distance);
        BlockPos ahead = BlockPos.containing(player.position().add(offset));
        if (!region.allows(ahead) || !level.hasChunkAt(ahead)) {
            return false;
        }
        if (!hasSafeFloor(level, ahead.below())
            && (!isClear(level, ahead.below()) || !hasSafeFloor(level, ahead.below(2)))) {
            return false;
        }

        AABB projected = player.getBoundingBox().move(offset).deflate(1.0E-5);
        var body = Shapes.create(projected);
        BlockPos obstruction = null;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(projected.minX, projected.minY, projected.minZ),
                BlockPos.containing(projected.maxX, projected.maxY, projected.maxZ))) {
            if (!region.allows(pos) || !level.hasChunkAt(pos)) {
                return false;
            }
            BlockState state = level.getBlockState(pos);
            if (isHazard(state)) {
                return false;
            }
            if (Shapes.joinIsNotEmpty(body, state.getCollisionShape(level, pos).move(pos), BooleanOp.AND)) {
                if (!canMine || !PowderNuker.isWalkMineable(level, pos, state)) {
                    return false;
                }
                if (obstruction == null || pos.getY() > obstruction.getY()) {
                    obstruction = pos.immutable();
                }
            }
        }
        forwardObstruction = obstruction;
        return true;
    }

    private boolean followDetour(LocalPlayer player, ClientLevel level) {
        rejoinRoute(player);
        while (!route.isEmpty()) {
            BlockPos next = route.getFirst();
            boolean stepUp = next.getY() > segmentStart.getY();
            if (stepUp ? !canStepUp(level, segmentStart, next, region) : !canStep(level, segmentStart, next, region)) {
                break;
            }

            int stepX = next.getX() - segmentStart.getX();
            int stepZ = next.getZ() - segmentStart.getZ();
            double along = (player.getX() - segmentStart.getX() - 0.5) * stepX
                + (player.getZ() - segmentStart.getZ() - 0.5) * stepZ;
            double side = (next.getZ() + 0.5 - player.getZ()) * stepX - (next.getX() + 0.5 - player.getX()) * stepZ;
            if (along < -0.65 || along > 1.65 || Math.abs(side) > 0.8
                || Math.abs(player.getY() - next.getY()) > 2.0) {
                break;
            }

            if (along >= 0.8 && player.onGround() && player.blockPosition().equals(next)) {
                segmentStart = route.removeFirst();
                if (route.isEmpty()) {
                    exitHeading = Direction.fromYRot((float)(Math.atan2(stepZ, stepX) * Mth.RAD_TO_DEG) - 90.0F);
                }
                resetProgress();
                continue;
            }

            if (!trackProgress(player, next, along) || along >= 0.95 && !player.onGround()) {
                return false;
            }

            boolean forward = turnAlong(player, stepX, stepZ, side) <= 22.0F;
            jump = forward && stepUp && player.onGround() && player.blockPosition().getY() < next.getY();
            return forward;
        }

        clearRoute();
        return false;
    }

    private void rejoinRoute(LocalPlayer player) {
        if (!player.onGround() || route.isEmpty()) {
            return;
        }
        BlockPos feet = player.blockPosition();
        if (feet.equals(segmentStart) || feet.equals(route.getFirst()) || !route.contains(feet)) {
            return;
        }
        do {
            segmentStart = route.removeFirst();
        } while (!segmentStart.equals(feet));
        resetProgress();
    }

    private void tryDescend(Minecraft client, BlockPos feet) {
        if (descentOrigin == null || feet.getX() != descentOrigin.getX() || feet.getZ() != descentOrigin.getZ()
            || feet.getY() > descentOrigin.getY()) {
            descentOrigin = feet;
        }
        if (descentOrigin.getY() - feet.getY() >= MAX_DESCENT || PowderNuker.isProtected(client.level, feet)) {
            return;
        }

        LocalPlayer player = client.player;
        double dx = feet.getX() + 0.5 - player.getX();
        double dz = feet.getZ() + 0.5 - player.getZ();
        BlockPos floor = feet.below();
        BlockPos landingFloor = floor.below();
        if (dx * dx + dz * dz > 0.25 * 0.25 || !region.allows(floor) || !isHardStone(client.level, floor)
            || !client.level.isInsideBuildHeight(landingFloor) || !hasSafeFloor(client.level, landingFloor)) {
            return;
        }
        // Adjacent liquid can flood the new foot position as soon as the block breaks.
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos adjacent = floor.relative(direction);
            if (!client.level.hasChunkAt(adjacent) || !client.level.getFluidState(adjacent).isEmpty()) {
                return;
            }
        }

        PowderNuker.tryDigDown(client, floor);
    }

    private float turnAlong(LocalPlayer player, double stepX, double stepZ, double side) {
        double excess = Math.max(0.0, Math.abs(side) - SIDE_TOLERANCE);
        double correction = Math.copySign(Math.min(0.60, excess * 1.2), side);
        double aimX = stepX - stepZ * correction;
        double aimZ = stepZ + stepX * correction;
        return turnToward(player, (float)(Math.atan2(aimZ, aimX) * Mth.RAD_TO_DEG) - 90.0F);
    }

    private float turnToward(LocalPlayer player, float yaw) {
        float current = player.getYRot();
        float delta = Mth.wrapDegrees(yaw - current);
        float desired = Mth.clamp(delta * 0.35F, -MAX_TURN_STEP, MAX_TURN_STEP);
        turnStep = Mth.approach(turnStep, desired, TURN_ACCELERATION);
        float magnitude = Math.abs(delta);
        turnStep = Mth.clamp(turnStep, -magnitude, magnitude);
        yawTo = current + (turnStep * delta > 0.0F ? turnStep : 0.0F);
        trackingYaw = true;
        player.setYRot(yawTo);
        return Math.abs(Mth.wrapDegrees(yaw - yawTo));
    }

    private boolean stepMakingProgress(double progress) {
        if (progress > bestProgress + 0.035) {
            bestProgress = progress;
            stalledTicks = 0;
            return true;
        }
        return ++stalledTicks < STALL_TICKS;
    }

    private boolean trackProgress(LocalPlayer player, BlockPos next, double progress) {
        if (!stepMakingProgress(progress)) {
            blockedSteps.put(next, player.tickCount + 80);
            nextDetourAt = player.tickCount + DETOUR_RETRY_TICKS;
            clearRoute();
            return false;
        }
        return true;
    }

    public float viewYaw(float fallback, float partialTick) {
        if (!trackingYaw || Math.abs(Mth.wrapDegrees(fallback - yawTo)) > 0.01F) {
            return fallback;
        }
        return Mth.rotLerp(Mth.clamp(partialTick, 0.0F, 1.0F), yawFrom, yawTo);
    }

    public interface ViewYaw {
        float csb_gameplay$walkViewYaw(float fallback, float partialTick);
        void csb_gameplay$manualLook();
        BlockPos csb_gameplay$forwardObstruction();
    }

    public BlockPos forwardObstruction() {
        return forwardObstruction;
    }

    public boolean shouldJump() {
        return jump;
    }

    public void manualLook() {
        clearRoute();
        returnPath.interrupt();
        resetProgress();
        exitHeading = null;
        forwardObstruction = null;
        waitingForBlock = null;
        diggingPassage = null;
        nextDetourAt = 0;
        nextPlanAt = 0;
        straightOrigin = null;
    }

    private void reset() {
        manualLook();
        clearLavaEscape();
        returnPath.reset();
        blockedSteps.clear();
        visitedStands.clear();
        lastStand = null;
        recoveryWalk = false;
        nearbyPlayers = List.of();
        nextPlayerScanAt = 0;
    }

    private void clearRoute() {
        route = null;
        turnStep = 0.0F;
        trackingYaw = false;
    }

    private void resetProgress() {
        bestProgress = Double.NEGATIVE_INFINITY;
        stalledTicks = 0;
    }

    private ArrayDeque<BlockPos> findRoute(LocalPlayer player, ClientLevel level, AddonConfig cfg,
                                          BlockPos start, boolean straightClear) {
        Direction forward = Direction.fromYRot(player.getYRot());
        int tick = player.tickCount;
        visitedStands.values().removeIf(visitedAt -> tick - visitedAt >= VISIT_MEMORY_TICKS);
        PowderMiningCoverage coverage = new PowderMiningCoverage(level, start, region, SEARCH_RADIUS,
            cfg.nukerRadius, player.getEyeHeight());
        List<BlockPos> chests = cfg.powderOpenChest ? PowderChests.lootNear(level, start, SEARCH_RADIUS + 6) : List.of();
        int directCoverage = Math.min(coverage.score(start), coverage.score(start.relative(forward, 3)));
        int bestMiningScore = straightClear ? directCoverage + COVERAGE_GAIN : 0;
        int straightCost = straightClear ? straightPlayerCost(player) : 0;
        boolean lookingForQuieterRoute = straightCost >= AVOID_STRAIGHT_COST;
        var open = new PriorityQueue<Node>(Comparator.comparingInt(Node::pathCost).thenComparingInt(Node::order));
        Map<BlockPos, Integer> costs = new HashMap<>();
        open.add(new Node(start, null, forward, 0, 0, 0, 0));
        costs.put(start, 0);
        int order = 1;
        Node miningStand = null;
        Node explorationStand = null;
        int bestExplorationScore = Integer.MIN_VALUE;
        boolean leavingProtection = PowderNuker.isProtected(level, start);
        List<Direction> directions = List.of(forward, forward.getClockWise(), forward.getCounterClockWise(), forward.getOpposite());

        for (int searched = 0; searched < SEARCH_LIMIT && !open.isEmpty(); searched++) {
            Node node = open.remove();
            BlockPos pos = node.pos();
            if (node.pathCost() > costs.get(pos)) {
                continue;
            }
            int dx = pos.getX() - start.getX();
            int dz = pos.getZ() - start.getZ();
            int ahead = dx * forward.getStepX() + dz * forward.getStepZ();
            if (node.depth() > 0 && (!leavingProtection || !PowderNuker.isProtected(level, pos))) {
                int revisit = visitedStands.containsKey(pos) ? 24 : 0;
                int distance = Math.abs(dx) + Math.abs(dz);
                int standCost = playerCost(pos, nearbyPlayers);
                boolean quieter = lookingForQuieterRoute && distance >= 3 && ahead >= 0
                    && node.crowdCost() + 2 * standCost < straightCost;
                int explorationScore = Math.min(distance, 8) * 3 + ahead - node.depth() - revisit
                    - 2 * node.crowdCost() - 3 * standCost - 2 * node.turns();
                if ((!straightClear || quieter) && (revisit == 0 || distance >= 3) && explorationScore > bestExplorationScore) {
                    explorationStand = node;
                    bestExplorationScore = explorationScore;
                }

                // Sample alternating stands on longer paths to keep each search bounded.
                if ((!lookingForQuieterRoute || quieter) && (node.depth() <= 2 || (node.depth() & 1) == 0)) {
                    int value = coverage.score(pos);
                    int miningScore = value - 2 * node.depth() - revisit - 2 * node.crowdCost()
                        - 6 * standCost - 3 * node.turns();
                    if (value > 0 && miningScore + CHEST_BONUS > bestMiningScore) {
                        if (chestAlongRoute(player, node, chests, cfg)) {
                            miningScore += CHEST_BONUS;
                        }
                        if (miningScore > bestMiningScore) {
                            miningStand = node;
                            bestMiningScore = miningScore;
                        }
                    }
                }
            }

            for (Direction direction : directions) {
                BlockPos neighbor = pos.relative(direction);
                if (start.distSqr(neighbor) > SEARCH_RADIUS * SEARCH_RADIUS) {
                    continue;
                }
                BlockPos next = reachableNeighbor(level, pos, neighbor, region);
                if (next != null && start.distSqr(next) <= SEARCH_RADIUS * SEARCH_RADIUS && !blockedSteps.containsKey(next)) {
                    int turn = direction == node.heading() ? 0 : 1;
                    int cost = node.pathCost() + 1 + turn + playerCost(next, nearbyPlayers);
                    if (cost < costs.getOrDefault(next, Integer.MAX_VALUE)) {
                        costs.put(next, cost);
                        open.add(new Node(next, node, direction, node.depth() + 1, cost, node.turns() + turn, order++));
                    }
                }
            }
        }

        Node destination = miningStand != null ? miningStand : explorationStand;
        return destination == null ? null : stepsTo(destination);
    }

    private static boolean chestAlongRoute(LocalPlayer player, Node node, List<BlockPos> chests, AddonConfig cfg) {
        if (chests.isEmpty()) {
            return false;
        }
        Vec3 eye = Vec3.atBottomCenterOf(node.pos()).add(0.0, player.getEyeHeight(), 0.0);
        BlockPos previous = node.previous().pos();
        Vec3 heading = new Vec3(node.pos().getX() - previous.getX(), 0.0, node.pos().getZ() - previous.getZ());
        for (BlockPos chest : chests) {
            if (PowderChests.canOpenFrom(player, eye, heading, chest, cfg)) {
                return true;
            }
        }
        return false;
    }

    private static ArrayDeque<BlockPos> stepsTo(Node node) {
        ArrayDeque<BlockPos> steps = new ArrayDeque<>();
        for (Node step = node; step.previous() != null; step = step.previous()) {
            steps.addFirst(step.pos());
        }
        return steps;
    }

    private static BlockPos reachableNeighbor(ClientLevel level, BlockPos from, BlockPos neighbor, PowderWalkRegion region) {
        if (canStep(level, from, neighbor, region)) {
            return neighbor;
        }
        BlockPos up = neighbor.above();
        if (canStepUp(level, from, up, region)) {
            return up;
        }
        BlockPos down = neighbor.below();
        if (!canStep(level, from, down, region)) {
            return null;
        }
        // Forward-only input cannot get out of a one-block hole by itself.
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            if (canStand(level, down.relative(direction), region)) {
                return down;
            }
        }
        return null;
    }

    private static boolean canStep(ClientLevel level, BlockPos from, BlockPos to, PowderWalkRegion region) {
        int dy = to.getY() - from.getY();
        return (dy == 0 || dy == -1 && level.hasChunkAt(to) && level.getBlockState(to.above(2)).isAir())
            && canStand(level, to, region);
    }

    private static boolean canStepUp(ClientLevel level, BlockPos from, BlockPos to, PowderWalkRegion region) {
        return to.getY() == from.getY() + 1 && canStand(level, to, region)
            && isClear(level, from.above(2));
    }

    private static boolean canStand(ClientLevel level, BlockPos pos, PowderWalkRegion region) {
        if (!region.allows(pos) || !level.hasChunkAt(pos)
            || !level.isInsideBuildHeight(pos.below()) || !level.isInsideBuildHeight(pos.above())) {
            return false;
        }
        if (!isClear(level, pos) || !isClear(level, pos.above())) {
            return false;
        }
        return hasSafeFloor(level, pos.below());
    }

    private static boolean isClear(ClientLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return !isHazard(state) && state.getCollisionShape(level, pos).isEmpty();
    }

    static boolean isHazard(BlockState state) {
        return !state.getFluidState().isEmpty() || state.is(net.minecraft.tags.BlockTags.FIRE) || state.is(Blocks.POWDER_SNOW)
            || state.is(Blocks.COBWEB) || state.is(Blocks.SWEET_BERRY_BUSH);
    }

    private static boolean hasSafeFloor(ClientLevel level, BlockPos floor) {
        var state = level.getBlockState(floor);
        return !state.is(Blocks.MAGMA_BLOCK) && state.getFluidState().isEmpty()
            && state.isFaceSturdy(level, floor, Direction.UP);
    }

    private static boolean isHardStone(ClientLevel level, BlockPos pos) {
        return level.hasChunkAt(pos) && !PowderNuker.isProtected(level, pos) && PowderNuker.isHardStone(level.getBlockState(pos));
    }

    private record Node(BlockPos pos, Node previous, Direction heading, int depth, int pathCost, int turns, int order) {
        int crowdCost() {
            return pathCost - depth - turns;
        }
    }
}
