// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customskyblock.addons.mining.gameplay.mixin.ChatComponentAccessor;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.Chat;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.Game;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.chat.GuiMessage;

public final class ProfitTracker {
   public static final ProfitTracker.Part[] PARTS = new ProfitTracker.Part[]{
      new ProfitTracker.Part("Robotron Reflector", "Reflector", "ROBOTRON_REFLECTOR", "robotron reflector"),
      new ProfitTracker.Part("Control Switch", "Control", "CONTROL_SWITCH", "control switch"),
      new ProfitTracker.Part("Electron Transmitter", "Transmitter", "ELECTRON_TRANSMITTER", "electron transmitter", "electron motor"),
      new ProfitTracker.Part("FTX 3070", "FTX", "FTX_3070", "ftx 3070"),
      new ProfitTracker.Part("Superlite Motor", "Superlite", "SUPERLITE_MOTOR", "superlite motor"),
      new ProfitTracker.Part("Synthetic Heart", "Heart", "SYNTHETIC_HEART", "synthetic heart")
   };
   private static final int[] counts = new int[PARTS.length];
   private static final long[] lastHitMs = new long[PARTS.length];
   private static final long DEDUPE_MS = 250L;
   private static long elapsedMs = 0L;
   private static long lastResumeMs = 0L;
   private static long lastDropMs = 0L;
   private static final int BUF = 24;
   private static final String[] recent = new String[24];
   private static int recentIdx = 0;
   private static int recentTotal = 0;
   private static int receivedTotal = 0;
   private static int matchedTotal = 0;
   private static final int SUSPECT = 8;
   private static final String[] suspect = new String[8];
   private static int suspectIdx = 0;
   private static int suspectTotal = 0;
   private static int lastTick = -1;
   private static final LongOpenHashSet seenTick = new LongOpenHashSet();
   private static volatile boolean hudOk = false;
   private static boolean userPaused = false;
   public static final int BTN_ROW = 5;
   private static final int PER_ROW = 2;
   private static final String CHIP_GAP = "  ";
   private static int hover = 0;
   private static final int[] rectPause = new int[4];
   private static final int[] rectReset = new int[4];
   private static boolean rectsValid = false;

   private ProfitTracker() {
   }

   public static void register() {
      ClientReceiveMessageEvents.GAME.register((Game)(message, overlay) -> onMessage(message.getString(), overlay ? "ab" : "sys"));
      ClientReceiveMessageEvents.CHAT.register((Chat)(message, signed, sender, params, timestamp) -> onMessage(message.getString(), "chat"));
   }

   static void onMessage(String raw, String channel) {
      if (raw != null && !raw.isEmpty()) {
         remember(raw, channel);
         if (!channel.equals("chat")) {
            if (channel.equals("ab")) {
               onChat(raw);
            } else if (!hudOk) {
               onChat(raw);
            }
         }
      }
   }

   public static void onTick(Minecraft mc) {
      if (mc == null || mc.level == null || mc.player == null) {
         lastTick = -1;
         seenTick.clear();
      } else if (AddonConfig.INSTANCE.profitTracker) {
         try {
            List<GuiMessage> all = ((ChatComponentAccessor)mc.gui.hud.getChat()).csb_gameplay$allMessages();
            int n = all.size();
            if (n == 0) {
               return;
            }

            hudOk = true;
            int newest = all.get(0).addedTime();
            if (lastTick < 0 || newest < lastTick) {
               lastTick = newest;
               seenTick.clear();
               return;
            }

            if (newest == lastTick) {
               return;
            }

            int base = lastTick;
            int cur = -1;

            for (int i = 0; i < n; i++) {
               GuiMessage m = all.get(i);
               int t = m.addedTime();
               if (t <= base) {
                  break;
               }

               if (t != cur) {
                  cur = t;
                  seenTick.clear();
               }

               String txt = m.content().getString();
               if (seenTick.add(fingerprint(txt))) {
                  try {
                     onChat(txt);
                  } catch (Throwable var11) {
                  }
               }
            }

            lastTick = newest;
         } catch (Throwable var12) {
         }
      }
   }

   private static long fingerprint(String s) {
      return (long)s.hashCode() << 32 ^ s.length();
   }

