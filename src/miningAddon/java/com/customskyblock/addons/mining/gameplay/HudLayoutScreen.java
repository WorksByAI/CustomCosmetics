// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientInput;
import com.customcosmetics.compatibility.ClientUiAccess;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class HudLayoutScreen extends Screen {
   private static final int DIM = 1711276032;
   private static final int EDGE_IDLE = 1090519039;
   private static final int EDGE_HOT = -13227;
   private final Screen parent;
   private int rx;
   private int ry;
   private int sx;
   private int sy;
   private int nx;
   private int ny;
   private int vx;
   private int vy;
   private int[] radarBox = new int[]{120, 60};
   private int[] statsBox = new int[]{120, 30};
   private int[] notifyBox = new int[]{120, 40};
   private int[] navBox = new int[]{0, 0, 120, 40};
   private int drag = 0;
   private double grabX;
   private double grabY;
   private final List<Renderable> paints = new ArrayList<>();

   public HudLayoutScreen(Screen parent) {
      super(Component.literal(Lang.s("HUD 布局", "HUD Layout")));
      this.parent = parent;
      AddonConfig cfg = AddonConfig.INSTANCE;
      this.rx = cfg.radarOffsetX;
      this.ry = cfg.radarOffsetY;
      this.sx = cfg.statsOffsetX;
      this.sy = cfg.statsOffsetY;
      this.nx = cfg.notifyOffsetX;
      this.ny = cfg.notifyOffsetY;
      this.vx = cfg.structNavOffsetX;
      this.vy = cfg.structNavOffsetY;
   }

   protected void init() {
      int y = this.height - 28;
      this.paints.clear();
      this.paints
         .add(
            (Renderable)this.addRenderableWidget(
               Button.builder(Component.literal(Lang.s("完成", "Done")), b -> this.onClose()).bounds(this.width / 2 - 154, y, 150, 20).build()
            )
         );
      this.paints.add((Renderable)this.addRenderableWidget(Button.builder(Component.literal(Lang.s("重置位置", "Reset positions")), b -> {
         AddonConfig cfg = AddonConfig.INSTANCE;
         this.rx = 238;
         this.ry = 199;
         this.sx = 8;
         this.sy = 60;
         this.nx = 8;
         this.ny = 8;
         this.vx = -6;
         this.vy = 6;
         cfg.radarScalePercent = 88;
         cfg.statsScalePercent = 100;
         cfg.notifyScalePercent = 100;
         cfg.structNavScalePercent = 100;
         this.commit();
      }).bounds(this.width / 2 + 4, y, 150, 20).build()));
   }

   public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
      g.fill(0, 0, this.width, this.height, 1711276032);
      AddonConfig cfg = AddonConfig.INSTANCE;
      String hint = Lang.s(
         "拖动元素摆放位置 · 滚轮缩放 · 面板上的 [暂停 / 重置] 可以直接点 · Esc 保存并返回", "Drag to place · scroll to scale · click [Pause / Reset] on the panel · Esc to save"
      );
      g.text(this.font, hint, this.width / 2 - this.font.width(hint) / 2, 8, -2236963, true);
      StatsHud.PREVIEW_PLACEHOLDER = true;

      try {
         this.radarBox = PlayerRadar.drawAt(g, this.rx, this.ry, cfg.radarScalePercent / 100.0F, cfg.radarBackground, true);
         this.statsBox = StatsHud.drawAt(g, this.sx, this.sy, cfg.statsScalePercent / 100.0F, cfg.statsBackground, mouseX, mouseY);
         this.notifyBox = NotifyHud.drawAt(g, this.nx, this.ny, cfg.notifyScalePercent / 100.0F, cfg.notifyBackground, true);
         this.navBox = StructureScan.drawNav(g, Minecraft.getInstance(), this.vx, this.vy, cfg.structNavScalePercent / 100.0F);
         if (this.navBox[2] <= 0) {
            int pw = 118;
            int ph = 46;
            int px = this.vx < 0 ? this.width + this.vx - pw : this.vx;
            int py = this.vy < 0 ? this.height + this.vy - ph : this.vy;
            this.navBox = new int[]{px, py, pw, ph};
            g.fill(px, py, px + pw, py + ph, 1073741824);
            g.text(this.font, Lang.s("§7结构导航 §8(仅在矿洞内有内容)", "§7Structure radar §8(Crystal Hollows only)"), px + 4, py + 4, -5592406, true);
         }
      } finally {
         StatsHud.PREVIEW_PLACEHOLDER = false;
      }

      boolean hotRadar = this.drag == 1 || this.drag == 0 && inside(mouseX, mouseY, this.rx, this.ry, this.radarBox);
      boolean hotStats = this.drag == 2 || this.drag == 0 && inside(mouseX, mouseY, this.sx, this.sy, this.statsBox);
      boolean hotNotify = this.drag == 3 || this.drag == 0 && inside(mouseX, mouseY, this.nx, this.ny, this.notifyBox);
      boolean hotNav = this.drag == 4 || this.drag == 0 && this.overNavigation(mouseX, mouseY);
      this.outline(g, this.rx, this.ry, this.radarBox, hotRadar);
      this.outline(g, this.sx, this.sy, this.statsBox, hotStats);
      this.outline(g, this.nx, this.ny, this.notifyBox, hotNotify);
      this.outline(g, this.navBox[0], this.navBox[1], this.navBox[2], this.navBox[3], hotNav);
      if (hotRadar) {
         this.tag(g, this.rx, this.ry, Lang.s("玩家雷达", "Player Radar"));
      }

      if (hotStats) {
         this.tag(g, this.sx, this.sy, Lang.s("统计面板", "Stats panel"));
      }

      if (hotNotify) {
         this.tag(g, this.nx, this.ny, Lang.s("功能状态", "Feature status"));
      }

      if (hotNav) {
         this.tag(g, this.navBox[0], this.navBox[1], Lang.s("结构导航", "Structure radar"));
      }

      String pos = Lang.s("雷达 ", "Radar ")
         + this.rx
         + ", "
         + this.ry
         + "  "
         + cfg.radarScalePercent
         + "%"
         + Lang.s("　｜　统计 ", "   |   Stats ")
         + this.sx
         + ", "
         + this.sy
         + "  "
         + cfg.statsScalePercent
         + "%"
         + Lang.s("　｜　提示 ", "   |   Notify ")
         + this.nx
         + ", "
         + this.ny
         + "  "
         + cfg.notifyScalePercent
         + "%"
         + Lang.s("　｜　结构 ", "   |   Radar ")
         + this.navBox[0]
         + ", "
         + this.navBox[1]
         + "  "
         + cfg.structNavScalePercent
         + "%";
      g.text(this.font, pos, this.width / 2 - this.font.width(pos) / 2, this.height - 42, -6710887, true);

      for (Renderable r : this.paints) {
         r.extractRenderState(g, mouseX, mouseY, partialTick);
      }
   }

   private void outline(GuiGraphicsExtractor g, int x, int y, int[] size, boolean hot) {
      this.outline(g, x, y, size[0], size[1], hot);
   }

   private void outline(GuiGraphicsExtractor g, int x, int y, int width, int height, boolean hot) {
      g.outline(x - 1, y - 1, width + 2, height + 2, hot ? EDGE_HOT : EDGE_IDLE);
   }

   private boolean overNavigation(double x, double y) {
      return x >= navBox[0] && x < navBox[0] + navBox[2] && y >= navBox[1] && y < navBox[1] + navBox[3];
   }

   private void tag(GuiGraphicsExtractor g, int x, int y, String label) {
      g.text(this.font, label, x, y - 11, -13227, true);
   }

   private static boolean inside(double mx, double my, int x, int y, int[] size) {
      return mx >= x && mx <= x + size[0] && my >= y && my <= y + size[1];
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      if (super.mouseClicked(event, doubleClick)) {
         return true;
      } else if (event.button() != ClientInput.MOUSE_LEFT) {
         return false;
      } else {
         double mx = event.x();
         double my = event.y();
         if (ProfitTracker.clickAt(mx, my)) {
            return true;
         } else if (this.overNavigation(mx, my)) {
            this.drag = 4;
            this.grabX = mx - this.navBox[0];
            this.grabY = my - this.navBox[1];
            return true;
         } else if (inside(mx, my, this.nx, this.ny, this.notifyBox)) {
            this.drag = 3;
            this.grabX = mx - this.nx;
            this.grabY = my - this.ny;
            return true;
         } else if (inside(mx, my, this.sx, this.sy, this.statsBox)) {
            this.drag = 2;
            this.grabX = mx - this.sx;
            this.grabY = my - this.sy;
            return true;
         } else if (inside(mx, my, this.rx, this.ry, this.radarBox)) {
            this.drag = 1;
            this.grabX = mx - this.rx;
            this.grabY = my - this.ry;
            return true;
         } else {
            return false;
         }
      }
   }

   public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
      if (this.drag == 0 || event.button() != ClientInput.MOUSE_LEFT) {
         return super.mouseDragged(event, dx, dy);
      }

      int tx = (int)Math.round(event.x() - this.grabX);
      int ty = (int)Math.round(event.y() - this.grabY);
      if (this.drag == 1) {
         this.rx = clamp(tx, 0, Math.max(0, this.width - this.radarBox[0]));
         this.ry = clamp(ty, 0, Math.max(0, this.height - this.radarBox[1]));
      } else if (this.drag == 2) {
         this.sx = clamp(tx, 0, Math.max(0, this.width - this.statsBox[0]));
         this.sy = clamp(ty, 0, Math.max(0, this.height - this.statsBox[1]));
      } else if (this.drag == 3) {
         this.nx = clamp(tx, 0, Math.max(0, this.width - this.notifyBox[0]));
         this.ny = clamp(ty, 0, Math.max(0, this.height - this.notifyBox[1]));
      } else {
         this.vx = clamp(tx, 0, Math.max(0, this.width - this.navBox[2]));
         this.vy = clamp(ty, 0, Math.max(0, this.height - this.navBox[3]));
      }

      return true;
   }

   public boolean mouseReleased(MouseButtonEvent event) {
      if (this.drag != 0 && event.button() == ClientInput.MOUSE_LEFT) {
         this.drag = 0;
         this.commit();
         return true;
      } else {
         return super.mouseReleased(event);
      }
   }

   public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
      if (scrollY == 0.0) {
         return super.mouseScrolled(mx, my, scrollX, scrollY);
      }

      int step = scrollY > 0.0 ? 5 : -5;
      AddonConfig cfg = AddonConfig.INSTANCE;
      if (this.overNavigation(mx, my)) {
         cfg.structNavScalePercent = clamp(cfg.structNavScalePercent + step, 50, 200);
      } else if (inside(mx, my, this.nx, this.ny, this.notifyBox)) {
         cfg.notifyScalePercent = clamp(cfg.notifyScalePercent + step, 50, 200);
      } else if (inside(mx, my, this.sx, this.sy, this.statsBox)) {
         cfg.statsScalePercent = clamp(cfg.statsScalePercent + step, 50, 200);
      } else {
         if (!inside(mx, my, this.rx, this.ry, this.radarBox)) {
            return super.mouseScrolled(mx, my, scrollX, scrollY);
         }

         cfg.radarScalePercent = clamp(cfg.radarScalePercent + step, 50, 200);
      }

      this.commit();
      return true;
   }

   private void commit() {
      AddonConfig cfg = AddonConfig.INSTANCE;
      cfg.radarOffsetX = this.rx;
      cfg.radarOffsetY = this.ry;
      cfg.statsOffsetX = this.sx;
      cfg.statsOffsetY = this.sy;
      cfg.notifyOffsetX = this.nx;
      cfg.notifyOffsetY = this.ny;
      cfg.structNavOffsetX = this.vx;
      cfg.structNavOffsetY = this.vy;
      AddonConfig.save();
   }

   public void onClose() {
      this.commit();
      ClientUiAccess.setScreen(Minecraft.getInstance(), this.parent);
   }

   public boolean isPauseScreen() {
      return false;
   }

   private static int clamp(int v, int lo, int hi) {
      return v < lo ? lo : Math.min(v, hi);
   }
}
