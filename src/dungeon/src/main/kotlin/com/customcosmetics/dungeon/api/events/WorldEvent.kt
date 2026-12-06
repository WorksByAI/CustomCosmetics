package com.customcosmetics.dungeon.api.events

import com.customcosmetics.dungeon.api.events.core.UnfilteredEvent
import net.minecraft.world.level.chunk.LevelChunk

abstract class WorldEvent {
    abstract class Chunk {
        class Load(val chunk: LevelChunk) : UnfilteredEvent()
    }
    class Change : UnfilteredEvent()
    abstract class Load {
        class Start : UnfilteredEvent()
    }
}