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
   private static int ticksWithoutHook;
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

      FishingHook hook = ownHook(client, player);
      if (hook == null) {
         pendingReel = null;
         reeledHook = null;
         if (!cfg.autoFishCast) {
            ticksWithoutHook = 0;
         } else if (castRetry == 0 && ticksWithoutHook++ >= Math.clamp(cfg.autoFishCastDelay, 0, 100)) {
            ticksWithoutHook = 0;
            castRetry = CAST_RETRY_TICKS;
            useRod(client, player);
         }
         return;
      }

      ticksWithoutHook = 0;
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

   private static FishingHook ownHook(Minecraft client, LocalPlayer player) {
      var hooks = client.level.getEntitiesOfClass(FishingHook.class, player.getBoundingBox().inflate(48),
         hook -> hook.isAlive() && hook.getPlayerOwner() == player);
      return hooks.isEmpty() ? null : hooks.getFirst();
   }

   private static void resetWait() {
      pendingReel = null;
      ticksWithoutHook = 0;
   }

   private static void useRod(Minecraft client, LocalPlayer player) {
      SwingAccess.swingMainHand(player);
      client.gameMode.useItem(player, InteractionHand.MAIN_HAND);
   }
}
