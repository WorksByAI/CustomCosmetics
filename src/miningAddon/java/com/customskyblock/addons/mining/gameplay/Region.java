// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import java.text.Normalizer;
import java.text.Normalizer.Form;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Region {
   private static final int REFRESH_TICKS = 10;
   private static final double CH_MAX = 1024.0;
   private static final double CH_MID = 513.0;
   private static final double CH_HEAT_Y = 65.0;
   private static final double CH_MAX_Y = 190.0;
   private static final double NU_MIN_X = 463.0;
   private static final double NU_MIN_Z = 460.0;
   private static final double NU_MAX_X = 560.0;
   private static final double NU_MAX_Z = 563.0;
   private static final int MAX_LINES = 24;
   private static final List<Region.Known> KNOWN = List.of(
      new Region.Known("crystalhollows", "Crystal Hollows", true),
      new Region.Known("dwarvenmines", "Dwarven Mines", false),
      new Region.Known("hub", "Hub", false),
      new Region.Known("village", "Village", false),
      new Region.Known("thegarden", "The Garden", false),
      new Region.Known("glacitetunnels", "Glacite Tunnels", false),
      new Region.Known("greaticewall", "Great Ice Wall", false),
      new Region.Known("themist", "The Mist", false),
      new Region.Known("goblinburrows", "Goblin Burrows", false),
      new Region.Known("royalmines", "Royal Mines", false),
      new Region.Known("palacebridge", "Palace Bridge", false),
      new Region.Known("uppermines", "Upper Mines", false),
      new Region.Known("rampartsquarry", "Rampart's Quarry", false),
      new Region.Known("cliffsideveins", "Cliffside Veins", false),
      new Region.Known("farreserve", "Far Reserve", false),
      new Region.Known("lavasprings", "Lava Springs", false),
      new Region.Known("precursorremnants", "Precursor Remnants", true),
      new Region.Known("mithrildeposits", "Mithril Deposits", true),
      new Region.Known("goblinholdout", "Goblin Holdout", true),
      new Region.Known("magmafields", "Magma Fields", true),
      new Region.Known("jungle", "Jungle", true),
      new Region.Known("lostprecursorcity", "Lost Precursor City", true),
      new Region.Known("goblinqueensden", "Goblin Queen's Den", true),
      new Region.Known("minesofdivan", "Mines of Divan", true),
      new Region.Known("divansgateway", "Divan's Gateway", true),
      new Region.Known("khazaddum", "Khazad-dûm", true),
      new Region.Known("jungletemple", "Jungle Temple", true),
      new Region.Known("kalhuikitribe", "Kalhuiki Tribe", true),
      new Region.Known("thecrystalnucleus", "Crystal Nucleus", true),
      new Region.Known("crystalnucleus", "Crystal Nucleus", true),
      new Region.Known("fairygrotto", "Fairy Grotto", true)
   );
   private static final Logger LOGGER = LoggerFactory.getLogger("csb_gameplay");
   private static String area = "";
   private static String folded = "";
   private static String raw = "";
   private static long plotSeenMs = 0L;
   private static int cooldown = 0;
   private static ClientLevel observedLevel;
   private static long lastDumpMs = 0L;
   private static int dumps = 0;

   private Region() {
   }

   public static void onTick(Minecraft mc) {
      if (mc.level != observedLevel) {
         observedLevel = mc.level;
         set("", "");
         cooldown = 0;
      }
      if (mc.level == null || mc.player == null) {
         set("", "");
         cooldown = 0;
      } else if (cooldown > 0) {
         cooldown--;
      } else {
         cooldown = 10;
         refresh(mc);
      }
   }

   public static String area() {
      return area;
   }

   public static String rawLine() {
      return raw;
   }

   public static boolean known() {
      return !area.isEmpty();
   }

   public static boolean inGarden() {
      return !area.isEmpty() ? folded.contains("garden") : plotSeenMs != 0L && System.currentTimeMillis() - plotSeenMs < 20000L;
   }

   public static boolean inCrystalHollows() {
      if (folded.isEmpty()) {
         return false;
      }

      for (Region.Known k : KNOWN) {
         if (k.ch && matches(folded, k.key)) {
            return true;
         }
      }

      return false;
   }

   public static String subArea() {
      if (!inCrystalHollows()) {
         return "";
      }

      for (Region.Known k : KNOWN) {
         if (k.ch && matches(folded, k.key)) {
            boolean quadrant = k.key.equals("jungle")
               || k.key.equals("goblinholdout")
               || k.key.equals("precursorremnants")
               || k.key.equals("mithrildeposits")
               || k.key.equals("magmafields")
               || k.key.equals("crystalhollows");
            if (!quadrant) {
               return k.display;
            }
         }
      }

      return "";
   }

   public static boolean coordInBounds(double x, double y, double z) {
      return x >= 0.0 && x <= 1024.0 && z >= 0.0 && z <= 1024.0 && y >= 0.0 && y <= 200.0;
   }

   static boolean isCrystalHollows(ClientLevel level) {
      return level != null && level == observedLevel && inCrystalHollows();
   }

   static PowderWalkRegion reportedWalkRegion() {
      return switch (folded) {
         case "jungle", "jungletemple", "kalhuikitribe" -> PowderWalkRegion.JUNGLE;
         case "precursorremnants", "lostprecursorcity" -> PowderWalkRegion.PRECURSOR;
         case "goblinholdout", "goblinqueensden" -> PowderWalkRegion.GOBLIN;
         case "mithrildeposits", "minesofdivan" -> PowderWalkRegion.MITHRIL;
         default -> null;
      };
   }

   static boolean isInWalkRegion(ClientLevel level, PowderWalkRegion selected, Vec3 pos) {
      if (!isCrystalHollows(level) || !coordInBounds(pos.x, pos.y, pos.z)) {
         return false;
      }
      if (selected == PowderWalkRegion.ANY) {
         return true;
      }
      PowderWalkRegion reported = reportedWalkRegion();
      if (reported != null) {
         return reported == selected;
      }
      return usesCoordinateFallback() && selected.allows(pos.x, pos.y, pos.z);
   }

   private static boolean usesCoordinateFallback() {
      return folded.equals("crystalhollows") || folded.equals("fairygrotto") || folded.equals("divansgateway");
   }

   static boolean hasSkyBlockSidebar(ClientLevel level) {
      if (level == null || level != observedLevel) {
         return false;
      }
      Objective sidebar = level.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
      return sidebar != null && fold(clean(sidebar.getDisplayName().getString())).equals("skyblock");
   }

   private static boolean inNucleusBounds(double x, double z) {
      return x >= NU_MIN_X && x <= NU_MAX_X && z >= NU_MIN_Z && z <= NU_MAX_Z;
   }

   static boolean inNucleus(ClientLevel level, double x, double y, double z) {
      return isCrystalHollows(level) && (area.equals("Crystal Nucleus")
         || usesCoordinateFallback() && y >= CH_HEAT_Y && inNucleusBounds(x, z));
   }

   static PowderWalkRegion quadrantAt(double x, double y, double z) {
      if (!coordInBounds(x, y, z) || y < CH_HEAT_Y || inNucleusBounds(x, z)) {
         return null;
      }
      if (x > CH_MID) {
         return z > CH_MID ? PowderWalkRegion.PRECURSOR : PowderWalkRegion.MITHRIL;
      }
      return z > CH_MID ? PowderWalkRegion.GOBLIN : PowderWalkRegion.JUNGLE;
   }

   static BlockPos walkEntryHint(PowderWalkRegion selected, BlockPos start) {
      var exit = selected.nucleusExit();
      int split = (int)CH_MID;
      int x = exit.getX() > split ? Math.max(start.getX(), split + 1) : Math.min(start.getX(), split - 1);
      int z = exit.getZ() > split ? Math.max(start.getZ(), split + 1) : Math.min(start.getZ(), split - 1);
      var entry = new BlockPos(x, start.getY(), z);
      return !selected.allows(start) && selected.allows(entry) ? entry : exit;
   }

   public static String subAreaAt(double x, double y, double z) {
      if (!coordInBounds(x, y, z)) {
         return "";
      }
      if (y < CH_HEAT_Y) {
         return Lang.s("岩浆地带", "Magma Fields");
      }
      if (inNucleusBounds(x, z)) {
         return Lang.s("水晶核心", "Crystal Nucleus");
      }
      return quadrantAt(x, y, z).displayName();
   }

   public static String coordSubArea(Minecraft mc) {
      if (mc.player == null) {
         return "";
      }

      Vec3 p = mc.player.position();
      return subAreaAt(p.x, p.y, p.z);
   }

   public static String hudLine() {
      if (!AddonConfig.INSTANCE.regionHud) {
         return null;
      }

      if (area.isEmpty()) {
         return Lang.s("§7区域 §8未知", "§7Area §8unknown");
      }

      String sub = inCrystalHollows() ? coordSubArea(Minecraft.getInstance()) : "";
      return "§7" + Lang.s("区域 ", "Area ") + (inCrystalHollows() ? "§a" : "§f") + area + (sub.isEmpty() ? "" : " §8· §f" + sub);
   }

   public static String statusLine() {
      if (area.isEmpty()) {
         return Lang.s("§7未知 §8(侧边栏里没读到区域行)", "§7unknown §8(no area line in sidebar)");
      } else if (inCrystalHollows()) {
         String sub = coordSubArea(Minecraft.getInstance());
         return "§a" + area + " §8(" + Lang.s("水晶矿洞", "Crystal Hollows") + (sub.isEmpty() ? "" : " §8· §f" + sub) + "§8)";
      } else {
         return "§f" + area + " §8(" + Lang.s("非水晶矿洞", "not Crystal Hollows") + "§8)";
      }
   }

   public static List<String> diagnose(Minecraft mc) {
      List<String> out = new ArrayList<>();
      out.add("§8[csb] §b区域 §8· " + statusLine());
      if (mc.player != null) {
         Vec3 pos = mc.player.position();
         String cs = subAreaAt(pos.x, pos.y, pos.z);
         out.add(
            " §7坐标 §8: §f"
               + (int)pos.x
               + " "
               + (int)pos.y
               + " "
               + (int)pos.z
               + " §8· §7在矿洞坐标范围内 §8= "
               + (coordInBounds(pos.x, pos.y, pos.z) ? "§a是" : "§c否")
               + (cs.isEmpty() ? "" : " §8· §7按布局应是 §f" + cs)
         );
      }

      if (!raw.isEmpty()) {
         out.add(" §7判据行 §8: §7" + clean(raw));
      }

      String struct = subArea();
      if (!struct.isEmpty()) {
         out.add(" §7结构 §8: §a" + struct + " §8(结构标记会在这里打个点)");
      }

      List<String> lines = sidebarLines(mc, 24);
      if (lines.isEmpty()) {
         out.add(" §c侧边栏为空或读不到记分板 §8→ §7无法判定（不影响任何功能）");
         return out;
      }

      out.add(" §7侧边栏前 " + Math.min(lines.size(), 8) + " 行（§7还原后§8）§7：");

      for (int i = 0; i < Math.min(lines.size(), 8); i++) {
         out.add(" §8  | §7" + clean(lines.get(i)));
      }

      if (area.isEmpty()) {
         out.add(" §7原始字段（§7文字到底长在哪一层§8）§7：");
         out.addAll(rawDetail(mc, 8));
         out.add(" §7→ 名字表和 ⏣ / §fArea: §7三条都没命中。把上面几行发我，我按现场加名字。");
      }

      return out;
   }

   public static void send(LocalPlayer p) {
      if (p != null) {
         p.sendSystemMessage(Component.literal("§8[csb] §b区域 §8· " + statusLine()));
      }
   }

   private static void refresh(Minecraft mc) {
      List<String> lines = sidebarLines(mc, 24);
      if (lines.isEmpty()) {
         set("", "");
      } else {
         Region.Known best = null;
         String bestLine = null;

         for (String line : lines) {
            String location = explicitLocation(clean(line));
            if (location.isEmpty()) {
               continue;
            }
            String name = fold(location);
            for (Region.Known k : KNOWN) {
               if (name.equals(k.key)) {
                  set(k.display, line);
                  return;
               }
            }
         }

         for (String l : lines) {
            String n = fold(clean(l));
            if (!n.isEmpty()) {
               for (Region.Known k : KNOWN) {
                  if (matches(n, k.key) && (best == null || k.key.length() > best.key.length())) {
                     best = k;
                     bestLine = l;
                  }
               }
            }
         }

         if (best != null) {
            set(best.display, bestLine);
         } else {
            for (String l : lines) {
               if (isPlotLine(clean(l))) {
                  plotSeenMs = System.currentTimeMillis();
                  set("The Garden", l);
                  return;
               }
            }

            for (String l : lines) {
               String t = clean(l);
               int i = t.indexOf(9187);
               if (i >= 0) {
                  String name = tidy(t.substring(i + 1));
                  if (!name.isEmpty()) {
                     set(name, l);
                     return;
                  }
               }
            }

            for (String l : lines) {
               String t = clean(l);
               int c = t.indexOf(58);
               if (c > 0 && c + 1 < t.length()) {
                  String head = fold(t.substring(0, c));
                  if (head.equals("area") || head.equals("location")) {
                     String name = tidy(t.substring(c + 1));
                     if (!name.isEmpty()) {
                        set(name, l);
                        return;
                     }
                  }
               }
            }

            set("", "");
            dumpToLog(lines);
         }
      }
   }

   private static String explicitLocation(String line) {
      if (line.startsWith("⏣") || line.startsWith("\uE067")) {
         return line.substring(1).strip();
      }
      int colon = line.indexOf(':');
      if (colon > 0) {
         String label = fold(line.substring(0, colon));
         if (label.equals("area") || label.equals("location")) {
            return line.substring(colon + 1).strip();
         }
      }
      return "";
   }

   private static boolean isPlotLine(String cleanedLine) {
      String n = fold(cleanedLine);
      if (n.isEmpty()) {
         return false;
      }

      if (n.equals("barn")) {
         return true;
      }

      String rest;
      if (n.startsWith("plots")) {
         rest = n.substring(5);
      } else {
         if (!n.startsWith("plot")) {
            return false;
         }

         rest = n.substring(4);
      }

      if (!rest.isEmpty() && !rest.startsWith("barn")) {
         char c = rest.charAt(0);
         return c >= '0' && c <= '9';
      } else {
         return true;
      }
   }

   private static void dumpToLog(List<String> lines) {
      long now = System.currentTimeMillis();
      if (dumps < 8 && now - lastDumpMs >= 30000L) {
         lastDumpMs = now;
         dumps++;
         StringBuilder b = new StringBuilder("[csb] sidebar dump #").append(dumps).append(" (area unknown):");

         for (String l : lines) {
            b.append("\n    | ").append(clean(l));
         }

         LOGGER.warn(b.toString());
      }
   }

   private static void set(String name, String line) {
      area = name;
      folded = fold(name);
      raw = line;
   }

   private static List<String> sidebarLines(Minecraft mc, int max) {
      List<String> out = new ArrayList<>();
      if (mc.level == null) {
         return out;
      }

      try {
         Scoreboard sb = mc.level.getScoreboard();
         Objective obj = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
         if (obj == null) {
            return out;
         }

         Component title = obj.getDisplayName();
         if (title != null) {
            String t = title.getString();
            if (t != null && !t.isBlank()) {
               out.add(t);
            }
         }

         List<PlayerScoreEntry> entries = new ArrayList<>(sb.listPlayerScores(obj));
         entries.sort(Comparator.comparingInt(PlayerScoreEntry::value).reversed());

         for (PlayerScoreEntry e : entries) {
            out.add(renderLine(sb, e));
            if (out.size() >= max) {
               break;
            }
         }
      } catch (Throwable var9) {
      }

      return out;
   }

   private static String renderLine(Scoreboard sb, PlayerScoreEntry e) {
      Component base = e.ownerName();
      if (base == null) {
         base = Component.literal(e.owner() == null ? "" : e.owner());
      }

      PlayerTeam team = null;

      try {
         team = sb.getPlayersTeam(e.owner());
      } catch (Throwable var6) {
      }

      try {
         return PlayerTeam.formatNameForTeam(team, base).getString();
      } catch (Throwable ignored) {
         return base.getString();
      }
   }

   private static List<String> rawDetail(Minecraft mc, int max) {
      List<String> out = new ArrayList<>();
      if (mc.level == null) {
         return out;
      }

      try {
         Scoreboard sb = mc.level.getScoreboard();
         Objective obj = sb.getDisplayObjective(DisplaySlot.SIDEBAR);
         if (obj == null) {
            return out;
         }

         List<PlayerScoreEntry> entries = new ArrayList<>(sb.listPlayerScores(obj));
         entries.sort(Comparator.comparingInt(PlayerScoreEntry::value).reversed());
         int i = 0;

         for (PlayerScoreEntry e : entries) {
            if (i++ >= max) {
               break;
            }

            PlayerTeam team = sb.getPlayersTeam(e.owner());
            out.add(
               " §8  #"
                  + i
                  + " §7v=§f"
                  + e.value()
                  + " §7owner=§f"
                  + cut(vis(e.owner()), 16)
                  + " §7disp=§f"
                  + (e.display() == null ? "null" : cut(vis(e.display().getString()), 16))
                  + (team == null ? " §8(no team)" : " §7pre=§f" + cut(vis(team.getPlayerPrefix() == null ? "" : team.getPlayerPrefix().getString()), 24))
                  + " §7→§f"
                  + cut(vis(renderLine(sb, e)), 24)
            );
         }
      } catch (Throwable var10) {
      }

      return out;
   }

   private static String vis(String s) {
      if (s == null) {
         return "";
      }

      StringBuilder b = new StringBuilder(s.length());

      for (int i = 0; i < s.length(); i++) {
         char c = s.charAt(i);
         if (c == 167) {
            b.append('&');
         } else if (c >= ' ' && c != 127) {
            b.append(c);
         } else {
            b.append('·');
         }
      }

      return b.toString();
   }

   private static String cut(String s, int max) {
      if (s == null) {
         return "";
      }

      String t = s.replace("\n", " ");
      return t.length() <= max ? t : t.substring(0, max) + "…";
   }

   private static String clean(String s) {
      StringBuilder sb = new StringBuilder(s.length());

      for (int i = 0; i < s.length(); i++) {
         char c = s.charAt(i);
         if (c == 167) {
            i++;
         } else if (c >= ' ' && c != 127) {
            sb.append(c);
         }
      }

      return sb.toString().trim();
   }

   private static String tidy(String s) {
      StringBuilder sb = new StringBuilder(s.length());

      for (int i = 0; i < s.length(); i++) {
         char c = s.charAt(i);
         if (Character.isLetterOrDigit(c) || c == ' ' || c == '-' || c == '\'') {
            sb.append(c);
         }
      }

      String t = sb.toString().trim().replaceAll("\\s{2,}", " ");
      String[] parts = t.split(" ");
      StringBuilder keep = new StringBuilder(t.length());
      int words = 0;

      for (String p : parts) {
         if (!p.isEmpty()) {
            if (p.chars().anyMatch(Character::isDigit) || words >= 4) {
               break;
            }

            if (keep.length() > 0) {
               keep.append(' ');
            }

            keep.append(p);
            words++;
         }
      }

      String r = keep.toString().trim();
      return r.length() > 32 ? r.substring(0, 32).trim() : r;
   }

   public static String fold(String s) {
      if (s != null && !s.isEmpty()) {
         String d = Normalizer.normalize(s, Form.NFD);
         StringBuilder sb = new StringBuilder(d.length());

         for (int i = 0; i < d.length(); i++) {
            char c = Character.toLowerCase(d.charAt(i));
            if (c >= 'a' && c <= 'z' || c >= '0' && c <= '9') {
               sb.append(c);
            }
         }

         return sb.toString();
      } else {
         return "";
      }
   }

   private static boolean matches(String foldedLine, String key) {
      if (key.length() >= 8) {
         return foldedLine.contains(key);
      }

      if (foldedLine.equals(key)) {
         return true;
      }

      if (!foldedLine.startsWith(key)) {
         return false;
      }

      String rest = foldedLine.substring(key.length());

      for (int i = 0; i < rest.length(); i++) {
         char c = rest.charAt(i);
         if (c < '0' || c > '9') {
            return false;
         }
      }

      return true;
   }

   public static String summary() {
      return String.format(Locale.ROOT, "area=%s ch=%s raw=%s", area, inCrystalHollows(), raw);
   }

   private record Known(String key, String display, boolean ch) {
   }
}
