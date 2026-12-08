// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import java.util.*;

/** Reconciles signed Sack and inventory changes before counting the same items again. */
final class ProfitLedger {
    enum Source { SACK, INVENTORY }
    private static final long RECONCILE_MS = 35_000;
    private static final int MAX_RECENT = 2048;

    private static final class Change {
        final Source source;
        final String id;
        final long time;
        final boolean added;
        double remaining, credited, confirmedReward;

        Change(Source source,String id,long delta,long time) {
            this.source=source; this.id=id; this.time=time; added=delta>0;
            remaining=Math.abs((double)delta);
        }
    }

    private final Map<String,Double> sack = new HashMap<>(), inventory = new HashMap<>();
    private final Deque<Change> recent = new ArrayDeque<>();

    record RewardMatch(double matched,boolean gained) {}

    RewardMatch confirmReward(ProfitDropReceipts.Reward reward,double quantity,long since,boolean dungeon) {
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
            if (dungeon) ProfitCatalog.markDungeonReward(change.id);
            if (credit>0) {
                change.credited+=credit;
                adjust(Source.INVENTORY,change.id,credit);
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
    boolean isEmpty() { return sack.isEmpty() && inventory.isEmpty(); }
    Set<String> ids() {
        var ids=new HashSet<>(sack.keySet());
        ids.addAll(inventory.keySet());
        return ids;
    }
    void remove(String id) {
        sack.remove(id); inventory.remove(id);
        recent.removeIf(change->change.id.equals(id));
    }
    void clear() { sack.clear(); inventory.clear(); recent.clear(); }
}
