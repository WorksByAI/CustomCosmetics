// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import java.util.*;

/** Reconciles signed Sack and inventory changes before counting the same items again. */
final class ProfitLedger {
    enum Source { SACK, INVENTORY }
    private static final long RECONCILE_MS = 35_000;
    private static final long INVENTORY_DROP_WINDOW_MS = 4_000;
    private static final int MAX_RECENT = 2048;

    private static final class Change {
        final Source source;
        final String id;
        final long time;
        final boolean added;
        double remaining, credited, confirmedReward, matchedDrop;

        Change(Source source,String id,long delta,long time) {
            this.source=source; this.id=id; this.time=time; added=delta>0;
            remaining=Math.abs((double)delta);
        }
    }

    private final Map<String,Double> sack = new HashMap<>(), inventory = new HashMap<>();
    private final Deque<Change> recent = new ArrayDeque<>();
    private final Map<String,Double> rareDrops=new HashMap<>(), rareInSack=new HashMap<>(), rareInInventory=new HashMap<>();
    private final Deque<Announcement> announcements=new ArrayDeque<>();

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
        var announcement=new Announcement(drop.id(),drop.quantity(),now);
        rareDrops.merge(drop.id(),(double)drop.quantity(),Double::sum);
        for (var iterator=recent.descendingIterator();iterator.hasNext() && announcement.unmatched>0;)
            matchDrop(iterator.next(),announcement);
        if (announcement.unmatched>0) {
            if (announcements.size()>=MAX_RECENT) announcements.removeFirst();
            announcements.addLast(announcement);
        }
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

    RewardMatch confirmDungeonReward(ProfitDungeonRewards.Reward reward,double quantity,long since) {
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
            matched+=units;
            ProfitCatalog.markDungeonReward(change.id);
            if (credit>0) {
                change.credited+=credit;
                adjust(Source.INVENTORY,change.id,credit);
                matchDrops(change);
                gained=true;
            }
        }
        return new RewardMatch(matched,gained);
    }

    boolean record(Source source,Map<String,Long> changes,long now,boolean acceptUnmatched) {
        expire(now);
        var batch = new ArrayList<Change>();
        changes.forEach((id,delta) -> { if (delta!=0) batch.add(new Change(source,id,delta,now)); });
        boolean gained = false;
        for (var change : batch) {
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
                gained=true;
            }
            recent.addLast(change);
        }

        // A compactor or quick craft can report input and output through different channels or in either order.
        var removed = new HashMap<String,List<Change>>();
        for (var delta : recent) if (!delta.added && delta.remaining>0)
            removed.computeIfAbsent(delta.id,ignored->new ArrayList<>()).add(delta);
        if (!removed.isEmpty()) for (var delta : recent) {
            if (!delta.added || delta.remaining<=0) continue;
            gained |= compact(delta,removed);
        }
        recent.removeIf(change -> change.remaining<=0);
        for (var change : batch) matchDrops(change);
        while (recent.size()>MAX_RECENT) recent.removeFirst();
        return gained;
    }

    private boolean compact(Change output,Map<String,List<Change>> removed) {
        boolean converted = false;
        double ratio = 1;
        var item = ProfitCatalog.item(output.id);
        for (int depth=0; depth<6 && item!=null && item.ingredient()!=null && output.remaining>0; depth++) {
            ratio*=item.units();
            String ingredient=item.ingredient();
            for (var input : removed.getOrDefault(ingredient,List.of()).reversed()) {
                double units=Math.min(output.remaining,input.remaining/ratio);
                if (units<=0) continue;
                double sourceUnits=units*ratio;
                double tracked=take(input.source,ingredient,sourceUnits);
                tracked+=take(input.source==Source.SACK ? Source.INVENTORY : Source.SACK,ingredient,sourceUnits-tracked);
                double alreadyCredited=Math.min(units,output.credited);
                output.credited-=alreadyCredited;
                output.remaining-=units;
                input.remaining-=sourceUnits;
                adjust(output.source,output.id,tracked/ratio-alreadyCredited);
                converted |= tracked>0;
            }
            item=ProfitCatalog.item(ingredient);
        }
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
        double sackCount=useSack ? count(Source.SACK,id) : 0;
        double inventoryCount=useInventory ? count(Source.INVENTORY,id) : 0;
        double duplicate=Math.min(sackCount,rareInSack.getOrDefault(id,0d))
            +Math.min(inventoryCount,rareInInventory.getOrDefault(id,0d));
        return sackCount+inventoryCount+Math.max(0,rareDrops.getOrDefault(id,0d)-duplicate);
    }
    boolean isEmpty() { return sack.isEmpty() && inventory.isEmpty() && rareDrops.isEmpty(); }
    Set<String> ids() {
        var ids=new HashSet<>(sack.keySet());
        ids.addAll(inventory.keySet());
        ids.addAll(rareDrops.keySet());
        return ids;
    }
    void remove(String id) {
        sack.remove(id); inventory.remove(id);
        rareDrops.remove(id); rareInSack.remove(id); rareInInventory.remove(id);
        recent.removeIf(change->change.id.equals(id));
        announcements.removeIf(announcement->announcement.id.equals(id));
    }
    void clear() {
        sack.clear(); inventory.clear(); recent.clear();
        rareDrops.clear(); rareInSack.clear(); rareInInventory.clear(); announcements.clear();
    }
}
