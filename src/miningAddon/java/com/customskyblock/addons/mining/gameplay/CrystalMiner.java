// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientUiAccess;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap.Entry;
import it.unimi.dsi.fastutil.objects.Object2FloatOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class CrystalMiner {
   private static final double REACH = 5.5;
   private static final double REACH_SQ = 30.25;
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
   private static int outputTicks = 0;
   private static int targetTicks = 4;
   private static int targetGen = 0;
   private static CrystalMiner.Profile targetProf = NONE;
   private static float targetTurnSpeed = 25.0F;
   private static boolean targetTurn = true;
   private static int alignTicks = 0;
   private static BlockPos anchor = null;
   private static CrystalMiner.Group anchorGroup = CrystalMiner.Group.NONE;
   private static BlockPos pending = null;
   private static boolean pendingTurn = true;
   private static float pendingTurnSpeed = 25.0F;
   private static final Long2LongOpenHashMap recent = new Long2LongOpenHashMap();
   private static long nextRescanMs = 0L;
   private static final Long2ObjectOpenHashMap<CrystalMiner.Confirm> confirm = new Long2ObjectOpenHashMap();
   private static final long CONFIRM_MS = 600L;
   private static int blocksInWindow = 0;
   private static int missInWindow = 0;
   private static int idleTicks = 0;
   private static int waitTicks = 0;
   private static int activeTicks = 0;
   private static String statsLine = null;
   private static float blocksPerSecond = 0.0F;
   private static float missPercent = 0.0F;
   private static long windowStartMs = 0L;
   private static int pendingLead = 1;
   private static boolean pendingAim = false;
   private static final Object2IntOpenHashMap<CrystalMiner.Group> extraTicks = new Object2IntOpenHashMap();
   private static final Object2IntOpenHashMap<CrystalMiner.Group> hitStreak = new Object2IntOpenHashMap();
   private static final Object2IntOpenHashMap<CrystalMiner.Group> budgetGen = new Object2IntOpenHashMap();
   private static final Object2LongOpenHashMap<CrystalMiner.Group> lastMissMs = new Object2LongOpenHashMap();
   private static final Object2FloatOpenHashMap<CrystalMiner.Group> slackEma = new Object2FloatOpenHashMap();
   private static final EnumSet<CrystalMiner.Group> slackSeen = EnumSet.noneOf(CrystalMiner.Group.class);
   private static boolean gateTool = true;
   private static String heldName = "";
   private static final long GATE_MSG_INTERVAL_MS = 20000L;
   private static long lastGateMsgMs = 0L;
   private static float visFromYaw = 0.0F;
   private static float visFromPitch = 0.0F;
   private static float visToYaw = 0.0F;
   private static float visToPitch = 0.0F;
   private static boolean visActive = false;
   private static float tickYawStep = 0.0F;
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

   private static void onMiss(AddonConfig cfg, CrystalMiner.Group g, int gen, int baseTicks) {
      if (cfg.crystalAutoTune && g != CrystalMiner.Group.NONE) {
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

   private static void onHit(AddonConfig cfg, CrystalMiner.Group g) {
      if (cfg.crystalAutoTune && g != CrystalMiner.Group.NONE) {
         int s = hitStreak.getInt(g) + 1;
         if (s >= relaxNeed(extraTicks.getInt(g))) {
            int floor = -Math.max(0, cfg.crystalTickMargin);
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
      if (cfg.crystalAutoTune && prof.group() != CrystalMiner.Group.NONE) {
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
                     int floor = -Math.max(0, cfg.crystalTickMargin);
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
                  blocksInWindow++;
                  onHit(cfg, c.group());
                  it.remove();
               } else if (now >= c.deadlineMs()) {
                  missInWindow++;
                  onMiss(cfg, c.group(), c.gen(), c.baseTicks());
                  it.remove();
               }
            }
         }
      }
   }

   public static void onPreTick(Minecraft mc) {
      LocalPlayer p = mc.player;
      if (p != null && mc.level != null) {
         AddonConfig cfg = AddonConfig.INSTANCE;
         if (active() && ClientUiAccess.screen(mc) == null) {
            BlockPos aim = pendingAim && pending != null ? pending : target;
            boolean turn = pendingAim && pending != null ? pendingTurn : targetTurn;
            if (aim != null && turn) {
               if (visActive) {
                  visFromYaw = visToYaw;
                  visFromPitch = visToPitch;
               } else {
                  visFromYaw = p.getYRot();
                  visFromPitch = p.getXRot();
               }

               float step = pendingAim ? pendingTurnSpeed : targetTurnSpeed;
               float gain = pendingAim ? 1.0F / Math.max(1, targetTicks - outputTicks) : 0.8F;
               turnToward(p, aim, step, gain);
               visToYaw = p.getYRot();
               visToPitch = p.getXRot();
               visActive = true;
               tickYawStep = Mth.wrapDegrees(visToYaw - visFromYaw);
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

   private static boolean holdingTool(LocalPlayer p, AddonConfig cfg) {
      ItemStack stack = p.getMainHandItem();
      heldName = stack.isEmpty() ? "" : stack.getHoverName().getString();
      if (!cfg.crystalRequireTool) {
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

   private static void abortTarget() {
      target = null;
      sent = false;
      outputTicks = 0;
      alignTicks = 0;
      targetProf = NONE;
      targetGen = 0;
      pending = null;
      pendingAim = false;
      confirm.clear();
      stopViewSmoothing();
   }

   private static void notifyGate(LocalPlayer p) {
      long now = System.currentTimeMillis();
      if (now - lastGateMsgMs >= 20000L) {
         lastGateMsgMs = now;
         String held = heldName.isEmpty() ? Lang.s("(空手)", "(empty hand)") : heldName;
         p.sendSystemMessage(
            Component.literal(
               "§8[csb] §7矿工 — "
                  + Lang.s(
                     "§c手持物不符 §8· §7手上是 §f" + held + " §8· §7需要 Drill / 拳套 / 镐子",
                     "§cno mining tool §8· §7holding §f" + held + " §8· §7need a Drill / Gauntlet / pickaxe"
                  )
            )
         );
      }
   }

   public static boolean blocked() {
      return !gateTool;
   }

   private static String gateLine() {
      if (!AddonConfig.INSTANCE.crystalRequireTool) {
         return null;
      }

      String held = heldName.isEmpty() ? Lang.s("空手", "empty hand") : heldName;
      return Lang.s("§c⚠ 手持物不符 §8· §7", "§c⚠ no mining tool §8· §7") + held + " §8· §7" + Lang.s("不挖", "idle");
   }

   public static void onTick(Minecraft mc) {
      LocalPlayer p = mc.player;
      AddonConfig cfg = AddonConfig.INSTANCE;
      if (p == null || mc.level == null) {
         reset();
      } else if (!active()) {
         gateTool = true;
         heldName = "";
         reset();
      } else {
         updateStats(mc, System.currentTimeMillis());
         pollConfirm(mc, cfg, System.currentTimeMillis());
         gateTool = holdingTool(p, cfg);
         if (!gateTool) {
            abortTarget();
            statsLine = gateLine();
            notifyGate(p);
         } else if (ClientUiAccess.screen(mc) == null) {
            if (target != null) {
               BlockState st = mc.level.getBlockState(target);
               CrystalMiner.Profile prof = profileOf(st);
               BlockPos cur = target;
               boolean gone = !allowed(cfg, st, prof);
               boolean tooFar = !gone && distSq(p, cur) > 30.25;
               boolean expired = !gone && !tooFar && sent && outputTicks >= targetTicks;
               if (gone) {
                  if (sent) {
                     blocksInWindow++;
                     onHit(cfg, targetProf.group());
                     onEarlyBreak(mc, cfg, targetProf, outputTicks);
                  }
               } else if (!tooFar && expired && sent && prof.group() != CrystalMiner.Group.NONE) {
                  confirm.put(
                     cur.asLong(), new CrystalMiner.Confirm(targetProf.group(), System.currentTimeMillis() + 600L, targetGen, baseBudget(cfg, targetProf))
                  );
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
                  alignTicks = 0;
               }
            }

            if (target == null) {
               BlockPos next = pending;
               pending = null;
               pendingTurn = true;
               pendingAim = false;
               pendingLead = 1;
               boolean usable = false;
               if (next != null) {
                  BlockState nst = mc.level.getBlockState(next);
                  usable = allowed(cfg, nst, profileOf(nst)) && distSq(p, next) <= 30.25;
               }

               if (usable) {
                  target = next;
               } else {
                  long now = System.currentTimeMillis();
                  if (now < nextRescanMs) {
                     idleTicks++;
                     return;
                  }

                  target = pickNext(mc, p, cfg, null);
                  if (target == null) {
                     nextRescanMs = now + 80L;
                     idleTicks++;
                     return;
                  }
               }

               CrystalMiner.Profile prof = profileOf(mc.level.getBlockState(target));
               targetProf = prof;
               targetTicks = tickBudget(cfg, prof);
               targetGen = budgetGen.getInt(prof.group());
               targetTurnSpeed = turnSpeedFor(cfg, targetTicks);
               targetTurn = needTurn(cfg, prof.group());
               sent = false;
               outputTicks = 0;
               alignTicks = 0;
            }

            if (!sent) {
               if (targetTurn && angleTo(p, target) > cfg.crystalAimTolerance) {
                  if (++alignTicks > 20) {
                     target = null;
                  }

                  p.swing(InteractionHand.MAIN_HAND);
                  waitTicks++;
                  return;
               }

               sendStart(p, target);
               sent = true;
               outputTicks = 0;
            }

            activeTicks++;
            outputTicks++;
            int leadCap = cfg.crystalLeadTicks;
            if (leadCap > 0 && pending == null && target != null && outputTicks >= 1) {
               BlockPos nxt = pickNext(mc, p, cfg, target);
               if (nxt != null) {
                  CrystalMiner.Profile np = profileOf(mc.level.getBlockState(nxt));
                  pending = nxt;
                  pendingTurn = needTurn(cfg, np.group());
                  pendingTurnSpeed = turnSpeedFor(cfg, tickBudget(cfg, np));
                  float deg = angleTo(p, nxt);
                  int need = (int)Math.ceil(deg / Math.max(1.0F, pendingTurnSpeed)) + 1;
                  pendingLead = Mth.clamp(need, 0, leadCap);
                  pendingLead = Math.min(pendingLead, Math.max(0, targetTicks - 1));
               }
            }

            pendingAim = pending != null && targetTicks - outputTicks <= pendingLead;
            p.swing(InteractionHand.MAIN_HAND);
         }
      }
   }

   private static int tickBudget(AddonConfig cfg, CrystalMiner.Profile prof) {
      int base = baseBudget(cfg, prof);
      int extra = cfg.crystalAutoTune ? extraTicks.getInt(prof.group()) : 0;
      return Mth.clamp(base + extra, 1, 60);
   }

   private static int baseBudget(AddonConfig cfg, CrystalMiner.Profile prof) {
      if (prof.group() != CrystalMiner.Group.NONE && prof.blockStrength() > 0) {
         int speed = Math.max(1, cfg.crystalMiningSpeed);
         if (prof.instaSpeed() > 0 && speed >= prof.instaSpeed()) {
            return 1;
         }

         int raw = (int)(prof.blockStrength() * 30L / speed);
         return raw < 4 ? 4 + Math.max(0, cfg.crystalSoftCapMargin) : Mth.clamp(raw, 4, 60) + Math.max(0, cfg.crystalTickMargin);
      } else {
         return 4;
      }
   }

   private static boolean isSoftCapped(AddonConfig cfg, CrystalMiner.Profile prof) {
      if (prof.group() != CrystalMiner.Group.NONE && prof.blockStrength() > 0) {
         int speed = Math.max(1, cfg.crystalMiningSpeed);
         return prof.instaSpeed() > 0 && speed >= prof.instaSpeed() ? false : prof.blockStrength() * 30L / speed < 4L;
      } else {
         return true;
      }
   }

   private static float turnSpeedFor(AddonConfig cfg, int ticks) {
      float base = Math.max(5, cfg.crystalTurnSpeed);
      return ticks > 5 ? base : Math.min(90.0F, base * 1.7F);
   }

   private static BlockPos pickNext(Minecraft mc, LocalPlayer p, AddonConfig cfg, BlockPos exclude) {
      BlockPos pp = p.blockPosition();
      int rFull = 0;

      for (CrystalMiner.Task t : CrystalMiner.Task.values()) {
         if (taskEnabled(cfg, t)) {
            rFull = Math.max(rFull, taskRadius(cfg, t));
         }
      }

      if (rFull <= 0) {
         return null;
      }

      Vec3 eye = p.getEyePosition();
      float yaw = p.getYRot();
      float pitch = p.getXRot();
      Vec3 anchorCenter = anchor == null ? null : Vec3.atCenterOf(anchor);
      int rNear = cfg.crystalNeighborFirst ? Math.min(3, rFull) : rFull;
      BlockPos best = pickWithin(mc, p, cfg, exclude, pp, rNear, eye, yaw, pitch, anchorCenter);
      if (best == null && rNear < rFull) {
         best = pickWithin(mc, p, cfg, exclude, pp, rFull, eye, yaw, pitch, anchorCenter);
      }

      return best;
   }

   private static BlockPos pickWithin(
      Minecraft mc, LocalPlayer p, AddonConfig cfg, BlockPos exclude, BlockPos pp, int r, Vec3 eye, float yaw, float pitch, Vec3 anchorCenter
   ) {
      BlockPos best = null;
      double bestScore = Double.MAX_VALUE;
      int scanned = 0;

      for (BlockPos pos : BlockPos.betweenClosed(pp.offset(-r, -r, -r), pp.offset(r, r, r))) {
         if (++scanned > 4096) {
            break;
         }

         if (exclude == null || !pos.equals(exclude)) {
            double d2 = distSq(p, pos);
            if (!(d2 > 30.25) && recent.getOrDefault(pos.asLong(), 0L) <= System.currentTimeMillis()) {
               BlockState st = mc.level.getBlockState(pos);
               CrystalMiner.Profile prof = profileOf(st);
               if (allowed(cfg, st, prof)) {
                  int pr = taskRadius(cfg, taskOf(prof.group()));
                  if (!(d2 > (double)pr * pr)) {
                     double dx = pos.getX() + 0.5 - eye.x;
                     double dy = pos.getY() + 0.5 - eye.y;
                     double dz = pos.getZ() + 0.5 - eye.z;
                     float angle = angleOf(dx, dy, dz, yaw, pitch);
                     if (!(angle > 100.0F) && canSee(mc, p, pos)) {
                        boolean shortBudget = tickBudget(cfg, prof) <= 5;
                        double angleWeight = shortBudget ? 0.3 : 0.12;
                        double score = Math.sqrt(d2) + angle * angleWeight;
                        if (cfg.crystalStayInCluster && anchorCenter != null) {
                           double anchorWeight = shortBudget ? 0.2 : 0.5;
                           score += anchorCenter.distanceTo(Vec3.atCenterOf(pos)) * anchorWeight;
                        }

                        if (cfg.crystalStickyType && anchorGroup != CrystalMiner.Group.NONE && prof.group() != anchorGroup) {
                           score += 0.8;
                        }

                        if (score < bestScore) {
                           bestScore = score;
                           best = pos.immutable();
                        }
                     }
                  }
               }
            }
         }
      }

      return best;
   }

   private static boolean canSee(Minecraft mc, LocalPlayer p, BlockPos pos) {
      BlockHitResult hit = mc.level
         .clip(new ClipContext(p.getEyePosition(), Vec3.atCenterOf(pos), net.minecraft.world.level.ClipContext.Block.OUTLINE, Fluid.NONE, p));
      return hit.getBlockPos().equals(pos);
   }

   private static void sendStart(LocalPlayer p, BlockPos pos) {
      p.connection.send(new ServerboundPlayerActionPacket(Action.START_DESTROY_BLOCK, pos, pickNearestFace(p, pos), MiningSequence.next()));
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

   private static void turnToward(LocalPlayer p, BlockPos pos, float maxStep, float gain) {
      Vec3 eye = p.getEyePosition();
      double dx = pos.getX() + 0.5 - eye.x;
      double dy = pos.getY() + 0.5 - eye.y;
      double dz = pos.getZ() + 0.5 - eye.z;
      double horiz = Math.sqrt(dx * dx + dz * dz);
      float wantYaw = (float)(Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
      float wantPitch = (float)(-(Mth.atan2(dy, horiz) * (180.0 / Math.PI)));
      float dYaw = Mth.wrapDegrees(wantYaw - p.getYRot());
      float dPitch = wantPitch - p.getXRot();
      if (Math.max(Math.abs(dYaw), Math.abs(dPitch)) <= 1.2F) {
         p.setYRot(Mth.wrapDegrees(p.getYRot() + dYaw));
         p.setXRot(Mth.clamp(p.getXRot() + dPitch, -90.0F, 90.0F));
         tickYawStep = dYaw;
      } else {
         float k = Math.min(1.0F, Math.max(0.15F, gain));
         float stepYaw = Mth.clamp(dYaw * k, -maxStep, maxStep);
         float stepPitch = Mth.clamp(dPitch * k, -maxStep, maxStep);
         if (tickYawStep != 0.0F && stepYaw != 0.0F && Math.signum(stepYaw) != Math.signum(tickYawStep) && Math.abs(stepYaw) < maxStep * 0.9F) {
            stepYaw *= 0.35F;
            stepPitch *= 0.35F;
         }

         p.setYRot(Mth.wrapDegrees(p.getYRot() + stepYaw));
         p.setXRot(Mth.clamp(p.getXRot() + stepPitch, -90.0F, 90.0F));
      }
   }

   public static boolean viewSmoothingActive() {
      return visActive && active() && AddonConfig.INSTANCE.crystalViewSmooth;
   }

   public static float smoothYaw(float fallback, float partialTick) {
      if (!viewSmoothingActive()) {
         return fallback;
      }

      float d = Mth.wrapDegrees(visToYaw - visFromYaw);
      return Math.abs(d) < 0.02F ? fallback : Mth.wrapDegrees(visFromYaw + d * Mth.clamp(partialTick, 0.0F, 1.0F));
   }

   public static float smoothPitch(float fallback, float partialTick) {
      if (!viewSmoothingActive()) {
         return fallback;
      }

      float d = visToPitch - visFromPitch;
      return Math.abs(d) < 0.02F ? fallback : visFromPitch + d * Mth.clamp(partialTick, 0.0F, 1.0F);
   }

   private static void stopViewSmoothing() {
      visActive = false;
      tickYawStep = 0.0F;
   }

   private static float angleTo(LocalPlayer p, BlockPos pos) {
      Vec3 eye = p.getEyePosition();
      return angleOf(pos.getX() + 0.5 - eye.x, pos.getY() + 0.5 - eye.y, pos.getZ() + 0.5 - eye.z, p.getYRot(), p.getXRot());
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

   public static int taskRadius(AddonConfig cfg, CrystalMiner.Task t) {
      int r = switch (t) {
         case DWARVEN -> cfg.dwarvenMinerRadius;
         case GEM -> cfg.gemMinerRadius;
         case ORE -> cfg.oreMinerRadius;
         case METAL -> cfg.metalMinerRadius;
      };
      return Mth.clamp(r, 1, 5);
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
            case TUNGSTEN -> cfg.metalTungsten && (cfg.metalTungstenCobble || !TUNGSTEN_COBBLE.contains(st.getBlock()));
            case OBSIDIAN -> cfg.crystalObsidian;
         };
      } else {
         return false;
      }
   }

   private static boolean needTurn(AddonConfig cfg, CrystalMiner.Group g) {
      return switch (g) {
         case PURE_ORE -> cfg.crystalTurnPureOres;
         case OBSIDIAN -> cfg.crystalTurnObsidian;
         default -> true;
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

   private static void updateStats(Minecraft mc, long now) {
      if (windowStartMs == 0L) {
         windowStartMs = now;
      } else {
         long span = now - windowStartMs;
         if (span >= 1000L) {
            blocksPerSecond = blocksInWindow * 1000.0F / (float)span;
            int total = blocksInWindow + missInWindow;
            missPercent = total > 0 ? missInWindow * 100.0F / total : 0.0F;
            int tickTotal = idleTicks + waitTicks + activeTicks;
            float idlePct = tickTotal > 0 ? idleTicks * 100.0F / tickTotal : 0.0F;
            float waitPct = tickTotal > 0 ? waitTicks * 100.0F / tickTotal : 0.0F;
            blocksInWindow = 0;
            missInWindow = 0;
            idleTicks = 0;
            waitTicks = 0;
            activeTicks = 0;
            windowStartMs = now;
            AddonConfig cfg = AddonConfig.INSTANCE;
            if (!gateTool) {
               statsLine = gateLine();
            } else if (cfg.crystalStats && mc.player != null) {
               float ceiling = 20.0F / Math.max(1, targetTicks);
               StringBuilder sb = new StringBuilder(64);
               sb.append(String.format(Lang.s("§b水晶 §f%.1f§8/§f%.1f §7块/秒", "§bCrystal §f%.1f§8/§f%.1f §7blk/s"), blocksPerSecond, ceiling));
               if (missPercent >= 1.0F) {
                  sb.append(
                     String.format(
                        Lang.s(" §8· §%c%.0f%% §7未挖穿", " §8· §%c%.0f%% §7missed"), Character.valueOf((char)(missPercent >= 20.0F ? 'c' : 'e')), missPercent
                     )
                  );
               }

               if (cfg.crystalAutoTune && target != null && mc.level != null) {
                  CrystalMiner.Profile tpf = profileOf(mc.level.getBlockState(target));
                  int ex = extraTicks.getInt(tpf.group());
                  if (ex > 0) {
                     sb.append(String.format(" §8· §a+%dt", ex));
                     if (ex >= 2) {
                        int base = baseBudget(cfg, tpf);
                        sb.append(String.format("§8(§a%d%%§8)", base * 100 / (base + ex)));
                     }
                  } else if (ex < 0) {
                     sb.append(String.format(" §8· §a%dt", ex));
                  }
               }

               if (idlePct >= 5.0F) {
                  sb.append(String.format(Lang.s(" §8· §e空转 %.0f%%", " §8· §eidle %.0f%%"), idlePct));
               }

               if (waitPct >= 5.0F) {
                  sb.append(String.format(Lang.s(" §8· §e等对准 %.0f%%", " §8· §eaiming %.0f%%"), waitPct));
               }

               statsLine = sb.toString();
            } else {
               statsLine = null;
            }
         }
      }
   }

   public static String describe(BlockState st) {
      CrystalMiner.Profile p = profileOf(st);
      if (p.group() == CrystalMiner.Group.NONE) {
         return Lang.s("非目标", "not a target");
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
            + Lang.s("半径", "r")
            + taskRadius(AddonConfig.INSTANCE, t)
            + "]";
   }

   public static String statsLine() {
      return statsLine;
   }

   public static String tuningReport() {
      AddonConfig cfg = AddonConfig.INSTANCE;
      if (!cfg.crystalAutoTune) {
         return Lang.s("§7自动校正：§c关", "§7auto-tune: §coff");
      }

      StringBuilder sb = new StringBuilder(Lang.s("§7预算", "§7budget"));
      if (target != null) {
         sb.append(" §f").append(targetTicks).append(Lang.s("t", "t"));
      }

      sb.append(Lang.s(" §8|", " §8|"));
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
         sb.append(Lang.s(" §8（还没数据）", " §8(no data yet)"));
      }

      return sb.toString();
   }

   private static void reset() {
      target = null;
      sent = false;
      outputTicks = 0;
      alignTicks = 0;
      targetTicks = 4;
      targetGen = 0;
      targetProf = NONE;
      targetTurnSpeed = 25.0F;
      targetTurn = true;
      anchor = null;
      anchorGroup = CrystalMiner.Group.NONE;
      pending = null;
      pendingTurn = true;
      pendingTurnSpeed = 25.0F;
      pendingAim = false;
      pendingLead = 1;
      recent.clear();
      confirm.clear();
      nextRescanMs = 0L;
      blocksInWindow = 0;
      missInWindow = 0;
      idleTicks = 0;
      waitTicks = 0;
      activeTicks = 0;
      statsLine = null;
      blocksPerSecond = 0.0F;
      missPercent = 0.0F;
      windowStartMs = 0L;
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
