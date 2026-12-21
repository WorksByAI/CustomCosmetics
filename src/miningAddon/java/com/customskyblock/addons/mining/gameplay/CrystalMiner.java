// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customskyblock.addons.mining.MiningRotation;
import com.customcosmetics.compatibility.ClientUiAccess;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap.Entry;
import it.unimi.dsi.fastutil.objects.Object2FloatOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class CrystalMiner {
   private static final int MAX_SCAN = 4096;
   private static final float MAX_APPROACH_ANGLE = 100.0F;
   private static final int MAX_ALIGN_TICKS = 20;
   private static final long RESCAN_MIN_MS = 80L;
   private static final long LAST_POS_COOLDOWN_MS = 250L;
   private static final int SOFT_CAP_TICKS = 4;
   private static final int HARD_CAP_TICKS = 60;
   private static final int SHORT_BUDGET_TICKS = 5;
   private static final long MISS_BURST_MS = 1500L;
   private static final float SLACK_CUT = -2.0F;
   private static final double STICKY_PENALTY = 0.8;
   private static final int NEAR_RADIUS = 3;
   private static final CrystalMiner.Profile NONE = new CrystalMiner.Profile(CrystalMiner.Group.NONE, "", 0, 0);
   private static final Map<String, CrystalMiner.Profile> GEM_BY_COLOR = Map.ofEntries(
      Map.entry("red", new CrystalMiner.Profile(CrystalMiner.Group.GEM, "Ruby", 2300, 138001)),
      Map.entry("orange", new CrystalMiner.Profile(CrystalMiner.Group.GEM, "Amber", 3000, 180001)),
      Map.entry("light_blue", new CrystalMiner.Profile(CrystalMiner.Group.GEM, "Sapphire", 3000, 180001)),
      Map.entry("lime", new CrystalMiner.Profile(CrystalMiner.Group.GEM, "Jade", 3000, 180001)),
      Map.entry("purple", new CrystalMiner.Profile(CrystalMiner.Group.GEM, "Amethyst", 3000, 180001)),
      Map.entry("white", new CrystalMiner.Profile(CrystalMiner.Group.GEM, "Opal", 3000, 180001)),
      Map.entry("yellow", new CrystalMiner.Profile(CrystalMiner.Group.GEM, "Topaz", 3800, 228001)),
      Map.entry("magenta", new CrystalMiner.Profile(CrystalMiner.Group.GEM, "Jasper", 4800, 288001)),
      Map.entry("black", new CrystalMiner.Profile(CrystalMiner.Group.GEM, "Onyx", 5200, 312001)),
      Map.entry("blue", new CrystalMiner.Profile(CrystalMiner.Group.GEM, "Aquamarine", 5200, 312001)),
      Map.entry("brown", new CrystalMiner.Profile(CrystalMiner.Group.GEM, "Citrine", 5200, 312001)),
      Map.entry("green", new CrystalMiner.Profile(CrystalMiner.Group.GEM, "Peridot", 5200, 312001))
   );
   private static final CrystalMiner.Profile PURE_ORE = new CrystalMiner.Profile(CrystalMiner.Group.PURE_ORE, "Pure Ore", 600, 36000);
   private static final CrystalMiner.Profile MITHRIL_500 = new CrystalMiner.Profile(CrystalMiner.Group.MITHRIL, "Mithril", 500, 30001);
   private static final CrystalMiner.Profile MITHRIL_800 = new CrystalMiner.Profile(CrystalMiner.Group.MITHRIL, "Mithril", 800, 48001);
   private static final CrystalMiner.Profile MITHRIL_1500 = new CrystalMiner.Profile(CrystalMiner.Group.MITHRIL, "Mithril", 1500, 90001);
   private static final CrystalMiner.Profile TITANIUM = new CrystalMiner.Profile(CrystalMiner.Group.TITANIUM, "Titanium", 2000, 120001);
   private static final CrystalMiner.Profile GLACITE = new CrystalMiner.Profile(CrystalMiner.Group.GLACITE, "Glacite", 6000, 360001);
   private static final CrystalMiner.Profile UMBER = new CrystalMiner.Profile(CrystalMiner.Group.UMBER, "Umber", 5600, 336001);
   private static final CrystalMiner.Profile TUNGSTEN = new CrystalMiner.Profile(CrystalMiner.Group.TUNGSTEN, "Tungsten", 5600, 336001);
   private static final CrystalMiner.Profile OBSIDIAN = new CrystalMiner.Profile(CrystalMiner.Group.OBSIDIAN, "Obsidian", 500, 30001);
   private static final Map<Block, AddonConfig.PureOre> ORE_KIND = Map.ofEntries(
      Map.entry(Blocks.COAL_BLOCK, AddonConfig.PureOre.COAL),
      Map.entry(Blocks.IRON_BLOCK, AddonConfig.PureOre.IRON),
      Map.entry(Blocks.RAW_IRON_BLOCK, AddonConfig.PureOre.IRON),
      Map.entry(Blocks.COPPER_BLOCK.weathering().unaffected(), AddonConfig.PureOre.COPPER),
      Map.entry(Blocks.RAW_COPPER_BLOCK, AddonConfig.PureOre.COPPER),
      Map.entry(Blocks.GOLD_BLOCK, AddonConfig.PureOre.GOLD),
      Map.entry(Blocks.RAW_GOLD_BLOCK, AddonConfig.PureOre.GOLD),
      Map.entry(Blocks.REDSTONE_BLOCK, AddonConfig.PureOre.REDSTONE),
      Map.entry(Blocks.EMERALD_BLOCK, AddonConfig.PureOre.EMERALD),
      Map.entry(Blocks.LAPIS_BLOCK, AddonConfig.PureOre.LAPIS),
      Map.entry(Blocks.DIAMOND_BLOCK, AddonConfig.PureOre.DIAMOND),
      Map.entry(Blocks.NETHERITE_BLOCK, AddonConfig.PureOre.NETHERITE),
      Map.entry(Blocks.QUARTZ_BLOCK, AddonConfig.PureOre.QUARTZ)
   );
   private static final Map<Block, CrystalMiner.Profile> BY_BLOCK = Map.ofEntries(
      Map.entry(Blocks.COAL_BLOCK, PURE_ORE),
      Map.entry(Blocks.IRON_BLOCK, PURE_ORE),
      Map.entry(Blocks.COPPER_BLOCK.weathering().unaffected(), PURE_ORE),
      Map.entry(Blocks.GOLD_BLOCK, PURE_ORE),
      Map.entry(Blocks.REDSTONE_BLOCK, PURE_ORE),
      Map.entry(Blocks.EMERALD_BLOCK, PURE_ORE),
      Map.entry(Blocks.LAPIS_BLOCK, PURE_ORE),
      Map.entry(Blocks.DIAMOND_BLOCK, PURE_ORE),
      Map.entry(Blocks.NETHERITE_BLOCK, PURE_ORE),
      Map.entry(Blocks.QUARTZ_BLOCK, PURE_ORE),
      Map.entry(Blocks.RAW_IRON_BLOCK, PURE_ORE),
      Map.entry(Blocks.RAW_COPPER_BLOCK, PURE_ORE),
      Map.entry(Blocks.RAW_GOLD_BLOCK, PURE_ORE),
      Map.entry(Blocks.DYED_TERRACOTTA.pick(DyeColor.CYAN), MITHRIL_500),
      Map.entry(Blocks.WOOL.pick(DyeColor.GRAY), MITHRIL_500),
      Map.entry(Blocks.PRISMARINE, MITHRIL_800),
      Map.entry(Blocks.PRISMARINE_BRICKS, MITHRIL_800),
      Map.entry(Blocks.DARK_PRISMARINE, MITHRIL_800),
      Map.entry(Blocks.WOOL.pick(DyeColor.LIGHT_BLUE), MITHRIL_1500),
      Map.entry(Blocks.POLISHED_DIORITE, TITANIUM),
      Map.entry(Blocks.PACKED_ICE, GLACITE),
      Map.entry(Blocks.TERRACOTTA, UMBER),
      Map.entry(Blocks.DYED_TERRACOTTA.pick(DyeColor.BROWN), UMBER),
      Map.entry(Blocks.RED_SANDSTONE, UMBER),
      Map.entry(Blocks.SMOOTH_RED_SANDSTONE, UMBER),
      Map.entry(Blocks.CUT_RED_SANDSTONE, UMBER),
      Map.entry(Blocks.CHISELED_RED_SANDSTONE, UMBER),
      Map.entry(Blocks.CLAY, TUNGSTEN),
      Map.entry(Blocks.COBBLESTONE, TUNGSTEN),
      Map.entry(Blocks.COBBLESTONE_SLAB, TUNGSTEN),
      Map.entry(Blocks.COBBLESTONE_STAIRS, TUNGSTEN),
      Map.entry(Blocks.COBBLESTONE_WALL, TUNGSTEN),
      Map.entry(Blocks.MOSSY_COBBLESTONE, TUNGSTEN),
      Map.entry(Blocks.MOSSY_COBBLESTONE_SLAB, TUNGSTEN),
      Map.entry(Blocks.MOSSY_COBBLESTONE_STAIRS, TUNGSTEN),
      Map.entry(Blocks.MOSSY_COBBLESTONE_WALL, TUNGSTEN),
      Map.entry(Blocks.OBSIDIAN, OBSIDIAN)
   );
   private static final Map<Block, CrystalMiner.Profile> CACHE = new HashMap<>();
   private static final Set<Block> TUNGSTEN_COBBLE = Set.of(
      Blocks.COBBLESTONE,
      Blocks.COBBLESTONE_SLAB,
      Blocks.COBBLESTONE_STAIRS,
      Blocks.COBBLESTONE_WALL,
      Blocks.MOSSY_COBBLESTONE,
      Blocks.MOSSY_COBBLESTONE_SLAB,
      Blocks.MOSSY_COBBLESTONE_STAIRS,
      Blocks.MOSSY_COBBLESTONE_WALL
   );
   private static BlockPos target = null;
   private static boolean sent = false;
   private static boolean nativeTarget;
   private static int outputTicks = 0;
   private static int targetTicks = 4;
   private static int targetGen = 0;
   private static CrystalMiner.Profile targetProf = NONE;
   private static final MiningRotation ROTATION = new MiningRotation();
   private static final MiningAim NATIVE_AIM = new MiningAim();
   private static final MiningVein METAL_VEIN = new MiningVein();
   private static final MiningPacketBudget DANGEROUS_PACKETS = new MiningPacketBudget(System::nanoTime);
   private static final int MIN_DANGEROUS_OUTLINES = 3;
   private static final LinkedHashMap<BlockPos, DangerousMiningAttempt> dangerousAttempts = new LinkedHashMap<>();
   private static final Map<BlockPos, Integer> dangerousLastStart = new HashMap<>();
   private static ClientLevel dangerousLevel;
   private static boolean dangerousRunning;
   private static int dangerousBatchStarted;
   private static boolean dangerousSingleTarget;
   private static BlockPos anchor = null;
   private static CrystalMiner.Group anchorGroup = CrystalMiner.Group.NONE;
   private static BlockPos pending = null;
   private static final Long2LongOpenHashMap recent = new Long2LongOpenHashMap();
   private static long nextRescanMs = 0L;
   private static final Long2ObjectOpenHashMap<CrystalMiner.Confirm> confirm = new Long2ObjectOpenHashMap();
   private static final int TICK_MARGIN = 1;
   private static final int SOFTCAP_EXTRA_MARGIN = 1;
   private static final int NEARBY_SEARCH_RADIUS = 3;
   private static final long CONFIRM_MS = 600L;
   private static int pendingLead = 1;
   private static boolean pendingAim = false;
   private static final Object2IntOpenHashMap<CrystalMiner.Group> extraTicks = new Object2IntOpenHashMap();
   private static final Object2IntOpenHashMap<CrystalMiner.Group> hitStreak = new Object2IntOpenHashMap();
   private static final Object2IntOpenHashMap<CrystalMiner.Group> budgetGen = new Object2IntOpenHashMap();
   private static final Object2LongOpenHashMap<CrystalMiner.Group> lastMissMs = new Object2LongOpenHashMap();
   private static final Object2FloatOpenHashMap<CrystalMiner.Group> slackEma = new Object2FloatOpenHashMap();
   private static final EnumSet<CrystalMiner.Group> slackSeen = EnumSet.noneOf(CrystalMiner.Group.class);
   private static boolean gateTool = true;
   private static float visFromYaw = 0.0F;
   private static float visFromPitch = 0.0F;
   private static float visToYaw = 0.0F;
   private static float visToPitch = 0.0F;
   private static boolean visActive = false;
   private static final float SNAP_DEG = 1.2F;
   private static final float TURN_GAIN = 0.8F;
   private static final float REVERSE_BRAKE = 0.35F;

   private static int extraCap(int baseTicks) {
      return Mth.clamp(baseTicks, 8, 48);
   }

   private static int relaxNeed(int extra) {
      if (extra >= 8) {
         return 3;
      } else {
         return extra >= 3 ? 6 : 12;
      }
   }

   private static void bumpGen(CrystalMiner.Group g) {
      if (g != CrystalMiner.Group.NONE) {
         budgetGen.put(g, budgetGen.getInt(g) + 1);
      }
   }

   private static void onMiss(CrystalMiner.Group g, int gen, int baseTicks) {
      if (g != CrystalMiner.Group.NONE) {
         if (gen == budgetGen.getInt(g)) {
            int cap = extraCap(baseTicks);
            int cur = extraTicks.getInt(g);
            if (cur >= cap) {
               hitStreak.put(g, 0);
            } else {
               long now = System.currentTimeMillis();
               long last = lastMissMs.getLong(g);
               int step = last != 0L && now - last <= 1500L ? 2 : 1;
               lastMissMs.put(g, now);
               extraTicks.put(g, Math.min(cap, cur + step));
               hitStreak.put(g, 0);
               bumpGen(g);
            }
         }
      }
   }

   private static void onHit(CrystalMiner.Group g) {
      if (g != CrystalMiner.Group.NONE) {
         int s = hitStreak.getInt(g) + 1;
         if (s >= relaxNeed(extraTicks.getInt(g))) {
            int floor = -TICK_MARGIN;
            int cur = extraTicks.getInt(g);
            if (cur > floor) {
               extraTicks.put(g, cur - 1);
               bumpGen(g);
            }

            s = 0;
         }

         hitStreak.put(g, s);
      }
   }

   private static void onEarlyBreak(Minecraft mc, AddonConfig cfg, CrystalMiner.Profile prof, int observedTicks) {
      if (prof.group() != CrystalMiner.Group.NONE) {
         if (observedTicks >= 3) {
            if (!isSoftCapped(cfg, prof)) {
               CrystalMiner.Group g = prof.group();
               long lastMiss = lastMissMs.getLong(g);
               if (lastMiss == 0L || System.currentTimeMillis() - lastMiss >= 600L) {
                  int real = Mth.clamp(observedTicks - rttTicks(mc), 1, 60);
                  float err = real - targetTicks;
                  float ema = slackSeen.contains(g) ? slackEma.getFloat(g) : err;
                  slackSeen.add(g);
                  ema += (err - ema) * 0.35F;
                  if (ema <= -2.0F) {
                     int floor = -TICK_MARGIN;
                     int cur = extraTicks.getInt(g);
                     if (cur > floor) {
                        extraTicks.put(g, cur - 1);
                        bumpGen(g);
                        hitStreak.put(g, 0);
                        ema += 2.0F;
                     } else {
                        ema = 0.0F;
                     }
                  }

                  slackEma.put(g, ema);
               }
            }
         }
      }
   }

   private static int rttTicks(Minecraft mc) {
      try {
         if (mc.getConnection() != null && mc.player != null) {
            PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
            if (info != null) {
               return Mth.clamp(Math.round(info.getLatency() / 50.0F), 0, 20);
            }
         }
      } catch (Exception var2) {
      }

      return 0;
   }

   private static void pollConfirm(Minecraft mc, AddonConfig cfg, long now) {
      if (!confirm.isEmpty()) {
         ObjectIterator<Entry<CrystalMiner.Confirm>> it = confirm.long2ObjectEntrySet().fastIterator();

         while (it.hasNext()) {
            Entry<CrystalMiner.Confirm> e = (Entry<CrystalMiner.Confirm>)it.next();
            long key = e.getLongKey();
            CrystalMiner.Confirm c = (CrystalMiner.Confirm)e.getValue();
            if (target != null && target.asLong() == key) {
               it.remove();
            } else {
               BlockState st = mc.level.getBlockState(BlockPos.of(key));
               boolean gone = !allowed(cfg, st, profileOf(st));
               if (gone) {
                  onHit(c.group());
                  it.remove();
               } else if (now >= c.deadlineMs()) {
                  onMiss(c.group(), c.gen(), c.baseTicks());
                  it.remove();
               }
            }
         }
      }
   }

   public static void onPreTick(Minecraft mc) {
      if (dangerousActive(AddonConfig.INSTANCE)) {
         stopViewSmoothing();
         return;
      }
      LocalPlayer p = mc.player;
      if (p != null && mc.level != null) {
         AddonConfig cfg = AddonConfig.INSTANCE;
         if (active() && MiningAim.available(mc) && holdingTool(p, cfg)) {
            BlockPos aim = pendingAim && pending != null ? pending : target;
            var group = aim == null ? Group.NONE : profileOf(mc.level.getBlockState(aim)).group();
            Vec3 point = null;
            if (aim != null && !paused(cfg, taskOf(group)) && needTurn(cfg, group) && cfg.maximumHeadRotationAngle() != 0) {
               double reach = taskRadius(cfg, taskOf(group));
               if (!ROTATION.turningTo(p, aim) && (aim.equals(MiningAim.crosshair(mc, p, reach))
                     || pendingAim && directTarget(mc, p, cfg, target) != null)) {
                  stopViewSmoothing();
                  return;
               }
               point = NATIVE_AIM.point(mc, p, aim, reach);
            }
            if (point != null) {
               if (visActive) {
                  visFromYaw = visToYaw;
                  visFromPitch = visToPitch;
               } else {
                  visFromYaw = p.getYRot();
                  visFromPitch = p.getXRot();
               }

               MiningAim.turn(ROTATION, p, aim, point);
               visToYaw = p.getYRot();
               visToPitch = p.getXRot();
               visActive = true;
            } else {
               stopViewSmoothing();
            }
         } else {
            stopViewSmoothing();
         }
      } else {
         stopViewSmoothing();
      }
   }

   private static boolean holdingTool(LocalPlayer player, AddonConfig cfg) {
      return !cfg.crystalRequireTool || PowderNuker.isMiningTool(player.getMainHandItem());
   }

   private static void abortTarget() {
      target = null;
      sent = false;
      outputTicks = 0;
      targetProf = NONE;
      targetGen = 0;
      pending = null;
      pendingAim = false;
      confirm.clear();
      stopViewSmoothing();
   }


   public static boolean blocked() {
      return !gateTool;
   }

   public static void onTick(Minecraft mc) {
      MiningTargetOutline.Source.CRYSTAL.beginTick(mc.level);
      LocalPlayer p = mc.player;
      AddonConfig cfg = AddonConfig.INSTANCE;
      boolean dangerous = dangerousActive(cfg);
      DangerousMiningTrace.update(mc, cfg.dangerousMiningDebug, dangerousEnabled(cfg, Task.GEM)
         || dangerousEnabled(cfg, Task.ORE) || dangerousEnabled(cfg, Task.METAL));
      if (p == null || mc.level == null) {
         reset();
      } else if (!active()) {
         gateTool = true;
         reset();
      } else if (!cancelPausedAttempts(mc, p, cfg)) {
         // Wait for packet budget before switching to ordinary mining.
         return;
      } else if (dangerous) {
         gateTool = holdingTool(p, cfg);
         tickDangerous(mc, p, cfg);
      } else {
         clearDangerousTargets();
         if (target != null && paused(cfg, taskOf(targetProf.group()))) {
            MiningAttempt.MINER.cancel(mc);
            abortTarget();
            nextRescanMs = 0L;
         }
         pollConfirm(mc, cfg, System.currentTimeMillis());
         gateTool = holdingTool(p, cfg);
         if (!gateTool) {
            abortTarget();
         } else if (ClientUiAccess.screen(mc) == null) {
            if (target != null) {
               BlockState st = mc.level.getBlockState(target);
               CrystalMiner.Profile prof = profileOf(st);
               BlockPos cur = target;
               boolean gone = !allowed(cfg, st, prof);
               boolean tooFar = !gone && !withinTaskDistance(p, cur, cfg, prof);
               int timeout = nativeTarget ? Math.max(40, targetTicks) : targetTicks;
               boolean expired = !gone && !tooFar && sent && outputTicks >= timeout;
               if (gone) {
                  if (sent) {
                     onHit(targetProf.group());
                     onEarlyBreak(mc, cfg, targetProf, outputTicks);
                  }
               } else if (!tooFar && expired && sent && prof.group() != CrystalMiner.Group.NONE) {
                  long confirmUntil = System.currentTimeMillis() + Math.max(600L, 50L * rttTicks(mc) + 200L);
                  confirm.put(cur.asLong(),new Confirm(targetProf.group(),confirmUntil,targetGen,baseBudget(cfg,targetProf)));
               }

               if (gone || tooFar || expired) {
                  if (targetProf.group() != CrystalMiner.Group.NONE) {
                     anchor = cur;
                     anchorGroup = targetProf.group();
                     recent.put(cur.asLong(), System.currentTimeMillis() + 250L);
                  }

                  target = null;
                  sent = false;
                  outputTicks = 0;
               }
            }

            if (target == null) {
               BlockPos next = directTarget(mc, p, cfg, null);
               // A newly exposed block can require less rotation than the old prediction.
               if (next == null && pending != null) {
                  var group = profileOf(mc.level.getBlockState(pending)).group();
                  if (!needTurn(cfg, group) || cfg.maximumHeadRotationAngle() == 0) next = pending;
               }
               pending = null;
               pendingAim = false;
               pendingLead = 1;
               boolean usable = false;
               if (next != null) {
                  BlockState nst = mc.level.getBlockState(next);
                  var profile = profileOf(nst);
                  usable = allowed(cfg, nst, profile) && !paused(cfg, taskOf(profile.group()))
                     && withinTaskDistance(p, next, cfg, profile)
                     && (taskOf(profile.group()) != Task.METAL || metalVeinSize(mc, cfg, next, profile.group(), null) >= minimumVein(cfg));
               }

               if (usable) {
                  target = next;
               } else {
                  long now = System.currentTimeMillis();
                  if (now < nextRescanMs) {
                     return;
                  }

                  target = pickNext(mc, p, cfg, null);
                  if (target == null) {
                     nextRescanMs = now + 80L;
                     return;
                  }
               }

               CrystalMiner.Profile prof = profileOf(mc.level.getBlockState(target));
               targetProf = prof;
               targetTicks = tickBudget(cfg, prof);
               targetGen = budgetGen.getInt(prof.group());
               sent = false;
               outputTicks = 0;
            }

            boolean turning = needTurn(cfg, targetProf.group()) && cfg.maximumHeadRotationAngle() != 0;
            boolean nativeMode = cfg.vanillaMining && !nuker(cfg, targetProf.group());
            if (sent && nativeTarget != nativeMode) {
               sent = false;
               outputTicks = 0;
            }
            if (nativeMode) {
               if (!MiningAim.available(mc)) return;
               MiningAttempt.MINER.cancel(mc);
               double reach = taskRadius(cfg, taskOf(targetProf.group()));
               if (turning && !sent) {
                  var passed = MiningAttack.MINER.crosshair();
                  if (resumeCrosshair(mc, p, cfg, passed)) {
                     target = passed.immutable();
                     targetProf = profileOf(mc.level.getBlockState(target));
                     targetTicks = tickBudget(cfg, targetProf);
                     targetGen = budgetGen.getInt(targetProf.group());
                     reach = taskRadius(cfg, taskOf(targetProf.group()));
                  }
               }
               MiningTargetOutline.Source.CRYSTAL.select(target);
               if (turning && ROTATION.turningTo(p, target) ||
                     !hits(MiningAim.hit(mc, p, target, false, reach, p.getYRot(), p.getXRot()), target)) {
                  if (!turning || MiningAim.nativeAimPoint(mc, p, target, reach) == null) abortTarget();
                  else {
                     sent = false;
                     MiningAttack.MINER.request(false, reach, swingHand(cfg, targetProf.group()));
                  }
                  return;
               }
               nativeTarget = true;
               if (target.equals(MiningAttack.MINER.crosshair())) {
                  sent = true;
                  outputTicks++;
               }
               if (turning) MiningAttack.MINER.request(true, reach, swingHand(cfg, targetProf.group()));
               else MiningAttack.MINER.requestAt(target, reach, swingHand(cfg, targetProf.group()));
               return;
            }

            MiningAttack.MINER.release(mc);
            nativeTarget = false;
            if (turning && !MiningAim.available(mc)) return;
            MiningTargetOutline.Source.CRYSTAL.select(target);
            boolean swing = swingHand(cfg, targetProf.group());
            if (!sent) {
               boolean throughWalls = !turning && throughWalls(cfg, targetProf.group());
               double reach = taskRadius(cfg, taskOf(targetProf.group()));
               var hit = nuker(cfg, targetProf.group()) ? MiningAim.targetHit(mc, p, target, reach, throughWalls)
                  : MiningAim.hit(mc, p, target, throughWalls, reach, p.getYRot(), p.getXRot());
               if (turning && (ROTATION.turningTo(p, target) || !hits(hit, target) || viewSmoothingActive()
                     && !hits(MiningAim.hit(mc, p, target, false, reach, visFromYaw, visFromPitch), target))) {
                  if (MiningAim.nativeAimPoint(mc, p, target, reach) == null) abortTarget();
                  else if (swing) AddonSwing.mining(p);
                  return;
               }
               if (!hits(hit, target)) {
                  abortTarget();
                  return;
               }
               targetTicks = tickBudget(cfg, targetProf);
               sendStart(p, hit);
               sent = true;
               outputTicks = 0;
            }

            MiningStats.useIfReady(p, target);
            outputTicks++;
            int leadCap = cfg.crystalLeadTicks;
            if (leadCap > 0 && pending == null && target != null && outputTicks >= 1) {
               BlockPos nxt = pickNext(mc, p, cfg, target);
               if (nxt != null) {
                  pending = nxt;
                  int need = MiningRotation.maximumTurnTicks();
                  pendingLead = Mth.clamp(need, 0, leadCap);
                  pendingLead = Math.min(pendingLead, Math.max(0, targetTicks - 1));
               }
            }

            pendingAim = pending != null && targetTicks - outputTicks <= pendingLead;
            if (swing) AddonSwing.mining(p);
         }
      }
   }

   private static void tickDangerous(Minecraft mc, LocalPlayer player, AddonConfig cfg) {
      if (dangerousLevel != mc.level) clearDangerousTargets();
      if (!gateTool || !MiningAim.available(mc) || !player.connection.getConnection().isConnected()) {
         dangerousAttempts.clear();
         return;
      }

      if (!dangerousRunning) {
         MiningAttack.MINER.release(mc);
         if (!MiningAttempt.MINER.cancel(mc, DANGEROUS_PACKETS)) return;
         abortTarget();
         anchor = null;
         anchorGroup = Group.NONE;
         recent.clear();
         nextRescanMs = 0L;
         dangerousRunning = true;
         dangerousLevel = mc.level;
      }

      int tick = player.tickCount;
      int confirmationTicks = Math.max(8, rttTicks(mc) + 4);
      double reach = 0;
      for (Task task : Task.values()) {
         if (dangerousEnabled(cfg, task) && !paused(cfg, task)) reach = Math.max(reach, taskRadius(cfg, task));
      }

      Vec3 eye = player.getEyePosition();
      BlockPos center = BlockPos.containing(eye);
      int radius = (int) Math.ceil(reach);
      BlockPos min = center.offset(-radius, -radius, -radius);
      BlockPos max = center.offset(radius, radius, radius);
      var outline = MiningTargetOutline.Source.CRYSTAL;
      var attempts = dangerousAttempts.reversed().entrySet().iterator();
      boolean swing = false;
      boolean sentStop = false;
      while (attempts.hasNext()) {
         var entry = attempts.next();
         var pos = entry.getKey();
         var attempt = entry.getValue();
         if (!validDangerousTarget(mc, cfg, eye, pos, attempt)) {
            attempts.remove();
            continue;
         }
         var profile = profileOf(mc.level.getBlockState(pos));
         var task = taskOf(profile.group());
         int speed = MiningStats.effectiveSpeed(cfg, task == Task.GEM, task == Task.METAL);
         int miningTicks = DangerousMiningAttempt.miningTicks(profile.blockStrength(), profile.instaSpeed(), speed);
         var action = attempt.next(tick, miningTicks, confirmationTicks);
         if (action == DangerousMiningAttempt.Action.START) {
            // Some servers only retain the latest START. Keep one break open if a batch failed to finish.
            if (!dangerousSingleTarget && dangerousBatchStarted > 1) {
               dangerousSingleTarget = true;
               DangerousMiningTrace.fallback(pos);
            }
            attempts.remove();
            continue;
         }
         outline.selectBatch(pos);
         swing |= !attempt.finishing() && swingHand(cfg, profile.group());
         if (action == DangerousMiningAttempt.Action.STOP && !sentStop
               && DANGEROUS_PACKETS.trySend(1, () ->
                  MiningAttempt.sendDangerous(player, pos, attempt.face(), Action.STOP_DESTROY_BLOCK))) {
            entry.setValue(new DangerousMiningAttempt(tick, attempt.blockId(), true, attempt.face()));
            sentStop = true;
         }
      }
      if (swing && tick % 4 == 0) DANGEROUS_PACKETS.trySend(1, () -> {
         if (AddonSwing.mining(player)) DangerousMiningTrace.swing();
      });
      dangerousLastStart.keySet().removeIf(pos -> pos.getX() < min.getX() || pos.getX() > max.getX()
         || pos.getY() < min.getY() || pos.getY() > max.getY() || pos.getZ() < min.getZ() || pos.getZ() > max.getZ());
      boolean canStart = dangerousAttempts.isEmpty();
      if (canStart) dangerousBatchStarted = 0;
      int batchLimit = cfg.dangerousMiningBatchSize();
      int startLimit = canStart ? (dangerousSingleTarget ? 1 : batchLimit) : 0;
      int outlineLimit = cfg.miningTargetOutline ? Math.max(MIN_DANGEROUS_OUTLINES, batchLimit) : 0;
      if (outlineLimit <= outline.batchSize() && (startLimit == 0 || DANGEROUS_PACKETS.remaining() == 0)) return;

      var candidates = new ArrayList<DangerousTarget>();
      for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
         if (!mc.level.hasChunkAt(pos) || dangerousAttempts.containsKey(pos)) continue;
         var state = mc.level.getBlockState(pos);
         var profile = profileOf(state);
         if (!allowed(cfg, state, profile)) continue;
         Task task = taskOf(profile.group());
         if (!dangerousEnabled(cfg, task) || paused(cfg, task)) continue;
         double range = taskRadius(cfg, task);
         double distance = distanceToBlockSquared(eye, pos);
         if (distance <= range * range) {
            candidates.add(new DangerousTarget(pos.immutable(), profile, BuiltInRegistries.BLOCK.getId(state.getBlock()),
               range, distance, dangerousLastStart.getOrDefault(pos, Integer.MIN_VALUE)));
         }
      }

      candidates.sort(Comparator.comparingInt(DangerousTarget::lastPacketTick)
         .thenComparingDouble(DangerousTarget::distance));
      var starts = new ArrayList<DangerousStart>(startLimit);
      for (var candidate : candidates) {
         if (starts.size() >= startLimit && outline.batchSize() >= outlineLimit) break;
         var group = candidate.profile().group();
         var pos = candidate.position();
         if (taskOf(group) == Task.METAL && metalVeinSize(mc, cfg, pos, group, null) < minimumVein(cfg)) continue;
         var hit = MiningAim.targetHit(mc, player, pos, candidate.range(), throughWalls(cfg, group));
         if (hit == null) continue;
         outline.selectBatch(pos);
         if (starts.size() < startLimit) starts.add(new DangerousStart(hit, candidate.blockId()));
      }
      if (starts.isEmpty()) return;

      // Reserve the whole batch together so two eligible targets never start in different ticks.
      DANGEROUS_PACKETS.trySend(starts.size(), () -> {
         for (var start : starts) {
            var pos = start.hit().getBlockPos();
            var face = start.hit().getDirection();
            MiningAttempt.sendDangerous(player, pos, face, Action.START_DESTROY_BLOCK);
            dangerousAttempts.put(pos, new DangerousMiningAttempt(tick, start.blockId(), false, face));
            dangerousLastStart.put(pos, tick);
            dangerousBatchStarted++;
         }
      });
   }

   private static boolean validDangerousTarget(Minecraft mc, AddonConfig cfg, Vec3 eye, BlockPos pos, DangerousMiningAttempt attempt) {
      if (!mc.level.hasChunkAt(pos)) return false;
      var state = mc.level.getBlockState(pos);
      if (BuiltInRegistries.BLOCK.getId(state.getBlock()) != attempt.blockId()) {
         DangerousMiningTrace.targetChanged(pos, state);
         return false;
      }
      var profile = profileOf(state);
      if (!allowed(cfg, state, profile) || !dangerousEnabled(cfg, taskOf(profile.group()))) return false;
      double reach = taskRadius(cfg, taskOf(profile.group()));
      return distanceToBlockSquared(eye, pos) <= reach * reach;
   }

   private static boolean paused(AddonConfig cfg, Task task) {
      return switch (task) {
         case DWARVEN -> cfg.dwarvenStopMiningMidAir && MiningLanding.paused(cfg.dwarvenLandingDelayTenths);
         case GEM -> cfg.gemStopMiningMidAir && MiningLanding.paused(cfg.gemLandingDelayTenths);
         case ORE -> cfg.oreStopMiningMidAir && MiningLanding.paused(cfg.oreLandingDelayTenths);
         case METAL -> cfg.metalStopMiningMidAir && MiningLanding.paused(cfg.metalLandingDelayTenths);
         case null -> false;
      };
   }

   private static boolean cancelPausedAttempts(Minecraft mc, LocalPlayer player, AddonConfig cfg) {
      if (dangerousLevel != mc.level || dangerousAttempts.isEmpty()) return true;
      var attempts = dangerousAttempts.entrySet().iterator();
      while (attempts.hasNext()) {
         var entry = attempts.next();
         var pos = entry.getKey();
         var attempt = entry.getValue();
         var state = mc.level.getBlockState(pos);
         if (BuiltInRegistries.BLOCK.getId(state.getBlock()) != attempt.blockId()
               || !paused(cfg, taskOf(profileOf(state).group()))) continue;
         if (!attempt.finishing() && !DANGEROUS_PACKETS.trySend(1, () ->
               MiningAttempt.sendDangerous(player, pos, attempt.face(), Action.ABORT_DESTROY_BLOCK))) return false;
         attempts.remove();
      }
      return true;
   }

   private static boolean dangerousActive(AddonConfig cfg) {
      for (Task task : Task.values()) {
         if (dangerousEnabled(cfg, task) && !paused(cfg, task)) return true;
      }
      return false;
   }

   private static boolean dangerousEnabled(AddonConfig cfg, Task task) {
      return switch (task) {
         case GEM -> cfg.gemMiner && cfg.gemNuker && cfg.gemDangerousMode;
         case ORE -> cfg.oreMiner && cfg.oreNuker && cfg.oreDangerousMode;
         case METAL -> cfg.metalMiner && cfg.metalNuker && cfg.metalDangerousMode;
         case DWARVEN -> false;
      };
   }

   private static void clearDangerousTargets() {
      if (!dangerousRunning) return;
      dangerousAttempts.clear();
      dangerousLastStart.clear();
      dangerousBatchStarted = 0;
      dangerousSingleTarget = false;
      dangerousLevel = null;
      dangerousRunning = false;
   }

   private static int tickBudget(AddonConfig cfg, CrystalMiner.Profile prof) {
      int base = baseBudget(cfg, prof);
      int extra = extraTicks.getInt(prof.group());
      return Mth.clamp(base + extra, 1, 60);
   }

   private static int baseBudget(AddonConfig cfg, CrystalMiner.Profile prof) {
      if (prof.group() != CrystalMiner.Group.NONE && prof.blockStrength() > 0) {
         int speed = MiningStats.effectiveSpeed(cfg, prof.group() == Group.GEM, taskOf(prof.group()) == Task.METAL);
         if (prof.instaSpeed() > 0 && speed >= prof.instaSpeed()) {
            return 1;
         }

         int raw = (int)(prof.blockStrength() * 30L / speed);
         return raw < 4 ? 4 + SOFTCAP_EXTRA_MARGIN : Mth.clamp(raw, 4, 60) + TICK_MARGIN;
      } else {
         return 4;
      }
   }

   private static boolean isSoftCapped(AddonConfig cfg, CrystalMiner.Profile prof) {
      if (prof.group() != CrystalMiner.Group.NONE && prof.blockStrength() > 0) {
         int speed = MiningStats.effectiveSpeed(cfg, prof.group() == Group.GEM, taskOf(prof.group()) == Task.METAL);
         return prof.instaSpeed() > 0 && speed >= prof.instaSpeed() ? false : prof.blockStrength() * 30L / speed < 4L;
      } else {
         return true;
      }
   }

   // While leading a packet break, look past only the current block. Never mine through it.
   private static BlockPos directTarget(Minecraft mc, LocalPlayer player, AddonConfig cfg, BlockPos breaking) {
      if (cfg.maximumHeadRotationAngle() == 0) return null;
      var eye = player.getEyePosition();
      var end = eye.add(player.getLookAngle().scale(AddonConfig.MAX_MINING_DISTANCE_TENTHS / 10.0));
      var hit = mc.level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player) {
         @Override
         public VoxelShape getBlockShape(BlockState state, BlockGetter level, BlockPos pos) {
            return pos.equals(breaking) ? Shapes.empty() : super.getBlockShape(state, level, pos);
         }
      });
      if (hit.getType() != HitResult.Type.BLOCK) return null;
      var pos = hit.getBlockPos();
      var state = mc.level.getBlockState(pos);
      var profile = profileOf(state);
      var task = taskOf(profile.group());
      if (!allowed(cfg, state, profile) || paused(cfg, task) || !needTurn(cfg, profile.group())
            || confirm.containsKey(pos.asLong()) || recent.getOrDefault(pos.asLong(), 0L) > System.currentTimeMillis()) return null;
      double reach = taskRadius(cfg, task);
      if (eye.distanceToSqr(hit.getLocation()) > reach * reach
            || task == Task.METAL && metalVeinSize(mc, cfg, pos, profile.group(), breaking) < minimumVein(cfg)) return null;
      return pos;
   }

   private static BlockPos pickNext(Minecraft mc, LocalPlayer p, AddonConfig cfg, BlockPos exclude) {
      Vec3 eye = p.getEyePosition();
      BlockPos pp = BlockPos.containing(eye);
      double rFull = 0;

      for (CrystalMiner.Task t : CrystalMiner.Task.values()) {
         if (taskEnabled(cfg, t) && !paused(cfg, t)) {
            rFull = Math.max(rFull, taskRadius(cfg, t));
         }
      }

      if (rFull <= 0) {
         return null;
      }

      float yaw = p.getYRot();
      float pitch = p.getXRot();
      Vec3 anchorCenter = anchor == null ? null : Vec3.atCenterOf(anchor);
      if (cfg.maximumHeadRotationAngle() > 0 && (cfg.dwarvenMiner && !paused(cfg, Task.DWARVEN) && needTurn(cfg, Group.MITHRIL)
               || cfg.gemMiner && !paused(cfg, Task.GEM) && needTurn(cfg, Group.GEM)
               || cfg.oreMiner && !paused(cfg, Task.ORE) && needTurn(cfg, Group.PURE_ORE)
               || cfg.metalMiner && !paused(cfg, Task.METAL) && needTurn(cfg, Group.GLACITE))) {
         return pickWithin(mc, p, cfg, exclude, pp, rFull, eye, yaw, pitch, anchorCenter,
            new MiningOrder(mc, p, exclude == null ? anchor : exclude));
      }
      double rNear = cfg.metalMiner && !paused(cfg, Task.METAL) ? rFull : Math.min(NEARBY_SEARCH_RADIUS, rFull);
      BlockPos best = pickWithin(mc, p, cfg, exclude, pp, rNear, eye, yaw, pitch, anchorCenter, null);
      if (best == null && rNear < rFull) {
         best = pickWithin(mc, p, cfg, exclude, pp, rFull, eye, yaw, pitch, anchorCenter, null);
      }

      return best;
   }

   private static BlockPos pickWithin(
      Minecraft mc, LocalPlayer p, AddonConfig cfg, BlockPos exclude, BlockPos pp, double radius, Vec3 eye, float yaw, float pitch, Vec3 anchorCenter, MiningOrder order
   ) {
      BlockPos best = null;
      double bestScore = Double.MAX_VALUE;
      int bestVein = 0;
      int r = (int)Math.ceil(radius);
      double radiusSq = radius * radius;
      long now = System.currentTimeMillis();
      BlockHitResult aimed = MiningAim.hit(mc, p, null, false, radius, yaw, pitch);
      int scanned = 0;

      for (BlockPos pos : BlockPos.betweenClosed(pp.offset(-r, -r, -r), pp.offset(r, r, r))) {
         if (++scanned > 4096) {
            break;
         }

         if (exclude == null || !pos.equals(exclude)) {
            double d2 = distSq(p, pos);
            if ((order == null ? d2 : distanceToBlockSquared(eye, pos)) <= radiusSq && !confirm.containsKey(pos.asLong()) && recent.getOrDefault(pos.asLong(), 0L) <= now) {
               BlockState st = mc.level.getBlockState(pos);
               CrystalMiner.Profile prof = profileOf(st);
               if (allowed(cfg, st, prof) && !paused(cfg, taskOf(prof.group()))) {
                  double pr = taskRadius(cfg, taskOf(prof.group()));
                  boolean turning = needTurn(cfg, prof.group()) && cfg.maximumHeadRotationAngle() != 0;
                  if ((turning ? distanceToBlockSquared(eye, pos) : d2) <= pr * pr) {
                     int vein = taskOf(prof.group()) == Task.METAL ? metalVeinSize(mc, cfg, pos, prof.group(), exclude) : 0;
                     if (vein > 0 && vein < minimumVein(cfg)) continue;
                     boolean throughWalls = (!cfg.vanillaMining || nuker(cfg, prof.group())) && throughWalls(cfg, prof.group());
                     if (turning && order != null) {
                        order.consider(pos, pr, vein);
                        continue;
                     }
                     boolean reachable = nuker(cfg, prof.group()) ? MiningAim.targetHit(mc, p, pos, pr, throughWalls) != null
                        : hits(throughWalls ? MiningAim.hit(mc, p, pos, true, pr, yaw, pitch) : aimed, pos);
                     if (reachable) {
                        double dx = pos.getX() + 0.5 - eye.x;
                        double dy = pos.getY() + 0.5 - eye.y;
                        double dz = pos.getZ() + 0.5 - eye.z;
                        float angle = angleOf(dx, dy, dz, yaw, pitch);
                        boolean shortBudget = tickBudget(cfg, prof) <= 5;
                        double angleWeight = shortBudget ? 0.3 : 0.12;
                        double score = Math.sqrt(d2) + angle * angleWeight;
                        if (anchorCenter != null) {
                           double anchorWeight = shortBudget ? 0.2 : 0.5;
                           score += anchorCenter.distanceTo(Vec3.atCenterOf(pos)) * anchorWeight;
                        }

                        if (anchorGroup != CrystalMiner.Group.NONE && prof.group() != anchorGroup) {
                           score += 0.8;
                        }

                        boolean compareVeins = vein > 0 && bestVein > 0 && vein != bestVein;
                        if (compareVeins ? vein > bestVein : score < bestScore) {
                           bestScore = score;
                           bestVein = vein;
                           best = pos.immutable();
                        }
                     }
                  }
               }
            }
         }
      }

      return order != null && order.target() != null ? order.target() : best;
   }

   private static int minimumVein(AddonConfig cfg) {
      return Math.clamp(cfg.metalMinVeinBlocks, 1, 12);
   }

   private static int metalVeinSize(Minecraft mc, AddonConfig cfg, BlockPos pos, Group group, BlockPos breaking) {
      int limit = Math.max(minimumVein(cfg), Math.clamp(1 + (MiningStats.spread() + 99) / 100, 8, MiningVein.MAX_BLOCKS));
      return METAL_VEIN.size(pos, limit, neighbor -> {
         if (neighbor.equals(breaking) || !mc.level.hasChunkAt(neighbor)) return false;
         var state = mc.level.getBlockState(neighbor);
         var profile = profileOf(state);
         return profile.group() == group && allowed(cfg, state, profile);
      });
   }

   static boolean nativeMiningActive(AddonConfig cfg) {
      Task task = taskOf(targetProf.group());
      return target != null && task != null && taskEnabled(cfg, task) && !paused(cfg, task)
         && !nuker(cfg, targetProf.group()) && !dangerousActive(cfg);
   }

   private static boolean resumeCrosshair(Minecraft client, LocalPlayer player, AddonConfig cfg, BlockPos pos) {
      if (pos == null || pos.equals(target) || MiningProgress.priority(client.level, pos) == 0) return false;
      var state = client.level.getBlockState(pos);
      var profile = profileOf(state);
      return allowed(cfg, state, profile) && !paused(cfg, taskOf(profile.group())) && needTurn(cfg, profile.group()) && withinTaskDistance(player, pos, cfg, profile)
         && (taskOf(profile.group()) != Task.METAL || metalVeinSize(client, cfg, pos, profile.group(), null) >= minimumVein(cfg))
         && MiningAim.nativeAimPoint(client, player, pos, taskRadius(cfg, taskOf(profile.group()))) != null;
   }

   private static boolean hits(BlockHitResult hit, BlockPos target) {
      return hit != null && hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(target);
   }

   private static void sendStart(LocalPlayer player, BlockHitResult hit) {
      MiningAttempt.MINER.start(player, hit.getBlockPos(), hit.getDirection());
   }

   public static boolean viewSmoothingActive() {
      return visActive && active();
   }

   public static float smoothYaw(float fallback, float partialTick) {
      if (!viewSmoothingActive()) {
         return fallback;
      }

      float d = Mth.wrapDegrees(visToYaw - visFromYaw);
      return Math.abs(d) < 0.02F ? fallback : Mth.wrapDegrees(visFromYaw + d * ROTATION.frameFraction(partialTick));
   }

   public static float smoothPitch(float fallback, float partialTick) {
      if (!viewSmoothingActive()) {
         return fallback;
      }

      float d = visToPitch - visFromPitch;
      return Math.abs(d) < 0.02F ? fallback : visFromPitch + d * ROTATION.frameFraction(partialTick);
   }

   private static void stopViewSmoothing() {
      NATIVE_AIM.reset();
      visActive = false;
      ROTATION.reset();
   }

   private static float angleOf(double dx, double dy, double dz, float yaw, float pitch) {
      double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
      if (len < 1.0E-6) {
         return 0.0F;
      }

      double yawRad = Math.toRadians(yaw);
      double pitchRad = Math.toRadians(pitch);
      double lookX = -Math.sin(yawRad) * Math.cos(pitchRad);
      double lookY = -Math.sin(pitchRad);
      double lookZ = Math.cos(yawRad) * Math.cos(pitchRad);
      double dot = (dx * lookX + dy * lookY + dz * lookZ) / len;
      return (float)Math.toDegrees(Math.acos(Mth.clamp(dot, -1.0, 1.0)));
   }

   private static double distanceToBlockSquared(Vec3 eye, BlockPos pos) {
      double dx = Math.max(0.0, Math.abs(eye.x - pos.getX() - 0.5) - 0.5);
      double dy = Math.max(0.0, Math.abs(eye.y - pos.getY() - 0.5) - 0.5);
      double dz = Math.max(0.0, Math.abs(eye.z - pos.getZ() - 0.5) - 0.5);
      return dx * dx + dy * dy + dz * dz;
   }

   private static double distSq(LocalPlayer p, BlockPos pos) {
      double dx = pos.getX() + 0.5 - p.getX();
      double dy = pos.getY() + 0.5 - p.getEyeY();
      double dz = pos.getZ() + 0.5 - p.getZ();
      return dx * dx + dy * dy + dz * dz;
   }

   private static CrystalMiner.Task taskOf(CrystalMiner.Group g) {
      return switch (g) {
         case GEM -> CrystalMiner.Task.GEM;
         case PURE_ORE, OBSIDIAN -> CrystalMiner.Task.ORE;
         case MITHRIL, TITANIUM -> CrystalMiner.Task.DWARVEN;
         case GLACITE, UMBER, TUNGSTEN -> CrystalMiner.Task.METAL;
         default -> null;
      };
   }

   public static boolean taskEnabled(AddonConfig cfg, CrystalMiner.Task t) {
      return switch (t) {
         case DWARVEN -> cfg.dwarvenMiner;
         case GEM -> cfg.gemMiner;
         case ORE -> cfg.oreMiner;
         case METAL -> cfg.metalMiner;
      };
   }

   private static boolean swingHand(AddonConfig cfg, Group group) {
      return switch (taskOf(group)) {
         case DWARVEN -> cfg.dwarvenSwingHand;
         case GEM -> cfg.gemSwingHand;
         case ORE -> cfg.oreSwingHand;
         case METAL -> cfg.metalSwingHand;
      };
   }

   private static boolean withinTaskDistance(LocalPlayer player, BlockPos pos, AddonConfig config, Profile profile) {
      double range = taskRadius(config, taskOf(profile.group()));
      double distance = needTurn(config, profile.group()) && config.maximumHeadRotationAngle() != 0
         ? distanceToBlockSquared(player.getEyePosition(), pos) : distSq(player, pos);
      return distance <= range * range;
   }

   public static double taskRadius(AddonConfig cfg, CrystalMiner.Task t) {
      double r = switch (t) {
         case DWARVEN -> cfg.dwarvenMinerRadius;
         case GEM -> cfg.gemMinerRadius;
         case ORE -> cfg.oreMinerRadius;
         case METAL -> cfg.metalMinerRadius;
      };
      return AddonConfig.miningDistance(r);
   }

   public static boolean active() {
      AddonConfig cfg = AddonConfig.INSTANCE;
      return cfg.dwarvenMiner || cfg.gemMiner || cfg.oreMiner || cfg.metalMiner;
   }

   private static boolean allowed(AddonConfig cfg, BlockState st, CrystalMiner.Profile prof) {
      CrystalMiner.Group g = prof.group();
      CrystalMiner.Task t = taskOf(g);
      if (t != null && taskEnabled(cfg, t)) {
         return switch (g) {
            case PURE_ORE -> {
               AddonConfig.PureOre want = cfg.crystalPureOre;
               yield want == null || want == AddonConfig.PureOre.OFF ? false : (want == AddonConfig.PureOre.ALL ? true : ORE_KIND.get(st.getBlock()) == want);
            }
            default -> true;
            case GLACITE -> cfg.metalGlacite;
            case UMBER -> cfg.metalUmber;
            case TUNGSTEN -> TUNGSTEN_COBBLE.contains(st.getBlock()) ? cfg.metalTungstenCobble : cfg.metalTungsten;
            case OBSIDIAN -> cfg.crystalObsidian;
         };
      } else {
         return false;
      }
   }

   private static boolean needTurn(AddonConfig cfg, CrystalMiner.Group group) {
      if (nuker(cfg, group)) return false;
      return switch (group) {
         case PURE_ORE, OBSIDIAN -> cfg.oreTurnCamera;
         case MITHRIL, TITANIUM -> cfg.dwarvenTurnCamera;
         case GEM -> cfg.gemTurnCamera;
         case GLACITE, UMBER, TUNGSTEN -> cfg.metalTurnCamera;
         case NONE -> false;
      };
   }

   private static boolean nuker(AddonConfig cfg, CrystalMiner.Group group) {
      return switch (group) {
         case PURE_ORE, OBSIDIAN -> cfg.oreNuker;
         case MITHRIL, TITANIUM -> cfg.dwarvenNuker;
         case GEM -> cfg.gemNuker;
         case GLACITE, UMBER, TUNGSTEN -> cfg.metalNuker;
         case NONE -> false;
      };
   }

   private static boolean throughWalls(AddonConfig cfg, CrystalMiner.Group group) {
      return switch (group) {
         case PURE_ORE, OBSIDIAN -> cfg.oreMineThroughWalls;
         case MITHRIL, TITANIUM -> cfg.dwarvenMineThroughWalls;
         case GEM -> cfg.gemMineThroughWalls;
         case GLACITE, UMBER, TUNGSTEN -> cfg.metalMineThroughWalls;
         case NONE -> false;
      };
   }

   private static CrystalMiner.Profile profileOf(BlockState s) {
      Block b = s.getBlock();
      CrystalMiner.Profile cached = CACHE.get(b);
      if (cached != null) {
         return cached;
      }

      CrystalMiner.Profile p = resolve(b);
      CACHE.put(b, p);
      return p;
   }

   private static CrystalMiner.Profile resolve(Block b) {
      if (b == Blocks.AIR) {
         return NONE;
      }

      CrystalMiner.Profile direct = BY_BLOCK.get(b);
      if (direct != null) {
         return direct;
      }

      String path = BuiltInRegistries.BLOCK.getKey(b).getPath();
      int cut = path.indexOf("_stained_glass");
      if (cut > 0) {
         CrystalMiner.Profile gem = GEM_BY_COLOR.get(path.substring(0, cut));
         if (gem != null) {
            return gem;
         }
      }

      return NONE;
   }

   public static void xrayTargets(Set<Block> special, Set<Block> metal) {
      for (java.util.Map.Entry<Block, CrystalMiner.Profile> e : BY_BLOCK.entrySet()) {
         switch (e.getValue().group()) {
            case NONE:
               break;
            case UMBER:
            case TUNGSTEN:
               metal.add(e.getKey());
               break;
            default:
               special.add(e.getKey());
         }
      }

      for (Block b : BuiltInRegistries.BLOCK) {
         String path = BuiltInRegistries.BLOCK.getKey(b).getPath();
         if (path.indexOf("_stained_glass") > 0 && GEM_BY_COLOR.containsKey(path.substring(0, path.indexOf("_stained_glass")))) {
            special.add(b);
         }
      }
   }

   public static String describe(BlockState st) {
      CrystalMiner.Profile p = profileOf(st);
      if (p.group() == CrystalMiner.Group.NONE) {
         return "not a target";
      }

      CrystalMiner.Task t = taskOf(p.group());
      return t == null
         ? p.name() + " BS" + p.blockStrength()
         : p.name()
            + " BS"
            + p.blockStrength()
            + " §8["
            + t.name()
            + (taskEnabled(AddonConfig.INSTANCE, t) ? " §aON" : " §cOFF")
            + "§8 "
            + "r"
            + taskRadius(AddonConfig.INSTANCE, t)
            + "]";
   }

   public static String tuningReport() {
      StringBuilder sb = new StringBuilder("§7budget");
      if (target != null) {
         sb.append(" §f").append(targetTicks).append("t");
      }

      sb.append(" §8|");
      boolean any = false;

      for (CrystalMiner.Group g : CrystalMiner.Group.values()) {
         if (g != CrystalMiner.Group.NONE) {
            int ex = extraTicks.getInt(g);
            boolean seen = slackSeen.contains(g);
            if (ex != 0 || seen) {
               any = true;
               sb.append(" §8[").append(g.name());
               if (ex != 0) {
                  sb.append(ex > 0 ? " §a+" + ex + "t" : " §a" + ex + "t");
               }

               if (seen) {
                  sb.append(String.format(" §7%.1f", slackEma.getFloat(g)));
               }

               sb.append("§8]");
            }
         }
      }

      if (!any) {
         sb.append(" §8(no data yet)");
      }

      return sb.toString();
   }

   static void reset() {
      Minecraft client = Minecraft.getInstance();
      MiningAttack.MINER.release(client);
      MiningAttempt.MINER.cancel(client);
      clearDangerousTargets();
      target = null;
      sent = false;
      outputTicks = 0;
      targetTicks = 4;
      targetGen = 0;
      targetProf = NONE;
      anchor = null;
      anchorGroup = CrystalMiner.Group.NONE;
      pending = null;
      pendingAim = false;
      pendingLead = 1;
      recent.clear();
      confirm.clear();
      nextRescanMs = 0L;
      extraTicks.clear();
      hitStreak.clear();
      budgetGen.clear();
      lastMissMs.clear();
      slackEma.clear();
      slackSeen.clear();
      stopViewSmoothing();
   }

   static {
      extraTicks.defaultReturnValue(0);
      hitStreak.defaultReturnValue(0);
      budgetGen.defaultReturnValue(0);
      lastMissMs.defaultReturnValue(0L);
      slackEma.defaultReturnValue(0.0F);
   }

   private record Confirm(CrystalMiner.Group group, long deadlineMs, int gen, int baseTicks) {
   }

   private record DangerousTarget(BlockPos position, Profile profile, int blockId, double range, double distance, int lastPacketTick) {
   }

   private record DangerousStart(BlockHitResult hit, int blockId) {
   }

   private enum Group {
      NONE,
      GEM,
      PURE_ORE,
      MITHRIL,
      TITANIUM,
      GLACITE,
      UMBER,
      TUNGSTEN,
      OBSIDIAN;
   }

   private record Profile(CrystalMiner.Group group, String name, int blockStrength, int instaSpeed) {
   }

   public enum Task {
      DWARVEN,
      GEM,
      ORE,
      METAL;
   }
}
