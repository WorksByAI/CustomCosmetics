// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.gameplay;

import net.minecraft.client.Minecraft;

final class MiningLanding {
   static final int MAX_TENTHS = 50;
   private static final MiningLanding CURRENT = new MiningLanding();
   private Object player;
   private Object level;
   private boolean airborne;
   private long landedAt;
   private int groundedTenths = MAX_TENTHS;

   static void update(Minecraft client) {
      CURRENT.sample(client.player, client.level, client.player != null && !client.player.onGround(), System.nanoTime());
   }

   // All miners see the same landing time, even when another miner owns the current target.
   void sample(Object player, Object level, boolean airborne, long now) {
      if (this.player != player || this.level != level) {
         this.player = player;
         this.level = level;
         this.airborne = false;
         groundedTenths = MAX_TENTHS;
      }
      if (airborne) {
         groundedTenths = 0;
      } else {
         if (this.airborne) landedAt = now;
         if (groundedTenths < MAX_TENTHS) {
            groundedTenths = Math.clamp((now - landedAt) / 100_000_000L, 0, MAX_TENTHS);
         }
      }
      this.airborne = airborne;
   }

   boolean waiting(int delayTenths) {
      return airborne || groundedTenths < Math.clamp(delayTenths, 0, MAX_TENTHS);
   }

   static boolean paused(int delayTenths) {
      return CURRENT.waiting(delayTenths);
   }
}
