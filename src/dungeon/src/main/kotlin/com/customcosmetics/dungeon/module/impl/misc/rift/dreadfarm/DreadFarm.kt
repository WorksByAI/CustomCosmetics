package com.customcosmetics.dungeon.module.impl.misc.rift.dreadfarm

import com.customcosmetics.dungeon.module.impl.misc.rift.Rift
import com.customcosmetics.dungeon.module.impl.misc.rift.dreadfarm.impl.*
import com.customcosmetics.dungeon.module.settings.group.SettingGroup

@Suppress("unused_expression")
object DreadFarm : SettingGroup(Rift, "Dread farm", subarea = "dreadfarm") {
    init {
        WiltedBerberis
    }
}