package com.customcosmetics.dungeon.module.impl.dungeon

import net.minecraft.core.BlockPos
import net.minecraft.network.protocol.game.ClientboundForgetLevelChunkPacket
import net.minecraft.world.phys.Vec3
import com.customcosmetics.dungeon.api.events.PacketEvent
import com.customcosmetics.dungeon.api.events.TickEvent
import com.customcosmetics.dungeon.api.events.WorldEvent
import com.customcosmetics.dungeon.api.events.core.Event
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.api.skyblock.dungeon.Dungeon
import com.customcosmetics.dungeon.api.skyblock.dungeon.odonscanning.tiles.OdonDoor
import com.customcosmetics.dungeon.api.skyblock.location.Island
import com.customcosmetics.dungeon.module.Module
import com.customcosmetics.dungeon.module.impl.dungeon.autoclear.executor.ClearExecutor
import com.customcosmetics.dungeon.module.impl.dungeon.autoclear.getLockedDoor
import com.customcosmetics.dungeon.module.impl.dungeon.autoclear.impl.InteractiveMap
import com.customcosmetics.dungeon.module.impl.dungeon.autoclear.pathToDoor
import com.customcosmetics.dungeon.utils.skyblock.player.interact.AuraManager

object AutoBloodRush : Module(
    "Auto Blood Rush",
    desc = "Travels to locked Wither and Blood doors and opens them automatically.", // TODO: change this
    area = Island.Dungeon
) {
    private val mode by selector("Mode", "Doorcamp", listOf("Doorcamp"), desc = "Doorcamp travels to the closest locked door and auras it until it opens.") // TODO: make this enums
    private val auraRange by slider("Aura range", 5.0, 3.0, 6.0, 0.1, desc = "Maximum distance for opening the targeted door.")
    private val retryDelay by slider("Retry delay", 500, 100, 2000, 50, unit = "ms", desc = "Delay between attempts to open the targeted door.")

    private var targetDoor: OdonDoor? = null
    private var lastPath = 0L
    private var lastClick = 0L

    init {
        on<TickEvent.End> {
            if (!Dungeon.hasStarted || !Dungeon.inClear || Dungeon.isDead || com.customcosmetics.dungeon.compat.GameAccess.screen() != null && !InteractiveMap.mapOpen || mode.selected != "Doorcamp") {
                reset()
                return@on
            }

            if (targetDoor?.locked == false) reset()
            if (ClearExecutor.routing) return@on

            val door = targetDoor ?: getLockedDoor()?.also { targetDoor = it } ?: return@on
            val doorPos = BlockPos(door.pos.x, 69, door.pos.z)
            val now = System.currentTimeMillis()

            if (player.eyePosition.distanceToSqr(Vec3.atCenterOf(doorPos)) <= auraRange * auraRange) {
                if (AutoDoorOpener.enabled || now - lastClick < retryDelay) return@on
                AuraManager.interactBlock(doorPos)
                lastClick = now
            } else if (now - lastPath >= 1000) {
                pathToDoor(door, owner = this@AutoBloodRush)
                lastPath = now
            }
        }

        on<PacketEvent.Received, ClientboundForgetLevelChunkPacket> {
            if (Dungeon.hasStarted && Dungeon.inClear && !Dungeon.isDead) cancel()
        }

        on<WorldEvent.Change> { reset() }
    }

    override fun onDisable() {
        reset()
    }

    override fun shouldHandle(event: Event): Boolean = event is WorldEvent.Change || super.shouldHandle(event)

    private fun reset() {
        if (ClearExecutor.owner === this) ClearExecutor.cancel()
        targetDoor = null
        lastPath = 0L
        lastClick = 0L
    }
}
