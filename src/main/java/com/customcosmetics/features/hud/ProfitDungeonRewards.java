// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Matches the server's claim receipt with actual increases in the player's inventory. */
final class ProfitDungeonRewards {
    private static final long WINDOW_MILLIS = 3_000;
    private static final Pattern HEADER = Pattern.compile("(?:WOOD|GOLD|DIAMOND|EMERALD|OBSIDIAN|BEDROCK) CHEST REWARDS");
    private static final Pattern COUNT = Pattern.compile("(.+?)\\s+[x×]([1-9][0-9,]{0,8})$");
    private static final Pattern ENCHANTMENT = Pattern.compile("Enchanted Book \\((.+) ([IVX]+)\\)");
    private static final List<String> LEVELS = List.of("", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X");

    static int enchantmentLevel(String numeral) { return LEVELS.indexOf(numeral); }

    record Reward(String name,String enchantmentSuffix) {
        boolean matches(String id) {
            if (enchantmentSuffix!=null)
                return id.equals("ENCHANTMENT_"+enchantmentSuffix) || id.equals("ENCHANTMENT_ULTIMATE_"+enchantmentSuffix);
            var item=ProfitCatalog.item(id);
            return item!=null && item.name().equalsIgnoreCase(name);
        }
    }

    private final List<Claim> pending=new ArrayList<>();
    private long headerAt;
    private boolean reading;

    private static final class Claim {
        final Reward reward;
        final long time;
        double remaining;

        Claim(Reward reward,long time,long quantity) {
            this.reward=reward;
            this.time=time;
            this.remaining=quantity;
        }
    }

    boolean read(String message,long now) {
        if (message.length()>4_096) return false;
        if (!reading && !message.contains("CHEST REWARDS")) return false;
        boolean added=false;
        for (String raw : message.split("\\R",-1)) {
            String clean=ProfitCatalog.LEGACY.matcher(raw).replaceAll("");
            String line=clean.strip();
            if (HEADER.matcher(line).matches()) {
                headerAt=now;
                reading=true;
                pending.removeIf(claim -> now-claim.time>WINDOW_MILLIS);
            } else if (reading && now-headerAt<=WINDOW_MILLIS && clean.startsWith("    ") && !line.isEmpty()) {
                if (pending.size()>=64) continue;
                String name=line.startsWith("RARE REWARD! ") ? line.substring("RARE REWARD! ".length()) : line;
                var amount=COUNT.matcher(name);
                long quantity=1;
                if (amount.matches()) {
                    name=amount.group(1);
                    quantity=Long.parseLong(amount.group(2).replace(",",""));
                }
                var enchantment=ENCHANTMENT.matcher(name);
                String enchantmentSuffix=null;
                if (enchantment.matches()) {
                    int level=enchantmentLevel(enchantment.group(2));
                    if (level<1) continue;
                    enchantmentSuffix=enchantment.group(1).toUpperCase(Locale.ROOT).replace(' ','_')+"_"+level;
                }
                pending.add(new Claim(new Reward(name,enchantmentSuffix),headerAt,quantity));
                added=true;
            } else {
                reading=false;
            }
        }
        return added;
    }

    boolean reconcile(ProfitLedger ledger,long now) {
        boolean gained=false;
        for (var iterator=pending.iterator();iterator.hasNext();) {
            var claim=iterator.next();
            if (now-claim.time>WINDOW_MILLIS) {
                iterator.remove();
                continue;
            }
            var match=ledger.confirmDungeonReward(claim.reward,claim.remaining,claim.time-WINDOW_MILLIS,now);
            claim.remaining-=match.matched();
            gained|=match.gained();
            if (claim.remaining<=0) iterator.remove();
        }
        return gained;
    }

    void reset() { pending.clear(); reading=false; }
}
