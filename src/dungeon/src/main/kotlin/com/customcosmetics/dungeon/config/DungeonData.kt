package com.customcosmetics.dungeon.config

import com.customcosmetics.dungeon.annotations.Internal
import com.customcosmetics.dungeon.module.settings.group.SettingGroup
import com.customcosmetics.dungeon.module.settings.impl.TextComponent

@Internal
object DungeonData : SettingGroup(DungeonOptions, TextComponent("").hide()) {
    var currentPet by textInput("Current pet", length = 0).hide()
}
