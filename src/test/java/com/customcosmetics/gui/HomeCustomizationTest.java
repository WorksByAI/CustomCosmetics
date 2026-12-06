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
    @Test void extractsOnlyThePlainQuoteFromTheProvider() {
        assertEquals("山海有相逢。", HomeQuote.parse("{\"hitokoto\":\" 山海有相逢。 \",\"from\":\"example\"}"));
        for (String body : List.of("null", "[]", "{}", "{\"hitokoto\":5}", "{\"hitokoto\":\"§kspam\"}", "{\"hitokoto\":\"a\\nb\"}"))
            assertNull(HomeQuote.parse(body));
    }
}
