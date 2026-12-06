package com.customcosmetics.dungeon.api.events

import com.customcosmetics.dungeon.api.events.core.Event

abstract class TickEvent {
    class Start : Event()
    class End : Event()
    class Server(val ticks: Int) : Event()
}