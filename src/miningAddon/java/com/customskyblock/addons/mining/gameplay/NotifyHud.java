// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientUiAccess;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public final class NotifyHud {
   private static final Identifier ID = Identifier.fromNamespaceAndPath("csb_nearby_mining", "notify");
   private static final int PAD = 3;
   private static final int LINE_GAP = 1;
   private static final int BG = -1610612736;
   private static final long FLASH_MS = 700L;
   private static final List<NotifyHud.Entry> entries = new ArrayList<>();

   private static void add(String zh, String en, BooleanSupplier state) {
      entries.add(new NotifyHud.Entry(zh, en, state));
   }

   private NotifyHud() {
   }

   public static void register() {
      HudElementRegistry.addLast(ID, NotifyHud::extract);
   }

   public static void pulse(String name) {
      long until = System.currentTimeMillis() + 700L;

      for (NotifyHud.Entry e : entries) {
         if (Lang.s(e.zh, e.en).equals(name)) {
            e.flashUntil = until;
            return;
         }
      }
   }

   private static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
      Minecraft mc = Minecraft.getInstance();
      AddonConfig cfg = AddonConfig.INSTANCE;
      if (mc.player != null) {
         if (ClientUiAccess.screen(mc) == null) {
            if (!mc.gui.hud.isHidden()) {
               drawAt(g, cfg.notifyOffsetX, cfg.notifyOffsetY, cfg.notifyScalePercent / 100.0F, cfg.notifyBackground, false);
            }
         }
      }
   }

   public static int[] drawAt(GuiGraphicsExtractor g, int offX, int offY, float s, boolean bg, boolean preview) {
      AddonConfig cfg = AddonConfig.INSTANCE;
      boolean hideOff = cfg.notifyHideOff;
      long now = System.currentTimeMillis();
      List<String> lines = new ArrayList<>(entries.size());

      for (NotifyHud.Entry e : entries) {
         boolean on = e.state.getAsBoolean();
         boolean hot = now < e.flashUntil;
         if (on || !hideOff || hot) {
            String name = Lang.s(e.zh, e.en);
            String dot = on ? "§a● " : "§8○ ";
            String color = hot ? "§e" : (on ? "§f" : "§7");
            lines.add(dot + color + name);
         }
      }

      if (lines.isEmpty() && preview) {
         lines.add("§a● §f" + Lang.s("粉末 Nuker", "Powder Nuker"));
         lines.add("§8○ §7" + Lang.s("箱子透视", "Chest ESP"));
         lines.add("§a● §f" + Lang.s("随机猫叫", "Random Meow"));
      }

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

      for (String l : lines) {
         g.text(font, l, 3, y, -1, true);
         y += lineH;
      }

      g.pose().popMatrix();
      return new int[]{Math.max(1, (int)(w * s)), Math.max(1, (int)(h * s))};
   }

   static {
      add("粉末 Nuker", "Powder Nuker", () -> AddonConfig.INSTANCE.powderNuker);
      add("自动开箱", "Auto chest", () -> AddonConfig.INSTANCE.powderOpenChest);
      add("矮人矿工", "Dwarven Miner", () -> AddonConfig.INSTANCE.dwarvenMiner);
      add("宝石矿工", "Gem Miner", () -> AddonConfig.INSTANCE.gemMiner);
      add("矿块矿工", "Ore Miner", () -> AddonConfig.INSTANCE.oreMiner);
      add("冰洞矿工", "Metal Miner", () -> AddonConfig.INSTANCE.metalMiner);
      add("软方块 Nuker", "Soft Block Nuker", () -> AddonConfig.INSTANCE.softBlockNuker);
      add("Xray 透视", "Xray", () -> AddonConfig.INSTANCE.xray);
      add("箱子透视", "Chest ESP", () -> AddonConfig.INSTANCE.chestEsp);
      add("尸体透视", "Corpse ESP", () -> AddonConfig.INSTANCE.corpseEsp);
      add("玩家名牌", "Player Nametag", () -> AddonConfig.INSTANCE.playerNametag);
      add("玩家雷达", "Player Radar", () -> AddonConfig.INSTANCE.playerRadar);
      add("长按左键", "Hold Left Click", HoldLeftClick::isEnabled);
      add("自动收杆(lasso)", "Auto Reel", () -> AddonConfig.INSTANCE.autoReel);
      add("自动钓鱼", "Auto Fish", () -> AddonConfig.INSTANCE.autoFish);
      add("随机猫叫", "Random Meow", () -> AddonConfig.INSTANCE.meowEnabled);
   }

   private static final class Entry {
      final String zh;
      final String en;
      final BooleanSupplier state;
      long flashUntil;

      Entry(String zh, String en, BooleanSupplier state) {
         this.zh = zh;
         this.en = en;
         this.state = state;
      }
   }
}
