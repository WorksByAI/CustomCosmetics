// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.SwingAccess;
import com.customskyblock.addons.mining.gameplay.mixin.FishingHookAccessor;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;

public final class AutoFish {
   private static boolean pendingReel = false;
   private static int reelDelay = 0;
   private static int cooldown = 0;
   private static int reeledHookId = -1;

   private AutoFish() {
   }

   public static void onTick(Minecraft client) {
      AddonConfig cfg = AddonConfig.INSTANCE;
      if (!cfg.autoFish) {
         pendingReel = false;
         cooldown = 0;
         reeledHookId = -1;
      } else if (client.level != null && client.player != null) {
         if (cooldown > 0) {
            cooldown--;
         }

         if (!pendingReel && cooldown <= 0 && ownHookBiting(client)) {
            startReel(client);
         }

         if (pendingReel) {
            reelDelay--;
            if (reelDelay <= 0) {
               pendingReel = false;
               cooldown = 12;
               SwingAccess.swingMainHand(client.player);
               client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
            }
         }
      }
   }

   private static boolean ownHookBiting(Minecraft client) {
      LocalPlayer p = client.player;
      ItemStack main = p.getMainHandItem();
      if (!(main.getItem() instanceof FishingRodItem)) {
         return false;
      }

      List<FishingHook> hooks = client.level
         .getEntitiesOfClass(FishingHook.class, p.getBoundingBox().inflate(48.0), h -> h.isAlive() && h.getPlayerOwner() == p);
      if (hooks.isEmpty()) {
         reeledHookId = -1;
         return false;
      }

      FishingHook hook = hooks.get(0);
      if (hook.getId() == reeledHookId) {
         return false;
      }

      if (!((FishingHookAccessor)hook).csb_gameplay$isBiting()) {
         return false;
      }

      reeledHookId = hook.getId();
      return true;
   }

   private static void startReel(Minecraft client) {
      if (!pendingReel && cooldown <= 0) {
         pendingReel = true;
         int min = Math.max(0, AddonConfig.INSTANCE.autoFishDelayMin);
         int max = Math.max(AddonConfig.INSTANCE.autoFishDelayMax, min + 1);
         if (client.level != null) {
            reelDelay = min + client.level.getRandom().nextInt(max - min + 1);
         } else {
            reelDelay = 4;
         }
      }
   }
}
