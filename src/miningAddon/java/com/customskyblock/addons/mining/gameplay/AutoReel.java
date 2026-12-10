// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.SwingAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Display.TextDisplay;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;

public class AutoReel {
   private static boolean pendingReel = false;
   private static int reelDelay = 0;
   private static int cooldown = 0;

   public static void onActionBar(String text) {
      if (text != null && text.contains("Reel")) {
         startReel(Minecraft.getInstance());
      }
   }

   public static void onTick(Minecraft client) {
      AddonConfig cfg = AddonConfig.INSTANCE;
      if (!cfg.autoReel) {
         pendingReel = false;
         cooldown = 0;
      } else if (client.level != null && client.player != null) {
         if (cooldown > 0) {
            cooldown--;
         }

         if (!pendingReel && cooldown <= 0 && hologramNearby(client)) {
            startReel(client);
         }

         if (pendingReel) {
            reelDelay--;
            if (reelDelay <= 0) {
               pendingReel = false;
               cooldown = Math.max(10, cfg.reelCooldown);
               SwingAccess.swingMainHand(client.player);
               client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND);
            }
         }
      }
   }

   private static boolean hologramNearby(Minecraft client) {
      LocalPlayer p = client.player;
      double r = AddonConfig.INSTANCE.reelScanRadius;
      double rSq = r * r;

      for (Entity e : client.level.entitiesForRendering()) {
         if ((e instanceof TextDisplay || e instanceof ArmorStand) && e.hasCustomName()) {
            String name = e.getCustomName().getString();
            if ((name.contains("REEL") || name.contains("Reel")) && !(p.distanceToSqr(e) > rSq)) {
               Player nearest = client.level.getNearestPlayer(e, r);
               if (nearest == null || nearest == p) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private static void startReel(Minecraft client) {
      if (!pendingReel && cooldown <= 0) {
         pendingReel = true;
         int min = AddonConfig.INSTANCE.reelMinDelay;
         int max = Math.max(AddonConfig.INSTANCE.reelMaxDelay, min + 1);
         if (client.level != null) {
            reelDelay = min + client.level.getRandom().nextInt(max - min + 1);
         } else {
            reelDelay = 4;
         }
      }
   }
}
