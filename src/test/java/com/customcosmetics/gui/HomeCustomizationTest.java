// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HomeCustomizationTest {
    @Test void pinningKeepsOrderAndAllowsAnEmptySelection() {
        var original = List.of("NICK", "ZOOM");
        assertEquals(List.of("NICK", "ZOOM", "FONTS"), HomePins.toggle(original, "FONTS"));
        assertEquals(List.of("ZOOM"), HomePins.toggle(original, "NICK"));
        assertEquals(List.of(), HomePins.toggle(List.of("CAPE"), "CAPE"));
        assertEquals(List.of("NICK", "ZOOM"), original);
    }
    @Test void explicitRefreshSkipsTheHomeCacheButSharesAShortCooldown() {
        long start = 100;
        assertTrue(HomeQuote.due(start, 0, false));
        assertFalse(HomeQuote.due(start + 1_999_999_999L, start, true));
        assertTrue(HomeQuote.due(start + 2_000_000_000L, start, true));
        assertFalse(HomeQuote.due(start + 299_999_999_999L, start, false));
        assertTrue(HomeQuote.due(start + 300_000_000_000L, start, false));
        assertEquals("刷新一言", UiText.zh("Refresh Quote"));
    }
    @Test void extractsOnlyThePlainQuoteFromTheProvider() {
        assertEquals("山海有相逢。", HomeQuote.parse("{\"hitokoto\":\" 山海有相逢。 \",\"from\":\"example\"}"));
        for (String body : List.of("null", "[]", "{}", "{\"hitokoto\":5}", "{\"hitokoto\":\"§kspam\"}", "{\"hitokoto\":\"a\\nb\"}"))
            assertNull(HomeQuote.parse(body));
    }
}
