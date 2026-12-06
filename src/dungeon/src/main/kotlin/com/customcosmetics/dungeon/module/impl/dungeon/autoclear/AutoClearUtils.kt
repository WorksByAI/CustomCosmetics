package com.customcosmetics.dungeon.module.impl.dungeon.autoclear

import net.minecraft.core.BlockPos
import net.minecraft.client.gui.components.toasts.SystemToast
import net.minecraft.network.chat.Component
import com.customcosmetics.dungeon.compat.GameAccess
import net.minecraft.world.phys.Vec3
import com.customcosmetics.dungeon.api.colour.Colour
import com.customcosmetics.dungeon.api.pathfinding.TeleportPathNode
import com.customcosmetics.dungeon.api.pathfinding.impl.DungeonMapPathfinder
import com.customcosmetics.dungeon.api.skyblock.dungeon.Dungeon
import com.customcosmetics.dungeon.api.skyblock.dungeon.odonscanning.ScanUtils
import com.customcosmetics.dungeon.api.skyblock.dungeon.odonscanning.tiles.DoorType
import com.customcosmetics.dungeon.api.skyblock.dungeon.odonscanning.tiles.OdonDoor
import com.customcosmetics.dungeon.api.skyblock.dungeon.odonscanning.tiles.OdonRoom
import com.customcosmetics.dungeon.api.skyblock.dungeon.odonscanning.tiles.RoomTile
import com.customcosmetics.dungeon.api.skyblock.dungeon.odonscanning.tiles.Rotations
import com.customcosmetics.dungeon.module.impl.dungeon.autoclear.executor.ClearExecutor
import com.customcosmetics.dungeon.module.impl.dungeon.autoclear.executor.nodes.ClearEtherNode
import com.customcosmetics.dungeon.module.impl.dungeon.autoclear.impl.AutoRoutes.routeNodes
import com.customcosmetics.dungeon.utils.ChatUtils.modMessage
import com.customcosmetics.dungeon.utils.StringUtils.containsOneOf
import com.customcosmetics.dungeon.utils.WorldUtils.etherwarpable
import com.customcosmetics.dungeon.utils.WorldUtils.firstNearbyBlock
import com.customcosmetics.dungeon.utils.addVec
import com.customcosmetics.dungeon.utils.distanceToSqr
import com.customcosmetics.dungeon.utils.equalsOneOf
import com.customcosmetics.dungeon.utils.floorPos
import com.customcosmetics.dungeon.utils.getDirection
import com.customcosmetics.dungeon.utils.getLook
import com.customcosmetics.dungeon.utils.player
import com.customcosmetics.dungeon.utils.rayCastVec
import com.customcosmetics.dungeon.utils.skyblock.player.PlayerUtils.getEyeHeight
import com.customcosmetics.dungeon.utils.skyblock.player.RotationUtils.rotate
import com.customcosmetics.dungeon.utils.center

const val HYPE_AOE = 6.0

private val mapToastId = SystemToast.SystemToastId()

fun mapToast(message: String) {
    SystemToast.addOrUpdate(GameAccess.toastManager(), mapToastId, Component.literal("Interactive Map"), Component.literal(message))
}

private val roomOverrides = mapOf(
    "Creeper Beams" to BlockPos(15, 68, 5),
    "Three Weirdos" to BlockPos(15, 68, 22),
    "Water Board" to BlockPos(15, 58, 9),
    "Ice Path" to BlockPos(10, 67, 8),
    "Tic Tac Toe" to BlockPos(11, 68, 16),
    "Ice Fill" to BlockPos(15, 69, 7),
    "Quiz" to BlockPos(15, 68, 5),
    "Boulder" to BlockPos(15, 68, -2),
    "Teleport Maze" to BlockPos(15, 68, -2),
    "Old Trap" to BlockPos(15, 68, -2),
    "New Trap" to BlockPos(15, 68, -2),
    "Cages" to BlockPos(15, 64, 16)
)

private val coreOverrides = mapOf(
    "Gold" to mapOf(
        35550104 to BlockPos(5, 68, 15),
        992885012 to BlockPos(55, 68, 15)
    ),
    "Layers" to mapOf(
        161195688 to BlockPos(53, 68, 53)
    ),
    "Mage" to mapOf(
        925853313 to BlockPos(15, 75, 15)
    ),
    "Deathmite" to mapOf(
        706341009 to BlockPos(5, 68, 15)
    ),
    "Dragon" to mapOf(
        -1334473473 to BlockPos(15, 68, 18)
    )
)

