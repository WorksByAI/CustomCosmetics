package com.customcosmetics.dungeon.module.impl.misc.rift

import com.customcosmetics.dungeon.api.skyblock.location.Island
import com.customcosmetics.dungeon.module.Module
import com.customcosmetics.dungeon.module.impl.misc.rift.dreadfarm.DreadFarm
import com.customcosmetics.dungeon.module.impl.misc.rift.dreadfarm.impl.WiltedBerberis

@Suppress("unused_expression")
object Rift : Module(
    "Rift",
    desc = "Helpers for the Rift.",
    area = Island.Rift
) {
    init {
        DreadFarm
    }

    override fun onDisable() {
        WiltedBerberis.onDisable()
    }
}