package com.customcosmetics.dungeon.module.impl.floor7

import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket
import net.minecraft.world.entity.monster.Creeper
import com.customcosmetics.dungeon.api.events.ChatEvent
import com.customcosmetics.dungeon.api.events.PacketEvent
import com.customcosmetics.dungeon.api.events.RenderEvent
import com.customcosmetics.dungeon.api.events.WorldEvent
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.api.skyblock.dungeon.Floor7.inF7Boss
import com.customcosmetics.dungeon.module.Module
import com.customcosmetics.dungeon.module.settings.UIComponent.Companion.childOf
import com.customcosmetics.dungeon.utils.ChatUtils.modMessage
import com.customcosmetics.dungeon.utils.Scheduler.scheduleTask
import com.customcosmetics.dungeon.utils.StringUtils.noControlCodes
import com.customcosmetics.dungeon.utils.skyblock.player.PlayerUtils
import com.customcosmetics.dungeon.utils.skyblock.player.SwapManager

object WitherCloak : Module(
    "Wither Cloak",
    desc = "Tracks Creeper Veil and optionally hides nearby cloak creepers."
) {
    private val hideCloak by switch("Hide cloak", desc = "Hides creepers around the player.")
    private val autoBossCloak by switch("Auto cloak", desc = "Automatically uses Wither Cloak on the F7 boss countdown at 2.")
    private val autoDelay by slider("Delay", 3, 1, 10, 1, unit = "t").childOf(::autoBossCloak)

    private var inCloak = false
    private var swapBackSlot = -1

    override fun onDisable() { reset() }

    init {
        on<ChatEvent.Packet> {
            when (unformatted) {
                "Creeper Veil Activated!" -> inCloak = true
                "Creeper Veil De-activated!",
                "Creeper Veil De-activated! (Expired)",
                "Not enough mana! Creeper Veil De-activated!" -> inCloak = false
            }
        }

        on<PacketEvent.Received, ClientboundSetTitleTextPacket> {
            if (!inF7Boss || !autoBossCloak || inCloak || swapBackSlot != -1 || packet.text.string.noControlCodes != "2") return@on

            val originalSlot = player.inventory.selectedSlot
            if (!SwapManager.swapById("WITHER_CLOAK").success) return@on

            swapBackSlot = originalSlot

            scheduleTask(autoDelay) {
                if (!enabled || swapBackSlot == -1) return@scheduleTask

                modMessage("&aCloaking!")
                PlayerUtils.interact()
            }

            scheduleTask(autoDelay * 2) {
                val slot = swapBackSlot
                swapBackSlot = -1

                if (slot !in 0..8 || !enabled) return@scheduleTask
                SwapManager.swapToSlot(slot)
            }
        }

        on<RenderEvent.Entity> {
            if (!hideCloak) return@on
            val creeper = entity as? Creeper ?: return@on
            if (creeper.health != 20f || !creeper.isInvisible || !creeper.isPowered || creeper.distanceTo(player) > 10f) return@on
            cancel()
        }

        on<WorldEvent.Change> { reset() }
    }

    private fun reset() {
        inCloak = false
        swapBackSlot = -1
    }
}
