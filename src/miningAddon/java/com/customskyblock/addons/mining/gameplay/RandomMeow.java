// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientUiAccess;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;

public final class RandomMeow {
   private static long nextAtMs = 0L;
   private static String lastWord = "";

   private RandomMeow() {
   }

   public static long msUntilNext() {
      return nextAtMs == 0L ? -1L : Math.max(0L, nextAtMs - System.currentTimeMillis());
   }

   public static void resetTimer() {
      nextAtMs = 0L;
   }

   public static void onTick(Minecraft mc) {
      AddonConfig cfg = AddonConfig.INSTANCE;
      if (!cfg.meowEnabled) {
         nextAtMs = 0L;
      } else {
         long now = System.currentTimeMillis();
         if (nextAtMs == 0L) {
            schedule(cfg, now);
         } else if (now >= nextAtMs) {
            if (ClientUiAccess.screen(mc) == null) {
               LocalPlayer p = mc.player;
               if (p != null && p.connection != null) {
                  String word = pickWord(cfg);
                  if (word.isEmpty()) {
                     nextAtMs = 0L;
                  } else {
                     try {
                        p.connection.send(new ServerboundChatCommandPacket(cfg.meowChannel.resolve() + " " + word));
                     } catch (Throwable t) {
                        return;
                     }

                     lastWord = word;
                     schedule(cfg, System.currentTimeMillis());
                  }
               } else {
                  nextAtMs = 0L;
               }
            }
         }
      }
   }

   private static void schedule(AddonConfig cfg, long now) {
      int min = Math.max(1, cfg.meowMinSeconds);
      int max = Math.max(min, cfg.meowMaxSeconds);
      long secs = min + ThreadLocalRandom.current().nextLong(max - min + 1L);
      nextAtMs = now + secs * 1000L;
   }

   private static String pickWord(AddonConfig cfg) {
      List<String> all = pool(cfg);
      if (all.isEmpty()) {
         return "";
      }

      if (all.size() == 1) {
         return all.get(0);
      }

      List<String> candidates = new ArrayList<>(all.size());

      for (String w : all) {
         if (!w.equalsIgnoreCase(lastWord)) {
            candidates.add(w);
         }
      }

      return candidates.get(ThreadLocalRandom.current().nextInt(candidates.size()));
   }

   private static List<String> pool(AddonConfig cfg) {
      List<String> all = new ArrayList<>();
      if (cfg.meowPool == null) {
         return all;
      }

      for (String raw : cfg.meowPool) {
         if (raw != null) {
            String w = raw.trim();
            if (!w.isEmpty()) {
               all.add(w);
            }
         }
      }

      return all;
   }

   public static int poolSize() {
      return pool(AddonConfig.INSTANCE).size();
   }
}
