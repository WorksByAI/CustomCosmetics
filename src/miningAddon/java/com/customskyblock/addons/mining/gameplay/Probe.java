// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;

public final class Probe {
   private Probe() {
   }

   public static List<String> scan(Minecraft mc, int radius) {
      List<String> out = new ArrayList<>();
      if (mc.player != null && mc.level != null) {
         BlockPos pp = mc.player.blockPosition();
         Map<String, Integer> counts = new HashMap<>();
         int r = Math.max(4, Math.min(radius, 32));

         for (BlockPos pos : BlockPos.betweenClosed(pp.offset(-r, -r, -r), pp.offset(r, r, r))) {
            double dx = pos.getX() - pp.getX();
            double dy = pos.getY() - pp.getY();
            double dz = pos.getZ() - pp.getZ();
            if (!(dx * dx + dy * dy + dz * dz > (double)r * r)) {
               BlockState st = mc.level.getBlockState(pos);
               if (!st.isAir()) {
                  String id = BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath();
                  counts.merge(id, 1, Integer::sum);
               }
            }
         }

         out.add("§8[csb] §7Radius §f" + r + " §7contains §f" + counts.values().stream().mapToInt(Integer::intValue).sum() + " §7blocks,§f" + counts.size() + " §7types");
         counts.entrySet()
            .stream()
            .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue()))
            .limit(14L)
            .forEach(e -> out.add("§8  §f" + e.getKey() + " §8× §7" + e.getValue()));
         return out;
      } else {
         return out;
      }
   }
}
