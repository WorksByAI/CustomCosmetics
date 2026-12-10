// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customskyblock.addons.mining.MiningRotation;
import com.customskyblock.addons.mining.MiningCamera;
import com.customcosmetics.compatibility.ClientUiAccess;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

final class PowderDefense {
    private static final double RANGE = 3.5;
    private static final Set<UUID> struck = new HashSet<>();
    private static LocalPlayer owner;
    private static boolean engaged;
    private static final MiningRotation ROTATION = new MiningRotation();

    private PowderDefense() {}

    static boolean engaged() {
        return engaged;
    }

    static boolean tick(Minecraft client, boolean enabled) {
        LocalPlayer player = client.player;
        if (player != owner) {
            owner = player;
            struck.clear();
        }
        if (engaged) MiningCamera.clear();
        engaged = false;
        if (!enabled || player == null || client.level == null || client.gameMode == null
            || ClientUiAccess.screen(client) != null || !client.isWindowActive() || !player.isAlive()
            || player.isSpectator() || player.isPassenger()) {
            ROTATION.reset();
            return false;
        }

        var nearby = client.level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(RANGE),
            entity -> entity instanceof Enemy && entity.isAlive() && entity.distanceToSqr(player) <= RANGE * RANGE);
        boolean rotate = AddonConfig.INSTANCE.powderTurnCamera;
        Vec3 eye = player.getEyePosition();
        Vec3 lookEnd = eye.add(player.getViewVector(1).scale(RANGE));
        struck.removeIf(id -> nearby.stream().noneMatch(entity -> entity.getUUID().equals(id)));
        LivingEntity target = null;
        double nearest = Double.POSITIVE_INFINITY;
        for (LivingEntity enemy : nearby) {
            double distance = player.distanceToSqr(enemy);
            if (distance < nearest && !struck.contains(enemy.getUUID()) && enemy.isAttackable()
                && !enemy.isInvisibleTo(player) && player.canAttack(enemy)
                && (rotate || enemy.getBoundingBox().clip(eye, lookEnd).isPresent())
                && player.isWithinEntityInteractionRange(enemy, 0.0) && player.hasLineOfSight(enemy)) {
                target = enemy;
                nearest = distance;
            }
        }
        if (target == null) {
            ROTATION.reset();
            return false;
        }

        var inventory = player.getInventory();
        int previous = inventory.getSelectedSlot();
        int sword = isSword(inventory.getSelectedItem()) ? previous : -1;
        for (int slot = 0; sword == -1 && slot < 9; slot++) {
            if (isSword(inventory.getItem(slot))) {
                sword = slot;
            }
        }
        if (sword < 0) {
            ROTATION.reset();
            return false;
        }

        engaged = true;
        if (rotate) {
            Vec3 delta = target.getBoundingBox().getCenter().subtract(eye);
            float yaw = (float)(Math.atan2(delta.z, delta.x) * Mth.RAD_TO_DEG) - 90.0F;
            float pitch = (float)(-Math.atan2(delta.y, delta.horizontalDistance()) * Mth.RAD_TO_DEG);
            float previousYaw = player.getYRot(), previousPitch = player.getXRot();
            boolean ready = ROTATION.aim(player,target.getUUID(),yaw,pitch);
            MiningCamera.record(player,previousYaw,previousPitch,player.getYRot(),player.getXRot());
            if (!ready) return true;
        } else {
            ROTATION.reset();
        }

        inventory.setSelectedSlot(sword);
        try {
            client.gameMode.attack(player, target);
            AddonSwing.local(player);
            struck.add(target.getUUID());
        } finally {
            inventory.setSelectedSlot(previous);
        }
        return true;
    }

    private static boolean isSword(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        var custom = stack.get(DataComponents.CUSTOM_DATA);
        if (custom != null) {
            var tag = custom.copyTag();
            String id = tag.getCompound("ExtraAttributes").orElse(tag).getStringOr("id", "");
            if (SwordIds.VALUES.contains(id)) {
                return true;
            }
        }

        var lore = stack.get(DataComponents.LORE);
        return lore != null && lore.lines().stream().map(line -> ChatFormatting.stripFormatting(line.getString()).strip())
            .anyMatch(line -> line.matches("(?:COMMON|UNCOMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|SPECIAL|VERY SPECIAL|SUPREME|ULTIMATE)(?: DUNGEON)? SWORD"));
    }

    private static final class SwordIds {
        private static final Set<String> VALUES = load();

        private static Set<String> load() {
            var stream = PowderDefense.class.getResourceAsStream("/assets/csb_nearby_mining/skyblock-swords.txt");
            if (stream == null) {
                return Set.of();
            }
            try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                Set<String> ids = new HashSet<>();
                for (String line; (line = reader.readLine()) != null;) {
                    if (!line.isBlank() && !line.startsWith("#")) {
                        ids.add(line);
                    }
                }
                return Set.copyOf(ids);
            } catch (IOException ignored) {
                return Set.of();
            }
        }
    }
}
