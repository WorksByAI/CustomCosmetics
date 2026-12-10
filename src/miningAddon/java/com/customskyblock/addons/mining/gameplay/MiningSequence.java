// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

public final class MiningSequence {
   private static int value = 0;

   private MiningSequence() {
   }

   public static int next() {
      if (++value <= 0) {
         value = 1;
      }

      return value;
   }
}
