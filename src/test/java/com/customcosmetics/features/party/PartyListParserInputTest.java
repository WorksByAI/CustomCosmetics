// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.party;

import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PartyListParserInputTest {
    @Test void rankedMultiLineReplyAcceptsWindowsAndClassicMacLineEndings() {
        for (String separator : new String[] {"\r\n", "\r", "\n"}) {
            var parser = new PartyListParser();
            var roster = parser.accept(String.join(separator, "§eParty Members (2)",
                "Party Leader: [MVP+] Alice_01 ●", "Party Members: [VIP] BOB ●", ""), 1).orElseThrow();
            assertEquals(Set.of("alice_01", "bob"), roster.names());
        }
    }

    @Test void shortAndOverlongTokensAreNotAddedToTheRoster() {
        var parser = new PartyListParser();
        assertTrue(parser.accept("", 0).isEmpty());
        assertTrue(parser.accept("Party Members (1)", 1).isEmpty());
        assertTrue(parser.accept("Party Members: X 12345678901234567", 2).isEmpty());
        assertEquals(Set.of("alice_01"), parser.accept("Party Members: Alice_01", 3).orElseThrow().names());
    }

    @Test void membershipEventsStillRejectOrdinaryChat() {
        assertTrue(PartyListParser.changed("§a[MVP+] Alice has joined the party."));
        assertTrue(PartyListParser.leftOrJoined("§a[MVP+] Alice has disbanded the party!"));
        assertFalse(PartyListParser.changed("Party > Alice: Bob left the party!"));
    }
}
