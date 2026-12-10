// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientUiAccess;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterInit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;

public final class PlotMenu {
   private static final int[] LAYOUT = new int[]{21, 13, 9, 14, 22, 15, 5, 1, 6, 16, 10, 2, 0, 3, 11, 17, 7, 4, 8, 18, 23, 19, 12, 20, 24};
   private static final int COLS = 5;
   private static final int ROWS = 5;
   private static final int CELLS = LAYOUT.length;
   private static final int CELL_W = 26;
   private static final int CELL_H = 22;
   private static final int GAP = 3;
   private static final int PAD = 8;
   private static final int HEADER_H = 20;
   private static final int FOOTER_H = 18;
   private static final int RULE_GAP = 4;
   private static final int GRID_W = 142;
   private static final int GRID_H = 122;
   private static final int PANEL_W = 158;
   private static final int PANEL_H = 184;
   private static final int GRID_X = 8;
   private static final int GRID_Y = 32;
   private static final int FOOTER_Y = 160;
   private static final int CHIP_H = 14;
   private static final int C_EDGE = 1720951480;
   private static final int C_BG = -435351274;
   private static final int C_RULE = 587202559;
   private static final int C_TITLE = -1379848;
   private static final int C_SUB = -8287076;
   private static final int C_CELL_EDGE = 872415231;
   private static final int C_CELL_BG = 1025188395;
   private static final int C_CELL_TXT = -4602670;
   private static final int C_PEST_EDGE = -1943985;
   private static final int C_PEST_BG = 1245320728;
   private static final int C_PEST_TXT = -14397;
   private static final int C_PEST_DOT = -41121;
   private static final int C_CUR_EDGE = -10234213;
   private static final int C_CUR_BG = 1076916818;
   private static final int C_CUR_TXT = -2623515;
   private static final int C_HOVER_EDGE = -1;
   private static final int C_HOVER_FILL = 536870911;
   private static final int C_BARN_EDGE = -2509732;
   private static final int C_BARN_BG = 3813920;
   private static final int C_BARN_TXT = -662604;
   private static final int C_CHIP_BG = 788529151;
   private static final int C_CHIP_EDGE = 872415231;
   private static final int C_CHIP_TXT = -3418654;
   private static final String[] CHIP_CMD = new String[]{"/desk", "/warp garden", "/setspawn"};
   private static final int CHIP_PAD = 5;
   private static final int CHIP_GAP = 4;

   private PlotMenu() {
   }

   public static void register() {
      ScreenEvents.AFTER_INIT
         .register(
            (AfterInit)(client, screen, w, h) -> {
               if (screen instanceof InventoryScreen) {
                  if (AddonConfig.INSTANCE.gardenMenu) {
                     if (!AddonConfig.INSTANCE.gardenOnlyInGarden || inGarden(client)) {
                        int x = w / 2 + 96 + AddonConfig.INSTANCE.gardenOffsetX;
                        if (x + 158 > w - 2) {
                           x = Math.max(2, w / 2 - 96 - 158 + AddonConfig.INSTANCE.gardenOffsetX);
                        }

                        int y = Math.max(2, h / 2 - 92 + AddonConfig.INSTANCE.gardenOffsetY);
                        Screens.getWidgets(screen)
                           .add(new PlotMenu.Grid(x, y, AddonConfig.INSTANCE.gardenPestHighlight ? readPests() : new int[0], readCurrentPlot()));
                     }
                  }
               }
            }
         );
   }

   private static String chipLabel(int i) {
      return switch (i) {
         case 0 -> Lang.s("书桌", "Desk");
         case 1 -> Lang.s("出生点", "Spawn");
         default -> Lang.s("设点", "Set");
      };
   }

   private static int chipW(Font font, int i) {
      return font.width(chipLabel(i)) + 10;
   }

   private static int[] chipLayout(Font font) {
      int[] xs = new int[CHIP_CMD.length];
      int x = 8;

      for (int i = 0; i < CHIP_CMD.length; i++) {
         xs[i] = x;
         x += chipW(font, i) + 4;
      }

      return xs;
   }

   private static int[] readPests() {
      List<Integer> out = new ArrayList<>();

      for (String line : tabLines()) {
         String t = line.trim();
         if (t.startsWith("Plots:")) {
            String tail = t.substring(6);

            for (String part : tail.split(",")) {
               int n = resolvePlot(part);
               if (n > 0) {
                  out.add(n);
               }
            }
         }
      }

      int[] arr = new int[out.size()];

      for (int i = 0; i < arr.length; i++) {
         arr[i] = out.get(i);
      }

      return arr;
   }

