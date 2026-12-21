// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

/** Identifies editor screens that replace the live module HUDs with previews. */
public interface HudManagerPreview {
    boolean previewsModuleHuds();
    default boolean previewsModuleList() { return previewsModuleHuds(); }
}
