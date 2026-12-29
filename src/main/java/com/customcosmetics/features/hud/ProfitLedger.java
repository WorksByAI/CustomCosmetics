// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import java.util.*;
import java.util.function.Predicate;

/** Reconciles signed Sack and inventory changes before counting the same items again. */
final class ProfitLedger {
    enum Source { SACK, INVENTORY }
    private static final long RECONCILE_MS = 35_000;
    private static final long INVENTORY_DROP_WINDOW_MS = 4_000;
    private static final long HIGHLIGHT_MILLIS = 10_000;
    private static final int MAX_RECENT = 2048;

    private static final class Change {
        final Source source;
        final String id;
        final long time;
        final boolean added;
        double remaining, credited, confirmedReward, matchedDrop, before;

        Change(Source source,String id,long delta,long time) {
            this.source=source; this.id=id; this.time=time; added=delta>0;
            remaining=Math.abs((double)delta);
        }
    }

    private final Map<String,Double> sack = new HashMap<>(), inventory = new HashMap<>();
    private final Map<String,Double> dungeonRewards = new HashMap<>();
    private final Deque<Change> recent = new ArrayDeque<>();
    private final Map<String,Double> rareDrops=new HashMap<>(), rareInSack=new HashMap<>(), rareInInventory=new HashMap<>();
    private final Deque<Announcement> announcements=new ArrayDeque<>();
    private final Map<String,Long> lastGain=new HashMap<>();
    private final Predicate<String> selected;

    ProfitLedger() { this(id -> true); }
    ProfitLedger(Predicate<String> selected) { this.selected=selected; }

    private static final class Announcement {
        final String id;
        final long time;
        double unmatched;

        Announcement(String id,long quantity,long now) {
            this.id=id;
            time=now;
            unmatched=quantity;
        }
    }

    void announce(ProfitChatDrops.Drop drop,long now) {
        expire(now);
        double before=quantity(drop.id(),true,true);
        var announcement=new Announcement(drop.id(),drop.quantity(),now);
        rareDrops.merge(drop.id(),(double)drop.quantity(),Double::sum);
        for (var iterator=recent.descendingIterator();iterator.hasNext() && announcement.unmatched>0;)
            matchDrop(iterator.next(),announcement);
        if (announcement.unmatched>0) {
            if (announcements.size()>=MAX_RECENT) announcements.removeFirst();
            announcements.addLast(announcement);
        }
        markGain(drop.id(),before,now);
    }

    private void matchDrops(Change change) {
        if (change.credited<=change.matchedDrop) return;
        for (var iterator=announcements.descendingIterator();iterator.hasNext() && change.credited>change.matchedDrop;) {
            var announcement=iterator.next();
            matchDrop(change,announcement);
            if (announcement.unmatched<=0) iterator.remove();
        }
    }

    private void matchDrop(Change delivered,Announcement announcement) {
        if (!delivered.id.equals(announcement.id) || delivered.credited<=delivered.matchedDrop) return;
        long window=delivered.source==Source.SACK ? RECONCILE_MS : INVENTORY_DROP_WINDOW_MS;
        if (Math.abs(delivered.time-announcement.time)>window) return;
        double matched=Math.min(announcement.unmatched,delivered.credited-delivered.matchedDrop);
        delivered.matchedDrop+=matched;
        announcement.unmatched-=matched;
        var overlaps=delivered.source==Source.SACK ? rareInSack : rareInInventory;
        overlaps.merge(delivered.id,matched,Double::sum);
    }

    record RewardMatch(double matched,boolean gained) {}

