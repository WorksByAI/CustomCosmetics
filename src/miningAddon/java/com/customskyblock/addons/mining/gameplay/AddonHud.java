// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.features.hud.HudEditTarget;
import com.customcosmetics.features.hud.HudViewport;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class AddonHud implements HudEditTarget {
   static final AddonHud RADAR = new AddonHud();

   private AddonHud() {}

   @Override public String name() {
      return "Player Radar";
   }

   @Override public boolean enabled() { return true; }
   @Override public boolean hasPreview() { return true; }
   @Override public void draw(GuiGraphicsExtractor graphics) { panel(graphics, true); }

   void render(GuiGraphicsExtractor graphics) {
      if (AddonConfig.INSTANCE.playerRadar) panel(graphics, false);
   }

   @Override public Bounds bounds(int width, int height) {
      int[] size = panel(null, true);
      var cfg = AddonConfig.INSTANCE;
      return new Bounds(cfg.radarOffsetX, cfg.radarOffsetY, size[0], size[1]);
   }

   @Override public float scale() {
      var cfg = AddonConfig.INSTANCE;
      return Math.clamp(cfg.radarScalePercent, 50, 200) / 100f;
   }

   @Override public void scale(double scroll) {
      int percent = Math.clamp(Math.round(scale() * 100) + (int)Math.signum(scroll) * 10, 50, 200);
      AddonConfig.INSTANCE.radarScalePercent = percent;
   }

   @Override public void move(int x, int y, int width, int height) {
      var box = bounds(width, height);
      var cfg = AddonConfig.INSTANCE;
      cfg.radarOffsetX = HudViewport.clamp(x, width, box.width());
      cfg.radarOffsetY = HudViewport.clamp(y, height, box.height());
   }

   @Override public void reset() {
      var cfg = AddonConfig.INSTANCE;
      cfg.radarOffsetX = 238;
      cfg.radarOffsetY = 199;
      cfg.radarScalePercent = AddonConfig.DEFAULT_RADAR_SCALE_PERCENT;
   }

   @Override public void save() { AddonConfig.save(); }

   private int[] panel(GuiGraphicsExtractor graphics, boolean preview) {
      var cfg = AddonConfig.INSTANCE;
      int background = cfg.radarBackground ? Math.round(Math.clamp(cfg.radarBackgroundOpacity, 0, 100) * 255 / 100f) << 24 : 0;
      return PlayerRadar.drawAt(graphics, cfg.radarOffsetX, cfg.radarOffsetY, scale(), background, preview);
   }
}
