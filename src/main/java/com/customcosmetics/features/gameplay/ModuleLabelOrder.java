// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.gameplay;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.function.ToIntFunction;

final class ModuleLabelOrder {
    private ModuleLabelOrder() {}

    static void byWidth(List<String> labels, ToIntFunction<String> measure, boolean longestFirst) {
        if (labels.size() < 2) return;
        var widths = HashMap.<String, Integer>newHashMap(labels.size());
        for (String label : labels) widths.put(label, measure.applyAsInt(label));
        Comparator<String> order = Comparator.comparingInt(widths::get);
        if (longestFirst) order = order.reversed();
        labels.sort(order.thenComparing(String::compareToIgnoreCase));
    }
}
