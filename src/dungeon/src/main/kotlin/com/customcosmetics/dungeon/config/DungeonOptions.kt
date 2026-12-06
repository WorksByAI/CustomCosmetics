package com.customcosmetics.dungeon.config

import com.customcosmetics.dungeon.api.skyblock.dungeon.Dungeon
import com.customcosmetics.dungeon.api.skyblock.dungeon.enums.Floor
import com.customcosmetics.dungeon.module.Module
import com.customcosmetics.dungeon.module.settings.UIComponent.Companion.childOf
import com.customcosmetics.dungeon.module.settings.impl.SelectorComponent

object DungeonOptions : Module("Click GUI") {
    val forceSkyblock by switch("Force skyblock")
    val forceDungeons by switch("Force dungeon").onValueChanged { _, new ->
        if (new) Dungeon.setFloor(dungeonFloor.selected)
    }
    val dungeonFloor: SelectorComponent<Floor> by selector("Floor", Floor.F7).childOf(::forceDungeons)
        .onValueChanged { _, new -> if (forceDungeons) Dungeon.setFloor(new.selected) }
}
