// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import com.customcosmetics.compatibility.ClientUiAccess;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.*;

final class ProfitInventory {
    private static final long CONTAINER_SETTLE_MILLIS = 1_250;
    private static final long DROP_SETTLE_MILLIS = 2_000;

    private static final class PendingDrop {
        long expires;
        long requested;
        long missing;
    }

    record Batch(Map<String,Long> changes,boolean acceptsPickups) {}
    private static final Batch UNCHANGED = new Batch(Map.of(),false);
    private record ItemKey(String id,String baseId) {}
    private static final ItemKey UNKNOWN = new ItemKey("", "");
    private final Map<CustomData,ItemKey> identities = new IdentityHashMap<>();
    private final Map<String,PendingDrop> drops = new HashMap<>();
    private Map<String,Long> previous=new HashMap<>(), scratch=new HashMap<>();
    private boolean hasBaseline;
    private long nextSample, settleUntil, craftUntil;
    private boolean craftingNow;

    Batch sample(Minecraft client,long now) {
        if (now<nextSample || client.player==null) return null;
        nextSample=now+200;
        var screen=ClientUiAccess.screen(client);
        var player=client.player;
        boolean externalMenu=player.containerMenu!=player.inventoryMenu || isExternalContainer(screen);
        boolean crafting=externalMenu && screen instanceof AbstractContainerScreen<?>
            && screen.getTitle().getString().toLowerCase(Locale.ROOT).contains("craft");
        if (externalMenu) guardContainer(now);
        craftingNow=crafting;
        var slots=player.getInventory();
        var current=scratch;
        current.clear();
        for (int i=0; i<slots.getContainerSize(); i++) add(current,slots.getItem(i));
        add(current,player.containerMenu.getCarried());
        var craft=player.inventoryMenu.getCraftSlots();
        for (int i=0; i<craft.getContainerSize(); i++) add(current,craft.getItem(i));
        var baseline=previous;
        previous=current;
        scratch=baseline;
        if (!hasBaseline) { hasBaseline=true; return null; }
        if (baseline.equals(current)) {
            if (!drops.isEmpty()) drops.values().removeIf(drop -> now>=drop.expires);
            return UNCHANGED;
        }
        var delta=difference(baseline,current);
        reconcileDrops(delta,now);
        if (crafting && delta.values().stream().anyMatch(count->count<0)) suppressCraftOutputs(now);
        return new Batch(delta,acceptsPickups(now));
    }

    void expectDrop(ItemStack stack, boolean entireStack, long now) {
        if (stack.isEmpty()) return;
        var key = identity(stack);
        if (key != UNKNOWN) expectDrop(key.id(),entireStack ? stack.getCount() : 1,now);
    }

    void expectDrop(String id, long quantity, long now) {
        var drop = drops.compute(id,(ignored,previousDrop) ->
            previousDrop == null || now >= previousDrop.expires ? new PendingDrop() : previousDrop);
        drop.requested += quantity;
        drop.expires = now + DROP_SETTLE_MILLIS;
    }

    // A blocked throw can subtract locally and be restored by a later server slot update.
    // Remove just the observed throw and its matching return from the inventory diff.
    void reconcileDrops(Map<String,Long> changes, long now) {
        for (var iterator = drops.entrySet().iterator(); iterator.hasNext();) {
            var entry = iterator.next();
            var drop = entry.getValue();
            if (now >= drop.expires) {
                iterator.remove();
                continue;
            }
            String id = entry.getKey();
            long delta = changes.getOrDefault(id,0L);
            if (delta < 0) {
                long thrown = Math.min(-delta,drop.requested);
                drop.requested -= thrown;
                drop.missing += thrown;
                delta += thrown;
            } else if (delta > 0) {
                long restored = Math.min(delta,drop.missing);
                drop.missing -= restored;
                delta -= restored;
            }
            if (delta == 0) changes.remove(id);
            else changes.put(id,delta);
            if (drop.requested == 0 && drop.missing == 0) iterator.remove();
        }
    }

    static boolean isExternalContainer(net.minecraft.client.gui.screens.Screen screen) {
        return screen instanceof AbstractContainerScreen<?> && !(screen instanceof InventoryScreen);
    }

