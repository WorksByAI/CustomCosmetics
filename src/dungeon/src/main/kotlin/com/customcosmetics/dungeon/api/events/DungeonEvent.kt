package com.customcosmetics.dungeon.api.events

import net.minecraft.core.BlockPos
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.level.block.state.BlockState
import com.customcosmetics.dungeon.api.events.core.Event
import com.customcosmetics.dungeon.api.skyblock.dungeon.dragons.WitherDragon
import com.customcosmetics.dungeon.api.skyblock.dungeon.enums.Floor
import com.customcosmetics.dungeon.api.skyblock.dungeon.enums.Phase
import com.customcosmetics.dungeon.api.skyblock.dungeon.enums.Stage
import com.customcosmetics.dungeon.api.skyblock.dungeon.odonscanning.tiles.OdonRoom
import com.customcosmetics.dungeon.api.skyblock.dungeon.odonscanning.tiles.RoomState
import com.customcosmetics.dungeon.utils.DualTime

abstract class DungeonEvent {
    class Enter(val floor: Floor) : Event()
    class Start : Event()

    abstract class Dragon {
        class Spawning(val dragon: WitherDragon) : Event()
        class Spawn(val dragon: WitherDragon) : Event()
        class Death(val dragon: WitherDragon, val reason: Reason, val timeAlive: DualTime?) : Event() {
            enum class Reason { Health, Scoreboard, Statue, SpawnTimeout }
        }

        class Priority(val old: WitherDragon?, val new: WitherDragon?) : Event()
    }

    abstract class Secret {
        class Interact(val blockPos: BlockPos, val blockState: BlockState) : Event()
        class Item(val entity: ItemEntity) : Event()
        class Bat : Event()
    }

    abstract class Room {
        class Enter(val room: OdonRoom?) : Event()
        class Scan(val room: OdonRoom) : Event()
        class State(val room: OdonRoom, val old: RoomState, val new: RoomState, val current: Boolean) : Event()
    }

    class DoorOpen(val opener: String) : Event()

    class PhaseComplete(val phase: Phase) : Event()

    class StageComplete(val stage: Stage) : Event() {
        class Full(val stage: Stage) : Event()
    }
}