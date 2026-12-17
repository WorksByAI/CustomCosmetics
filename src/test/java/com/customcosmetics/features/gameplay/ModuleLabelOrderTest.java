// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.gameplay;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ModuleLabelOrderTest {
    @Test void matchesPreviousOrderIncludingTieBreaksAndOnlyMeasuresOncePerLabel() {
        var names = IntStream.range(0, 120).mapToObj(i -> "X".repeat(i % 17) + "-" + i).toList();
        var input = new ArrayList<>(names);
        java.util.Collections.shuffle(input, new Random(703));
        for (boolean longest : new boolean[] {false, true}) {
            var baseline = new ArrayList<>(input);
            var baselineCalls = new AtomicInteger();
            Comparator<String> comparator = Comparator.comparingInt(label -> {
                baselineCalls.incrementAndGet();
                return label.length();
            });
            if (longest) comparator = comparator.reversed();
            baseline.sort(comparator.thenComparing(String::compareToIgnoreCase));
            var optimized = new ArrayList<>(input);
            var calls = new AtomicInteger();
            ModuleLabelOrder.byWidth(optimized, label -> { calls.incrementAndGet(); return label.length(); }, longest);
            assertEquals(baseline, optimized);
            assertEquals(input.size(), calls.get());
            assertTrue(baselineCalls.get() > calls.get());
            System.out.printf("HUD 120 labels %s: font measurements %d -> %d%n", longest ? "longest" : "shortest", baselineCalls.get(), calls.get());
        }
    }

    @Test void skipsMeasurementsWhenNoSortIsNeeded() {
        ModuleLabelOrder.byWidth(new ArrayList<>(List.of("Only row")), label -> fail("No sort needed"), true);
    }
}
