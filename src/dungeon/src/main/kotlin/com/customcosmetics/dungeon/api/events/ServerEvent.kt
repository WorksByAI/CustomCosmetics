package com.customcosmetics.dungeon.api.events

import com.customcosmetics.dungeon.api.events.core.Event

abstract class ServerEvent {
    class Connect(val ip: String) : Event()
    class Disconnect(val ip: String) : Event()
}