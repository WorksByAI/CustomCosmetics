package com.customcosmetics.dungeon.api.events

import com.customcosmetics.dungeon.api.events.core.Event
import com.customcosmetics.dungeon.api.skyblock.dungeon.enums.DungeonPlayer

object SkyblockPlayerEvent {
    class Leap(val target: DungeonPlayer) : Event()
}
