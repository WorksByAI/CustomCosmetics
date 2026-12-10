// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class RegionHud {
   private RegionHud() {}

   static int[] drawAt(GuiGraphicsExtractor g, int offX, int offY, float s, int background, boolean preview) {
      String line = line(preview);
      if (line == null) return new int[]{0, 0};
      Font font = Minecraft.getInstance().font;
      int w = font.width(line) + 6;
      int h = font.lineHeight + 6;
      int[] size = {Math.max(1, (int)Math.ceil(w * s)), Math.max(1, (int)Math.ceil(h * s))};
      if (g == null) return size;
      g.pose().pushMatrix();
      g.pose().translate(offX, offY);
      g.pose().scale(s, s);
      if (background != 0) {
         g.fill(0, 0, w, h, background);
      }

      g.text(font, line, 3, 3, -1, true);
      g.pose().popMatrix();
      return size;
   }

   private static String line(boolean preview) {
      String region = Region.hudLine();
      if (region != null) return region;
      return preview ? Lang.s("§7区域 §f水晶矿洞", "§7Area §fCrystal Hollows") : null;
   }
}