   static void onChat(String raw) {
      String s = normalize(raw);
      if (!s.isEmpty()) {
         if (!s.contains("csb_gameplay")) {
            if (!looksLikePlayerChat(raw, s)) {
               if (!userPaused) {
                  long now = System.currentTimeMillis();
                  boolean strong = hasDropContext(s);
                  boolean any = false;

                  for (int i = 0; i < PARTS.length; i++) {
                     String key = matchKey(s, i);
                     if (key != null) {
                        int at = s.indexOf(key);
                        int q = qtyNear(s, at, at + key.length());
                        if (!strong && q <= 0) {
                           suspect(raw, "有零件名但没掉落/数量语境");
                        } else if (now - lastHitMs[i] >= 250L) {
                           lastHitMs[i] = now;
                           int add = Math.max(1, q);
                           counts[i] = counts[i] + add;
                           matchedTotal += add;
                           lastDropMs = now;
                           any = true;
                        }
                     }
                  }

                  if (any) {
                     ensureRunning();
                  }
               }
            }
         }
      }
   }

   private static String matchKey(String s, int part) {
      for (String k : PARTS[part].keys()) {
         if (s.contains(k)) {
            return k;
         }
      }

      return null;
   }

   private static boolean hasDropContext(String s) {
      return s.contains("drop")
         || s.contains("rare")
         || s.contains("loot")
         || s.contains("obtained")
         || s.contains("magic find")
         || s.contains("received")
         || s.contains("reward")
         || s.contains("found");
   }

   private static int qtyNear(String s, int from, int to) {
      String before = s.substring(Math.max(0, from - 8), from).trim();
      String after = s.substring(to, Math.min(s.length(), to + 8)).trim();
      int q = 0;
      if (after.startsWith("x")) {
         q = Math.max(q, leadingInt(after.substring(1).trim()));
      }

      if (after.length() > 1 && after.charAt(after.length() - 1) == 'x') {
         q = Math.max(q, leadingInt(after.substring(0, after.length() - 1).trim()));
      }

      if (after.startsWith("(")) {
         int close = after.indexOf(41);
         String inner = (close > 0 ? after.substring(1, close) : after.substring(1)).trim();
         if (inner.startsWith("x")) {
            inner = inner.substring(1).trim();
         }

         if (isDigits(inner) && !inner.isEmpty()) {
            q = Math.max(q, leadingInt(inner));
         }
      }

      if (before.startsWith("+")) {
         q = Math.max(q, trailingInt(before.substring(1).trim()));
      }

      if (before.startsWith("x")) {
         q = Math.max(q, leadingInt(before.substring(1).trim()));
      }

      if (before.endsWith("x")) {
         q = Math.max(q, trailingInt(before.substring(0, before.length() - 1).trim()));
      }

      if (q > 0) {
         return q;
      } else {
         return !before.startsWith("+") && !before.startsWith("x") && !before.endsWith("x") ? 0 : 1;
      }
   }

   private static int leadingInt(String s) {
      int v = 0;
      int n = 0;

      for (int i = 0; i < s.length() && n < 4; i++) {
         char c = s.charAt(i);
         if (c < '0' || c > '9') {
            break;
         }

         v = v * 10 + (c - '0');
         n++;
      }

      return v;
   }

   private static int trailingInt(String s) {
      int v = 0;
      int mul = 1;
      int n = 0;

      for (int i = s.length() - 1; i >= 0 && n < 4; i--) {
         char c = s.charAt(i);
         if (c < '0' || c > '9') {
            break;
         }

         v += (c - '0') * mul;
         mul *= 10;
         n++;
      }

      return v;
   }

   private static boolean isDigits(String s) {
      if (s.isEmpty()) {
         return false;
      }

      for (int i = 0; i < s.length(); i++) {
         char c = s.charAt(i);
         if (c < '0' || c > '9') {
            return false;
         }
      }

      return true;
   }

   private static boolean looksLikePlayerChat(String raw, String s) {
      return raw.indexOf(62) >= 0 ? true : s.startsWith("from ") || s.startsWith("to ");
   }

   private static void suspect(String raw, String why) {
      suspect[suspectIdx] = "§8[" + why + "] §7" + raw.replace('§', '&');
      suspectIdx = (suspectIdx + 1) % 8;
      if (suspectTotal < 8) {
         suspectTotal++;
      }
   }

   private static void remember(String raw, String channel) {
      recent[recentIdx] = "§8[" + channel + "] §7" + raw.replace('§', '&');
      recentIdx = (recentIdx + 1) % 24;
      receivedTotal++;
      if (recentTotal < 24) {
         recentTotal++;
      }
   }

