// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents.BeforeGizmos;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class CorpseEsp {
   private static final int STROKE_COLOR = -9447169;
   private static final int FILL_COLOR = 711973119;
   private static final float STROKE_WIDTH = 2.0F;
   private static final double BOX_INFLATE = 0.02;
   private static final int RESCAN_INTERVAL_TICKS = 5;
   private static final int MAX_RESULTS = 64;
   private static final List<ArmorStand> corpses = new ArrayList<>();
   private static int tick = 0;
   private static Vec3 lastCenter = null;

   private CorpseEsp() {
   }

   public static void register() {
      LevelRenderEvents.BEFORE_GIZMOS.register((BeforeGizmos)ctx -> render());
   }

   public static void onTick(Minecraft mc) {
      if (mc.player == null || mc.level == null) {
         clear();
      } else if (!AddonConfig.INSTANCE.corpseEsp) {
         clear();
      } else {
         Vec3 center = mc.player.position();
         boolean moved = lastCenter == null || lastCenter.distanceToSqr(center) > 4.0;
         if (moved || ++tick >= 5) {
            tick = 0;
            lastCenter = center;
            scan(mc);
         }
      }
   }

   private static void clear() {
      if (!corpses.isEmpty()) {
         corpses.clear();
      }

      lastCenter = null;
      tick = 0;
   }

   private static void scan(Minecraft mc) {
      corpses.clear();
      int r = AddonConfig.INSTANCE.corpseRadius;
      AABB box = mc.player.getBoundingBox().inflate(r, r, r);

      for (ArmorStand as : mc.level.getEntitiesOfClass(ArmorStand.class, box, CorpseEsp::looksLikeCorpse)) {
         if (!as.isRemoved()) {
            corpses.add(as);
            if (corpses.size() >= 64) {
               break;
            }
         }
      }
   }

   private static boolean looksLikeCorpse(ArmorStand as) {
      return as.isMarker()
         ? false
         : hasArmor(as, EquipmentSlot.HEAD) || hasArmor(as, EquipmentSlot.CHEST) || hasArmor(as, EquipmentSlot.LEGS) || hasArmor(as, EquipmentSlot.FEET);
   }

   private static boolean hasArmor(ArmorStand as, EquipmentSlot slot) {
      return !as.getItemBySlot(slot).isEmpty();
   }

   private static void render() {
      if (!corpses.isEmpty()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.player != null && mc.level != null) {
            AddonConfig cfg = AddonConfig.INSTANCE;
            if (cfg.corpseEsp) {
               GizmoStyle style = cfg.corpseEspFill ? GizmoStyle.strokeAndFill(-9447169, 2.0F, 711973119) : GizmoStyle.stroke(-9447169, 2.0F);

               for (ArmorStand as : corpses) {
                  if (!as.isRemoved()) {
                     AABB box = as.getBoundingBox().inflate(0.02);
                     GizmoProperties props = Gizmos.cuboid(box, style);
                     if (cfg.corpseEspThroughWall) {
                        props.setAlwaysOnTop();
                     }

                     if (cfg.corpseEspText) {
                        double d = Math.sqrt(as.distanceToSqr(mc.player));
                        Gizmos.billboardTextOverMob(as, 0, String.format(Locale.ROOT, "%.1fm", d), -9447169, 0.6F);
                     }
                  }
               }
            }
         }
      }
   }
}
