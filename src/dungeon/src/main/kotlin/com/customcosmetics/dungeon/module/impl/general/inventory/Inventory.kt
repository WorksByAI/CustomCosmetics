package com.customcosmetics.dungeon.module.impl.general.inventory

import com.customcosmetics.dungeon.module.Module
import com.customcosmetics.dungeon.module.impl.general.inventory.impl.InventoryHud
import com.customcosmetics.dungeon.module.impl.general.inventory.impl.InventorySearch

object Inventory : Module(
    "Inventory",
    desc = "Various quality of life features for inventory GUIs"
) {
    @Suppress("unused")
    private val feat = listOf(
        InventorySearch, InventoryHud
    )
}
