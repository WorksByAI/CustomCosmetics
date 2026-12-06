package com.customcosmetics.dungeon.api.events

import com.customcosmetics.dungeon.api.events.core.Event

abstract class GameEvent {
    class Load : Event()
    class Unload : Event()
}