   private static int readCurrentPlot() {
      for (String line : tabLines()) {
         String t = line.trim();
         if (t.startsWith("Plot:")) {
            return resolvePlot(t.substring(5));
         }
      }

      return -1;
   }

   private static String rawPlotLine() {
      for (String line : tabLines()) {
         String t = line.trim();
         if (t.startsWith("Plot:")) {
            return t.substring(5).trim();
         }
      }

      return "";
   }

   private static int resolvePlot(String raw) {
      int n = parseInt(raw);
      if (n > 0) {
         return n;
      }

      String name = normalize(raw);
      if (name.isEmpty()) {
         return -1;
      }

      String map = AddonConfig.INSTANCE.gardenPlotNames;
      if (map != null && !map.isBlank()) {
         for (String pair : map.split("[,;]")) {
            int eq = pair.indexOf(61);
            if (eq > 0 && normalize(pair.substring(0, eq)).equals(name)) {
               int v = parseInt(pair.substring(eq + 1));
               if (v > 0) {
                  return v;
               }
            }
         }

         return -1;
      } else {
         return -1;
      }
   }

   private static int parseInt(String s) {
      StringBuilder sb = new StringBuilder();

      for (int i = 0; i < s.length(); i++) {
         char c = s.charAt(i);
         if (c >= '0' && c <= '9') {
            sb.append(c);
         }
      }

      if (sb.length() != 0 && sb.length() <= 2) {
         try {
            return Integer.parseInt(sb.toString());
         } catch (NumberFormatException e) {
            return -1;
         }
      } else {
         return -1;
      }
   }

   private static List<String> tabLines() {
      List<String> out = new ArrayList<>();
      Minecraft mc = Minecraft.getInstance();

      try {
         if (mc.getConnection() == null) {
            return out;
         }

         for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
            Component name = info.getTabListDisplayName();
            if (name != null) {
               out.add(strip(name.getString()));
            }
         }
      } catch (Throwable var5) {
      }

