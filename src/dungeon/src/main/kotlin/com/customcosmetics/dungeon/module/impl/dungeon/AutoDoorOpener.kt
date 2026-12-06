package com.customcosmetics.dungeon.module.impl.dungeon

import net.minecraft.core.BlockPos
import net.minecraft.world.InteractionHand
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import com.customcosmetics.dungeon.api.events.TickEvent
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.api.skyblock.dungeon.Dungeon.isDead
import com.customcosmetics.dungeon.api.skyblock.dungeon.odonscanning.ScanUtils
import com.customcosmetics.dungeon.api.skyblock.dungeon.odonscanning.tiles.DoorType
import com.customcosmetics.dungeon.api.skyblock.dungeon.odonscanning.tiles.OdonDoor
import com.customcosmetics.dungeon.api.skyblock.location.Island
import com.customcosmetics.dungeon.api.skyblock.location.invoke
import com.customcosmetics.dungeon.module.Module
import com.customcosmetics.dungeon.module.impl.dungeon.autoclear.impl.InteractiveMap
import com.customcosmetics.dungeon.module.settings.UIComponent.Companion.visibleIf
import com.customcosmetics.dungeon.utils.WorldUtils.state
import com.customcosmetics.dungeon.utils.skyblock.player.interact.AuraManager
import kotlin.math.abs

object AutoDoorOpener : Module(
    "Auto Door Opener",
    desc = "Automatically opens nearby Wither and Blood doors.",
    area = Island.Dungeon(inClear = true)
) {
    private val mode by selector("Mode", "Triggerbot", listOf("Aura", "Triggerbot"), desc = "Aura opens nearby doors automatically. Triggerbot only opens the door you are looking at.")
    private val auraRange by slider("Range", 5.0, 2.0, 6.0, 0.1, desc = "Maximum distance for opening a door.").visibleIf { mode.selected == "Aura" }
    private val retryDelay by slider("Retry delay", 500, 100, 2000, 50, unit = "ms", desc = "Delay between attempts to open a door.")
    private val swing by switch("Swing hand", desc = "Swings the hand when opening a door.")
    private val inMenus by switch("In menus", desc = "Allows doors to be opened while a menu is open.")

    private var lastClick = 0L

    init {
        on<TickEvent.End> {
            if (isDead || com.customcosmetics.dungeon.compat.GameAccess.screen() != null && !inMenus && !InteractiveMap.mapOpen) return@on

            val now = System.currentTimeMillis()
            if (now - lastClick < retryDelay) return@on

            val lockedDoors = ScanUtils.scannedDoors.filter { it.locked }
            val doorPos = when (mode.selected) {
                "Aura" -> findClosestDoor(lockedDoors)
                "Triggerbot" -> findLookedAtDoor(lockedDoors)
                else -> return@on
            } ?: return@on

            AuraManager.interactBlock(doorPos)
            if (swing) player.swing(InteractionHand.MAIN_HAND)
            lastClick = now
        }
    }

    private fun findClosestDoor(doors: Collection<OdonDoor>): BlockPos? {
        val eyePosition = player.eyePosition
        val rangeSq = auraRange * auraRange

        return doors.asSequence()
            .map { BlockPos(it.pos.x, 69, it.pos.z) }
            .filter { eyePosition.distanceToSqr(Vec3.atCenterOf(it)) <= rangeSq }
            .minByOrNull { eyePosition.distanceToSqr(Vec3.atCenterOf(it)) }
    }

    private fun findLookedAtDoor(doors: Collection<OdonDoor>): BlockPos? {
        val hitResult = (mc.hitResult as? BlockHitResult)?.takeIf { it.type == HitResult.Type.BLOCK } ?: return null
        val interactionRange = player.blockInteractionRange()
        if (player.eyePosition.distanceToSqr(hitResult.location) > interactionRange * interactionRange) return null

        val hitPos = hitResult.blockPos

        if (hitPos.y !in 69..73) return null

        return hitPos.takeIf {
            doors.any { door ->
                abs(hitPos.x - door.pos.x) <= 2 &&
                        abs(hitPos.z - door.pos.z) <= 2 &&
                        when (door.type) {
                            DoorType.WITHER -> hitPos.state.block == Blocks.COAL_BLOCK
                            DoorType.BLOOD -> hitPos.state.block == com.customcosmetics.dungeon.compat.GameAccess.colored("DYED_TERRACOTTA", "red")
                            else -> false
                        }
            }
        }
    }
}