   private static String normalize(String s) {
      StringBuilder sb = new StringBuilder(s.length());

      for (int i = 0; i < s.length(); i++) {
         char c = Character.toLowerCase(s.charAt(i));
         if (c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == ' ' || c == '\'' || c == '+' || c == '(' || c == ')') {
            sb.append(c);
         }
      }

      return sb.toString().replaceAll(" +", " ").trim();
   }

   public static boolean isRunning() {
      return lastResumeMs != 0L;
   }

   public static void start() {
      userPaused = false;
      if (!isRunning()) {
         lastResumeMs = System.currentTimeMillis();
      }
   }

   private static void ensureRunning() {
      if (!userPaused && !isRunning()) {
         lastResumeMs = System.currentTimeMillis();
      }
   }

   public static void pause() {
      userPaused = true;
      if (isRunning()) {
         elapsedMs = elapsedMs + (System.currentTimeMillis() - lastResumeMs);
         lastResumeMs = 0L;
      }
   }

   public static void toggle() {
      if (isRunning()) {
         pause();
      } else {
         start();
      }
   }

   public static void reset() {
      for (int i = 0; i < counts.length; i++) {
         counts[i] = 0;
         lastHitMs[i] = 0L;
      }

      elapsedMs = 0L;
      lastResumeMs = 0L;
      userPaused = false;
      lastDropMs = 0L;
      matchedTotal = 0;
      suspectTotal = 0;
      suspectIdx = 0;

      for (int i = 0; i < 8; i++) {
         suspect[i] = null;
      }
   }

   public static long elapsed() {
      return lastResumeMs == 0L ? elapsedMs : elapsedMs + (System.currentTimeMillis() - lastResumeMs);
   }

   public static int total() {
      int t = 0;

      for (int c : counts) {
         t += c;
      }

      return t;
   }

   public static int countOf(int i) {
      return i >= 0 && i < counts.length ? counts[i] : 0;
   }

   public static float perHour() {
      long ms = elapsed();
      return ms < 30000L ? 0.0F : total() * 3600000.0F / (float)ms;
   }

   public static double priceOf(int i) {
      double p = BazaarPrices.sell(i);
      if (p > 0.0) {
         return p;
      }

      double manual = AddonConfig.INSTANCE.profitPartValue;
      return manual > 0.0 ? manual : 0.0;
   }

   public static double totalValue() {
      double v = 0.0;

      for (int i = 0; i < counts.length; i++) {
         v += counts[i] * priceOf(i);
      }

      return v;
   }

   public static double valuePerHour() {
      long ms = elapsed();
      return ms < 30000L ? 0.0 : totalValue() * 3600000.0 / ms;
   }

   public static List<String> hudLines() {
      AddonConfig cfg = AddonConfig.INSTANCE;
      if (!cfg.profitTracker) {
         return List.of();
      }

      if (cfg.profitOnlyInCh && !Region.inCrystalHollows() && !StatsHud.PREVIEW_PLACEHOLDER) {
         rectsValid = false;
         return List.of();
      }

      List<String> out = new ArrayList<>(6);
      out.add(headLine(cfg));

      for (int row = 0; row * 2 < PARTS.length; row++) {
         StringBuilder sb = new StringBuilder(48);

         for (int c = 0; c < 2; c++) {
            int i = row * 2 + c;
            if (i >= PARTS.length) {
               break;
            }

            if (c > 0) {
               sb.append(" §8· ");
            }

            sb.append("§7").append(PARTS[i].label()).append(" §f").append(counts[i]);
         }

         out.add(sb.toString());
      }

      out.add(footLine(cfg));
      out.add(chipPause() + "  " + chipReset());
      return out;
   }

   private static String headLine(AddonConfig cfg) {
      int t = total();
      return !BazaarPrices.ready() && cfg.profitPartValue <= 0L
         ? "§dProfit §f" + t + "§7件 §8/ §f" + String.format(Locale.ROOT, "%.1f", perHour()) + "§7件/h"
         : "§dProfit §6" + money(totalValue()) + " §8/ §6" + money(valuePerHour()) + "§7/h §8· §f" + t + "§7件";
   }

