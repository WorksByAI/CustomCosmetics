// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.google.gson.stream.JsonReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicBoolean;

public final class BazaarPrices {
   private static final String ENDPOINT = "https://api.hypixel.net/v2/skyblock/bazaar";
   private static final double[] sell = new double[ProfitTracker.PARTS.length];
   private static final double[] buy = new double[ProfitTracker.PARTS.length];
   private static volatile long fetchedAt = 0L;
   private static volatile boolean ready = false;
   private static volatile String error = "";
   private static volatile int updatedProducts = 0;
   private static final AtomicBoolean busy = new AtomicBoolean(false);
   private static int cooldown = 0;

   private BazaarPrices() {
   }

   public static void onTick() {
      AddonConfig cfg = AddonConfig.INSTANCE;
      if (cfg.profitPrices) {
         if (cooldown > 0) {
            cooldown--;
         } else {
            cooldown = 20;
            long interval = Math.max(1, cfg.profitPriceMinutes) * 60000L;
            if (System.currentTimeMillis() - fetchedAt >= interval) {
               fetchAsync();
            }
         }
      }
   }

   public static void forceRefresh() {
      fetchedAt = 0L;
      cooldown = 0;
      fetchAsync();
   }

   private static void fetchAsync() {
      if (busy.compareAndSet(false, true)) {
         Thread t = new Thread(BazaarPrices::fetch, "csb_gameplay-bazaar");
         t.setDaemon(true);
         t.start();
      }
   }

   private static void fetch() {
      HttpURLConnection c = null;

      try {
         c = (HttpURLConnection)URI.create("https://api.hypixel.net/v2/skyblock/bazaar").toURL().openConnection();
         c.setConnectTimeout(8000);
         c.setReadTimeout(20000);
         c.setRequestProperty("User-Agent", "CustomSkyBlock Addon");
         c.setRequestProperty("Accept", "application/json");
         int code = c.getResponseCode();
         if (code == 200) {
            int n;
            try (InputStream in = c.getInputStream()) {
               n = parse(in);
            }

            updatedProducts = n;
            error = n == 0 ? "解析到 0 个商品（接口结构可能变了）" : "";
            fetchedAt = System.currentTimeMillis();
            ready = n > 0 || ready;
            return;
         }

         error = "HTTP " + code;
      } catch (Throwable t) {
         error = t.getClass().getSimpleName() + (t.getMessage() == null ? "" : ": " + t.getMessage());
         return;
      } finally {
         if (c != null) {
            c.disconnect();
         }

         busy.set(false);
      }
   }

   private static int parse(InputStream in) throws Exception {
      int hits = 0;
      JsonReader r = new JsonReader(new InputStreamReader(in, StandardCharsets.UTF_8));

      try {
         r.setLenient(true);
         r.beginObject();

         while (r.hasNext()) {
            if (!"products".equals(r.nextName())) {
               r.skipValue();
            } else {
               r.beginObject();

               while (r.hasNext()) {
                  String id = r.nextName();
                  int idx = indexOf(id);
                  boolean got = false;
                  r.beginObject();

                  while (r.hasNext()) {
                     if (!"quick_status".equals(r.nextName())) {
                        r.skipValue();
                     } else {
                        got = true;
                        r.beginObject();

                        while (r.hasNext()) {
                           String k = r.nextName();
                           if (idx < 0) {
                              r.skipValue();
                           } else if ("buyPrice".equals(k)) {
                              buy[idx] = r.nextDouble();
                           } else if ("sellPrice".equals(k)) {
                              sell[idx] = r.nextDouble();
                           } else {
                              r.skipValue();
                           }
                        }

                        r.endObject();
                     }
                  }

                  r.endObject();
                  if (idx >= 0 && got) {
                     hits++;
                  }
               }

               r.endObject();
            }
         }

         r.endObject();
      } catch (Throwable var8) {
         try {
            r.close();
         } catch (Throwable var7) {
            var8.addSuppressed(var7);
         }

         throw var8;
      }

      r.close();
      return hits;
   }

   private static int indexOf(String id) {
      for (int i = 0; i < ProfitTracker.PARTS.length; i++) {
         if (ProfitTracker.PARTS[i].bazaarId().equals(id)) {
            return i;
         }
      }

      return -1;
   }

   public static boolean ready() {
      return ready;
   }

   public static double sell(int i) {
      return i >= 0 && i < sell.length ? sell[i] : 0.0;
   }

   public static double buy(int i) {
      return i >= 0 && i < buy.length ? buy[i] : 0.0;
   }

   public static long ageSeconds() {
      long t = fetchedAt;
      return t == 0L ? -1L : (System.currentTimeMillis() - t) / 1000L;
   }

   public static String lastError() {
      return error;
   }

   public static int updatedProducts() {
      return updatedProducts;
   }

   public static String statusLine() {
      AddonConfig cfg = AddonConfig.INSTANCE;
      if (!cfg.profitPrices) {
         return Lang.s("§7价格接口关", "§7price api off");
      }

      long age = ageSeconds();
      if (age < 0L) {
         return Lang.s("§c还没拉过", "§cnever fetched") + (error.isEmpty() ? "" : " §8(" + error + ")");
      }

      String fresh = age < 90L ? "§a" : (age < 600L ? "§e" : "§c");
      return fresh + (age < 120L ? age + "s" : age / 60L + "m") + " §7前 §8· §7商品 §f" + updatedProducts + (error.isEmpty() ? "" : " §8· §c" + error);
   }
}
