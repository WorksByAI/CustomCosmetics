// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientUiAccess;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.Map.Entry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.BeforeGizmos;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo.Style;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class StructureScan {
   private static final Logger LOGGER = LoggerFactory.getLogger("csb_gameplay");
   private static final Identifier HUD_ID = Identifier.fromNamespaceAndPath("csb_nearby_mining", "struct_nav");
   private static final int CH_XZ_MIN = 201;
   private static final int CH_XZ_MAX = 824;
   private static final int CH_Y_MIN = 30;
   private static final int CH_Y_MAX = 189;
   private static final int QUAD_MID = 513;
   private static final StructureScan.Box Q_PRECURSOR = new StructureScan.Box(512, 64, 512, 824, 189, 824);
   private static final StructureScan.Box Q_MITHRIL = new StructureScan.Box(512, 64, 201, 824, 189, 513);
   private static final StructureScan.Box Q_GOBLIN = new StructureScan.Box(201, 64, 512, 513, 189, 824);
   private static final StructureScan.Box Q_JUNGLE = new StructureScan.Box(201, 64, 201, 513, 189, 513);
   private static final StructureScan.Box Q_MAGMA = new StructureScan.Box(201, 30, 201, 824, 63, 824);
   private static final StructureScan.Box NUCLEUS = new StructureScan.Box(462, 63, 461, 564, 181, 565);
   private static final StructureScan.Site DIVAN = new StructureScan.Site("秘金矿场", "Mines of Divan", -10163, 97, 102, true, false, 1, Q_MITHRIL, false, 10);
   private static final StructureScan.Site PRECURSOR = new StructureScan.Site(
      "先驱者之城", "Lost Precursor City", -9447681, 121, 130, true, true, 3, Q_PRECURSOR, false, 10
   );
   private static final StructureScan.Site JUNGLE = new StructureScan.Site("丛林神庙", "Jungle Temple", -10693028, 72, 81, false, false, 0, Q_JUNGLE, false, 10);
   private static final StructureScan.Site QUEEN = new StructureScan.Site("女王巢穴", "Goblin Queen's Den", -1531061, 125, 140, false, true, 2, Q_GOBLIN, false, 10);
   private static final StructureScan.Site KHAZAD = new StructureScan.Site("卡兹德杜姆", "Khazad-dûm", -36797, 30, 63, false, false, -1, Q_MAGMA, true, 10);
   private static final StructureScan.Site FAIRY = new StructureScan.Site("仙女洞", "Fairy Grotto", -20256, 64, 189, false, false, -1, null, false, 1);
   private static final StructureScan.Site KING = new StructureScan.Site("哥布林之王", "Goblin King", -15043, 82, 168, false, true, 2, Q_GOBLIN, false, 1);
   private static final List<StructureScan.Site> SITES = List.of(DIVAN, PRECURSOR, JUNGLE, QUEEN, KHAZAD);
   private static final List<StructureScan.Site> ALL = List.of(DIVAN, PRECURSOR, JUNGLE, QUEEN, KING, KHAZAD, FAIRY);
   private static final LongOpenHashSet scanned = new LongOpenHashSet();
   private static final LongOpenHashSet fairySections = new LongOpenHashSet();
   private static final LongOpenHashSet kingSections = new LongOpenHashSet();
   private static final List<LevelChunk> queue = new ArrayList<>();
   private static ClientLevel lastLevel;
   private static int cursor;
   private static int rebuildCooldown;
   private static int scannedChunks;
   private static final int REBUILD_TICKS = 10;
   private static final List<StructureScan.Mark> manual = new ArrayList<>();
   private static final int MAX_MANUAL = 24;
   private static final int RENDER_DIST = 384;
   private static final int MARK_COLUMN = 14;

   private StructureScan() {
   }

   private static List<StructureScan.Site> all() {
      return ALL;
   }

   public static void register() {
      LevelRenderEvents.BEFORE_GIZMOS.register((BeforeGizmos)ctx -> render());
      HudElementRegistry.addLast(HUD_ID, StructureScan::extract);
   }

   public static void onTick(Minecraft mc) {
      if (mc.level != null && mc.player != null) {
         AddonConfig cfg = AddonConfig.INSTANCE;
         if (!cfg.structScan) {
            if (!queue.isEmpty()) {
               queue.clear();
            }
         } else {
            if (lastLevel != mc.level) {
               lastLevel = mc.level;
               resetProgress();
            }

            if (inHollows(mc)) {
               if (rebuildCooldown-- <= 0) {
                  rebuildCooldown = 10;
                  rebuild(mc, cfg);
                  cursor = 0;
               }

               scanBatch(mc, Math.max(1, cfg.structChunksPerTick));
            }
         }
      } else {
         lastLevel = null;
         queue.clear();
         cursor = 0;
      }
   }

   private static boolean inHollows(Minecraft mc) {
      if (Region.inCrystalHollows()) {
         return true;
      } else if (!Region.known() && mc.player != null) {
         Vec3 p = mc.player.position();
         return Region.coordInBounds(p.x, p.y, p.z);
      } else {
         return false;
      }
   }

   private static void rebuild(Minecraft mc, AddonConfig cfg) {
      queue.clear();
      ClientLevel level = mc.level;
      if (level != null && mc.player != null) {
         ClientChunkCache cache = level.getChunkSource();
         int r = Math.max(4, cfg.structScanRangeChunks);
         BlockPos c = mc.player.blockPosition();
         int pcx = c.getX() >> 4;
         int pcz = c.getZ() >> 4;

         for (int cx = pcx - r; cx <= pcx + r; cx++) {
            for (int cz = pcz - r; cz <= pcz + r; cz++) {
               if (!scanned.contains(ChunkPos.pack(cx, cz))) {
                  LevelChunk ch = cache.getChunk(cx, cz, ChunkStatus.FULL, false);
                  if (ch != null) {
                     queue.add(ch);
                  }
               }
            }
         }

         if (!queue.isEmpty()) {
            double px = mc.player.getX();
            double pz = mc.player.getZ();
            queue.sort(Comparator.comparingDouble(ch -> {
               double dx = ch.getPos().getMiddleBlockX() - px;
               double dz = ch.getPos().getMiddleBlockZ() - pz;
               return dx * dx + dz * dz;
            }));
         }
      }
   }

   private static void scanBatch(Minecraft mc, int budget) {
      int done = 0;

      while (cursor < queue.size() && done < budget) {
         LevelChunk ch = queue.get(cursor++);
         long key = ch.getPos().pack();
         if (!scanned.contains(key)) {
            scanned.add(key);
            scannedChunks++;
            scanChunk(mc, ch);
            done++;
         }
      }
   }

   private static boolean interesting(BlockState st) {
      Block b = st.getBlock();
      return b == Blocks.BARRIER || b == Blocks.STAINED_GLASS.pick(DyeColor.MAGENTA) || b == Blocks.STAINED_GLASS_PANE.pick(DyeColor.MAGENTA) || b == Blocks.WOOL.pick(DyeColor.RED);
   }

   private static void scanChunk(Minecraft mc, LevelChunk ch) {
      AddonConfig cfg = AddonConfig.INSTANCE;
      LevelChunkSection[] secs = ch.getSections();
      if (secs != null && secs.length != 0) {
         int minY = ch.getMinY();
         int si0 = Math.max(0, 30 - minY >> 4);
         int si1 = Math.min(secs.length - 1, 189 - minY >> 4);
         int baseX = ch.getPos().getMinBlockX();
         int baseZ = ch.getPos().getMinBlockZ();
         int fairyMin = Math.max(1, cfg.structFairyMinBlocks);
         boolean fairy = cfg.structFairy;
         boolean king = cfg.structGoblinKing;

         for (int si = si0; si <= si1; si++) {
            LevelChunkSection s = secs[si];
            if (s != null && !s.hasOnlyAir() && s.maybeHas(StructureScan::interesting)) {
               int baseY = minY + (si << 4);
               int mag = 0;

               for (int y = 0; y < 16; y++) {
                  int wy = baseY + y;
                  if (wy >= 30 && wy <= 189) {
                     for (int x = 0; x < 16; x++) {
                        int wx = baseX + x;

                        for (int z = 0; z < 16; z++) {
                           Block b = s.getBlockState(x, y, z).getBlock();
                           int wz = baseZ + z;
                           if (b == Blocks.BARRIER) {
                              if (!NUCLEUS.contains(wx, wy, wz)) {
                                 classify(wx, wy, wz);
                              }
                           } else if (b != Blocks.STAINED_GLASS.pick(DyeColor.MAGENTA) && b != Blocks.STAINED_GLASS_PANE.pick(DyeColor.MAGENTA)) {
                              if (king && b == Blocks.WOOL.pick(DyeColor.RED)) {
                                 tryKing(ch, wx, wy, wz);
                              }
                           } else if (fairy && wy >= 64 && (wx + wz) % 5 == 0) {
                              mag++;
                           }
                        }
                     }
                  }
               }

               if (mag >= fairyMin) {
                  long key = BlockPos.asLong(baseX, baseY, baseZ);
                  if (fairySections.add(key)) {
                     FAIRY.hit(baseX + 8, baseY + 8, baseZ + 8, true);
                  }
               }
            }
         }
      }
   }

   private static void tryKing(LevelChunk ch, int rx, int y, int z) {
      int fy = y - 1;
      if (fy >= KING.yMin && fy <= KING.yMax) {
         if (Q_GOBLIN.near(rx, fy, z, 32)) {
            long sec = BlockPos.asLong(rx & -16, fy & -16, z & -16);
            if (!kingSections.contains(sec)) {
               for (int dx = -2; dx <= 2; dx++) {
                  for (int dz = -2; dz <= 2; dz++) {
                     int cx = rx + dx;
                     int cz = z + dz;
                     if ((cx & 1) != 0 && (cz & 1) == 0 && stoneFloor(ch, cx, fy, cz) && woolCount(ch, cx, fy + 1, cz) == 6) {
                        if (kingSections.add(sec)) {
                           KING.hit(cx, fy, cz, true);
                        }

                        return;
                     }
                  }
               }
            }
         }
      }
   }

   private static boolean stoneFloor(LevelChunk ch, int cx, int y, int cz) {
      MutableBlockPos m = new MutableBlockPos();

      for (int dx = -2; dx <= 2; dx++) {
         for (int dz = -2; dz <= 2; dz++) {
            m.set(cx + dx, y, cz + dz);
            if (ch.getBlockState(m).getBlock() != Blocks.STONE_BRICKS) {
               return false;
            }
         }
      }

      return true;
   }

   private static int woolCount(LevelChunk ch, int cx, int y, int cz) {
      MutableBlockPos m = new MutableBlockPos();
      int n = 0;

      for (int dx = -2; dx <= 2; dx++) {
         for (int dz = -2; dz <= 2; dz++) {
            m.set(cx + dx, y, cz + dz);
            if (ch.getBlockState(m).getBlock() == Blocks.WOOL.pick(DyeColor.RED)) {
               n++;
            }
         }
      }

      return n;
   }

   private static void classify(int x, int y, int z) {
      int q = (x > 513 ? 1 : 0) | (z > 513 ? 2 : 0);
      boolean xEven = (x & 1) == 0;
      boolean zEven = (z & 1) == 0;
      StructureScan.Site loose = null;

      for (StructureScan.Site s : SITES) {
         if ((s.qmask < 0 || s.qmask == q) && y >= s.yMin && y <= s.yMax) {
            if (xEven == s.xEven && zEven == s.zEven) {
               s.hit(x, y, z, true);
               return;
            }

            if (loose == null) {
               loose = s;
            }
         }
      }

      if (loose != null) {
         loose.hit(x, y, z, false);
      }
   }

   private static void render() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null) {
         if (AddonConfig.INSTANCE.structScan) {
            try {
               Vec3 eye = mc.player.position();

               for (StructureScan.Site s : all()) {
                  if (s.found) {
                     drawMark(eye, s.name() + "  " + Math.round(dist(eye, s)) + "m", s.pos(), s.color);
                  }
               }

               for (StructureScan.Mark m : manual) {
                  drawMark(eye, m.name + "  " + Math.round(eye.distanceTo(Vec3.atCenterOf(m.pos))) + "m", m.pos, -7350017);
               }
            } catch (Throwable t) {
               resetProgress();
               LOGGER.warn("[csb] structure render failed", t);
            }
         }
      }
   }

   private static void drawMark(Vec3 eye, String label, BlockPos pos, int color) {
      double d = eye.distanceTo(Vec3.atCenterOf(pos));
      if (!(d > 384.0)) {
         float w = d > 192.0 ? 3.0F : (d > 80.0 ? 4.5F : 6.0F);
         AABB col = new AABB(pos.getX() + 0.15, pos.getY(), pos.getZ() + 0.15, pos.getX() + 0.85, pos.getY() + 14, pos.getZ() + 0.85);
         Gizmos.cuboid(col, GizmoStyle.stroke(color, w)).setAlwaysOnTop();
         Gizmos.cuboid(new AABB(pos).inflate(1.5), GizmoStyle.stroke(color, w)).setAlwaysOnTop();
         float base = Math.min(2.2F, 0.9F + (float)d / 130.0F);
         float scale = base * Math.max(0.5F, AddonConfig.INSTANCE.structMarkScalePercent / 100.0F);
         Gizmos.billboardText(label, new Vec3(pos.getX() + 0.5, pos.getY() + 14 + 1.6, pos.getZ() + 0.5), Style.forColorAndCentered(color).withScale(scale))
            .setAlwaysOnTop();
      }
   }

   private static double dist(Vec3 eye, StructureScan.Site s) {
      return eye.distanceTo(Vec3.atCenterOf(s.pos()));
   }

   private static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
      Minecraft mc = Minecraft.getInstance();
      AddonConfig cfg = AddonConfig.INSTANCE;
      if (mc.player != null && mc.level != null) {
         if (ClientUiAccess.screen(mc) == null) {
            if (!mc.gui.hud.isHidden()) {
               if (cfg.structScan && cfg.structNav) {
                  if (cfg.structNavAnywhere || Region.inCrystalHollows()) {
                     drawNav(g, mc, cfg.structNavOffsetX, cfg.structNavOffsetY, cfg.structNavScalePercent / 100.0F);
                  }
               }
            }
         }
      }
   }

   public static int[] drawNav(GuiGraphicsExtractor g, Minecraft mc, int offX, int offY, float scale) {
      AddonConfig cfg = AddonConfig.INSTANCE;
      LocalPlayer p = mc.player;
      if (p == null) {
         return new int[]{0, 0, 0, 0};
      }

      double px = p.getX();
      double py = p.getY();
      double pz = p.getZ();
      float yaw = p.getYRot();
      int found = 0;

      for (StructureScan.Site s : all()) {
         if (s.found) {
            found++;
         }
      }

      record Row(String text, double d) {
      }

      List<Row> rows = new ArrayList<>(8);

      for (StructureScan.Site s : all()) {
         if (s.found) {
            double dx = s.cx - px;
            double dz = s.cz - pz;
            double hd = Math.sqrt(dx * dx + dz * dz);
            double dy = s.cy - py;
            String arrow = Math.abs(dy) > hd + 6.0 ? (dy < 0.0 ? "⇩" : "⇧") : arrow(dx, dz, yaw);
            rows.add(new Row("§8◈ §f" + s.name() + " §8" + arrow + " §a" + yd(hd), hd));
         } else if (cfg.structNavUnfound && s.quad != null) {
            if (s.vertical) {
               rows.add(new Row("§8◇ §7" + s.name() + " §8⇩ §7岩浆层", 1.0E9));
            } else {
               double dx = s.quad.midX() - px;
               double dz = s.quad.midZ() - pz;
               double hd = Math.sqrt(dx * dx + dz * dz);
               rows.add(new Row("§8◇ §7" + s.name() + " §8" + arrow(dx, dz, yaw) + " §8" + Math.round(hd) + "m", hd + 1000000.0));
            }
         }
      }

      rows.sort(Comparator.comparingDouble(Row::d));
      List<String> lines = new ArrayList<>(8);
      lines.add("§d水晶矿洞 §8· §7" + found + "§8/§7" + all().size());

      for (Row r : rows) {
         lines.add(r.text());
      }

      if (rows.isEmpty()) {
         return new int[]{0, 0, 0, 0};
      }

      Font font = Minecraft.getInstance().font;
      int lineH = 9 + 1;
      int textW = 0;

      for (String l : lines) {
         textW = Math.max(textW, font.width(l));
      }

      int w = textW + 8;
      int h = lines.size() * lineH + 4;
      int sw = mc.getWindow().getGuiScaledWidth();
      int sh = mc.getWindow().getGuiScaledHeight();
      int scaledW = Math.max(1, (int)(w * scale));
      int scaledH = Math.max(1, (int)(h * scale));
      int x = offX < 0 ? sw + offX - scaledW : offX;
      int y = offY < 0 ? sh + offY - scaledH : offY;
      g.pose().pushMatrix();
      g.pose().translate(x, y);
      g.pose().scale(scale, scale);
      g.fill(0, 0, w, h, -1610612736);
      int ty = 2;

      for (String l : lines) {
         g.text(font, l, 4, ty, -1, true);
         ty += lineH;
      }

      g.pose().popMatrix();
      return new int[]{x, y, scaledW, scaledH};
   }

   private static String yd(double d) {
      return d < 1000.0 ? Math.round(d) + "m" : String.format(Locale.ROOT, "%.1fk", d / 1000.0);
   }

   private static String arrow(double dx, double dz, float yaw) {
      double rad = Math.toRadians(yaw);
      double sin = Math.sin(rad);
      double cos = Math.cos(rad);
      double fwd = -sin * dx + cos * dz;
      double right = -cos * dx - sin * dz;
      double deg = Math.toDegrees(Math.atan2(right, fwd));
      int i = (int)Math.round(deg / 45.0);
      String[] arr = new String[]{"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
      return arr[(i % 8 + 8) % 8];
   }

   public static boolean found(String key) {
      for (StructureScan.Site s : SITES) {
         if (s.en.equalsIgnoreCase(key)) {
            return s.found;
         }
      }

      return false;
   }

   public static int markCount() {
      int n = manual.size();

      for (StructureScan.Site s : all()) {
         if (s.found) {
            n++;
         }
      }

      return n;
   }

   public static String statusLine() {
      AddonConfig cfg = AddonConfig.INSTANCE;
      if (!cfg.structScan) {
         return Lang.s("关", "off");
      }

      int found = 0;

      for (StructureScan.Site s : all()) {
         if (s.found) {
            found++;
         }
      }

      return Lang.s("§a开 §8· §f", "§aon §8· §f")
         + found
         + Lang.s("§8/§7", "§8/§7")
         + all().size()
         + Lang.s(" §8· §7已扫 §f", " §8 · scanned §f")
         + scannedChunks
         + Lang.s(" §7区块", " §7chunks");
   }

   public static void clear() {
      for (StructureScan.Site s : all()) {
         s.clear();
      }

      manual.clear();
      scanned.clear();
      fairySections.clear();
      kingSections.clear();
      queue.clear();
      cursor = 0;
      scannedChunks = 0;
      rebuildCooldown = 0;
   }

   public static void rescan() {
      scanned.clear();
      fairySections.clear();
      kingSections.clear();
      queue.clear();
      cursor = 0;
      scannedChunks = 0;
      rebuildCooldown = 0;
   }

   private static void resetProgress() {
      scanned.clear();
      fairySections.clear();
      kingSections.clear();
      queue.clear();
      cursor = 0;
      scannedChunks = 0;
      rebuildCooldown = 0;

      for (StructureScan.Site s : all()) {
         s.clear();
      }
   }

   public static void markHere(Minecraft mc, String name) {
      if (mc.player != null) {
         BlockPos p = mc.player.blockPosition();

         for (StructureScan.Mark m : manual) {
            if (m.name.equals(name) && m.pos.distSqr(p) <= 4.0) {
               return;
            }
         }

         manual.add(new StructureScan.Mark(name, p.immutable()));

         while (manual.size() > 24) {
            manual.remove(0);
         }
      }
   }

   public static List<String> diagnose(Minecraft mc) {
      List<String> out = new ArrayList<>();
      AddonConfig cfg = AddonConfig.INSTANCE;
      out.add(
         "§8[csb] §d结构探测 §8· §7开关 §f"
            + (cfg.structScan ? "§a开" : "§c关")
            + " §8· §7HUD §f"
            + (cfg.structNav ? "§a开" : "§c关")
            + " §8· §7已扫 §f"
            + scannedChunks
            + " §7区块 §8· §7队列 §f"
            + Math.max(0, queue.size() - cursor)
      );
      String area = Region.area();
      out.add(
         " §7区域 §8: "
            + (area.isEmpty() ? "§c未知 §8→ 坐标兜底 " + (inHollows(mc) ? "§a可用" : "§c不可用") : "§f" + area + (Region.inCrystalHollows() ? " §a(水晶矿洞)" : "§8(不在矿洞)"))
      );
      out.add(" §7结构 §8:");

      for (StructureScan.Site s : all()) {
         if (s.found) {
            Vec3 eye = mc.player == null ? Vec3.ZERO : mc.player.position();
            double d = eye.distanceTo(Vec3.atCenterOf(s.pos()));
            out.add(
               " §8  ◈ §a"
                  + s.name()
                  + " §8@ §7"
                  + s.cx
                  + " "
                  + s.cy
                  + " "
                  + s.cz
                  + " §8(§7"
                  + String.format(Locale.ROOT, "%.0f", d)
                  + " 米 · 精确 "
                  + s.hits
                  + " · 宽松 "
                  + s.soft
                  + "§8)"
            );
         } else {
            out.add(" §8  ◇ §7" + s.name() + " §8· §8未发现");
         }
      }

      for (StructureScan.Mark m : manual) {
         out.add(" §8  · §b" + m.name + " §8@ §7" + m.pos.getX() + " " + m.pos.getY() + " " + m.pos.getZ());
      }

      out.add(" §7判据 §8: §f屏障 + 象限(硬边界 x/z=513) + Y区间 §8· §7奇偶只加权 §8(核心已排除)");
      out.add(
         " §7哥布林之王 §8: "
            + (
               cfg.structGoblinKing
                  ? "§a开 §8· §7判据 §f5×5 石砖地板 + 红羊毛 6 块 §8· §7已确认格 §f"
                     + kingSections.size()
                     + (KING.found ? " §8· §a@" + KING.cx + " " + KING.cy + " " + KING.cz : "")
                  : "§c关 §8(和女王巢穴是两个结构，关掉就只能靠运气撞上他)"
            )
      );
      out.add(
         " §7仙女洞 §8: "
            + (cfg.structFairy ? "§a开 §8· §7门槛 §f" + cfg.structFairyMinBlocks + " §7块/16³ §8· §7已确认格 §f" + fairySections.size() : "§c关 §8(散落的品红装饰容易误判，关掉最干净)")
      );
      out.add(
         " §7范围 §8: §f" + Math.max(4, cfg.structScanRangeChunks) + " §7区块 ≈ §f" + Math.max(4, cfg.structScanRangeChunks) * 16 + " §7格 §8(再远服务端没发数据，客户端读不到)"
      );
      long found = all().stream().filter(s -> s.found).count();
      if (scannedChunks > 40 && found == 0L) {
         out.add(" §c扫了 " + scannedChunks + " 个区块还是 0 命中 §8→ §7判据可能和这个版本对不上。");
         out.add(" §7在结构附近跑 §f/csb addons struct barrier §7看现场屏障的真实 Y 和奇偶，");
         out.add(" §7或者用 §f/csb addons struct here <名字> §7先手动标一个。");
      }

      out.add(
         " §7用法 §8: §f/csb addons struct scan §8| §f/csb addons struct rescan §8| §f/csb addons struct barrier [半径] §8| §f/csb addons struct here <名字> §8| §f/csb addons struct clear"
      );
      return out;
   }

   public static List<String> barrierDump(Minecraft mc, int radius) {
      List<String> out = new ArrayList<>();
      if (mc.level != null && mc.player != null) {
         BlockPos c = mc.player.blockPosition();
         int r = Math.max(8, Math.min(64, radius));
         int r2 = r * r;
         Map<Integer, Integer> hist = new TreeMap<>(Comparator.reverseOrder());
         int total = 0;
         MutableBlockPos m = new MutableBlockPos();

         for (int dy = -r; dy <= r; dy++) {
            for (int dx = -r; dx <= r; dx++) {
               for (int dz = -r; dz <= r; dz++) {
                  if (dx * dx + dy * dy + dz * dz <= r2) {
                     m.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
                     if (mc.level.getBlockState(m).getBlock() == Blocks.BARRIER) {
                        total++;
                        int key = m.getY() << 2 | ((m.getX() & 1) == 0 ? 2 : 0) | ((m.getZ() & 1) == 0 ? 1 : 0);
                        hist.merge(key, 1, Integer::sum);
                     }
                  }
               }
            }
         }

         out.add("§8[csb] §d屏障剖面 §8· §7半径 §f" + r + " §8· §7命中 §f" + total + " §7块");
         if (total == 0) {
            out.add(" §7这一带没有屏障 —— 正常。屏障只在结构内部，平时脚下全是石头。");
            out.add(" §7走到结构附近再跑一次（看到金块墙 / 绿宝石墙 / 岩浆池就差不多了）。");
            return out;
         }

         out.add(" §7Y §8| §7X §8| §7Z §8| §7块数 §8| §7匹配");
         int shown = 0;

         for (Entry<Integer, Integer> e : hist.entrySet()) {
            if (shown++ >= 12) {
               break;
            }

            int k = e.getKey();
            boolean xe = (k & 2) != 0;
            boolean ze = (k & 1) != 0;
            out.add(" §f" + (k >> 2) + " §8| " + (xe ? "偶" : "奇") + " §8| " + (ze ? "偶" : "奇") + " §8| §f" + e.getValue() + " §8| " + label(k >> 2, xe, ze));
         }

         if (hist.size() > 12) {
            out.add(" §8… 共 " + hist.size() + " 组");
         }

         return out;
      } else {
         return out;
      }
   }

   private static String label(int y, boolean xEven, boolean zEven) {
      for (StructureScan.Site s : SITES) {
         if (y >= s.yMin && y <= s.yMax && xEven == s.xEven && zEven == s.zEven) {
            return "§a" + s.name();
         }
      }

      return "§8不匹配已知结构";
   }

   public static List<String> scanNow(Minecraft mc) {
      List<String> out = new ArrayList<>();
      AddonConfig cfg = AddonConfig.INSTANCE;
      if (!cfg.structScan) {
         out.add("§8[csb] §c结构探测是关的，先打开开关。");
         return out;
      } else {
         rebuild(mc, cfg);
         cursor = 0;
         scanBatch(mc, queue.size() + 1);
         out.add("§8[csb] §d结构 §8· §7本次扫完 §f" + queue.size() + " §7区块 §8· §7累计 §f" + scannedChunks);
         out.addAll(diagnose(mc));
         return out;
      }
   }

   private record Box(int x0, int y0, int z0, int x1, int y1, int z1) {
      boolean contains(int x, int y, int z) {
         return x >= this.x0 && x <= this.x1 && y >= this.y0 && y <= this.y1 && z >= this.z0 && z <= this.z1;
      }

      boolean near(int x, int y, int z, int r) {
         return x >= this.x0 - r && x <= this.x1 + r && y >= this.y0 - r && y <= this.y1 + r && z >= this.z0 - r && z <= this.z1 + r;
      }

      int midX() {
         return (this.x0 + this.x1) / 2;
      }

      int midZ() {
         return (this.z0 + this.z1) / 2;
      }
   }

   private static final class Mark {
      final String name;
      final BlockPos pos;

      Mark(String name, BlockPos pos) {
         this.name = name;
         this.pos = pos;
      }
   }

   private static final class Site {
      final String zh;
      final String en;
      final int color;
      final int yMin;
      final int yMax;
      final boolean xEven;
      final boolean zEven;
      final int qmask;
      final StructureScan.Box quad;
      final boolean vertical;
      final int confirmHits;
      boolean found;
      int hits;
      int soft;
      long sx;
      long sy;
      long sz;
      long ux;
      long uy;
      long uz;
      int cx;
      int cy;
      int cz;

      Site(
         String zh,
         String en,
         int color,
         int yMin,
         int yMax,
         boolean xEven,
         boolean zEven,
         int qmask,
         StructureScan.Box quad,
         boolean vertical,
         int confirmHits
      ) {
         this.zh = zh;
         this.en = en;
         this.color = color;
         this.yMin = yMin;
         this.yMax = yMax;
         this.xEven = xEven;
         this.zEven = zEven;
         this.qmask = qmask;
         this.quad = quad;
         this.vertical = vertical;
         this.confirmHits = Math.max(1, confirmHits);
      }

      String name() {
         return Lang.s(this.zh, this.en);
      }

      void hit(int x, int y, int z, boolean exact) {
         if (exact) {
            this.hits++;
            this.sx += x;
            this.sy += y;
            this.sz += z;
         } else {
            this.soft++;
            this.ux += x;
            this.uy += y;
            this.uz += z;
         }

         if (this.hits >= this.confirmHits) {
            this.cx = (int)(this.sx / this.hits);
            this.cy = (int)(this.sy / this.hits);
            this.cz = (int)(this.sz / this.hits);
         } else if (this.soft > 0) {
            this.cx = (int)(this.ux / this.soft);
            this.cy = (int)(this.uy / this.soft);
            this.cz = (int)(this.uz / this.soft);
         }

         if (!this.found && (this.hits >= this.confirmHits || this.soft >= this.confirmHits * 3)) {
            this.found = true;
            if (AddonConfig.INSTANCE.structNotify) {
               LocalPlayer p = Minecraft.getInstance().player;
               if (p != null) {
                  p.sendSystemMessage(
                     Component.literal(
                        "§8[csb] §d发现 §f"
                           + this.name()
                           + " §8@ §7"
                           + this.cx
                           + " "
                           + this.cy
                           + " "
                           + this.cz
                           + (this.hits < this.confirmHits ? " §8(§7坐标约§8)" : "")
                     )
                  );
               }
            }
         }
      }

      void clear() {
         this.found = false;
         this.hits = 0;
         this.soft = 0;
         this.sx = this.sy = this.sz = 0L;
         this.ux = this.uy = this.uz = 0L;
         this.cx = this.cy = this.cz = 0;
      }

      BlockPos pos() {
         return new BlockPos(this.cx, this.cy, this.cz);
      }
   }
}