private val canPath: Boolean
    get() {
        if (!player.onGround()) return false
        val room = Dungeon.currentRoom ?: return true
        if (room.name.containsOneOf("Maze", "Boulder")) return false
        if (room.name.contains("Trap") && room.getRelativeCoords(player.blockPosition()).z >= 0) return false
        return true
    }

/**
 * Searches for the nearest locked Wither or Blood door in the dungeon.
 *
 * @return The closest locked [OdonDoor] based on pathfinding distance, or null if none found.
 */
fun getLockedDoor(): OdonDoor? {
    val room = Dungeon.currentRoom ?: return null
    return ScanUtils.scannedDoors
        .filter { it.locked && it.type.equalsOneOf(DoorType.WITHER, DoorType.BLOOD) }
        .map { it to DungeonMapPathfinder.getDistToDoor(room, it) }
        .filter { it.second != Int.MAX_VALUE }
        .minWithOrNull(
            compareBy<Pair<OdonDoor, Int>> { it.second }
                .thenBy { player.position().distanceToSqr(Vec3(it.first.pos.x + 0.5, 69.0, it.first.pos.z + 0.5)) }
        )?.first
}

/**
 * Starts an etherwarp path towards the specified [door]
 *
 * @param door Destination door
 */
fun pathToDoor(door: OdonDoor, faceOnArrival: Boolean = false, owner: Any? = null) {
    val feedback = if (owner == null) ::mapToast else null
    if (!canPath) return feedback?.invoke("Can't start travel from this position.") ?: Unit
    val room = Dungeon.currentRoom ?: return feedback?.invoke("Current room hasn't been detected yet.") ?: Unit
    val goal = DungeonMapPathfinder.getDoorPos(room, door) ?: run {
        if (feedback != null) feedback("Could not find the door coordinates.")
        else modMessage("Could not find door coordinates")
        return
    }

    val onArrival = {
        if (faceOnArrival) {
            val doorCentre = Vec3(door.pos.x + 0.5, 71.0, door.pos.z + 0.5)
            player.rotate(getDirection(doorCentre))
        }
        feedback?.invoke("Reached the door.")
        Unit
    }
    feedback?.invoke("Travelling to the door...")
    ClearExecutor.etherPath(to = goal, owner = owner, onComplete = onArrival, onUnavailable = feedback)
}

/**
 * Navigates to a specific [room] based on target [type]
 *
 * @param room Destination room.
 * @param tile Specific room tile.
 * @param type Navigation type: 0 for room entry, 1 for an autoroute start, 2 for room entry followed by an autoroute start.
 */
fun pathToRoom(room: OdonRoom, tile: RoomTile = room.tiles.first(), type: Int) {
    if (type !in 0..2) return
    if (!canPath) return mapToast("Can't start travel from this position.")

    val enterRoomFirst = type == 2 && Dungeon.currentRoom != room
    val goal = when {
        type == 0 || enterRoomFirst -> {
            val overridePos = roomOverrides[room.name] ?: coreOverrides[room.name]?.get(tile.core)

            if (overridePos != null && room.rotation != Rotations.NONE) {
                room.getRealCoords(overridePos)
            } else {
                tile.blockPos.firstNearbyBlock(25f) { it.etherwarpable }
                    ?: return mapToast("Could not find a landing point in ${room.name}.")
            }
        }
        else -> {
            if (!room.ready) return mapToast("Enter the room before starting its route.")
            val rings = routeNodes[room.name] ?: return mapToast("No route nodes found in ${room.name}.")

            val starts = rings
                .filter { it.start == true }
                .map { room.getRealCoords(it.relative.floorPos) }
                .filter { it.etherwarpable }

            val target = starts
                .find { it.distanceToSqr(tile.blockPos) < 225 } ?: starts.firstOrNull()
            ?: return mapToast("Could not find a reachable route start.")

            target
        }
    }

    val destination = if (type == 0 || enterRoomFirst) room.name else "${room.name} route start"
    mapToast("Travelling to $destination...")
    ClearExecutor.etherPath(to = goal, onUnavailable = ::mapToast, onComplete = {
        if (enterRoomFirst) {
            if (Dungeon.currentRoom == room) pathToRoom(room, tile, type = 1)
            else mapToast("Couldn't reach ${room.name}.")
        } else {
            mapToast("Reached $destination.")
        }
    })
}

fun TeleportPathNode.toEther(): ClearEtherNode {
    val from = vec.addVec(y = getEyeHeight(true))
    val to = getLook(yaw, pitch).scale(60.0)
    val target = rayCastVec(from, to).vec
    return ClearEtherNode(vec, yaw, pitch, Colour.ORANGE, listOf(from, target))
}
