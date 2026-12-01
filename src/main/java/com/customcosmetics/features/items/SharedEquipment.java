// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.items;

import com.customcosmetics.features.animations.PresenceWorld;
import com.customcosmetics.features.blocking.SwordItems;
import com.customcosmetics.sync.PresenceSync;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.EnumMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

/** A scoped display hint for equipment packets that omit the owner's item UUID. */
public final class SharedEquipment {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND,
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final Pattern WORLD = Pattern.compile("[a-f0-9]{64}");
    private static final Pattern ITEM = Pattern.compile("minecraft:[a-z0-9_]{1,100}");
    private static final Pattern SKYBLOCK = Pattern.compile("[A-Z0-9_.;-]{0,120}");
    private static final Map<ItemStack, Proxy> COPIES = new WeakHashMap<>();
    public static final Snapshot EMPTY = new Snapshot("", Map.of());

    public record SlotItem(String uuid, String item, String skyblockId) {
        boolean matches(String seenItem, String seenSkyblockId) {
            return item.equals(seenItem) && (seenSkyblockId.isEmpty() || skyblockId.equals(seenSkyblockId));
        }
    }
    public record Snapshot(String world, Map<EquipmentSlot, SlotItem> slots) {}
    private record Proxy(String uuid, Object components, int count, ItemStack rendered) {}

    private SharedEquipment() {}

    public static Snapshot capture(Minecraft client, Map<String, ItemAppearanceStore.Appearance> shared) {
        if (shared.isEmpty() || client.player == null) return EMPTY;
        String world = PresenceWorld.appearanceWorld(client);
        if (world.isEmpty()) return EMPTY;
        var slots = new EnumMap<EquipmentSlot, SlotItem>(EquipmentSlot.class);
        for (var slot : SLOTS) {
            var stack = client.player.getItemBySlot(slot);
            var uuid = ItemCosmetics.appearanceKey(stack);
            if (shared.containsKey(uuid)) slots.put(slot, new SlotItem(uuid, item(stack), skyblockId(stack)));
        }
        return slots.isEmpty() ? EMPTY : new Snapshot(world, Map.copyOf(slots));
    }

    public static void encode(JsonObject features, Snapshot snapshot) {
        if (snapshot.slots().isEmpty()) return;
        var equipment = new JsonObject();
        var slots = new JsonObject();
        snapshot.slots().forEach((slot, item) -> {
            var value = new JsonObject();
            value.addProperty("uuid", item.uuid());
            value.addProperty("item", item.item());
            if (!item.skyblockId().isEmpty()) value.addProperty("skyblockId", item.skyblockId());
            slots.add(slot.getName(), value);
        });
        equipment.addProperty("world", snapshot.world());
        equipment.add("slots", slots);
        features.add("itemEquipment", equipment);
    }

    public static Snapshot decode(JsonElement input, Map<String, ItemAppearanceStore.Appearance> shared) {
        if (shared.isEmpty() || !(input instanceof JsonObject value) || !(value.get("slots") instanceof JsonObject slots)
                || slots.size() > SLOTS.length) return EMPTY;
        String world = string(value, "world");
        if (!WORLD.matcher(world).matches()) return EMPTY;
        var result = new EnumMap<EquipmentSlot, SlotItem>(EquipmentSlot.class);
        for (var slot : SLOTS) {
            if (!(slots.get(slot.getName()) instanceof JsonObject item)) continue;
            String uuid = string(item, "uuid"), base = string(item, "item"), id = string(item, "skyblockId");
            if (shared.containsKey(uuid) && ITEM.matcher(base).matches() && SKYBLOCK.matcher(id).matches())
                result.put(slot, new SlotItem(uuid, base, id));
        }
        return result.isEmpty() ? EMPTY : new Snapshot(world, Map.copyOf(result));
    }

    public static ItemStack render(LivingEntity entity, EquipmentSlot slot, ItemStack stack) {
        if (!(entity instanceof Player) || stack.isEmpty() || !ItemCosmetics.active()) return stack;
        var client = Minecraft.getInstance();
        if (entity == client.player || !client.isSameThread()) return stack;
        var hint = PresenceSync.remoteEquipment(entity.getUUID(), slot);
        if (hint == null || !ItemCosmetics.uuid(stack).isEmpty() || !hint.matches(item(stack), skyblockId(stack))) return stack;

        Object revision = ItemCosmetics.componentIdentity(stack);
        var cached = COPIES.get(stack);
        if (cached != null && revision != null && cached.components() == revision && cached.uuid().equals(hint.uuid())
                && cached.count() == stack.getCount()) return cached.rendered();
        var copy = stack.copy();
        var original = stack.get(DataComponents.CUSTOM_DATA);
        var data = original == null ? new CompoundTag() : original.copyTag();
        data.putString("uuid", hint.uuid());
        copy.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        if (COPIES.size() >= 256) COPIES.clear();
        COPIES.put(stack, new Proxy(hint.uuid(), revision, stack.getCount(), copy));
        return copy;
    }

    private static String item(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    private static String skyblockId(ItemStack stack) {
        return SwordItems.skyblockId(stack).orElse("");
    }

    private static String string(JsonObject object, String key) {
        return object.get(key) instanceof com.google.gson.JsonPrimitive text && text.isString() ? text.getAsString() : "";
    }
}
