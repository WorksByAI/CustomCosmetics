// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientUiAccess;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.Long2LongMap.Entry;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.BeforeGizmos;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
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
   static final double REACH = 6.0;
   static final double REACH_SQ = REACH * REACH;
   private static final int MAX_RADIUS = 16;
   private static final int MAX_SCAN = 12000;
   private static final int MAX_PACKETS_PER_SECOND = 20;
   private static final long ONE_SECOND_NS = 1_000_000_000L;
   private static final ArrayDeque<Long> miningPacketTimes = new ArrayDeque<>(MAX_PACKETS_PER_SECOND);
   private static final List<BlockPos> cache = new ArrayList<>();
   private static int cacheIdx = 0;
   private static long lastRefillMs = 0L;
   private static BlockPos heldPos = null;
   private static int heldTicks = 0;
   private static int sentInWindow = 0;
   private static int skippedInWindow = 0;
   private static float packetsPerSecond = 0.0F;
   private static float skipsPerSecond = 0.0F;
   private static long windowStartMs = 0L;
   private static String statsLine = null;
   private static final Long2LongOpenHashMap cooldown = new Long2LongOpenHashMap();
   private static final Long2LongOpenHashMap inFlight = new Long2LongOpenHashMap();
   private static final Long2LongOpenHashMap deferredWalkBlocks = new Long2LongOpenHashMap();
   private static final long IN_FLIGHT_MIN_MS = 1000L;
   private static final long REFILL_MIN_MS = 100L;
   private static int chestsInWindow = 0;
   private static float chestsPerSecond = 0.0F;
   private static boolean gateOpen = false;
   private static boolean gateTool = true;
   private static boolean hudGateTool = true;
   private static long lastNukeMs = 0L;
   private static int recentNukes = 0;
   private static final long MINING_WINDOW_MS = 6000L;
   private static final int MINING_MIN_PACKETS = 6;
   private static String heldName = "";
   private static final long GATE_MSG_INTERVAL_MS = 20000L;
   private static long lastGateMsgMs = 0L;
   private static final int OUTLINE_COLOR = -7350017;
   private static final long OUTLINE_HOLD_MS = 140L;
   private static final Long2LongOpenHashMap outlineUntil = new Long2LongOpenHashMap();
   private static boolean outlineErrorLogged = false;

   public static boolean miningActive() {
      return System.currentTimeMillis() - lastNukeMs > 6000L ? false : recentNukes >= 6;
   }

   public static int recentNukeCount() {
      return System.currentTimeMillis() - lastNukeMs > 6000L ? 0 : recentNukes;
   }

   public static void onTick(Minecraft mc) {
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
      PowderMouse.tick(mc, active && cfg.powderUngrabMouse);
      BlockPos digDown = pendingDigDown;
      pendingDigDown = null;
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
      if (!active || !cfg.powderOpenChest) {
         PowderChests.pause();
      }
      if (mc.player != null && mc.level != null && cfg != null) {
         LocalPlayer p = mc.player;
         if (!cfg.powderNuker) {
            resetMining();
            chestsInWindow = 0;
            sentInWindow = 0;
            skippedInWindow = 0;
            packetsPerSecond = 0.0F;
            chestsPerSecond = 0.0F;
            gateOpen = false;
            gateTool = true;
            recentNukes = 0;
            lastNukeMs = 0L;
            windowStartMs = 0L;
         } else {
            gateTool = holdingTool(p, cfg);
            syncGateHud(cfg);
            boolean chestAction = active && cfg.powderOpenChest && PowderChests.tick(mc, cfg);
            boolean defending = PowderDefense.tick(mc, active && !chestAction && cfg.powderAutoDefend);
            if (!gateTool) {
               if (gateOpen) {
                  resetMining();
                  gateOpen = false;
               }

               notifyGate(p);
               updatePacketStats(mc, cfg);
            } else {
               gateOpen = true;
               updatePacketStats(mc, cfg);
               if (!chestAction && !defending) {
                  if (digDown != null && cfg.powderAutoWalk && ClientUiAccess.screen(mc) == null && p.onGround()
                     && p.blockPosition().below().equals(digDown) && !isProtected(mc.level, digDown)
                     && isHardStone(mc.level.getBlockState(digDown))) {
                     sendStart(p, cfg, digDown, Direction.UP);
                  } else {
                     tickMining(mc, cfg);
                  }
               }
            }
         }
      }
   }

   static boolean holdingTool(LocalPlayer p, AddonConfig cfg) {
      ItemStack stack = p.getMainHandItem();
      heldName = stack.isEmpty() ? "" : stack.getHoverName().getString();
      if (!cfg.nukeRequireTool) {
         return true;
      }

      if (stack.isEmpty()) {
         return false;
      }

      String display = heldName.toLowerCase(Locale.ROOT);
      String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().toLowerCase(Locale.ROOT);

      for (String raw : cfg.nukeToolKeywords.split(",")) {
         String k = raw.trim().toLowerCase(Locale.ROOT);
         if (!k.isEmpty() && (display.contains(k) || id.contains(k))) {
            return true;
         }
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
            skipsPerSecond = skippedInWindow * 1000.0F / (float)elapsed;
            skippedInWindow = 0;
            chestsPerSecond = chestsInWindow * 1000.0F / (float)elapsed;
            chestsInWindow = 0;
            windowStartMs = now;
            statsLine = statsIfNeeded(cfg);
         }
      }
   }

   private static String buildStatsLine(AddonConfig cfg) {
      StringBuilder sb = new StringBuilder(Lang.s("§b挖矿 §f", "§bNuke §f"))
         .append(String.format(Locale.ROOT, "%.1f", packetsPerSecond))
         .append(Lang.s(" §7包/秒", " §7pkt/s"));
      if (cfg.powderOpenChest) {
         sb.append(String.format(Lang.s(" §8· §d箱 §f%.1f§7/秒", " §8· §dchest §f%.1f§7/s"), chestsPerSecond));
      }

      if (cfg.skipChancePercent > 0) {
         sb.append(Lang.s(" §8· 跳包 §f", " §8· §7skip §f"))
            .append(String.format(Locale.ROOT, "%.1f", skipsPerSecond))
            .append(Lang.s("§7/秒 §8(§f", "§7/s §8(§f"))
            .append(cfg.skipChancePercent)
            .append("%§8)");
      }

      if (!gateTool) {
         sb.insert(0, toolBadge());
      } else if (cfg.powderOpenChest && !PowderChests.canLoot(Minecraft.getInstance(), cfg)) {
         sb.append(Lang.s(" §8· §7箱 待机(未挖掘)", " §8· §7chest idle (not mining)"));
      }

      return sb.toString();
   }

   private static String toolBadge() {
      if (heldName.isEmpty()) {
         return Lang.s("§c⚠ 空手 §8· ", "§c⚠ empty hand §8· ");
      }

      String n = heldName.length() > 18 ? heldName.substring(0, 18) + "…" : heldName;
      return Lang.s("§c⚠ 手持物不符 §8· §7", "§c⚠ no mining tool §8· §7") + n + " §8· ";
   }

   private static void syncGateHud(AddonConfig cfg) {
      if (gateTool != hudGateTool) {
         hudGateTool = gateTool;
         statsLine = statsIfNeeded(cfg);
      }
   }

   private static String statsIfNeeded(AddonConfig cfg) {
      return !cfg.nukeStats && gateTool ? null : buildStatsLine(cfg);
   }

   private static void notifyGate(LocalPlayer p) {
      long now = System.currentTimeMillis();
      if (now - lastGateMsgMs >= 20000L) {
         lastGateMsgMs = now;
         String held = heldName.isEmpty() ? Lang.s("(空手)", "(empty hand)") : heldName;
         String body = Lang.s(
            "§c手持物不符 §8· §7手上是 §f" + held + " §8· §7需要 Drill / 拳套 / 镐子",
            "§cno mining tool §8· §7holding §f" + held + " §8· §7need a Drill / Gauntlet / pickaxe"
         );
         p.sendSystemMessage(Component.literal("§8[csb] §7Powder Nuker — " + body));
      }
   }

   public static String statsLine() {
      return statsLine;
   }

   public static boolean blocked() {
      return !gateTool;
   }

   private static void tickMining(Minecraft mc, AddonConfig cfg) {
      LocalPlayer p = mc.player;
      int budget = Math.min(cfg.nukesPerTick, remainingPacketBudget(System.nanoTime()));
      if (Region.inCrystalHollows()) {
         budget = Math.min(1, budget);
      }
      if (budget <= 0) {
         return;
      }
      if (!cfg.dontMineMidAir || p.onGround()) {
         int skipPct = cfg.skipChancePercent;
         if (skipPct > 0 && ThreadLocalRandom.current().nextInt(100) < skipPct) {
            skippedInWindow++;
         } else {
            long nowMs = System.currentTimeMillis();
            BlockPos front = cfg.powderAutoWalk && p.input instanceof PowderAutoWalk.ViewYaw walk
               ? walk.csb_gameplay$forwardObstruction() : null;
            if (front != null && stillValid(mc, p, front) && (!cfg.lineOfSightCheck || hasLineOfSight(mc, p, front))) {
               sendStart(mc, p, cfg, front);
            } else if (cfg.holdTargetTicks > 1) {
               tickHold(mc, p, cfg, nowMs);
            } else {
               List<BlockPos> picks = acquireBatch(mc, p, budget, cfg.randomTarget);
               if (!picks.isEmpty()) {
                  for (BlockPos pos : picks) {
                     long next = cooldown.getOrDefault(pos.asLong(), 0L);
                     if (nowMs >= next) {
                        BlockState state = mc.level.getBlockState(pos);
                        if (isTargetBlock(state)) {
                           sendStart(mc, p, cfg, pos);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static void tickHold(Minecraft mc, LocalPlayer p, AddonConfig cfg, long nowMs) {
      int hold = cfg.holdTargetTicks;
      if (heldPos != null && heldTicks < hold && canHold(mc, p, heldPos)) {
         sendStart(mc, p, cfg, heldPos);
         heldTicks++;
      } else {
         heldPos = null;
         heldTicks = 0;
         List<BlockPos> one = acquireBatch(mc, p, 1, cfg.randomTarget);
         if (!one.isEmpty()) {
            BlockPos pos = one.get(0);
            if (nowMs >= cooldown.getOrDefault(pos.asLong(), 0L)) {
               BlockState state = mc.level.getBlockState(pos);
               if (isTargetBlock(state)) {
                  heldPos = pos.immutable();
                  heldTicks = 1;
                  sendStart(mc, p, cfg, heldPos);
               }
            }
         }
      }
   }

   private static boolean canHold(Minecraft mc, LocalPlayer p, BlockPos pos) {
      if (!isAvailableTarget(mc, pos)) {
         return false;
      }

      return inMiningRange(pos, p.getX(), p.getEyeY(), p.getZ());
   }

   private static void sendStart(Minecraft mc, LocalPlayer p, AddonConfig cfg, BlockPos pos) {
      Direction face;
      if (cfg.lineOfSightCheck && cfg.powderAutoWalk && Region.inCrystalHollows()) {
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

   private static void sendStart(LocalPlayer p, AddonConfig cfg, BlockPos pos, Direction face) {
      if (remainingPacketBudget(System.nanoTime()) == 0) {
         return;
      }
      lastAttempt = pos.immutable();
      p.connection.send(new ServerboundPlayerActionPacket(Action.START_DESTROY_BLOCK, pos, face, MiningSequence.next()));
      miningPacketTimes.addLast(System.nanoTime());
      PowderRecovery.observeBreak(p, cfg, pos);
      long nowMs = System.currentTimeMillis();
      inFlight.put(pos.asLong(), nowMs + Math.max(cfg.sameBlockCooldownMs, 1000L));
      cooldown.put(pos.asLong(), nowMs + cfg.sameBlockCooldownMs);
      sentInWindow++;
      if (nowMs - lastNukeMs > 6000L) {
         recentNukes = 0;
      }

      lastNukeMs = nowMs;
      recentNukes++;
      p.swing(InteractionHand.MAIN_HAND, false);
      outlineUntil.put(pos.asLong(), nowMs + 140L);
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
      LevelRenderEvents.BEFORE_GIZMOS.register((BeforeGizmos)ctx -> renderOutline());
   }

   private static void renderOutline() {
      if (!outlineUntil.isEmpty()) {
         long now = System.currentTimeMillis();
         ObjectIterator<Entry> it = outlineUntil.long2LongEntrySet().iterator();

         while (it.hasNext()) {
            if (((Entry)it.next()).getLongValue() <= now) {
               it.remove();
            }
         }

         if (!outlineUntil.isEmpty()) {
            AddonConfig cfg = AddonConfig.INSTANCE;
            if (cfg.nukeTargetOutline) {
               Minecraft mc = Minecraft.getInstance();
               if (mc.player != null && mc.level != null) {
                  try {
                     GizmoStyle style = GizmoStyle.stroke(-7350017, 2.0F);
                     LongIterator var6 = outlineUntil.keySet().iterator();

                     while (var6.hasNext()) {
                        long key = (Long)var6.next();
                        Gizmos.cuboid(new AABB(BlockPos.of(key)).inflate(0.002), style);
                     }
                  } catch (Throwable t) {
                     outlineUntil.clear();
                     if (!outlineErrorLogged) {
                        outlineErrorLogged = true;
                        System.err.println("[csb] target outline render failed, disabled for this session: " + t);
                     }
                  }
               }
            }
         }
      }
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

   private static List<BlockPos> acquireBatch(Minecraft mc, LocalPlayer p, int maxN, boolean random) {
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
         refill(mc, p, random);
         if (cache.isEmpty()) {
            break;
         }
      }

      return out;
   }

   private static void resetMining() {
      cache.clear();
      cacheIdx = 0;
      lastRefillMs = 0L;
      heldPos = null;
      heldTicks = 0;
      cooldown.clear();
      inFlight.clear();
   }

   private static boolean stillValid(Minecraft mc, LocalPlayer p, BlockPos pos) {
      long now = System.currentTimeMillis();
      if (inFlight.getOrDefault(pos.asLong(), 0L) > now) {
         return false;
      }

      if (!isAvailableTarget(mc, pos)) {
         return false;
      }

      double dx = pos.getX() + 0.5 - p.getX();
      double dy = pos.getY() + 0.5 - p.getEyeY();
      double dz = pos.getZ() + 0.5 - p.getZ();
      return dx * dx + dy * dy + dz * dz <= 36.0;
   }

   private static void refill(Minecraft mc, LocalPlayer p, boolean random) {
      cache.clear();
      cacheIdx = 0;
      AddonConfig cfg = AddonConfig.INSTANCE;
      int r = Math.min(cfg.nukerRadius, 16);
      BlockPos pp = p.blockPosition();
      long nowMs = System.currentTimeMillis();
      long cd = cfg.sameBlockCooldownMs;
      boolean losCheck = cfg.lineOfSightCheck;
      int playerY = pp.getY();
      int scanned = 0;

      for (BlockPos pos : BlockPos.betweenClosed(pp.offset(-r, 0, -r), pp.offset(r, 4, r))) {
         if (++scanned > 12000) {
            break;
         }

         if (pos.getY() >= playerY) {
            long key = pos.asLong();
            if (cd <= 0L || nowMs >= cooldown.getOrDefault(key, 0L)) {
               if (inMiningRange(pos, p.getX(), p.getEyeY(), p.getZ())) {
                  if (isAvailableTarget(mc, pos) && (!losCheck || hasLineOfSight(mc, p, pos))) {
                     cache.add(pos.immutable());
                  }
               }
            }
         }
      }

      if (random) {
         Collections.shuffle(cache, ThreadLocalRandom.current());
      } else {
         cache.sort((a, b) -> Double.compare(distSq(p, a), distSq(p, b)));
      }

      if (cooldown.size() > 4096) {
         cooldown.long2LongEntrySet().removeIf(e -> nowMs >= e.getLongValue());
      }

      if (inFlight.size() > 4096) {
         inFlight.long2LongEntrySet().removeIf(e -> nowMs >= e.getLongValue());
      }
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
      if (cfg.nukesPerTick <= 0 || inFlight.getOrDefault(floor.asLong(), 0L) > now
         || cooldown.getOrDefault(floor.asLong(), 0L) > now) {
         return;
      }

      BlockPos feet = player.blockPosition();
      int radius = Math.clamp(cfg.nukerRadius, 1, 6);
      for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-radius, 0, -radius), feet.offset(radius, 4, radius))) {
         if (distSq(player, pos) <= REACH_SQ && client.level.hasChunkAt(pos) && isAvailableTarget(client, pos)
            && (!cfg.lineOfSightCheck || hasLineOfSight(client, player, pos))) {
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
      return pos.distToCenterSqr(eyeX, eyeY, eyeZ) <= REACH_SQ;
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

   static {
      outlineUntil.defaultReturnValue(0L);
   }
}
