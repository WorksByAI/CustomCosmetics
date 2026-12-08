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
    record Batch(Map<String,Long> changes,boolean acceptsPickups) {}
    private record ItemKey(String id,String baseId) {}
    private static final ItemKey UNKNOWN = new ItemKey("", "");
    private final Map<CustomData,ItemKey> identities = new IdentityHashMap<>();
    private Map<String,Long> previous;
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
        var current=new HashMap<String,Long>();
        for (int i=0; i<slots.getContainerSize(); i++) add(current,slots.getItem(i));
        add(current,player.containerMenu.getCarried());
        var craft=player.inventoryMenu.getCraftSlots();
        for (int i=0; i<craft.getContainerSize(); i++) add(current,craft.getItem(i));
        var baseline=previous;
        previous=current;
        if (baseline==null) return null;
        var delta=difference(baseline,current);
        if (crafting && delta.values().stream().anyMatch(count->count<0)) suppressCraftOutputs(now);
        return new Batch(delta,acceptsPickups(now));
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
        previous=null; nextSample=0; settleUntil=now+1_500; craftUntil=0;
        craftingNow=false;
        identities.clear();
    }

    static Map<String,Long> difference(Map<String,Long> before,Map<String,Long> after) {
        var delta=new HashMap<>(after);
        before.forEach((id,count)->delta.merge(id,-count,Long::sum));
        delta.values().removeIf(count->count==0);
        return delta;
    }

    private void add(Map<String,Long> counts,ItemStack stack) {
        if (stack.isEmpty()) return;
        var data=stack.get(DataComponents.CUSTOM_DATA);
        if (data==null) return;
        if (identities.size()>512) identities.clear();
        var key=identities.computeIfAbsent(data,tag->{
            var identity=itemKey(tag.copyTag(),stack);
            if (identity!=UNKNOWN) {
                var name=stack.getHoverName();
                ProfitCatalog.observeRarity(identity.id(),name,name.getString());
            }
            return identity;
        });
        if (key==UNKNOWN) return;
        if (ProfitCatalog.item(key.id())==null) {
            var base=ProfitCatalog.item(key.baseId());
            var categories=base==null ? Set.of(ProfitCatalog.Category.OTHER) : base.categories();
            ProfitCatalog.observe(key.id(),stack.getHoverName().getString(),categories);
        }
        counts.merge(key.id(),(long)stack.getCount(),Long::sum);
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
