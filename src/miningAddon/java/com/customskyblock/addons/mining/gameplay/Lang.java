// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class Lang {
   private static String cachedCode = null;
   private static boolean cachedZh = true;

   private Lang() {
   }

   public static boolean zh() {
      Minecraft mc = Minecraft.getInstance();
      String code = mc != null && mc.getLanguageManager() != null ? mc.getLanguageManager().getSelected() : "zh_cn";
      if (code == null) {
         code = "en_us";
      }

      if (!code.equals(cachedCode)) {
         cachedCode = code;
         cachedZh = code.toLowerCase(Locale.ROOT).startsWith("zh");
      }

      return cachedZh;
   }

   public static String s(String zh, String en) {
      return zh() ? zh : en;
   }

   public static Component t(String zh, String en) {
      return Component.literal(s(zh, en));
   }
}
