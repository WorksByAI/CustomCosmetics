// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.compatibility.SwingAccess;
import com.customcosmetics.features.animations.PresenceWorld;
import com.customcosmetics.features.blocking.SwordItems;
import com.customskyblock.addons.mining.gameplay.mixin.FishingHookAccessor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.RandomSource;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public final class AutoFish {
   private static final long CAST_RETRY_NANOS = TimeUnit.SECONDS.toNanos(3);
   private static final double BITE_MARKER_RADIUS = 2.0;
   private static final double BITE_MARKER_HEIGHT = 3.0;
   private static LocalPlayer previousPlayer;
   private static ClientLevel previousLevel;
   private static int previousSlot = -1;
   private static RodAction pending;
   private static FishingHook observedHook;
   private static FishingHook reeledHook;
   private static ArmorStand consumedMarker;
   private static long castRetryAt;

   private record RodAction(LocalPlayer player, ClientLevel level, int slot, FishingHook hook, ArmorStand marker) {}

   private AutoFish() {}

   public static void onTick(Minecraft client) {
      var cfg = AddonConfig.INSTANCE;
      LocalPlayer player = client.player;
      int slot = player == null ? -1 : player.getInventory().getSelectedSlot();
      boolean newContext = !cfg.autoFish || player != previousPlayer || client.level != previousLevel;
      if (newContext) {
         observedHook = null;
         reeledHook = null;
      }
      if (newContext || slot != previousSlot) {
         previousPlayer = player;
         previousLevel = client.level;
         previousSlot = slot;
         castRetryAt = 0;
         consumedMarker = null;
         pending = null;
      }
      FishingHook hook = player == null ? null : player.fishing;
      observeHook(client, player, hook);
      if (AutoFishCombat.tick(client)) {
         pending = null;
         return;
      }
      if (consumedMarker != null && (!consumedMarker.isAlive() || !isBiteMarker(consumedMarker))) consumedMarker = null;
      if (!canUseRod(client, player)) {
         pending = null;
         return;
      }

      if (hook == null || !hook.isAlive()) {
         reeledHook = null;
         if (!cfg.autoFishCast || pending != null && pending.hook() != null) pending = null;
         if (cfg.autoFishCast && pending == null && (castRetryAt == 0 || System.nanoTime() - castRetryAt >= 0)) {
            int delay = randomDelay(client.level.getRandom(), cfg.autoFishCastDelayMinMs,
               cfg.autoFishCastDelayMaxMs, AddonConfig.MAX_FISH_CAST_DELAY_MS);
            schedule(client, new RodAction(player, client.level, slot, null, null), delay);
         }
         return;
      }

      castRetryAt = 0;
      if (pending != null && pending.hook() == hook) return;
      pending = null;
      if (hook == reeledHook) return;
      // SkyBlock can announce a bite with a server nametag without setting vanilla bobber metadata.
      boolean vanillaBite = ((FishingHookAccessor)hook).csb_gameplay$isBiting();
      ArmorStand marker = PresenceWorld.isSkyblock(client) ? findBiteMarker(client.level, hook) : null;
      if (!vanillaBite && marker == null) return;
      int delay = randomDelay(client.level.getRandom(), cfg.autoFishReelDelayMinMs,
         cfg.autoFishReelDelayMaxMs, AddonConfig.MAX_FISH_REEL_DELAY_MS);
      schedule(client, new RodAction(player, client.level, slot, hook, marker), delay);
   }

   private static void observeHook(Minecraft client, LocalPlayer player, FishingHook hook) {
      if (!hasActiveRod(client, player)) {
         observedHook = null;
         return;
      }
      if (hook != null && hook.isAlive()) {
         observedHook = hook;
         return;
      }
      if (observedHook != null && observedHook != reeledHook) {
         AddonConfig.INSTANCE.autoFish = false;
         pending = null;
         AddonConfig.save();
         player.sendSystemMessage(Component.literal("[csb] Auto Fish stopped because the bobber disappeared unexpectedly.")
            .withStyle(ChatFormatting.YELLOW));
      }
      observedHook = null;
   }

   public static void beforeRodUse(Player user, InteractionHand hand) {
      if (!AddonConfig.INSTANCE.autoFish || !isFishingRod(user.getItemInHand(hand))) return;
      var client = Minecraft.getInstance();
      if (client.player != user || user.fishing == null || !user.fishing.isAlive()) return;
      reeledHook = user.fishing;
      AutoFishCombat.beforeRodUse(user, hand);
   }

   static int randomDelay(RandomSource random, int first, int second, int limit) {
      int min = Math.clamp(Math.min(first, second), 0, limit);
      int max = Math.clamp(Math.max(first, second), 0, limit);
      return min + random.nextInt(max - min + 1);
   }

   public static boolean keepsRunningOnFocusLoss(Minecraft client) {
      return canUseRod(client, client.player) || AutoFishCombat.active(client);
   }

   static boolean isFishingRod(ItemStack stack) {
      return stack.getItem() instanceof FishingRodItem && !isFlayWeapon(stack);
   }

   private static boolean isFlayWeapon(ItemStack stack) {
      return switch (SwordItems.skyblockId(stack).orElse("")) {
         case "FLAMING_FLAY", "SOUL_WHIP" -> true;
         default -> false;
      };
   }

   private static boolean hasActiveRod(Minecraft client, LocalPlayer player) {
      return AddonConfig.INSTANCE.autoFish && player != null && client.level != null && client.gameMode != null
         && player.isAlive() && !player.isSpectator() && isFishingRod(player.getMainHandItem());
   }

   private static boolean canUseRod(Minecraft client, LocalPlayer player) {
      return hasActiveRod(client, player)
         && ClientUiAccess.screen(client) == null && !ClientUiAccess.hasOverlay(client)
         && !client.options.keyUse.isDown();
   }

   private static void schedule(Minecraft client, RodAction action, int delayMs) {
      pending = action;
      if (delayMs == 0) {
         finish(client, action);
         return;
      }
      CompletableFuture.delayedExecutor(delayMs, TimeUnit.MILLISECONDS, client).execute(() -> finish(client, action));
   }

   private static void finish(Minecraft client, RodAction action) {
      if (pending != action) return;
      pending = null;
      LocalPlayer player = client.player;
      if (player != action.player() || client.level != action.level() || !canUseRod(client, player)
            || player.getInventory().getSelectedSlot() != action.slot()) return;
      FishingHook hook = player.fishing;
      if (action.hook() == null) {
         if (!AddonConfig.INSTANCE.autoFishCast || hook != null && hook.isAlive()) return;
         castRetryAt = System.nanoTime() + CAST_RETRY_NANOS;
      } else {
         if (hook != action.hook() || !hook.isAlive() || hook == reeledHook) return;
         if (action.marker() != null) consumedMarker = action.marker();
      }
      useRod(client, player);
   }

   private static ArmorStand findBiteMarker(ClientLevel level, FishingHook hook) {
      var area = hook.getBoundingBox().inflate(BITE_MARKER_RADIUS, BITE_MARKER_HEIGHT, BITE_MARKER_RADIUS);
      var markers = level.getEntitiesOfClass(ArmorStand.class, area,
         stand -> stand != consumedMarker && stand.isAlive() && isBiteMarker(stand));
      if (markers.isEmpty()) return null;
      var otherHooks = level.getEntitiesOfClass(FishingHook.class,
         area.inflate(BITE_MARKER_RADIUS, BITE_MARKER_HEIGHT, BITE_MARKER_RADIUS), entity -> entity != hook && entity.isAlive());
      ArmorStand closest = null;
      double distance = BITE_MARKER_RADIUS * BITE_MARKER_RADIUS;
      for (var marker : markers) {
         double markerDistance = horizontalDistanceSquared(hook, marker);
         if (markerDistance < distance && otherHooks.stream().noneMatch(other ->
               Math.abs(other.getY() - marker.getY()) <= BITE_MARKER_HEIGHT
                  && horizontalDistanceSquared(other, marker) <= markerDistance)) {
            closest = marker;
            distance = markerDistance;
         }
      }
      return closest;
   }

   private static boolean isBiteMarker(ArmorStand stand) {
      var name = stand.getCustomName();
      return name != null && "!!!".equals(ChatFormatting.stripFormatting(name.getString()).strip());
   }

   private static double horizontalDistanceSquared(FishingHook hook, ArmorStand marker) {
      double dx = hook.getX() - marker.getX();
      double dz = hook.getZ() - marker.getZ();
      return dx * dx + dz * dz;
   }

   private static void useRod(Minecraft client, LocalPlayer player) {
      SwingAccess.swingMainHand(player);
      client.gameMode.useItem(player, InteractionHand.MAIN_HAND);
   }
}
