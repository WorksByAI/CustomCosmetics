// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/** Matches dungeon chest and Double or Nothing messages to loot delivered to inventory. */
final class ProfitDropReceipts {
    private static final long WINDOW_MILLIS = 3_000;
    private static final long PAIR_WINDOW_MILLIS = 1_250;
    private static final Pattern HEADER = Pattern.compile("(?:WOOD|GOLD|DIAMOND|EMERALD|OBSIDIAN|BEDROCK) CHEST REWARDS");
    private static final Pattern COUNT = Pattern.compile("(.+?)\\s+[x×]([1-9][0-9,]{0,8})$");
    private static final Pattern ENCHANTMENT = Pattern.compile("Enchanted Book \\((.+) ([IVX]+)\\)");
    private static final Pattern HELMET = Pattern.compile("(?:JACKPOT! You just (DOUBLED)|WOMP WOMP! You just (DELETED)) an? (.+)!");
    private static final List<String> LEVELS = List.of("", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X");

    record Reward(String name,String enchantmentSuffix) {
        boolean matches(String id) {
            if (enchantmentSuffix!=null)
                return id.equals("ENCHANTMENT_"+enchantmentSuffix) || id.equals("ENCHANTMENT_ULTIMATE_"+enchantmentSuffix);
            var item=ProfitCatalog.item(id);
            return item!=null && item.name().equalsIgnoreCase(name);
        }
        boolean sameItem(Reward other) {
            return enchantmentSuffix!=null || other.enchantmentSuffix!=null
                ? Objects.equals(enchantmentSuffix,other.enchantmentSuffix) : name.equalsIgnoreCase(other.name);
        }
    }

    private record RewardStack(Reward reward,long quantity,boolean explicitQuantity) {}
    private final List<Claim> pending=new ArrayList<>();
    private long headerAt;
    private boolean reading;

    private static final class Claim {
        final Reward reward;
        final long time;
        double matched;
        long allowed;
        boolean chest, helmet, deleted;

        Claim(Reward reward,long time) {
            this.reward=reward;
            this.time=time;
        }
    }

    boolean read(String message,long now) {
        if (message.length()>4_096) return false;
        if (!reading && !message.contains("CHEST REWARDS") && !message.contains("You just ")) return false;
        boolean added=false;
        for (String raw : message.split("\\R",-1)) {
            String clean=ProfitCatalog.LEGACY.matcher(raw).replaceAll("");
            String line=clean.strip();
            var helmet=HELMET.matcher(line);
            if (helmet.matches()) {
                var stack=parse(helmet.group(3));
                if (stack!=null) {
                    boolean deleted=helmet.group(2)!=null;
                    // The jackpot suffix is the delivered total. A single doubled item has no suffix.
                    long quantity=stack.explicitQuantity ? stack.quantity : 2;
                    addClaim(stack.reward,now,quantity,true,deleted);
                    added=true;
                }
            } else if (HEADER.matcher(line).matches()) {
                headerAt=now;
                reading=true;
            } else if (reading && now-headerAt<=WINDOW_MILLIS && clean.startsWith("    ") && !line.isEmpty()) {
                String name=line.startsWith("RARE REWARD! ") ? line.substring("RARE REWARD! ".length()) : line;
                var stack=parse(name);
                if (stack!=null) {
                    addClaim(stack.reward,now,stack.quantity,false,false);
                    added=true;
                }
            } else {
                reading=false;
            }
        }
        return added;
    }

    private static RewardStack parse(String name) {
        var amount=COUNT.matcher(name);
        boolean explicit=amount.matches();
        long quantity=1;
        if (explicit) {
            name=amount.group(1);
            quantity=Long.parseLong(amount.group(2).replace(",",""));
        }
        var enchantment=ENCHANTMENT.matcher(name);
        String suffix=null;
        if (enchantment.matches()) {
            int level=LEVELS.indexOf(enchantment.group(2));
            if (level<1) return null;
            suffix=enchantment.group(1).toUpperCase(Locale.ROOT).replace(' ','_')+"_"+level;
        }
        return new RewardStack(new Reward(name,suffix),quantity,explicit);
    }

    private void addClaim(Reward reward,long now,long quantity,boolean helmet,boolean deleted) {
        pending.removeIf(claim -> now-claim.time>WINDOW_MILLIS);
        Claim claim=null;
        // A chest and the helmet can announce the same drop independently.
        for (int i=pending.size()-1;i>=0;i--) {
            var candidate=pending.get(i);
            if (now-candidate.time<=PAIR_WINDOW_MILLIS
                    && (helmet ? candidate.chest && !candidate.helmet : candidate.helmet && !candidate.chest)
                    && candidate.reward.sameItem(reward)) {
                claim=candidate;
                break;
            }
        }
        if (claim==null) {
            if (pending.size()>=64) return;
            claim=new Claim(reward,now);
            pending.add(claim);
        }
        claim.helmet|=helmet;
        claim.chest|=!helmet;
        claim.deleted|=deleted;
        claim.allowed=Math.max(claim.allowed,quantity);
    }

    boolean reconcile(ProfitLedger ledger,long now) {
        boolean gained=false;
        for (var iterator=pending.iterator();iterator.hasNext();) {
            var claim=iterator.next();
            if (now-claim.time>WINDOW_MILLIS) {
                iterator.remove();
                continue;
            }
            if (claim.deleted || claim.matched>=claim.allowed) continue;
            var match=ledger.confirmReward(claim.reward,claim.allowed-claim.matched,claim.time-WINDOW_MILLIS,claim.chest);
            claim.matched+=match.matched();
            gained|=match.gained();
        }
        return gained;
    }

    void reset() { pending.clear(); reading=false; }
}