    RewardMatch confirmDungeonReward(ProfitDungeonRewards.Reward reward,double quantity,long since,long now) {
        double matched=0;
        boolean gained=false;
        for (var changes=recent.descendingIterator();changes.hasNext() && matched<quantity;) {
            var change=changes.next();
            if (change.time<since) break;
            if (change.source!=Source.INVENTORY || !change.added || change.remaining<=change.confirmedReward
                    || !reward.matches(change.id)) continue;
            double units=Math.min(quantity-matched,change.remaining-change.confirmedReward);
            double credit=Math.max(0,units-Math.max(0,change.credited-change.confirmedReward));
            change.confirmedReward+=units;
            dungeonRewards.merge(change.id,units,Double::sum);
            matched+=units;
            ProfitCatalog.markDungeonReward(change.id);
            if (credit>0) {
                double before=quantity(change.id,true,true);
                change.credited+=credit;
                adjust(Source.INVENTORY,change.id,credit);
                matchDrops(change);
                markGain(change.id,before,now);
                gained |= selected.test(change.id);
            }
        }
        return new RewardMatch(matched,gained);
    }

    boolean record(Source source,Map<String,Long> changes,long now,boolean acceptUnmatched) {
        return record(source,changes,now,acceptUnmatched,id -> true);
    }

    // Reconcile all items even when only some should keep the activity timer running.
    boolean record(Source source,Map<String,Long> changes,long now,boolean acceptUnmatched,Predicate<String> includeSource) {
        expire(now);
        var batch = new ArrayList<Change>();
        changes.forEach((id,delta) -> { if (delta!=0) batch.add(new Change(source,id,delta,now)); });
        boolean gained = false;
        for (var change : batch) {
            if (change.added) change.before=quantity(change.id,true,true);
            var earlier = recent.descendingIterator();
            while (change.remaining>0 && earlier.hasNext()) {
                var other=earlier.next();
                if (other.source==source || other.added==change.added || !other.id.equals(change.id)) continue;
                double matched=Math.min(change.remaining,other.remaining);
                change.remaining-=matched; other.remaining-=matched;
                if (other.added && other.credited>0) {
                    double counted=Math.min(other.credited,matched);
                    other.credited-=counted;
                    adjust(other.source,other.id,-counted);
                }
            }
            if (change.remaining<=0) continue;
            if (change.added && acceptUnmatched) {
                change.credited=change.remaining;
                adjust(source,change.id,change.credited);
            }
            recent.addLast(change);
        }

        // A compactor or quick craft can report input and output through different channels or in either order.
        var removed = new HashMap<String,List<Change>>();
        for (var delta : recent) if (!delta.added && delta.remaining>0)
            removed.computeIfAbsent(delta.id,ignored->new ArrayList<>()).add(delta);
        if (!removed.isEmpty()) for (var delta : recent) {
            if (!delta.added || delta.remaining<=0) continue;
            gained |= compact(delta,removed,now) && selected.test(delta.id) && includeSource.test(delta.id);
        }
        recent.removeIf(change -> change.remaining<=0);
        for (var change : batch) {
            matchDrops(change);
            if (change.added && markGain(change.id,change.before,now))
                gained |= selected.test(change.id) && includeSource.test(change.id);
        }
        while (recent.size()>MAX_RECENT) recent.removeFirst();
        return gained;
    }

    private boolean compact(Change output,Map<String,List<Change>> removed,long now) {
        double before=quantity(output.id,true,true);
        boolean converted = false;
        long ratio = 1;
        var item = ProfitCatalog.item(output.id);
        for (int depth=0; depth<6 && item!=null && item.ingredient()!=null && output.remaining>0; depth++) {
            ratio*=item.units();
            String ingredient=item.ingredient();
            var inputs=removed.getOrDefault(ingredient,List.of()).reversed();
            long observed=inputs.stream().mapToLong(input->(long)input.remaining).sum();
            long delivered=Math.min((long)output.remaining,observed/ratio);
            if (delivered>0) {
                long available=(long)(count(Source.SACK,ingredient)+count(Source.INVENTORY,ingredient));
                long convertedItems=Math.min(delivered,available/ratio);
                long consumed=delivered*ratio;
                double trackedToConsume=convertedItems*ratio;
                // Only move tracked raw items when the delivered output accounts for a whole recipe.
                for (var input : inputs) {
                    long used=Math.min(consumed,(long)input.remaining);
                    input.remaining-=used;
                    consumed-=used;
                    double target=Math.min(used,trackedToConsume);
                    double taken=take(input.source,ingredient,target);
                    taken+=take(input.source==Source.SACK ? Source.INVENTORY : Source.SACK,ingredient,target-taken);
                    trackedToConsume-=taken;
                    if (consumed==0) break;
                }
                double alreadyCredited=Math.min(delivered,output.credited);
                output.credited+=convertedItems-alreadyCredited;
                output.remaining-=delivered;
                adjust(output.source,output.id,convertedItems-alreadyCredited);
                converted|=convertedItems>0;
            }
            item=ProfitCatalog.item(ingredient);
        }
        if (converted) markGain(output.id,before,now);
        return converted;
    }