    // Screen events also catch menus opened and closed between two inventory samples.
    void guardContainer(long now) { settleUntil=Math.max(settleUntil,now+CONTAINER_SETTLE_MILLIS); }
    boolean acceptsPickups(long now) { return now>=settleUntil; }

    boolean craftingRecently(long now) { return craftingNow || now<craftUntil; }
    void suppressCraftOutputs(long now) { craftUntil=now+35_000; }

    void start(long now) {
        hasBaseline=false; nextSample=0; settleUntil=now+1_500; craftUntil=0;
        previous.clear(); scratch.clear();
        craftingNow=false;
        identities.clear();
        drops.clear();
    }

    static Map<String,Long> difference(Map<String,Long> before,Map<String,Long> after) {
        var delta=new HashMap<String,Long>();
        after.forEach((id,count) -> {
            long change=count-before.getOrDefault(id,0L);
            if (change!=0) delta.put(id,change);
        });
        before.forEach((id,count) -> {
            if (!after.containsKey(id) && count!=0) delta.put(id,-count);
        });
        return delta;
    }

    private void add(Map<String,Long> counts,ItemStack stack) {
        if (stack.isEmpty()) return;
        var key = identity(stack);
        if (key==UNKNOWN) return;
        if (ProfitCatalog.item(key.id())==null) {
            var base=ProfitCatalog.item(key.baseId());
            var categories=base==null ? Set.of(ProfitCatalog.Category.OTHER) : base.categories();
            ProfitCatalog.observe(key.id(),stack.getHoverName().getString(),categories);
        }
        counts.merge(key.id(),(long)stack.getCount(),Long::sum);
    }

    private ItemKey identity(ItemStack stack) {
        var data=stack.get(DataComponents.CUSTOM_DATA);
        if (data==null) return UNKNOWN;
        if (identities.size()>512) identities.clear();
        return identities.computeIfAbsent(data,tag->{
            var identity=itemKey(tag.copyTag(),stack);
            if (identity!=UNKNOWN) {
                var name=stack.getHoverName();
                ProfitCatalog.observeRarity(identity.id(),name,name.getString());
            }
            return identity;
        });
    }

    private static ItemKey itemKey(CompoundTag root,ItemStack stack) {
        var data=root.getCompound("ExtraAttributes").orElse(root);
        String id=data.getStringOr("id",root.getStringOr("id",""));
        if (id.isEmpty() || id.length()>128) return UNKNOWN;
        if (id.equals("ENCHANTED_BOOK")) {
            var ench=data.getCompound("enchantments").orElse(null);
            if (ench==null || ench.size()!=1) return UNKNOWN;
            String name=ench.keySet().iterator().next();
            return new ItemKey(ProfitCatalog.normalizeId("ENCHANTMENT_"+name+"_"+ench.getIntOr(name,0)),id);
        }
        if (id.equals("PET")) {
            var variant=petId(data.getStringOr("petInfo",""),stack.getHoverName().getString());
            return variant.isEmpty() ? UNKNOWN : new ItemKey(variant,id);
        }
        if (id.equals("RUNE") || id.equals("UNIQUE_RUNE")) {
            var runes=data.getCompound("runes").orElse(null);
            if (runes!=null && runes.size()==1) {
                String name=runes.keySet().iterator().next();
                return new ItemKey(ProfitCatalog.normalizeId(id+"_"+name+"_"+runes.getIntOr(name,0)),id);
            }
        }
        return new ItemKey(ProfitCatalog.normalizeId(id),ProfitCatalog.normalizeId(id));
    }

    private static String petId(String petInfo,String name) {
        if (petInfo.isEmpty() || petInfo.length()>4096) return "";
        try {
            var pet=JsonParser.parseString(petInfo).getAsJsonObject();
            String tier=pet.get("tier").getAsString(), type=pet.get("type").getAsString();
            int level= name.contains("[Lvl 100]") || name.contains("[Lvl 200]") ? 100 : 1;
            return ProfitCatalog.normalizeId("LVL_"+level+"_"+tier+"_"+type);
        } catch (RuntimeException invalid) { return ""; }
    }
}