   private static String footLine(AddonConfig cfg) {
      String s = "§7" + Lang.s("时长", "Time") + " §f" + duration(elapsed());
      if (userPaused) {
         s = s + " §8(" + Lang.s("已暂停", "paused") + ")";
      } else if (!isRunning()) {
         s = s + " §8(" + Lang.s("待机", "idle") + ")";
      }

      return s + " §8· §7" + Lang.s("价", "px") + " §f" + ageLabel();
   }

   private static String chipPause() {
      boolean run = isRunning();
      String edge = hover == 1 ? "§e" : "§8";
      return edge
         + "["
         + (run ? "§a⏸" : "§a▶")
         + " §7"
         + (run ? Lang.s("暂停", "Pause") : Lang.s("继续", "Resume"))
         + " §8·§f"
         + keyName(SkyBlockAddon.profitPauseKey, ";")
         + edge
         + "]";
   }

   private static String chipReset() {
      String edge = hover == 2 ? "§e" : "§8";
      return edge + "[§c↺ §7" + Lang.s("重置", "Reset") + " §8·§f" + keyName(SkyBlockAddon.profitResetKey, "'") + edge + "]";
   }

   private static String keyName(KeyMapping km, String fallback) {
      if (km == null) {
         return fallback;
      }

      try {
         String s = km.getTranslatedKeyMessage().getString();
         return s != null && !s.isEmpty() ? s : fallback;
      } catch (Throwable ignored) {
         return fallback;
      }
   }

   static void drawButtonLine(GuiGraphicsExtractor g, Font font, int x, int y, int offX, int offY, float s, int mx, int my) {
      String a = chipPause();
      String b = chipReset();
      int wa = font.width(a);
      int gap = font.width("  ");
      int wb = font.width(b);
      int ax0 = (int)(offX + x * s);
      int ay0 = (int)(offY + y * s);
      int ah = Math.max(1, (int)(9.0F * s));
      int ax1 = ax0 + (int)(wa * s);
      int bx0 = ax0 + (int)((wa + gap) * s);
      int bx1 = bx0 + (int)(wb * s);
      hover = 0;
      if (mx >= 0 && my >= 0) {
         if (mx >= ax0 && mx <= ax1 && my >= ay0 && my <= ay0 + ah) {
            hover = 1;
         } else if (mx >= bx0 && mx <= bx1 && my >= ay0 && my <= ay0 + ah) {
            hover = 2;
         }
      }

      if (hover == 1) {
         g.fill(x - 1, y - 1, x + wa + 1, y + 9, 872415231);
      }

      if (hover == 2) {
         g.fill(x + wa + gap - 1, y - 1, x + wa + gap + wb + 1, y + 9, 872415231);
      }

      g.text(font, chipPause(), x, y, -1, true);
      g.text(font, chipReset(), x + wa + gap, y, -1, true);
      rectPause[0] = ax0;
      rectPause[1] = ay0;
      rectPause[2] = ax1;
      rectPause[3] = ay0 + ah;
      rectReset[0] = bx0;
      rectReset[1] = ay0;
      rectReset[2] = bx1;
      rectReset[3] = ay0 + ah;
      rectsValid = true;
   }

   public static boolean clickAt(double mx, double my) {
      if (!rectsValid) {
         return false;
      } else if (inside(rectPause, mx, my)) {
         toggle();
         NotifyHud.pulse(Lang.s("零件计时", "Profit timer") + " " + (isRunning() ? Lang.s("继续", "resumed") : Lang.s("暂停", "paused")));
         return true;
      } else if (inside(rectReset, mx, my)) {
         reset();
         NotifyHud.pulse(Lang.s("零件计时", "Profit timer") + " " + Lang.s("重置", "reset"));
         return true;
      } else {
         return false;
      }
   }

   private static boolean inside(int[] r, double mx, double my) {
      return r[2] > r[0] && mx >= r[0] && mx <= r[2] && my >= r[1] && my <= r[3];
   }

   private static String ageLabel() {
      if (!AddonConfig.INSTANCE.profitPrices) {
         return Lang.s("手填", "manual");
      } else {
         long age = BazaarPrices.ageSeconds();
         if (age < 0L) {
            return "?";
         } else {
            return age < 120L ? age + "s" : age / 60L + "m";
         }
      }
   }

   public static String money(double v) {
      if (v >= 1.0E9) {
         return String.format(Locale.ROOT, "%.2fB", v / 1.0E9);
      } else if (v >= 1000000.0) {
         return String.format(Locale.ROOT, "%.2fM", v / 1000000.0);
      } else {
         return v >= 1000.0 ? String.format(Locale.ROOT, "%.1fk", v / 1000.0) : String.format(Locale.ROOT, "%.0f", v);
      }
   }

