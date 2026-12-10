// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.features.hud.HudEditTarget;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class AddonHud implements HudEditTarget {
   static final AddonHud RADAR = new AddonHud(true);
   static final AddonHud REGION = new AddonHud(false);
   private final boolean radar;

   private AddonHud(boolean radar) { this.radar = radar; }

   @Override public String name() {
      return radar ? Lang.s("玩家雷达", "Player Radar") : Lang.s("区域 HUD", "Region HUD");
   }

   @Override public boolean enabled() { return true; }
   @Override public boolean hasPreview() { return true; }
   @Override public void draw(GuiGraphicsExtractor graphics) { panel(graphics, true); }

   void render(GuiGraphicsExtractor graphics) {
      var cfg = AddonConfig.INSTANCE;
      if (radar ? cfg.playerRadar : cfg.regionHud) panel(graphics, false);
   }

   @Override public Bounds bounds(int width, int height) {
      int[] size = panel(null, true);
      return new Bounds(x(), y(), size[0], size[1]);
   }

   @Override public float scale() {
      var cfg = AddonConfig.INSTANCE;
      return Math.clamp(radar ? cfg.radarScalePercent : cfg.statsScalePercent, 50, 200) / 100f;
   }

   @Override public void scale(double scroll) {
      int percent = Math.clamp(Math.round(scale() * 100) + (int)Math.signum(scroll) * 10, 50, 200);
      if (radar) AddonConfig.INSTANCE.radarScalePercent = percent;
      else AddonConfig.INSTANCE.statsScalePercent = percent;
   }

   @Override public void move(int x, int y, int width, int height) {
      var box = bounds(width, height);
      place(Math.clamp(x, 0, Math.max(0, width - box.width())), Math.clamp(y, 0, Math.max(0, height - box.height())));
   }

   @Override public void reset() {
      place(radar ? 238 : 8, radar ? 199 : 60);
      if (radar) AddonConfig.INSTANCE.radarScalePercent = AddonConfig.DEFAULT_RADAR_SCALE_PERCENT;
      else AddonConfig.INSTANCE.statsScalePercent = 100;
   }

   @Override public void save() { AddonConfig.save(); }

   private int x() {
      var cfg = AddonConfig.INSTANCE;
      return radar ? cfg.radarOffsetX : cfg.statsOffsetX;
   }

   private int y() {
      var cfg = AddonConfig.INSTANCE;
      return radar ? cfg.radarOffsetY : cfg.statsOffsetY;
   }

   private void place(int x, int y) {
      var cfg = AddonConfig.INSTANCE;
      if (radar) {
         cfg.radarOffsetX = x;
         cfg.radarOffsetY = y;
      } else {
         cfg.statsOffsetX = x;
         cfg.statsOffsetY = y;
      }
   }

   private int[] panel(GuiGraphicsExtractor graphics, boolean preview) {
      var cfg = AddonConfig.INSTANCE;
      boolean backdrop = radar ? cfg.radarBackground : cfg.statsBackground;
      int opacity = radar ? cfg.radarBackgroundOpacity : cfg.statsBackgroundOpacity;
      int background = backdrop ? Math.round(Math.clamp(opacity, 0, 100) * 255 / 100f) << 24 : 0;
      return radar ? PlayerRadar.drawAt(graphics, x(), y(), scale(), background, preview)
         : RegionHud.drawAt(graphics, x(), y(), scale(), background, preview);
   }
}
