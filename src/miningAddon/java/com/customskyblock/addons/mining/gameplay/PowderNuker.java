// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientUiAccess;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class PowderNuker {
   private static final String PROTECTION_MESSAGE = "A magical force surrounding this area prevents you from breaking blocks";
   private static final int PROTECTED_RADIUS = 8;
   private static final List<BlockPos> protectedAreas = new ArrayList<>();
   private static ClientLevel protectionLevel;
   private static BlockPos lastAttempt;
   private static BlockPos pendingDigDown;
   private static final int MAX_SCAN = 12000;
   private static final int MAX_PACKETS_PER_SECOND = 20;
   private static final long ONE_SECOND_NS = 1_000_000_000L;
   private static final ArrayDeque<Long> miningPacketTimes = new ArrayDeque<>(MAX_PACKETS_PER_SECOND);
   private static final List<BlockPos> cache = new ArrayList<>();
   private static final MiningAim AIM = new MiningAim();
   private static int cacheIdx = 0;
   private static long lastRefillMs = 0L;
   private static BlockPos heldPos = null;
   private static BlockPos aimAnchor;
   private static int heldTicks = 0;
   private static int sentInWindow = 0;
   private static float packetsPerSecond = 0.0F;
   private static long windowStartMs = 0L;
   private static final Long2LongOpenHashMap inFlight = new Long2LongOpenHashMap();
   private static final Long2LongOpenHashMap deferredWalkBlocks = new Long2LongOpenHashMap();
   private static final long IN_FLIGHT_MIN_MS = 1000L;
   private static final long REFILL_MIN_MS = 100L;
   private static int chestsInWindow = 0;
   private static float chestsPerSecond = 0.0F;
   private static boolean gateOpen = false;
   private static boolean gateTool = true;
   private static long lastNukeMs = 0L;
   private static int recentNukes = 0;
   private static final long MINING_WINDOW_MS = 6000L;
   private static final int MINING_MIN_PACKETS = 6;
   private static final List<String> MINING_TOOL_KEYWORDS = List.of("drill", "gauntlet", "pickaxe");

   public static boolean miningActive() {
      return System.currentTimeMillis() - lastNukeMs > 6000L ? false : recentNukes >= 6;
   }

   public static int recentNukeCount() {
      return System.currentTimeMillis() - lastNukeMs > 6000L ? 0 : recentNukes;
   }

   public static void onTick(Minecraft mc) {
      MiningTargetOutline.Source.POWDER.beginTick(mc.level);
      PowderChests.syncLevel(mc.level);
      if (mc.level != protectionLevel) {
         protectionLevel = mc.level;
         protectedAreas.clear();
         chestsInWindow = 0;
         chestsPerSecond = 0.0F;
         pendingDigDown = null;
         lastAttempt = null;
         deferredWalkBlocks.clear();
      }
      AddonConfig cfg = AddonConfig.INSTANCE;
      PowderDrillFuel.tick(mc, cfg);
      PowderRecovery.tick(mc, cfg);
      boolean active = cfg != null && cfg.powderNuker && mc.player != null && mc.level != null && mc.player.isAlive();
      boolean screenPause = active && cfg.chestRequireNoScreen && ClientUiAccess.screen(mc) != null;
      BlockPos digDown = pendingDigDown;
      pendingDigDown = null;
      if (screenPause) {
         if (!cfg.openChestsActive() || !PowderChests.closeOwnedMenu(mc)) PowderChests.pause();
         PowderDefense.tick(mc, false);
         resetMining();
         return;
      }
      if (PowderRecovery.blocksMining() || PowderDrillFuel.blocksWork()
         || active && cfg.powderAutoWalk && PowderRecovery.escapingLava(mc.player)) {
         PowderChests.pause();
         PowderDefense.tick(mc, false);
         resetMining();
         return;
      }
      if (!active) {
         PowderDefense.tick(mc, false);
      }
      if (!active || !cfg.openChestsActive()) {
         PowderChests.pause();
      }
      if (mc.player != null && mc.level != null && cfg != null) {
         LocalPlayer p = mc.player;
         if (!cfg.powderNuker) {
            resetMining();
            chestsInWindow = 0;
            sentInWindow = 0;
            packetsPerSecond = 0.0F;
            chestsPerSecond = 0.0F;
            gateOpen = false;
            gateTool = true;
            recentNukes = 0;
            lastNukeMs = 0L;
            windowStartMs = 0L;
         } else {
            gateTool = holdingTool(p, cfg);
            boolean chestAction = active && cfg.openChestsActive() && PowderChests.tick(mc, cfg);
            boolean defending = PowderDefense.tick(mc, active && !chestAction && cfg.powderAutoDefend);
            if (!gateTool) {
               if (gateOpen) {
                  resetMining();
                  gateOpen = false;
               }

               updatePacketStats(mc, cfg);
            } else {
               gateOpen = true;
               updatePacketStats(mc, cfg);
               if (cfg.powderStopMiningMidAir && MiningLanding.paused(cfg.powderLandingDelayTenths)) {
                  resetMining();
               } else if (!chestAction && !defending) {
                  if (cfg.vanillaMining && !rotates(cfg)) {
                     AIM.reset();
                     MiningAttempt.POWDER.cancel(mc);
                     if (!MiningAim.available(mc)) return;
                     double reach = AddonConfig.miningDistance(cfg.nukerRadius);
                     var hit = MiningAim.hit(mc, p, null, false, reach, p.getYRot(), p.getXRot());
                     if (hit != null && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK
                           && canHold(mc, p, hit.getBlockPos())) {
                        MiningTargetOutline.Source.POWDER.select(hit.getBlockPos());
                        MiningAttack.POWDER.requestAt(hit.getBlockPos(), reach, cfg.powderSwingHand);
                     }
                  } else if (digDown != null && cfg.powderAutoWalk && ClientUiAccess.screen(mc) == null && p.onGround()
                     && p.blockPosition().below().equals(digDown) && !isProtected(mc.level, digDown)
                     && isHardStone(mc.level.getBlockState(digDown))) {
                     if (cfg.powderTurnCamera) tickAimed(mc, p, cfg, digDown);
                     else {
                        MiningAttack.POWDER.release(mc);
                        sendStart(mc, p, cfg, digDown);
                     }
                  } else {
                     tickMining(mc, cfg);
                  }
               }
            }
         }
      }
   }

   static boolean holdingTool(LocalPlayer player, AddonConfig cfg) {
      return !cfg.nukeRequireTool || isMiningTool(player.getMainHandItem());
   }

   static boolean isMiningTool(ItemStack stack) {
      if (stack.isEmpty()) return false;
      String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
      String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
      for (String keyword : MINING_TOOL_KEYWORDS) {
         if (name.contains(keyword) || id.contains(keyword)) return true;
      }
      return false;
   }

   private static void updatePacketStats(Minecraft mc, AddonConfig cfg) {
      long now = System.currentTimeMillis();
      if (windowStartMs == 0L) {
         windowStartMs = now;
      } else {
         long elapsed = now - windowStartMs;
         if (elapsed >= 1000L) {
            packetsPerSecond = sentInWindow * 1000.0F / (float)elapsed;
            sentInWindow = 0;
            chestsPerSecond = chestsInWindow * 1000.0F / (float)elapsed;
            chestsInWindow = 0;
            windowStartMs = now;
         }
      }
   }


   public static boolean blocked() {
      return !gateTool;
   }

   private static void tickMining(Minecraft mc, AddonConfig cfg) {
      LocalPlayer player = mc.player;
      BlockPos front = cfg.powderAutoWalk && player.input instanceof PowderAutoWalk.ViewYaw walk
         ? walk.csb_gameplay$forwardObstruction() : null;
      if (front != null && (!stillValid(mc, player, front)
            || !cfg.powderMineThroughWalls && !hasMiningAim(mc, player, front, cfg))) front = null;
      if (cfg.powderTurnCamera) {
         tickAimed(mc, player, cfg, front);
         return;
      }
      MiningAttack.POWDER.release(mc);
      int budget = Math.min(cfg.nukesPerTick, remainingPacketBudget(System.nanoTime()));
      if (Region.inCrystalHollows()) budget = Math.min(1, budget);
      if (budget <= 0) return;
      AIM.reset();
      if (front != null) {
         sendStart(mc, player, cfg, front);
      } else if (cfg.holdTargetTicks > 1) {
         tickHold(mc, player, cfg);
      } else {
         for (BlockPos pos : acquireBatch(mc, player, budget)) {
            if (isTargetBlock(mc.level.getBlockState(pos))) sendStart(mc, player, cfg, pos);
         }
      }
   }

   private static boolean rotates(AddonConfig cfg) {
      return cfg.powderTurnCamera && cfg.maximumHeadRotationAngle() != 0;
   }

   private static void tickAimed(Minecraft client, LocalPlayer player, AddonConfig cfg, BlockPos preferred) {
      if (!MiningAim.available(client)) {
         AIM.reset();
         return;
      }
      boolean turning = rotates(cfg);
      boolean nativeMode = turning && cfg.vanillaMining;
      if (nativeMode && heldPos != null && heldPos.equals(MiningAttack.POWDER.crosshair())) heldTicks++;
      if ((preferred != null && !preferred.equals(heldPos)) || heldPos == null
            || heldTicks >= cfg.holdTargetTicks || !canHold(client, player, heldPos)) {
         if (heldPos != null) aimAnchor = heldPos;
         heldPos = preferred;
         heldTicks = 0;
         if (heldPos == null && turning) {
            heldPos = nextAimedTarget(client, player, aimAnchor);
            if (heldPos == null) return;
         } else if (heldPos == null) {
            List<BlockPos> candidates = acquireBatch(client, player, 1);
            if (candidates.isEmpty()) return;
            heldPos = candidates.getFirst();
         }
      }
      double reach = AddonConfig.miningDistance(cfg.nukerRadius);
      Vec3 point = turning ? AIM.point(client, player, heldPos, reach)
         : aimPoint(client, player, heldPos, cfg, reach);
      if (point == null || !turning && !MiningAim.allowsTarget(client, player, heldPos, point, reach, cfg.powderMineThroughWalls)) {
         heldPos = null;
         AIM.reset();
         return;
      }
      MiningTargetOutline.Source.POWDER.select(heldPos);
      var hit = AIM.turnAndHit(client, player, heldPos, point,
         reach, !turning && cfg.powderMineThroughWalls);
      if (nativeMode) {
         MiningAttempt.POWDER.cancel(client);
         MiningAttack.POWDER.request(hit != null, reach, cfg.powderSwingHand);
         return;
      }
      MiningAttack.POWDER.release(client);
      if (hit != null) {
         if (sendStart(player, cfg, heldPos, hit.getDirection())) heldTicks++;
      } else if (turning && cfg.powderSwingHand) {
         AddonSwing.mining(player);
      }
   }

   private static Vec3 aimPoint(Minecraft client, LocalPlayer player, BlockPos position, AddonConfig cfg, double reach) {
      if (cfg.miningTargetShape == AddonConfig.MiningTargetShape.COLLISION)
         return MiningAim.collisionAimPoint(client, player, position, reach, cfg.powderMineThroughWalls);
      if (cfg.powderMineThroughWalls) return Vec3.atCenterOf(position);
      var visible = visibleMiningFace(client, player, position);
      return visible == null ? null : visible.getLocation();
   }

   private static void tickHold(Minecraft mc, LocalPlayer player, AddonConfig cfg) {
      if (heldPos != null && heldTicks < cfg.holdTargetTicks && canHold(mc, player, heldPos)) {
         sendStart(mc, player, cfg, heldPos);
         heldTicks++;
         return;
      }
      heldPos = null;
      heldTicks = 0;
      List<BlockPos> candidates = acquireBatch(mc, player, 1);
      if (candidates.isEmpty()) return;
      BlockPos candidate = candidates.getFirst();
      if (!isTargetBlock(mc.level.getBlockState(candidate))) return;
      heldPos = candidate.immutable();
      heldTicks = 1;
      sendStart(mc, player, cfg, heldPos);
   }

   private static boolean canHold(Minecraft mc, LocalPlayer p, BlockPos pos) {
      if (!isAvailableTarget(mc, pos)) {
         return false;
      }

      if (!inMiningRange(pos, p.getX(), p.getEyeY(), p.getZ())) return false;
      var cfg = AddonConfig.INSTANCE;
      if (!cfg.powderTurnCamera || cfg.maximumHeadRotationAngle() >= 180) return true;
      double reach = AddonConfig.miningDistance(cfg.nukerRadius);
      return MiningAim.allowsTarget(mc, p, pos, aimPoint(mc, p, pos, cfg, reach), reach, cfg.powderMineThroughWalls);
   }

   private static void sendStart(Minecraft mc, LocalPlayer p, AddonConfig cfg, BlockPos pos) {
      Direction face;
      if (!cfg.powderMineThroughWalls) {
         BlockHitResult hit = visibleMiningFace(mc, p, pos);
         if (hit == null) {
            return;
         }
         face = hit.getDirection();
      } else {
         face = cfg.playerFacingFace ? pickPlayerFacingFace(p, pos) : pickNearestFace(p, pos);
      }
      sendStart(p, cfg, pos, face);
   }

   private static int remainingPacketBudget(long now) {
      while (!miningPacketTimes.isEmpty() && now - miningPacketTimes.getFirst() >= ONE_SECOND_NS) {
         miningPacketTimes.removeFirst();
      }
      return MAX_PACKETS_PER_SECOND - miningPacketTimes.size();
   }

   private static boolean sendStart(LocalPlayer p, AddonConfig cfg, BlockPos pos, Direction face) {
      if (remainingPacketBudget(System.nanoTime()) == 0) {
         return false;
      }
      MiningAttempt.POWDER.start(p, pos, face);
      miningPacketTimes.addLast(System.nanoTime());
      inFlight.put(pos.asLong(), System.currentTimeMillis() + 1000L);
      recordAttempt(p, cfg, pos);
      if (cfg.powderSwingHand) AddonSwing.mining(p);
      return true;
   }

   static void observeNativeHit(Minecraft client, BlockPos pos) {
      if (!pos.equals(lastAttempt) || System.currentTimeMillis() - lastNukeMs >= 1000L) {
         recordAttempt(client.player, AddonConfig.INSTANCE, pos);
      }
   }

   private static void recordAttempt(LocalPlayer p, AddonConfig cfg, BlockPos pos) {
      lastAttempt = pos.immutable();
      PowderRecovery.observeBreak(p, cfg, pos);
      long nowMs = System.currentTimeMillis();
      sentInWindow++;
      if (nowMs - lastNukeMs > 6000L) {
         recentNukes = 0;
      }

      lastNukeMs = nowMs;
      recentNukes++;
      MiningTargetOutline.Source.POWDER.attempted(pos);
   }

   public static void register() {
      PowderChests.register();
      ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
         Minecraft client = Minecraft.getInstance();
         onProtectionMessage(message);
         PowderDrillFuel.observeMessage(client, message);
         PowderRecovery.observeMessage(client, message);
         PowderChests.syncLevel(client.level);
         PowderChests.observeMessage(message);
      });
   }

   private static Direction pickPlayerFacingFace(LocalPlayer p, BlockPos pos) {
      List<Direction> faces = new ArrayList<>(3);
      double px = p.getX();
      double py = p.getY();
      double pz = p.getZ();
      if (pos.getX() >= px) {
         faces.add(Direction.WEST);
      }

      if (pos.getX() <= px) {
         faces.add(Direction.EAST);
      }

      if (pos.getZ() >= pz) {
         faces.add(Direction.NORTH);
      }

      if (pos.getZ() <= pz) {
         faces.add(Direction.SOUTH);
      }

      if (pos.getY() >= py) {
         faces.add(Direction.DOWN);
      }

      if (pos.getY() <= py) {
         faces.add(Direction.UP);
      }

      return faces.isEmpty() ? Direction.UP : faces.get(ThreadLocalRandom.current().nextInt(faces.size()));
   }

   private static Direction pickNearestFace(LocalPlayer p, BlockPos pos) {
      double dx = p.getX() - (pos.getX() + 0.5);
      double dy = p.getEyeY() - (pos.getY() + 0.5);
      double dz = p.getZ() - (pos.getZ() + 0.5);
      double ax = Math.abs(dx);
      double ay = Math.abs(dy);
      double az = Math.abs(dz);
      if (ax >= ay && ax >= az) {
         return dx > 0.0 ? Direction.EAST : Direction.WEST;
      } else if (ay >= az) {
         return dy > 0.0 ? Direction.UP : Direction.DOWN;
      } else {
         return dz > 0.0 ? Direction.SOUTH : Direction.NORTH;
      }
   }

   private static BlockPos nextAimedTarget(Minecraft client, LocalPlayer player, BlockPos previous) {
      double reach = AddonConfig.miningDistance(AddonConfig.INSTANCE.nukerRadius);
      var direct = MiningAim.crosshair(client, player, reach);
      if (direct != null && stillValid(client, player, direct)) return direct;
      var order = new MiningOrder(client, player, previous);
      java.util.function.Predicate<BlockPos> eligible = pos -> !pos.equals(previous) && stillValid(client, player, pos);
      order.considerNeighbors(reach, eligible);
      for (BlockPos pos : cache) order.consider(pos, reach, eligible);
      long now = System.currentTimeMillis();
      if (now - lastRefillMs >= REFILL_MIN_MS) {
         lastRefillMs = now;
         refill(client, player);
         for (BlockPos pos : cache) order.consider(pos, reach, eligible);
      }
      if (order.target() != null) return order.target();
      return previous != null && stillValid(client, player, previous)
         && MiningAim.nativeAimPoint(client, player, previous, AddonConfig.miningDistance(AddonConfig.INSTANCE.nukerRadius)) != null
         ? previous : null;
   }

   private static List<BlockPos> acquireBatch(Minecraft mc, LocalPlayer p, int maxN) {
      List<BlockPos> out = new ArrayList<>();
      if (maxN <= 0) {
         return out;
      }

      boolean refilled = false;

      while (out.size() < maxN) {
         while (cacheIdx < cache.size()) {
            BlockPos c = cache.get(cacheIdx++);
            if (stillValid(mc, p, c)) {
               out.add(c);
               if (out.size() >= maxN) {
                  return out;
               }
            }
         }

         if (refilled) {
            break;
         }

         refilled = true;
         long now = System.currentTimeMillis();
         if (now - lastRefillMs < 100L) {
            break;
         }

         lastRefillMs = now;
         refill(mc, p);
         if (cache.isEmpty()) {
            break;
         }
      }

      return out;
   }

   static void stop(Minecraft client) {
      pendingDigDown = null;
      lastAttempt = null;
      deferredWalkBlocks.clear();
      PowderChests.pause();
      PowderDefense.tick(client, false);
      resetMining();
   }

   private static void resetMining() {
      Minecraft client = Minecraft.getInstance();
      MiningAttack.POWDER.release(client);
      MiningAttempt.POWDER.cancel(client);
      AIM.reset();
      cache.clear();
      cacheIdx = 0;
      lastRefillMs = 0L;
      heldPos = null;
      aimAnchor = null;
      heldTicks = 0;
      inFlight.clear();
   }

   private static boolean stillValid(Minecraft mc, LocalPlayer p, BlockPos pos) {
      long now = System.currentTimeMillis();
      return inFlight.getOrDefault(pos.asLong(), 0L) <= now && canHold(mc, p, pos);
   }

   private static void refill(Minecraft mc, LocalPlayer p) {
      cache.clear();
      cacheIdx = 0;
      AddonConfig cfg = AddonConfig.INSTANCE;
      int r = (int)Math.ceil(AddonConfig.miningDistance(cfg.nukerRadius));
      BlockPos pp = p.blockPosition();
      long nowMs = System.currentTimeMillis();
      boolean losCheck = !cfg.powderMineThroughWalls;
      for (BlockPos pos : BlockPos.betweenClosed(pp.offset(-r, 0, -r), pp.offset(r, 4, r))) {
         if (inMiningRange(pos, p.getX(), p.getEyeY(), p.getZ()) && isAvailableTarget(mc, pos)
               && (!losCheck || hasMiningAim(mc, p, pos, cfg))) {
            cache.add(pos.immutable());
         }
      }
      Collections.shuffle(cache, ThreadLocalRandom.current());

      if (inFlight.size() > 4096) {
         inFlight.long2LongEntrySet().removeIf(e -> nowMs >= e.getLongValue());
      }
   }

   private static boolean hasMiningAim(Minecraft mc, LocalPlayer p, BlockPos pos, AddonConfig cfg) {
      if (cfg.powderTurnCamera && cfg.miningTargetShape == AddonConfig.MiningTargetShape.COLLISION) {
         return MiningAim.collisionAimPoint(mc, p, pos, AddonConfig.miningDistance(cfg.nukerRadius), false) != null;
      }
      return hasLineOfSight(mc, p, pos);
   }

   static boolean hasLineOfSight(Minecraft mc, LocalPlayer p, BlockPos pos) {
      return visibleMiningFace(mc, p, pos) != null;
   }

   private static BlockHitResult visibleMiningFace(Minecraft mc, LocalPlayer p, BlockPos pos) {
      Vec3 from = p.getEyePosition();
      Vec3 center = Vec3.atCenterOf(pos);
      BlockHitResult hit = miningRay(mc, p, pos, from, center);
      if (hit != null || !AddonConfig.INSTANCE.powderAutoWalk || !Region.inCrystalHollows()) {
         return hit;
      }
      Vec3 towardsEye = from.subtract(center);
      for (Direction face : Direction.values()) {
         double dot = towardsEye.x * face.getStepX() + towardsEye.y * face.getStepY() + towardsEye.z * face.getStepZ();
         BlockPos adjacent = pos.relative(face);
         if (dot <= 0.5 || mc.level.getBlockState(adjacent).isFaceSturdy(mc.level, adjacent, face.getOpposite())) {
            continue;
         }
         Vec3 sample = center.add(face.getStepX() * 0.49, face.getStepY() * 0.49, face.getStepZ() * 0.49);
         hit = miningRay(mc, p, pos, from, sample);
         if (hit != null) {
            return hit;
         }
         for (int a = -1; a <= 1; a += 2) {
            for (int b = -1; b <= 1; b += 2) {
               Vec3 offset = switch (face.getAxis()) {
                  case X -> new Vec3(0.0, a * 0.34, b * 0.34);
                  case Y -> new Vec3(a * 0.34, 0.0, b * 0.34);
                  case Z -> new Vec3(a * 0.34, b * 0.34, 0.0);
               };
               hit = miningRay(mc, p, pos, from, sample.add(offset));
               if (hit != null) {
                  return hit;
               }
            }
         }
      }
      return null;
   }

   private static BlockHitResult miningRay(Minecraft mc, LocalPlayer p, BlockPos pos, Vec3 from, Vec3 to) {
      BlockHitResult hit = mc.level.clip(new ClipContext(from, to, Block.OUTLINE, Fluid.NONE, p));
      return hit.getType() == Type.BLOCK && hit.getBlockPos().equals(pos) ? hit : null;
   }

   private static double distSq(LocalPlayer p, BlockPos pos) {
      double dx = pos.getX() + 0.5 - p.getX();
      double dy = pos.getY() + 0.5 - p.getEyeY();
      double dz = pos.getZ() + 0.5 - p.getZ();
      return dx * dx + dy * dy + dz * dz;
   }

   public static void onProtectionMessage(Component message) {
      Minecraft client = Minecraft.getInstance();
      AddonConfig cfg = AddonConfig.INSTANCE;
      if (cfg == null || !cfg.powderNuker || !cfg.powderAutoWalk || client.player == null || client.level == null
         || client.level != protectionLevel || !Region.inCrystalHollows()) {
         return;
      }

      String text = ChatFormatting.stripFormatting(message.getString());
      if (!text.contains(PROTECTION_MESSAGE)) {
         return;
      }
      BlockPos feet = client.player.blockPosition();
      BlockPos center = lastAttempt != null && System.currentTimeMillis() - lastNukeMs < 1000L
         && lastAttempt.distSqr(feet) <= 49.0 ? lastAttempt : feet;
      if (!isProtected(client.level, center)) {
         if (protectedAreas.size() >= 64) {
            protectedAreas.removeFirst();
         }
         protectedAreas.add(center);
         resetMining();
         lastAttempt = null;
      }
   }

   static boolean isProtected(ClientLevel level, BlockPos pos) {
      if (level != protectionLevel) {
         return false;
      }
      for (BlockPos center : protectedAreas) {
         int dx = center.getX() - pos.getX();
         int dz = center.getZ() - pos.getZ();
         if (Math.abs(center.getY() - pos.getY()) <= 6 && (long)dx * dx + (long)dz * dz <= PROTECTED_RADIUS * PROTECTED_RADIUS) {
            return true;
         }
      }
      return false;
   }

   static void tryDigDown(Minecraft client, BlockPos floor) {
      AddonConfig cfg = AddonConfig.INSTANCE;
      LocalPlayer player = client.player;
      long now = System.currentTimeMillis();
      if (cfg.nukesPerTick <= 0 || inFlight.getOrDefault(floor.asLong(), 0L) > now) {
         return;
      }

      BlockPos feet = player.blockPosition();
      double range = AddonConfig.miningDistance(cfg.nukerRadius);
      int radius = (int)Math.ceil(range);
      for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-radius, 0, -radius), feet.offset(radius, 4, radius))) {
         if (distSq(player, pos) <= range * range && client.level.hasChunkAt(pos) && isAvailableTarget(client, pos)
            && (cfg.powderMineThroughWalls || hasLineOfSight(client, player, pos))) {
            return;
         }
      }

      pendingDigDown = floor.immutable();
   }

   private static boolean isAvailableTarget(Minecraft mc, BlockPos pos) {
      BlockState state = mc.level.getBlockState(pos);
      return AddonConfig.INSTANCE.powderAutoWalk ? isWalkMineable(mc.level, pos, state) : isTargetBlock(state);
   }

   static boolean isHardStone(BlockState state) {
      return state.is(Blocks.STONE) || state.is(Blocks.DIORITE) || state.is(Blocks.GRANITE) || state.is(Blocks.ANDESITE);
   }

   static boolean isWalkMineable(ClientLevel level, BlockPos pos, BlockState state) {
      return isTargetBlock(state) && !isProtected(level, pos)
         && deferredWalkBlocks.getOrDefault(pos.asLong(), 0L) <= System.currentTimeMillis();
   }

   static boolean hasPendingBreak(BlockPos pos) {
      return inFlight.getOrDefault(pos.asLong(), 0L) > System.currentTimeMillis();
   }

   static void deferWalkBlock(BlockPos pos) {
      long now = System.currentTimeMillis();
      deferredWalkBlocks.long2LongEntrySet().removeIf(entry -> entry.getLongValue() <= now);
      deferredWalkBlocks.put(pos.asLong(), now + 8_000L);
   }

   static boolean inMiningRange(BlockPos pos, double eyeX, double eyeY, double eyeZ) {
      double range = AddonConfig.miningDistance(AddonConfig.INSTANCE.nukerRadius);
      return pos.distToCenterSqr(eyeX, eyeY, eyeZ) <= range * range;
   }

   static boolean isTargetBlock(BlockState s) {
      return s.is(Blocks.STONE)
         || (AddonConfig.INSTANCE.powderAutoWalk && isHardStone(s) && Region.inCrystalHollows())
         || s.is(Blocks.COAL_ORE)
         || s.is(Blocks.IRON_ORE)
         || s.is(Blocks.GOLD_ORE)
         || s.is(Blocks.DIAMOND_ORE)
         || s.is(Blocks.EMERALD_ORE)
         || s.is(Blocks.REDSTONE_ORE);
   }

   static void chestConfirmed() {
      chestsInWindow++;
   }

}