    private void expire(long now) {
        while (!recent.isEmpty() && now-recent.getFirst().time>RECONCILE_MS) recent.removeFirst();
        while (!announcements.isEmpty() && now-announcements.getFirst().time>RECONCILE_MS) announcements.removeFirst();
    }
    private Map<String,Double> amounts(Source source) { return source==Source.SACK ? sack : inventory; }
    private double take(Source source,String id,double units) {
        double amount=Math.min(units,count(source,id));
        adjust(source,id,-amount);
        return amount;
    }
    private void adjust(Source source,String id,double delta) {
        if (delta==0) return;
        var map=amounts(source);
        double value=map.getOrDefault(id,0d)+delta;
        if (value>0.0000001) map.put(id,value);
        else map.remove(id);
    }

    double count(Source source,String id) { return amounts(source).getOrDefault(id,0d); }
    double quantity(String id,boolean useSack,boolean useInventory) {
        return quantity(id,useSack,useInventory,true,false);
    }

    double quantity(String id, boolean useSack, boolean useInventory, boolean includeDrops, boolean includeDungeonRewards) {
        double sackCount = useSack ? count(Source.SACK,id) : 0;
        double inventoryTotal = count(Source.INVENTORY,id);
        double confirmed = Math.min(inventoryTotal,dungeonRewards.getOrDefault(id,0d));
        double inventoryCount = useInventory ? inventoryTotal : includeDungeonRewards ? confirmed : 0;
        double duplicate = Math.min(sackCount,rareInSack.getOrDefault(id,0d))
            + Math.min(inventoryCount,rareInInventory.getOrDefault(id,0d));
        if (includeDrops) return sackCount + inventoryCount + Math.max(0,rareDrops.getOrDefault(id,0d)-duplicate);
        return Math.max(0,sackCount + inventoryCount - duplicate - (useInventory ? confirmed : 0));
    }
    private boolean markGain(String id,double before,long now) {
        if (quantity(id,true,true)<=before+0.0000001) return false;
        lastGain.put(id,now);
        return true;
    }

    boolean recentlyGained(String id,long now) {
        Long at=lastGain.get(id);
        return at!=null && now>=at && now-at<HIGHLIGHT_MILLIS;
    }
    boolean isEmpty() { return sack.isEmpty() && inventory.isEmpty() && rareDrops.isEmpty(); }
    Set<String> ids() {
        var ids=new HashSet<>(sack.keySet());
        ids.addAll(inventory.keySet());
        ids.addAll(rareDrops.keySet());
        return ids;
    }
    void remove(String id) {
        sack.remove(id); inventory.remove(id); dungeonRewards.remove(id);
        lastGain.remove(id);
        rareDrops.remove(id); rareInSack.remove(id); rareInInventory.remove(id);
        recent.removeIf(change->change.id.equals(id));
        announcements.removeIf(announcement->announcement.id.equals(id));
    }
    void clear() {
        sack.clear(); inventory.clear(); recent.clear(); dungeonRewards.clear();
        lastGain.clear();
        rareDrops.clear(); rareInSack.clear(); rareInInventory.clear(); announcements.clear();
    }
}
