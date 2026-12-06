package com.customcosmetics.dungeon.api.events

import com.customcosmetics.dungeon.api.events.core.Event
import com.customcosmetics.dungeon.api.skyblock.Pet

abstract class PetEvent {
    class Change(val pet: Pet?, val cause: Cause) : Event()

    enum class Cause {
        SUMMON, DESPAWN, AUTOPET, MENU,
    }
}
