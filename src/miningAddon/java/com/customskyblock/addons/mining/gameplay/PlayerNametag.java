// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import java.util.Locale;
import java.util.UUID;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.BeforeGizmos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo.Style;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

public final class PlayerNametag {
   private static final int COLOR = -1;
   private static final int SHADOW_COLOR = -16777216;
   private static final int COLOR_DIST = -11141121;
   private static final int BG_COLOR = -1342177280;
   private static final float BG_PAD_X = 2.0F;
   private static final float BG_PAD_Y = 1.0F;
   private static final float SHADOW_PX = 1.0F;
   private static final int MAX_PLAYERS = 64;

   private PlayerNametag() {
   }

   public static void register() {
      LevelRenderEvents.BEFORE_GIZMOS.register((BeforeGizmos)ctx -> render());
   }

   private static void render() {
      AddonConfig cfg = AddonConfig.INSTANCE;
      if (cfg.playerNametag) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.level != null) {
            float baseScale = cfg.nametagScalePercent / 100.0F;
            double rSq = (double)cfg.nametagRadius * cfg.nametagRadius;
            ClientPacketListener conn = mc.getConnection();
            Vec3[] basis = screenBasis(mc);
            int drawn = 0;

            for (AbstractClientPlayer p : mc.level.players()) {
               if (p != mc.player && !p.isRemoved() && p.isAlive()) {
                  double distSq = p.distanceToSqr(mc.player);
                  if (!(distSq > rSq)) {
                     String name = p.getGameProfile().name();
                     if (name != null && !name.isEmpty() && (!cfg.nametagHideNpc || !isNpc(conn, p))) {
                        String nameText = cfg.nametagShowHealth ? name + " [" + formatHp(p) + Lang.s(" 血]", " HP]") : name;
                        String distText = cfg.nametagShowDistance ? "  " + Math.round(Math.sqrt(distSq)) + "m" : "";
                        float scale = baseScale * (float)(1.0 + Math.sqrt(distSq) / 100.0);
                        Vec3 pos = new Vec3(p.getX(), p.getY() + p.getBbHeight() + 0.5, p.getZ());
                        int nameW = mc.font.width(nameText);
                        int distW = mc.font.width(distText);
                        float left = -(nameW + distW) / 2.0F;
                        if (cfg.nametagBackground) {
                           drawBackground(basis, pos, scale, left, nameW + distW, 9);
                        }

                        drawText(basis, nameText, pos, scale, left, -1);
                        if (distW > 0) {
                           drawText(basis, distText, pos, scale, left + nameW, -11141121);
                        }

                        if (++drawn >= 64) {
                           return;
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private static void drawBackground(Vec3[] basis, Vec3 pos, float scale, float leftPx, float widthPx, int lineH) {
      float px = scale / 16.0F;
      float x0 = (leftPx - 2.0F) * px;
      float x1 = (leftPx + widthPx + 2.0F) * px;
      float y0 = -1.0F * px;
      float y1 = (lineH + 1.0F) * px;
      Vec3 right = basis[0];
      Vec3 down = basis[1];
      Vec3 a = pos.add(right.scale(x0)).add(down.scale(y0));
      Vec3 b = pos.add(right.scale(x1)).add(down.scale(y0));
      Vec3 c = pos.add(right.scale(x1)).add(down.scale(y1));
      Vec3 d = pos.add(right.scale(x0)).add(down.scale(y1));
      Gizmos.rect(a, b, c, d, GizmoStyle.fill(-1342177280)).setAlwaysOnTop();
   }

   private static void drawText(Vec3[] basis, String text, Vec3 pos, float scale, float leftPx, int color) {
      double d = scale / 16.0 * 1.0;
      Vec3 shadowPos = pos.add(basis[0].scale(d)).add(basis[1].scale(d));
      Gizmos.billboardText(text, shadowPos, styleAt(-16777216, scale, leftPx)).setAlwaysOnTop();
      Gizmos.billboardText(text, pos, styleAt(color, scale, leftPx)).setAlwaysOnTop();
   }

   private static Style styleAt(int color, float scale, float leftPx) {
      return Style.forColor(color).withScale(scale).withLeftAlignment(-leftPx * scale);
   }

   private static Vec3[] screenBasis(Minecraft mc) {
      Vector3fc f = mc.gameRenderer.mainCamera().forwardVector();
      Vec3 fwd = new Vec3(f.x(), f.y(), f.z());
      Vec3 right = fwd.cross(new Vec3(0.0, 1.0, 0.0));
      if (right.length() < 1.0E-4) {
         right = new Vec3(1.0, 0.0, 0.0);
      } else {
         right = right.normalize();
      }

      Vec3 up = right.cross(fwd).normalize();
      return new Vec3[]{right, up.scale(-1.0)};
   }

   public static boolean isNpc(ClientPacketListener conn, AbstractClientPlayer p) {
      if (conn == null) {
         return false;
      }

      UUID id = p.getUUID();
      PlayerInfo info = conn.getPlayerInfo(id);
      return info == null ? true : id.version() != 4;
   }

   private static String formatHp(AbstractClientPlayer p) {
      return String.format(Locale.ROOT, "%.1f", p.getHealth());
   }
}
