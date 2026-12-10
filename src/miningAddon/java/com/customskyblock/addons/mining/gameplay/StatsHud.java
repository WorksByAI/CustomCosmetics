// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class StatsHud {
   private StatsHud() {}

   static int[] drawAt(GuiGraphicsExtractor g, int offX, int offY, float s, int background, boolean preview) {
      List<String> lines = lines(preview);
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
      int[] size = {Math.max(1, (int)Math.ceil(w * s)), Math.max(1, (int)Math.ceil(h * s))};
      if (g == null) return size;
      g.pose().pushMatrix();
      g.pose().translate(offX, offY);
      g.pose().scale(s, s);
      if (background != 0) {
         g.fill(0, 0, w, h, background);
      }

      int y = 3;

      for (int i = 0; i < lines.size(); i++) {
         g.text(font, lines.get(i), 3, y, -1, true);

         y += lineH;
      }

      g.pose().popMatrix();
      return size;
   }

   private static List<String> lines(boolean preview) {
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

      String region = Region.hudLine();
      if (region != null) {
         out.add(region);
      }

      if (out.isEmpty() && preview) {
         out.add(Lang.s("§b水晶 §f4.8§8/§f5.0 §7块/秒", "§bCrystal §f4.8§8/§f5.0 §7blk/s"));
         out.add(Lang.s("§b挖矿 §f19.6 §7包/秒", "§bNuke §f19.6 §7pkt/s"));
      }

      return out;
   }
}
