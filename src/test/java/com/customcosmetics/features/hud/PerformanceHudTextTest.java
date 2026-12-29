// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import org.junit.jupiter.api.Test;
import static com.customcosmetics.features.hud.PerformanceHudText.Metric.*;
import static org.junit.jupiter.api.Assertions.*;

final class PerformanceHudTextTest {
    @Test void cpsIncludesBothButtonsAndSupportsCustomLabelsAndTotals() {
        assertEquals(new PerformanceHudText.Line("", "8 | 3", " CPS"),
            PerformanceHudText.cps(8, 3, "", " CPS", "", "none"));
        assertEquals(new PerformanceHudText.Line("[L ", "8 | R 3 = 11", "]"),
            PerformanceHudText.cps(8, 3, "L ", "", "#left | R #right = #total", "square"));
        assertEquals("0", PerformanceHudText.cps(0, 1, "", "", "#cps", "none").value());
    }

    @Test void bracketsWrapTheWholeLine() {
        assertEquals(new PerformanceHudText.Line("[FPS: ", "144", "]"),
            PerformanceHudText.format(FPS, 144, "FPS: ", "", "#fps", "square"));
        assertEquals(new PerformanceHudText.Line("(Ping: ", "42 ms", " OK)"),
            PerformanceHudText.format(PING, 42, "Ping: ", " OK", "#pingms", "round"));
    }

    @Test void labelCanFollowTheMetricValueInsideBrackets() {
        assertEquals(new PerformanceHudText.Line("[", "144", " FPS]"),
            PerformanceHudText.format(FPS, 144, "", " FPS", "#fps", "square"));
        assertEquals(new PerformanceHudText.Line("", "42", " Ping"),
            PerformanceHudText.format(PING, 42, "", " Ping", "#ping", "none"));
    }

    @Test void tpsOmitsTheEstimateMarkerButKeepsMissingDataDistinct() {
        assertEquals("19.8", PerformanceHudText.format(TPS, 19.8, "", "", "", null).value());
        assertEquals("19.8", PerformanceHudText.format(TPS, 19.8, "", "", "#tps", "none").value());
        assertEquals("—", PerformanceHudText.format(PING, -1, "", "", "#pingms", "none").value());
    }

    @Test void customFormatsPreserveLiteralsButDropControlCharacters() {
        assertEquals(new PerformanceHudText.Line("{T: ", "42/42 ms", "}"),
            PerformanceHudText.format(PING, 42, "T:\u0007 ", "", "#ping/#pingms", "curly"));
    }

    @Test void tpsPrecisionAndTrailingZerosAreConfigurable() {
        assertEquals("20", PerformanceHudText.format(TPS, 19.8, "", "", "#tps", "none", 0, true).value());
        assertEquals("19.800", PerformanceHudText.format(TPS, 19.8, "", "", "#tps", "none", 3, true).value());
        assertEquals("20", PerformanceHudText.format(TPS, 20, "", "", "#tps", "none", 3, false).value());
        assertEquals("19.8", PerformanceHudText.format(TPS, 19.8, "", "", "#tps", "none", 3, false).value());
        assertEquals("—", PerformanceHudText.format(TPS, Double.NaN, "", "", "#tps", "none", 2, true).value());
        assertEquals("42 ms", PerformanceHudText.format(PING, 42, "", "", "#pingms", "none", 3, true).value());
    }

    @Test void fontChoicesAreIndependentForEachMetric() {
        Object game = new Object(), clickGui = new Object();
        int mask = PerformanceHudText.fontMask(true, false, true);
        assertSame(clickGui, PerformanceHudText.font(mask, 0, game, clickGui));
        assertSame(game, PerformanceHudText.font(mask, 1, game, clickGui));
        assertSame(clickGui, PerformanceHudText.font(mask, 2, game, clickGui));
        assertEquals(7, PerformanceHudText.fontMask(true, true, true));
    }
}
