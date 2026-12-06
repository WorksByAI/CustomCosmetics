package com.customcosmetics.dungeon.api.events

import com.customcosmetics.dungeon.api.events.core.Event
import com.customcosmetics.dungeon.api.skyblock.dungeon.enums.DungeonClass

abstract class PartyEvent {
    class Message(val sender: String, val content: String) : Event()

    abstract class Member {
        class Join(val name: String, val clazz: DungeonClass? = null) : Event()
    }

    class Disband : Event()
}
