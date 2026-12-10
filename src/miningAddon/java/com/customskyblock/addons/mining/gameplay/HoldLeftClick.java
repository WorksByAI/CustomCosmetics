// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import net.minecraft.client.Minecraft;

public class HoldLeftClick {
   private static boolean enabled = false;
   private static boolean wasEnabled = false;

   public static boolean isEnabled() {
      return enabled;
   }

   public static void toggle() {
      enabled = !enabled;
      NotifyHud.pulse(Lang.s("长按左键", "Hold Left Click"));
   }

   public static void onTick(Minecraft client) {
      if (client.player != null && client.level != null) {
         if (enabled) {
            client.options.keyAttack.setDown(true);
         } else if (wasEnabled) {
            client.options.keyAttack.setDown(false);
         }

         wasEnabled = enabled;
      }
   }
}
