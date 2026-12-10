// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.gameplay;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Optional CSB client addon, discovered only by the Cheating edition. */
public interface CheatingAddon {
    String name();
    void init();
    List<Option> options();

    record Option(String label, BooleanSupplier enabled, Consumer<Boolean> setEnabled) {}
}
