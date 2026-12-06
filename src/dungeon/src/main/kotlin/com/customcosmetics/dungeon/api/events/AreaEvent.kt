package com.customcosmetics.dungeon.api.events

import com.customcosmetics.dungeon.api.events.core.UnfilteredEvent
import com.customcosmetics.dungeon.api.skyblock.location.Island

abstract class AreaEvent {
    class Main(val area: Island?) : UnfilteredEvent()
    class Sub(val subarea: String?) : UnfilteredEvent()
}