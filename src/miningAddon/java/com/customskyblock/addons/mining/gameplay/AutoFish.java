// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.compatibility.SwingAccess;
import com.customskyblock.addons.mining.gameplay.mixin.FishingHookAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.FishingRodItem;

public final class AutoFish {
   private static final int CAST_RETRY_TICKS = 60;
   private static LocalPlayer previousPlayer;
   private static ClientLevel previousLevel;
   private static int previousSlot = -1;
   private static FishingHook pendingReel;
   private static FishingHook reeledHook;
   private static int ticksUntilReel;
   private static int ticksUntilCast = -1;
   private static int castRetry;

   private AutoFish() {}

   public static void onTick(Minecraft client) {
      var cfg = AddonConfig.INSTANCE;
      LocalPlayer player = client.player;
      int slot = player == null ? -1 : player.getInventory().getSelectedSlot();
      if (player != previousPlayer || client.level != previousLevel || slot != previousSlot) {
         previousPlayer = player;
         previousLevel = client.level;
         previousSlot = slot;
         castRetry = 0;
         reeledHook = null;
         resetWait();
      }
      if (castRetry > 0) castRetry--;
      if (!cfg.autoFish || player == null || client.level == null || client.gameMode == null || !player.isAlive()
            || player.isSpectator() || !(player.getMainHandItem().getItem() instanceof FishingRodItem)
            || ClientUiAccess.screen(client) != null || ClientUiAccess.hasOverlay(client) || !client.isWindowActive()
            || client.options.keyUse.isDown()) {
         resetWait();
         return;
      }

      FishingHook hook = player.fishing;
      if (hook == null || !hook.isAlive()) {
         pendingReel = null;
         reeledHook = null;
         if (!cfg.autoFishCast) {
            ticksUntilCast = -1;
         } else if (castRetry == 0) {
            if (ticksUntilCast < 0) {
               int min = Math.clamp(Math.min(cfg.autoFishCastDelayMin, cfg.autoFishCastDelayMax), 0, AddonConfig.MAX_FISH_CAST_DELAY_TICKS);
               int max = Math.clamp(Math.max(cfg.autoFishCastDelayMin, cfg.autoFishCastDelayMax), 0, AddonConfig.MAX_FISH_CAST_DELAY_TICKS);
               ticksUntilCast = min + client.level.getRandom().nextInt(max - min + 1);
            }
            if (ticksUntilCast-- == 0) {
               castRetry = CAST_RETRY_TICKS;
               useRod(client, player);
            }
         }
         return;
      }

      ticksUntilCast = -1;
      castRetry = 0;
      if (hook != pendingReel) {
         pendingReel = null;
         if (hook == reeledHook || !((FishingHookAccessor)hook).csb_gameplay$isBiting()) return;
         pendingReel = hook;
         int min = Math.clamp(cfg.autoFishDelayMin, 0, 40);
         int max = Math.clamp(cfg.autoFishDelayMax, min, 60);
         ticksUntilReel = min + client.level.getRandom().nextInt(max - min + 1);
      }
      if (ticksUntilReel-- == 0) {
         pendingReel = null;
         reeledHook = hook;
         useRod(client, player);
      }
   }

   private static void resetWait() {
      pendingReel = null;
      ticksUntilCast = -1;
   }

   private static void useRod(Minecraft client, LocalPlayer player) {
      SwingAccess.swingMainHand(player);
      client.gameMode.useItem(player, InteractionHand.MAIN_HAND);
   }
}
