package com.customcosmetics.dungeon.module.impl.general

import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.api.events.ServerEvent
import com.customcosmetics.dungeon.api.events.TickEvent
import com.customcosmetics.dungeon.api.skyblock.location.Location
import com.customcosmetics.dungeon.module.Module
import com.customcosmetics.dungeon.utils.ChatUtils

object AutoJoinSkyBlock : Module(
    "Auto Join SkyBlock",
    desc = "Automatically joins SkyBlock after connecting to Hypixel."
) {
    private var armed = false
    private var pendingJoin = false
    private var joinTicks = 0
    private var lastJoinAt = 0L

    init {
        on<ServerEvent.Connect> {
            if (System.currentTimeMillis() - lastJoinAt < 30_000L) return@on

            armed = true
            pendingJoin = false
            joinTicks = 0
        }

        on<ServerEvent.Disconnect> {
            reset()
        }

        on<TickEvent.End> {
            if (!armed) return@on

            if (!pendingJoin) {
                if (!Location.onHypixel) return@on
                lastJoinAt = System.currentTimeMillis()
                pendingJoin = true
                joinTicks = 0
            }

            if (Location.inSkyblock) return@on.also { reset() }

            if (++joinTicks < 20) return@on
            if (mc.player?.connection == null) return@on

            reset()
            ChatUtils.command("skyblock")
        }
    }

    override fun onDisable() {
        reset()
    }

    private fun reset() {
        armed = false
        pendingJoin = false
        joinTicks = 0
    }
}
