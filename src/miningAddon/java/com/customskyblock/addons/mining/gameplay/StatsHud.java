// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientUiAccess;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public final class StatsHud {
   private static final Identifier ID = Identifier.fromNamespaceAndPath("csb_nearby_mining", "stats");
   private static final int PAD = 3;
   private static final int LINE_GAP = 1;
   private static final int BG = -1610612736;
   private static int buttonLine = -1;
   public static boolean PREVIEW_PLACEHOLDER = false;

   private StatsHud() {
   }

   public static void register() {
      HudElementRegistry.addLast(ID, StatsHud::extract);
   }

   private static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
      Minecraft mc = Minecraft.getInstance();
      AddonConfig cfg = AddonConfig.INSTANCE;
      if (mc.player != null) {
         if (ClientUiAccess.screen(mc) == null) {
            if (!mc.gui.hud.isHidden()) {
               drawAt(g, cfg.statsOffsetX, cfg.statsOffsetY, cfg.statsScalePercent / 100.0F, cfg.statsBackground);
            }
         }
      }
   }

   public static int[] drawAt(GuiGraphicsExtractor g, int offX, int offY, float s, boolean bg) {
      return drawAt(g, offX, offY, s, bg, -1, -1);
   }

   public static int[] drawAt(GuiGraphicsExtractor g, int offX, int offY, float s, boolean bg, int mouseX, int mouseY) {
      List<String> lines = lines();
      if (lines.isEmpty()) {
         return new int[]{0, 0};
      }

      Font font = Minecraft.getInstance().font;
      int lineH = 9 + 1;
      int textW = 0;

      for (String l : lines) {
         textW = Math.max(textW, font.width(l));
      }

      int w = textW + 6;
      int h = lines.size() * lineH + 6 - 1;
      g.pose().pushMatrix();
      g.pose().translate(offX, offY);
      g.pose().scale(s, s);
      if (bg) {
         g.fill(0, 0, w, h, -1610612736);
      }

      int y = 3;

      for (int i = 0; i < lines.size(); i++) {
         if (i == buttonLine) {
            ProfitTracker.drawButtonLine(g, font, 3, y, offX, offY, s, mouseX, mouseY);
         } else {
            g.text(font, lines.get(i), 3, y, -1, true);
         }

         y += lineH;
      }

      g.pose().popMatrix();
      return new int[]{Math.max(1, (int)(w * s)), Math.max(1, (int)(h * s))};
   }

   public static List<String> lines() {
      AddonConfig cfg = AddonConfig.INSTANCE;
      List<String> out = new ArrayList<>(2);
      if (cfg.powderNuker && (cfg.nukeStats || PowderNuker.blocked())) {
         String n = PowderNuker.statsLine();
         if (n != null && !n.isEmpty()) {
            out.add(n);
         }
      }

      if (CrystalMiner.active() && (cfg.crystalStats || CrystalMiner.blocked())) {
         String c = CrystalMiner.statsLine();
         if (c != null && !c.isEmpty()) {
            out.add(c);
         }
      }

      int profitStart = out.size();
      List<String> profit = ProfitTracker.hudLines();
      out.addAll(profit);
      buttonLine = profit.size() > 5 ? profitStart + 5 : -1;
      String region = Region.hudLine();
      if (region != null) {
         out.add(region);
      }

      if (out.isEmpty() && PREVIEW_PLACEHOLDER) {
         out.add(Lang.s("§b水晶 §f4.8§8/§f5.0 §7块/秒", "§bCrystal §f4.8§8/§f5.0 §7blk/s"));
         out.add(Lang.s("§b挖矿 §f19.6 §7包/秒", "§bNuke §f19.6 §7pkt/s"));
      }

      return out;
   }
}
