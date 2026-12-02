// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class FontCoverageTest {
    @Test void chineseRetainsGameGlyphsForEnglishAndNumbers() {
        var scope = new FontCoverage("chinese", "");
        for (int codepoint : "中文漢字。！？「」ㄅ𠮷".codePoints().toArray()) assertTrue(scope.includes(codepoint));
        for (int codepoint : "English 123Ａ１あ한Ω".codePoints().toArray()) assertFalse(scope.includes(codepoint));
    }

    @Test void customScopeOnlyMatchesTheEnteredCodePoints() {
        var scope = new FontCoverage("custom", "中𠮷A中\uE000");
        for (int codepoint : "中𠮷A".codePoints().toArray()) assertTrue(scope.includes(codepoint));
        for (int codepoint : "文a𠮶\uE000".codePoints().toArray()) assertFalse(scope.includes(codepoint));
        assertFalse(new FontCoverage("custom", null).includes('A'));

        String atLimit = "A".repeat(FontCoverage.MAX_CUSTOM_LENGTH - 1);
        assertEquals(atLimit, FontCoverage.normalizeCharacters(atLimit + "𠮷"));
    }

    @Test void defaultPreservesTheExistingCoverageAndPackIcons() {
        var scope = new FontCoverage(null, null);
        assertTrue(scope.includes('A'));
        assertTrue(scope.includes('中'));
        assertFalse(scope.includes(0xE000));
        assertFalse(scope.includes(0xF0000));
        var latin = new FontCoverage("latin", "");
        assertTrue(latin.includes('é'));
        assertTrue(latin.includes('1'));
        assertFalse(latin.includes('中'));
    }
}
