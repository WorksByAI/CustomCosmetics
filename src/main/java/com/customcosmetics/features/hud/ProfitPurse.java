// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import com.customcosmetics.features.map.DungeonSidebarReader;
import net.minecraft.client.Minecraft;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Pattern;

final class ProfitPurse {
    enum Transfer { NONE, BANK, MARKET }

    private static final long SETTLE_MILLIS=1_500;
    private static final Pattern BANK_MENU=Pattern.compile(
        "(?:.*\\b(?:bank|banker|banking)\\b.*|(?:withdraw|deposit)(?: coins)?)(?:[!?])?");
    private static final Pattern MARKET_MENU=Pattern.compile(
        ".*\\b(?:bazaar|auction|auctions)\\b.*|manage orders|your orders");
    private static final Pattern BAZAAR_MESSAGE=Pattern.compile(
        "^\\[bazaar] (?:claim(?:ing|ed)|executing|bought|sold|cancelling|cancelled|submitting|putting goods)(?:\\s|!|\\.).*");
    private static final Pattern AUCTION_MESSAGE=Pattern.compile(
        "^(?:\\[auction] )?(?:you )?(?:claimed|claiming|refunded|collected) .*(?:auction|bid).*");
    private static final Pattern BANK_MESSAGE=Pattern.compile(
        "^(?:\\[bank] )?(?:you (?:have )?)?(?:withdrew|withdrawn|deposited) .+ coins!.*(?:account|bank).*");

    private BigDecimal previous, pending=BigDecimal.ZERO, total=BigDecimal.ZERO;
    private long readyAt, excludedUntil, nextSample;
    private Object level;

    static Transfer menu(String title) {
        if (MARKET_MENU.matcher(title).matches()) return Transfer.MARKET;
        if (BANK_MENU.matcher(title).matches()) return Transfer.BANK;
        return Transfer.NONE;
    }

    static Transfer message(String text) {
        String line=text.strip().toLowerCase(Locale.ROOT);
        if (BAZAAR_MESSAGE.matcher(line).matches() || AUCTION_MESSAGE.matcher(line).matches()) return Transfer.MARKET;
        return BANK_MESSAGE.matcher(line).matches() ? Transfer.BANK : Transfer.NONE;
    }

    boolean sample(Minecraft client,long now) {
        if (level!=client.level) {
            rebase();
            level=client.level;
        }
        if (now<nextSample) return false;
        nextSample=now+200;
        BigDecimal balance=null;
        for (String row : DungeonSidebarReader.read(client).rows()) {
            balance=PurseDisplay.balance(row);
            if (balance!=null) break;
        }
        return observe(balance,now);
    }

    boolean observe(BigDecimal balance,long now) {
        boolean changed=false;
        if (readyAt!=0 && now>=readyAt) {
            changed=pending.signum()!=0;
            total=total.add(pending);
            pending=BigDecimal.ZERO;
            readyAt=0;
        }
        if (previous!=null && balance!=null && now>=excludedUntil && balance.compareTo(previous)!=0) {
            pending=pending.add(balance.subtract(previous));
            if (readyAt==0) readyAt=now+SETTLE_MILLIS;
        }
        previous=balance;
        return changed;
    }

    void excludeTransfer(long now) {
        excludedUntil=now+SETTLE_MILLIS;
        pending=BigDecimal.ZERO;
        readyAt=0;
    }

    double total() { return total.doubleValue(); }

    void clearTotal() {
        pending=BigDecimal.ZERO;
        readyAt=0;
        total=BigDecimal.ZERO;
    }

    void rebase() {
        previous=null;
        pending=BigDecimal.ZERO;
        nextSample=readyAt=excludedUntil=0;
        level=null;
    }

    void reset() {
        rebase();
        clearTotal();
    }
}
