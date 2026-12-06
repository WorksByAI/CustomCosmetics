package com.customcosmetics.dungeon.utils.skyblock.player

import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket
import net.minecraft.world.item.ItemStack
import com.customcosmetics.dungeon.annotations.Init
import com.customcosmetics.dungeon.api.events.PacketEvent
import com.customcosmetics.dungeon.api.events.TickEvent
import com.customcosmetics.dungeon.api.events.WorldEvent
import com.customcosmetics.dungeon.api.events.core.EventListener
import com.customcosmetics.dungeon.api.events.core.Priority
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.utils.ChatUtils.modMessage
import com.customcosmetics.dungeon.utils.Shortcuts
import com.customcosmetics.dungeon.utils.StringUtils.noControlCodes
import com.customcosmetics.dungeon.utils.skyblock.item.ItemUtils.loreString
import com.customcosmetics.dungeon.utils.skyblock.item.ItemUtils.skyblockId

@Init
object SwapManager : EventListener, Shortcuts {
    private var lastKnownServerSlot: Int = -1
    private var hasSwappedThisTick: Boolean = false

    init {
        on<TickEvent.Start>(Priority.HIGHEST) { hasSwappedThisTick = false }

        on<WorldEvent.Change> {
            lastKnownServerSlot = -1
            hasSwappedThisTick = false
        }

        on<PacketEvent.ReceivedPost, ClientboundSetHeldSlotPacket> {
            lastKnownServerSlot = packet.slot()
        }

        on<PacketEvent.Sent, ServerboundSetCarriedItemPacket>(Priority.HIGHEST) {
            if (packet.slot == lastKnownServerSlot) {
                cancel()
                return@on
            }

            if (hasSwappedThisTick) {
                cancel()
                if (packet.slot != lastKnownServerSlot) {
                    player.inventory.selectedSlot = lastKnownServerSlot
                }
                return@on
            }

            lastKnownServerSlot = packet.slot
            hasSwappedThisTick = true
        }
    }

    fun swapToSlot(slot: Int) = when {
        mc.player == null -> SwapResult.FAILED
        slot !in 0..8 -> SwapResult.FAILED
        player.inventory.selectedSlot == slot -> SwapResult.ALREADY_SELECTED
        hasSwappedThisTick -> SwapResult.TOO_FAST
        else -> {
            player.inventory.selectedSlot = slot
            connection.send(ServerboundSetCarriedItemPacket(slot))
            SwapResult.SUCCESS
        }
    }

    fun swapByLore(lore: String) = findAndSwap(lore) { it.loreString.noControlCodes.contains(lore, true) }

    fun swapByName(name: String) = findAndSwap(name) { it.hoverName.string.contains(name, true) }

    fun swapById(vararg skyblockIds: String, warnIfMissing: Boolean = true) = findAndSwap(*skyblockIds, warnIfMissing = warnIfMissing) { stack ->
        val id = stack.skyblockId
        id != null && skyblockIds.any { it.equals(id, true) }
    }

    private inline fun findAndSwap(vararg items: String, warnIfMissing: Boolean = true, predicate: (ItemStack) -> Boolean): SwapResult {
        for (i in 0..8) {
            val stack = player.inventory.getItem(i)
            if (stack.isEmpty) continue
            if (predicate(stack)) return swapToSlot(i)
        }

        if (warnIfMissing) modMessage("Could not find ${items.joinToString(", ")}")
        return SwapResult.NOT_FOUND
    }
}

enum class SwapResult(
    val success: Boolean,
    val already: Boolean = false
) {
    SUCCESS(true),
    ALREADY_SELECTED(true, true),
    TOO_FAST(false),
    NOT_FOUND(false),
    FAILED(false);
}