   private static String duration(long ms) {
      long s = ms / 1000L;
      long h = s / 3600L;
      long m = s % 3600L / 60L;
      long sec = s % 60L;
      return h > 0L ? String.format(Locale.ROOT, "%dh%02dm", h, m) : String.format(Locale.ROOT, "%dm%02ds", m, sec);
   }

   public static String sinceLastDrop() {
      return lastDropMs == 0L ? "-" : (System.currentTimeMillis() - lastDropMs) / 1000L + "s";
   }

   public static List<String> diagnose() {
      List<String> out = new ArrayList<>();
      out.add("§8[csb] §d零件追踪 §8· " + (AddonConfig.INSTANCE.profitTracker ? "§a开" : "§c关"));
      out.add(
         " §7总计 §8: §f"
            + total()
            + " §7件 §8· §f"
            + String.format(Locale.ROOT, "%.1f", perHour())
            + "§7/h §8· "
            + (isRunning() ? "§a运行中" : "§7已暂停")
            + " §7"
            + duration(elapsed())
            + " §8· §7上次掉落 §f"
            + sinceLastDrop()
      );
      out.add(" §7价值 §8: §6" + money(totalValue()) + " §8· §6" + money(valuePerHour()) + "§7/h §8· §7价格 §f" + BazaarPrices.statusLine());
      out.add(" §7聊天 §8: §7收到 §f" + receivedTotal + " §7条 §8· §7命中 §f" + matchedTotal + " §7条 §8· §7缓冲 §f" + recentTotal + "§7/24");
      out.add(" §7来源 §8: " + (hudOk ? "§a聊天框轮询 §8(主通道，一条消息只算一次)" : "§e网络事件 §8(轮询没接上，正在用兜底通道)") + " §8· §7水位 §f" + lastTick + " §8· §7可疑 §f" + suspectTotal);
      out.add(
         " §7HUD §8: "
            + (
               AddonConfig.INSTANCE.profitOnlyInCh
                  ? (Region.inCrystalHollows() ? "§a显示中 §8(在水晶矿洞)" : "§7隐藏 §8(不在水晶矿洞；§7想一直显示就关掉「仅水晶矿洞」§8)")
                  : "§a显示中 §8(没有区域限制)"
            )
      );

      for (int i = 0; i < PARTS.length; i++) {
         out.add(" §8  · §7" + PARTS[i].name() + " §f" + counts[i] + " §8@ §6" + money(priceOf(i)) + " §8(§7" + PARTS[i].bazaarId() + "§8)");
      }

      out.add(" §7用法 §8: §f/csb addons profit chat §8(看聊天原文) §8| §fprice §8(立即拉价) §8| §fstart §8/ §fpause §8/ §freset");
      out.add(
         " §7快捷键 §8: §f"
            + keyName(SkyBlockAddon.profitPauseKey, ";")
            + " §7暂停/继续 §8· §f"
            + keyName(SkyBlockAddon.profitResetKey, "'")
            + " §7清零 §8| §7HUD 上的按钮在按 §fH §7的布局界面里可以点"
      );
      return out;
   }

   public static List<String> chatDump() {
      List<String> out = new ArrayList<>();
      out.add("§8[csb] §7最近 §f" + recentTotal + " §7条聊天（最近的在前，§ 显示成 &）：");
      if (recentTotal == 0) {
         out.add(" §c一条都没收到 §8→ §7说明聊天事件根本没触发（不是判据问题）。");
         return out;
      }

      int start = (recentIdx - recentTotal + 24) % 24;

      for (int n = 0; n < recentTotal; n++) {
         int i = (start + n) % 24;
         out.add(" §8  | " + recent[i]);
      }

      if (suspectTotal > 0) {
         out.add("§8[csb] §e看着像掉落、但没算 §f" + suspectTotal + " §e条（格式不对就发我）：");
         int s0 = (suspectIdx - suspectTotal + 8) % 8;

         for (int n = 0; n < suspectTotal; n++) {
            String l = suspect[(s0 + n) % 8];
            if (l != null) {
               out.add(" §8  ? " + l);
            }
         }
      }

      return out;
   }

   public record Part(String name, String label, String bazaarId, String... keys) {
   }
}