      return out;
   }

   private static boolean contains(int[] arr, int v) {
      for (int a : arr) {
         if (a == v) {
            return true;
         }
      }

      return false;
   }

   private static void send(String command) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.getConnection() != null) {
         if (AddonConfig.INSTANCE.gardenCloseOnClick) {
            Screen s = ClientUiAccess.screen(mc);
            ClientUiAccess.setScreen(mc, null);
            if (s != null) {
               s.onClose();
            }
         }

         mc.getConnection().send(new ServerboundChatCommandPacket(command.startsWith("/") ? command.substring(1) : command));
      }
   }

   private static boolean inGarden(Minecraft mc) {
      if (Region.inGarden()) {
         return true;
      }

      if (Region.known()) {
         return false;
      }

      List<String> lines = sidebarLines(mc, 40);
      if (lines.isEmpty()) {
         return true;
      }

      for (String l : lines) {
         String n = normalize(strip(l));
         if (n.contains("garden")) {
            return true;
         }

         if (n.equals("barn") || n.startsWith("plot")) {
            return true;
         }
      }

      return false;
   }

   private static List<String> sidebarLines(Minecraft mc, int max) {
      List<String> out = new ArrayList<>();
      if (mc.level == null) {
         return out;
      }

      try {
         Objective obj = mc.level.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
         if (obj == null) {
            return out;
         }

         for (PlayerScoreEntry e : mc.level.getScoreboard().listPlayerScores(obj)) {
            PlayerTeam team = mc.level.getScoreboard().getPlayersTeam(e.owner());
            out.add(PlayerTeam.formatNameForTeam(team, e.ownerName()).getString());
            if (out.size() >= max) {
               break;
            }
         }
      } catch (Throwable var7) {
      }

      return out;
   }

   private static String strip(String s) {
      if (s == null) {
         return "";
      }

      StringBuilder sb = new StringBuilder(s.length());

      for (int i = 0; i < s.length(); i++) {
         char c = s.charAt(i);
         if (c == 167) {
            i++;
         } else if (c >= ' ') {
            sb.append(c);
         }
      }

      return sb.toString().trim();
   }

   private static String normalize(String s) {
      if (s == null) {
         return "";
      }

      StringBuilder sb = new StringBuilder(s.length());

      for (int i = 0; i < s.length(); i++) {
         char c = Character.toLowerCase(s.charAt(i));
         if (Character.isLetterOrDigit(c)) {
            sb.append(c);
         }
      }

      return sb.toString();
   }

   public static List<String> diagnose(Minecraft mc) {
      AddonConfig cfg = AddonConfig.INSTANCE;
      List<String> out = new ArrayList<>();
      out.add("§8[csb] §a花园地块面板 §7诊断");
      out.add(
         " §7启用 §8= "
            + (cfg.gardenMenu ? "§a是" : "§c否")
            + " §8· §7只在花园显示 §8= "
            + (cfg.gardenOnlyInGarden ? "§a是" : "§c否")
            + " §8· §7点完关界面 §8= "
            + (cfg.gardenCloseOnClick ? "§a是" : "§c否")
      );
      int[] pests = readPests();
      if (pests.length == 0) {
         out.add(" §7害虫 §8: §a没有已知害虫");
      } else {
         StringBuilder sb = new StringBuilder();

         for (int i = 0; i < pests.length; i++) {
            if (i > 0) {
               sb.append("§8, §c");
            }

            sb.append(pests[i]);
         }

         out.add(" §7害虫 §8: §c" + pests.length + " §7个地块 §8→ §c" + sb);
      }

      int cur = readCurrentPlot();
      String rawPlot = rawPlotLine();
      out.add(
         " §7当前地块 §8: "
            + (
               cur > 0
                  ? "§a" + cur
                  : (
                     rawPlot.isEmpty()
                        ? "§7未读到 §8(tab 里没有 Plot: 行)"
                        : "§c没解析出来 §8→ §7原文 §f" + rawPlot + " §8(改名了就在配置里加 §f" + rawPlot.replace(" ", "") + "=<地块号>§8)"
                  )
            )
      );
      out.add(" §7布局顺序 §8: §7谷仓在中心，按解锁圈层排（1 在谷仓右侧）");
      if (!cfg.gardenMenu) {
         out.add(" §e→ 面板没开，去 §f配置 → 花园面板 → 启用花园地块面板");
         return out;
      }

      if (!cfg.gardenOnlyInGarden) {
         out.add(" §7→ 没有区域限制，任何地方打开背包都会显示");
         return out;
      }

      if (Region.known()) {
         out.add(" §7区域 §8: §f" + Region.area() + (Region.inGarden() ? " §a→ 在花园，面板会显示" : " §c→ 不在花园，面板被隐藏"));
         return out;
      }

      List<String> lines = sidebarLines(mc, 8);
      if (lines.isEmpty()) {
         out.add(" §7→ 读不到侧边栏 §8（记分板关了或还没进世界）§7 → §afail-open，面板照样显示");
         return out;
      }

      out.add(" §7区域未知，侧边栏前几行 §8：");

      for (String l : lines) {
         out.add(" §8  | §7" + strip(l));
      }

      out.add(" §7→ 上面没有 GARDEN 时面板会被隐藏 §8（§7想一直显示就关掉「只在花园里显示」§8）");
      return out;
   }

   public static List<String> tabReport() {
      List<String> out = new ArrayList<>();
      List<String> lines = tabLines();
      out.add("§8[csb] §7Tab 列表共 §f" + lines.size() + " §7行，含 §fPlot §7的行：");
      int n = 0;

      for (String l : lines) {
         String t = l.trim();
         if (t.toLowerCase(Locale.ROOT).contains("plot")) {
            out.add(" §8  | §7" + t);
            n++;
         }
      }

      if (n == 0) {
         out.add(" §8  （一行都没有 → tab 里没有害虫行，面板不会标红）");
      }

      return out;
   }

   private static final class Grid extends AbstractWidget {
      private final int[] pests;
      private final int current;
      private int hoverCell = -1;
      private int hoverChip = -1;

      Grid(int x, int y, int[] pests, int current) {
         super(x, y, 158, 184, Component.literal(Lang.s("花园地块", "Garden plots")));
         this.pests = pests == null ? new int[0] : pests;
         this.current = current;
      }

      protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
         Font font = Minecraft.getInstance().font;
         int mx = mouseX - this.getX();
         int my = mouseY - this.getY();
         g.pose().pushMatrix();
         g.pose().translate(this.getX(), this.getY());
         g.fill(0, 0, 158, 184, 1720951480);
         g.fill(1, 1, 157, 183, -435351274);
         g.fill(8, 25, 150, 26, 587202559);
         g.fill(8, 156, 150, 157, 587202559);
         g.text(font, Lang.s("花园地块", "Garden plots"), 8, 13, -1379848, true);
         this.hoverCell = -1;
         this.hoverChip = -1;

         for (int i = 0; i < PlotMenu.CELLS; i++) {
            int cx = 8 + i % 5 * 29;
            int cy = 32 + i / 5 * 25;
            int num = PlotMenu.LAYOUT[i];
            boolean barn = num == 0;
            boolean pest = !barn && PlotMenu.contains(this.pests, num);
            boolean cur = !barn && this.current == num;
            boolean hov = mx >= cx && mx < cx + 26 && my >= cy && my < cy + 22;
            if (hov) {
               this.hoverCell = i;
            }

            int edge = barn ? -2509732 : (pest ? -1943985 : (cur ? -10234213 : 872415231));
            int bg = barn ? 3813920 : (pest ? 1245320728 : (cur ? 1076916818 : 1025188395));
            int txt = barn ? -662604 : (pest ? -14397 : (cur ? -2623515 : -4602670));
            g.fill(cx, cy, cx + 26, cy + 22, edge);
            g.fill(cx + 1, cy + 1, cx + 26 - 1, cy + 22 - 1, bg);
            if (hov) {
               g.fill(cx + 1, cy + 1, cx + 26 - 1, cy + 22 - 1, 536870911);
               g.fill(cx, cy, cx + 26, cy + 1, -1);
               g.fill(cx, cy + 22 - 1, cx + 26, cy + 22, -1);
               g.fill(cx, cy, cx + 1, cy + 22, -1);
               g.fill(cx + 26 - 1, cy, cx + 26, cy + 22, -1);
            }

            g.centeredText(font, barn ? Lang.s("谷仓", "Barn") : String.valueOf(num), cx + 13, cy + 6, txt);
            if (pest) {
               g.fill(cx + 26 - 5, cy + 2, cx + 26 - 2, cy + 5, -41121);
            }
         }

         int[] chipX = PlotMenu.chipLayout(font);

         for (int i = 0; i < PlotMenu.CHIP_CMD.length; i++) {
            int cx = chipX[i];
            int cw = PlotMenu.chipW(font, i);
            int cy = 160;
            boolean hov = mx >= cx && mx < cx + cw && my >= cy && my < cy + 14;
            if (hov) {
               this.hoverChip = i;
            }

            g.fill(cx, cy, cx + cw, cy + 14, hov ? -1 : 872415231);
            g.fill(cx + 1, cy + 1, cx + cw - 1, cy + 14 - 1, hov ? 1308622847 : 788529151);
            g.centeredText(font, PlotMenu.chipLabel(i), cx + cw / 2, cy + 3, -3418654);
         }

         String right;
         if (this.hoverCell >= 0) {
            int hn = PlotMenu.LAYOUT[this.hoverCell];
            right = hn == 0 ? "/plottp barn" : "/plottp " + hn;
         } else if (this.hoverChip >= 0) {
            right = PlotMenu.CHIP_CMD[this.hoverChip];
         } else if (this.pests.length > 0) {
            right = Lang.s("§c" + this.pests.length + " 个地块有害虫", this.pests.length + " plot(s) infested");
         } else {
            right = Lang.s("无已知害虫", "no known pests");
         }

         int rw = font.width(right);
         g.text(font, right, 150 - rw, 13, this.hoverCell < 0 && this.hoverChip < 0 ? -8287076 : -1379848, true);
         g.pose().popMatrix();
      }

      public void onClick(MouseButtonEvent event, boolean doubled) {
         int mx = (int)Math.round(event.x()) - this.getX();
         int my = (int)Math.round(event.y()) - this.getY();
         int cell = cellAt(mx, my);
         if (cell >= 0) {
            int num = PlotMenu.LAYOUT[cell];
            PlotMenu.send(num == 0 ? "/plottp barn" : "/plottp " + num);
         } else {
            int chip = chipAt(mx, my);
            if (chip >= 0) {
               PlotMenu.send(PlotMenu.CHIP_CMD[chip]);
            }
         }
      }

      private static int cellAt(int mx, int my) {
         for (int i = 0; i < PlotMenu.CELLS; i++) {
            int cx = 8 + i % 5 * 29;
            int cy = 32 + i / 5 * 25;
            if (mx >= cx && mx < cx + 26 && my >= cy && my < cy + 22) {
               return i;
            }
         }

         return -1;
      }

      private static int chipAt(int mx, int my) {
         Font font = Minecraft.getInstance().font;
         int[] xs = PlotMenu.chipLayout(font);
         if (my >= 160 && my < 174) {
            for (int i = 0; i < PlotMenu.CHIP_CMD.length; i++) {
               if (mx >= xs[i] && mx < xs[i] + PlotMenu.chipW(font, i)) {
                  return i;
               }
            }

            return -1;
         } else {
            return -1;
         }
      }

      protected void updateWidgetNarration(NarrationElementOutput output) {
         this.defaultButtonNarrationText(output);
      }
   }
}
