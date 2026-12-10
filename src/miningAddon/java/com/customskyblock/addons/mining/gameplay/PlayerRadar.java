// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientUiAccess;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.Identifier;

public final class PlayerRadar {
   private static final Identifier ID = Identifier.fromNamespaceAndPath("csb_nearby_mining", "player_radar");
   private static final int PAD = 4;
   private static final int GAP = 8;
   private static final int NAME_MAX_W = 130;
   private static final int COLOR_TITLE = -13227;
   private static final int COLOR_NAME = -1;
   private static final int COLOR_DIST = -11141121;
   private static final int COLOR_UP = -10027162;
   private static final int COLOR_DOWN = -34953;
   private static final List<PlayerRadar.Row> rows = new ArrayList<>();
   private static final List<PlayerRadar.Row> PREVIEW_ROWS = List.of(
      new PlayerRadar.Row("Steve", 32.0, 5.0), new PlayerRadar.Row("Alex", 47.0, -12.0), new PlayerRadar.Row("1234", 58.0, 0.0)
   );

   private PlayerRadar() {
   }

   public static void register() {
      HudElementRegistry.addLast(ID, PlayerRadar::extract);
   }

   private static void extract(GuiGraphicsExtractor g, DeltaTracker delta) {
      AddonConfig cfg = AddonConfig.INSTANCE;
      if (cfg.playerRadar) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.level != null) {
            if (ClientUiAccess.screen(mc) == null) {
               if (!mc.gui.hud.isHidden()) {
                  drawAt(g, cfg.radarOffsetX, cfg.radarOffsetY, cfg.radarScalePercent / 100.0F, cfg.radarBackground, false);
               }
            }
         }
      }
   }

   public static int[] drawAt(GuiGraphicsExtractor g, int offX, int offY, float s, boolean bg, boolean preview) {
      Minecraft mc = Minecraft.getInstance();
      AddonConfig cfg = AddonConfig.INSTANCE;
      List<PlayerRadar.Row> list;
      if (mc.player != null && mc.level != null) {
         list = collect(mc, cfg);
         if (list.isEmpty()) {
            if (!preview) {
               return new int[]{0, 0};
            }

            list = PREVIEW_ROWS;
         }
      } else {
         if (!preview) {
            return new int[]{0, 0};
         }

         list = PREVIEW_ROWS;
      }

      Font font = mc.font;
      int lineH = 9 + 1;
      int shown = Math.min(list.size(), cfg.radarMaxEntries);
      boolean more = list.size() > shown;
      int nameW = 36;

      for (int i = 0; i < shown; i++) {
         nameW = Math.max(nameW, font.width(list.get(i).name()));
      }

      nameW = Math.min(nameW, 130);
      int distW = font.width("999m");
      int dyW = font.width("+128m");
      int contentW = nameW + 8 + distW;
      if (cfg.radarShowHeight) {
         contentW += 8 + dyW;
      }

      int totalLines = 1 + shown + (more ? 1 : 0);
      int w = contentW + 8;
      int h = totalLines * lineH + 8 - 1;
      g.pose().pushMatrix();
      g.pose().translate(offX, offY);
      g.pose().scale(s, s);
      if (bg) {
         g.fill(0, 0, w, h, -1610612736);
      }

      int ty = 4;
      g.text(font, Lang.s("附近玩家（" + list.size() + "）", "Nearby Players (" + list.size() + ")"), 4, ty, -13227, true);
      ty += lineH;
      int colDist = 4 + nameW + 8;
      int colDy = colDist + distW + 8;

      for (int i = 0; i < shown; i++) {
         PlayerRadar.Row r = list.get(i);
         g.text(font, fit(font, r.name(), nameW), 4, ty, -1, true);
         String ds = distText(r);
         g.text(font, ds, colDist + distW - font.width(ds), ty, -11141121, true);
         if (cfg.radarShowHeight && Math.abs(r.dy()) >= 1.0) {
            int dyi = (int)Math.round(r.dy());
            String hs = (dyi > 0 ? "+" : "") + dyi + "m";
            g.text(font, hs, colDy, ty, dyi > 0 ? -10027162 : -34953, true);
         }

         ty += lineH;
      }

      if (more) {
         g.text(font, Lang.s("§8+" + (list.size() - shown) + " 个", "§8+" + (list.size() - shown) + " more"), 4, ty, -7829368, true);
      }

      g.pose().popMatrix();
      return new int[]{Math.max(1, (int)(w * s)), Math.max(1, (int)(h * s))};
   }

   private static List<PlayerRadar.Row> collect(Minecraft mc, AddonConfig cfg) {
      rows.clear();
      for (AbstractClientPlayer player : nearbyPlayers(mc, cfg.radarRadius, cfg.radarHideNpc)) {
         rows.add(new PlayerRadar.Row(player.getGameProfile().name(), Math.sqrt(player.distanceToSqr(mc.player)),
            player.getY() - mc.player.getY()));
      }

      rows.sort((a, b) -> Double.compare(a.dist(), b.dist()));
      return rows;
   }

   static List<AbstractClientPlayer> nearbyPlayers(Minecraft client, double radius, boolean hideNpc) {
      List<AbstractClientPlayer> result = new ArrayList<>();
      double radiusSq = radius * radius;
      var connection = client.getConnection();
      for (AbstractClientPlayer player : client.level.players()) {
         String name = player.getGameProfile().name();
         if (player != client.player && !player.isRemoved() && player.isAlive() && player.distanceToSqr(client.player) <= radiusSq
            && name != null && !name.isEmpty() && (!hideNpc || !isNpc(connection, player))) {
            result.add(player);
         }
      }
      return result;
   }

   private static String distText(PlayerRadar.Row r) {
      return Math.round(r.dist()) + "m";
   }

   private static String fit(Font font, String s, int maxW) {
      if (font.width(s) <= maxW) {
         return s;
      }

      String dots = font.width("...") <= maxW ? "..." : "";
      int budget = maxW - font.width(dots);
      StringBuilder sb = new StringBuilder();

      for (int i = 0; i < s.length(); i++) {
         char c = s.charAt(i);
         if (font.width(sb.toString() + c) > budget) {
            break;
         }

         sb.append(c);
      }

      return sb + dots;
   }

   private record Row(String name, double dist, double dy) {
   }
   private static boolean isNpc(net.minecraft.client.multiplayer.ClientPacketListener conn, AbstractClientPlayer p) {
      if (conn == null) {
         return false;
      }

      var id = p.getUUID();
      var info = conn.getPlayerInfo(id);
      return info == null ? true : id.version() != 4;
   }

}
