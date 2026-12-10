// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.SwingAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;

public class AutoClicker {
   private static long lastClickTime = 0L;
   private static long nextDelayMs = 0L;

   public static void onTick(Minecraft client) {
      if (client.player != null && client.level != null) {
         if (AddonConfig.INSTANCE.autoClicker && SkyBlockAddon.autoClickerKey.isDown()) {
            long now = System.currentTimeMillis();

            for (int clicksThisTick = 0; clicksThisTick < 2 && (lastClickTime == 0L || now - lastClickTime >= nextDelayMs); clicksThisTick++) {
               performClick(client);
               lastClickTime = now;
               nextDelayMs = generateDelay(client);
            }
         } else {
            lastClickTime = 0L;
            nextDelayMs = 0L;
         }
      }
   }

   private static long generateDelay(Minecraft client) {
      int minMs = 1000 / Math.max(AddonConfig.INSTANCE.clickMaxCps, 1);
      int maxMs = 1000 / Math.max(AddonConfig.INSTANCE.clickMinCps, 1);
      if (maxMs <= minMs) {
         maxMs = minMs + 1;
      }

      return minMs + client.level.getRandom().nextInt(maxMs - minMs + 1);
   }

   private static void performClick(Minecraft client) {
      HitResult hit = client.hitResult;
      if (hit != null) {
         if (hit instanceof EntityHitResult entityHit) {
            client.gameMode.attack(client.player, entityHit.getEntity());
         } else if (hit.getType() == Type.BLOCK) {
            BlockHitResult blockHit = (BlockHitResult)hit;
            client.gameMode.startDestroyBlock(blockHit.getBlockPos(), blockHit.getDirection());
         }

         SwingAccess.swingMainHand(client.player);
      }
   }
}
