// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientUiAccess;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class PowderChests {
    private static final double MAX_REACH = 6.0;
    private static final int RETRY_TICKS = 4;
    private static final int LOOT_CONFIRM_TICKS = 8;
    private static final int MAX_ATTEMPTS = 3;
    private static final int REARM_TICKS = 20;
    private static final double REARM_DISTANCE_SQ = 0.75 * 0.75;
    private static final int MENU_WINDOW_TICKS = 24;
    private static final Vec3[] FACE_SAMPLES = {
        new Vec3(0.0, -0.4, 0.0), new Vec3(0.0, 0.28, 0.0),
        new Vec3(-0.36, -0.32, 0.0), new Vec3(0.36, -0.32, 0.0),
        new Vec3(0.0, -0.32, -0.36), new Vec3(0.0, -0.32, 0.36),
        new Vec3(-0.36, 0.05, 0.0), new Vec3(0.36, 0.05, 0.0),
        new Vec3(0.0, 0.05, -0.36), new Vec3(0.0, 0.05, 0.36)
    };

    private static final Map<BlockPos, Attempt> attempts = new HashMap<>();
    private static ClientLevel level;
    private static boolean sawGreatExplorer;
    private static int tick;
    private static int lastSent = -MENU_WINDOW_TICKS - 1;
    private static BlockPos awaitingMenu;
    private static ChestMenu ownedMenu;
    private static int closeAt;
    private static BlockPos delayedChest;
    private static int readyAt;

    private PowderChests() {}

    static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (screen instanceof AbstractContainerScreen<?> container && container.getMenu() instanceof ChestMenu menu) {
                observeMenu(menu);
            }
        });
    }

    static void syncLevel(ClientLevel current) {
        if (level != current) {
            level = current;
            sawGreatExplorer = false;
            attempts.clear();
            pause();
        }
    }

    static void observeMessage(Component message) {
        String text = ChatFormatting.stripFormatting(message.getString());
        if (text.contains("Great Explorer Perk instantly unlocks this chest")) {
            sawGreatExplorer = true;
        }
    }

    static void pause() {
        delayedChest = null;
        awaitingMenu = null;
        ownedMenu = null;
        lastSent = tick - MENU_WINDOW_TICKS - 1;
    }

    static boolean canLoot(Minecraft client, AddonConfig cfg) {
        if (!cfg.chestRequireMining || PowderNuker.miningActive()) {
            return true;
        }
        if (client.player == null || client.level == null || !Region.inCrystalHollows()) {
            return false;
        }
        var keys = client.player.input.keyPresses;
        if (sawGreatExplorer || keys.forward() || keys.backward() || keys.left() || keys.right()) {
            return true;
        }
        if (!cfg.powderAutoWalk) {
            return false;
        }
        PowderWalkRegion region = cfg.powderWalkRegion == null ? PowderWalkRegion.ANY : cfg.powderWalkRegion;
        return Region.isInWalkRegion(client.level, region, client.player.position());
    }

    static boolean tick(Minecraft client, AddonConfig cfg) {
        tick++;
        collectBlockChanges(client.player.blockPosition());

        if (ClientUiAccess.screen(client) instanceof AbstractContainerScreen && client.player.containerMenu instanceof ChestMenu menu) {
            observeMenu(menu);
            if (cfg.chestAutoClose && ownedMenu == menu && tick >= closeAt) {
                ClientUiAccess.screen(client).onClose();
                ownedMenu = null;
                lastSent = tick - MENU_WINDOW_TICKS - 1;
                return true;
            }
            return false;
        }
        if (ownedMenu != null) {
            ownedMenu = null;
            lastSent = tick - MENU_WINDOW_TICKS - 1;
        }
        if (!canLoot(client, cfg) || client.gameMode == null || client.player.isSpectator()
            || (cfg.chestRequireNoScreen && ClientUiAccess.screen(client) != null)) {
            delayedChest = null;
            return false;
        }

        // Hollows loot can be granted without opening a container, so each chest retries independently.
        boolean directLoot = Region.inCrystalHollows() && (sawGreatExplorer || !client.hasSingleplayerServer());
        if (!directLoot && awaitingMenu != null && tick - lastSent < MENU_WINDOW_TICKS) {
            return false;
        }
        awaitingMenu = null;

        LocalPlayer player = client.player;
        Vec3 eye = player.getEyePosition();
        BlockHitResult aimed = aimedChest(player, eye, cfg);
        BlockHitResult target = findTarget(player, eye, aimed, cfg);
        if (target == null) {
            delayedChest = null;
            return false;
        }
        BlockPos pos = target.getBlockPos().immutable();
        if (!pos.equals(delayedChest)) {
            delayedChest = pos;
            int min = Math.clamp(cfg.chestMinDelay, 0, 10);
            int max = Math.clamp(cfg.chestMaxDelay, min, 10);
            readyAt = tick + min + level.getRandom().nextInt(max - min + 1);
        }
        if (tick < readyAt) {
            return false;
        }

        delayedChest = null;
        boolean directlyAimed = target == aimed;
        int count = retryCount(attempts.get(pos), eye, directlyAimed);
        attempts.put(pos, new Attempt(count + 1, tick, false, eye, directlyAimed));
        lastSent = tick;
        if (!directLoot) {
            awaitingMenu = pos;
        }
        client.gameMode.useItemOn(client.player, InteractionHand.MAIN_HAND, target);
        return true;
    }

    private static BlockHitResult aimedChest(LocalPlayer player, Vec3 eye, AddonConfig cfg) {
        Vec3 end = eye.add(player.getViewVector(1.0F).scale(MAX_REACH));
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        BlockPos pos = hit.getBlockPos();
        return hit.getType() == HitResult.Type.BLOCK && isChest(pos)
            && withinScanRadius(eye, pos, cfg)
            && hit.getLocation().distanceToSqr(eye) <= MAX_REACH * MAX_REACH ? hit : null;
    }

    private static int retryCount(Attempt attempt, Vec3 eye, boolean aimed) {
        if (attempt == null) {
            return 0;
        }
        if (attempt.count() >= MAX_ATTEMPTS && (tick - attempt.sentAt() >= REARM_TICKS
            || eye.distanceToSqr(attempt.eye()) >= REARM_DISTANCE_SQ || aimed && !attempt.aimed())) {
            return 0;
        }
        return attempt.count();
    }

    private static BlockHitResult findTarget(LocalPlayer player, Vec3 eye, BlockHitResult aimed, AddonConfig cfg) {
        Vec3 view = Vec3.directionFromRotation(0.0F, player.getYRot());
        double minDot = angleThreshold(cfg);
        int radius = Math.clamp(cfg.chestRadius, 1, (int)MAX_REACH);
        double reachSq = MAX_REACH * MAX_REACH;
        BlockPos eyeBlock = BlockPos.containing(eye);
        BlockHitResult best = null;
        double nearest = Double.POSITIVE_INFINITY;
        int fewestAttempts = Integer.MAX_VALUE;
        int height = (int)Math.ceil(MAX_REACH);

        for (BlockPos pos : BlockPos.betweenClosed(eyeBlock.offset(-radius, -height, -radius),
                eyeBlock.offset(radius, height, radius))) {
            Attempt attempt = attempts.get(pos);
            if ((attempt != null && (attempt.confirmed() || tick - attempt.sentAt() < RETRY_TICKS)) || !isChest(pos)) {
                continue;
            }
            boolean directlyAimed = aimed != null && aimed.getBlockPos().equals(pos);
            int count = retryCount(attempt, eye, directlyAimed);
            if (count >= MAX_ATTEMPTS) {
                continue;
            }
            Vec3 center = Vec3.atCenterOf(pos);
            Vec3 delta = center.subtract(eye);
            if (!directlyAimed && (!withinReach(delta, MAX_REACH) || !withinAngle(view, delta, minDot))) {
                continue;
            }
            BlockHitResult hit = directlyAimed ? aimed : visibleHit(player, eye, pos, center, reachSq);
            if (hit == null) {
                continue;
            }
            if (directlyAimed) {
                return hit;
            }
            double distance = hit.getLocation().distanceToSqr(eye);
            if (count < fewestAttempts || count == fewestAttempts && distance < nearest) {
                fewestAttempts = count;
                nearest = distance;
                best = hit;
            }
        }
        return best;
    }

    private static boolean withinScanRadius(Vec3 eye, BlockPos pos, AddonConfig cfg) {
        int radius = Math.clamp(cfg.chestRadius, 1, (int)MAX_REACH);
        BlockPos eyeBlock = BlockPos.containing(eye);
        return Math.abs(pos.getX() - eyeBlock.getX()) <= radius && Math.abs(pos.getZ() - eyeBlock.getZ()) <= radius;
    }

    static List<BlockPos> lootNear(ClientLevel current, BlockPos center, int radius) {
        List<BlockPos> result = new ArrayList<>();
        if (level != current) {
            return result;
        }
        for (int x = (center.getX() - radius) >> 4; x <= (center.getX() + radius) >> 4; x++) {
            for (int z = (center.getZ() - radius) >> 4; z <= (center.getZ() + radius) >> 4; z++) {
                var chunk = current.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
                if (chunk == null) {
                    continue;
                }
                chunk.getBlockEntities().forEach((pos, entity) -> {
                    if (entity instanceof ChestBlockEntity && pos.distSqr(center) <= radius * radius) {
                        Attempt attempt = attempts.get(pos);
                        if (attempt == null || !attempt.confirmed() && (attempt.count() < MAX_ATTEMPTS
                            || tick - attempt.sentAt() >= REARM_TICKS)) {
                            result.add(pos);
                        }
                    }
                });
            }
        }
        return result;
    }

    static boolean canOpenFrom(LocalPlayer player, Vec3 eye, Vec3 heading, BlockPos chest, AddonConfig cfg) {
        Vec3 center = Vec3.atCenterOf(chest);
        Vec3 delta = center.subtract(eye);
        return withinReach(delta, MAX_REACH) && withinScanRadius(eye, chest, cfg)
            && withinAngle(heading, delta, angleThreshold(cfg))
            && visibleHit(player, eye, chest, center, MAX_REACH * MAX_REACH) != null;
    }

    private static boolean withinReach(Vec3 delta, double reach) {
        return delta.lengthSqr() <= (reach + 0.87) * (reach + 0.87);
    }

    private static BlockHitResult visibleHit(LocalPlayer player, Vec3 eye, BlockPos pos, Vec3 center, double reachSq) {
        BlockHitResult hit = trace(player, eye, pos, center, reachSq);
        if (hit != null) {
            return hit;
        }
        for (Vec3 offset : FACE_SAMPLES) {
            hit = trace(player, eye, pos, center.add(offset), reachSq);
            if (hit != null) {
                return hit;
            }
        }
        return null;
    }

    private static BlockHitResult trace(LocalPlayer player, Vec3 eye, BlockPos pos, Vec3 sample, double reachSq) {
        BlockHitResult hit = level.clip(new ClipContext(eye, sample, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos)
            && hit.getLocation().distanceToSqr(eye) <= reachSq ? hit : null;
    }

    private static double angleThreshold(AddonConfig cfg) {
        return Math.cos(Math.toRadians(Math.clamp(cfg.chestMaxAngle, 30, 360) * 0.5));
    }

    private static boolean withinAngle(Vec3 view, Vec3 delta, double minDot) {
        if (minDot <= -1.0) {
            return true;
        }
        double length = Math.hypot(delta.x, delta.z);
        return length <= 1.0 && Math.abs(delta.y) > length
            || length == 0.0 || (view.x * delta.x + view.z * delta.z) / length >= minDot;
    }

    private static void collectBlockChanges(BlockPos player) {
        attempts.entrySet().removeIf(entry -> {
            BlockPos pos = entry.getKey();
            if (pos.distSqr(player) > 32 * 32 || !level.hasChunkAt(pos)) {
                return true;
            }
            if (isChest(pos)) {
                return false;
            }
            Attempt attempt = entry.getValue();
            if (!attempt.confirmed() && tick - attempt.sentAt() <= LOOT_CONFIRM_TICKS) {
                PowderNuker.chestConfirmed();
            }
            return true;
        });
    }

    private static void observeMenu(ChestMenu menu) {
        if (ownedMenu == menu || tick - lastSent > MENU_WINDOW_TICKS) {
            return;
        }
        ownedMenu = menu;
        closeAt = tick + Math.max(0, AddonConfig.INSTANCE.chestCloseDelay);
        if (awaitingMenu != null) {
            confirm(awaitingMenu);
            awaitingMenu = null;
        }
    }

    private static void confirm(BlockPos pos) {
        Attempt attempt = attempts.get(pos);
        if (attempt != null && !attempt.confirmed()) {
            attempts.put(pos, new Attempt(attempt.count(), attempt.sentAt(), true, attempt.eye(), attempt.aimed()));
            PowderNuker.chestConfirmed();
        }
    }

    private static boolean isChest(BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.is(Blocks.CHEST) || state.is(Blocks.TRAPPED_CHEST);
    }

    private record Attempt(int count, int sentAt, boolean confirmed, Vec3 eye, boolean aimed) {}
}
