package com.customcosmetics.dungeon.api.skyblock.location

import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket
import net.minecraft.network.protocol.game.ClientboundSetObjectivePacket
import net.minecraft.network.protocol.game.ClientboundSetPlayerTeamPacket
import com.customcosmetics.dungeon.DungeonClient.mc
import com.customcosmetics.dungeon.annotations.Init
import com.customcosmetics.dungeon.api.events.AreaEvent
import com.customcosmetics.dungeon.api.events.PacketEvent
import com.customcosmetics.dungeon.api.events.ServerEvent
import com.customcosmetics.dungeon.api.events.WorldEvent
import com.customcosmetics.dungeon.api.events.core.EventListener
import com.customcosmetics.dungeon.api.events.core.Priority
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.config.DungeonOptions
import com.customcosmetics.dungeon.utils.StringUtils.noControlCodes
import com.customcosmetics.dungeon.utils.StringUtils.startsWithOneOf
import com.customcosmetics.dungeon.utils.equalsOneOf

/**
 * modified OdinFabric (BSD 3-Clause)
 * copyright (c) 2025-2026 odtheking
 * original: https://github.com/odtheking/OdinFabric/blob/main/src/main/kotlin/com/odtheking/odin/utils/skyblock/LocationUtils.kt
 */
@Init
object Location : EventListener {
    private val hypixelService by lazy {
        net.fabricmc.loader.api.FabricLoader.getInstance()
            .getEntrypoints("csb-dungeon-hypixel", java.util.function.BooleanSupplier::class.java).single()
    }
    val onHypixel: Boolean get() = hypixelService.asBoolean
    var onP3Sim: Boolean = false
        private set
    var onAlpha: Boolean = false
        private set
    var inSkyblock: Boolean = false
        private set
    var currentArea: Island = Island.Unknown
        private set
    var subarea: String? = null
        private set
    var currentServer: String? = null
        private set
    var previousServer: String? = null
        private set

    private val teamRegex = Regex("^team_(\\d+)$")
    private val subAreaRegex = Regex("^ ([\uE067\uE020]) .*")
    private val serverIdRegex = Regex("\\d\\d/\\d\\d/\\d\\d (\\w{0,6}) *")

    init {
        on<com.customcosmetics.dungeon.api.events.TickEvent.Start> {
            if (!inSkyblock && onHypixel && mc.level?.scoreboard?.getObjective("SBScoreboard") != null) inSkyblock = true
        }
        on<PacketEvent.ReceivedPost> {
            when (packet) {
                is ClientboundPlayerInfoUpdatePacket -> {
                    if ((!onHypixel && !onP3Sim) || !currentArea.isArea(Island.Unknown) || packet.actions()
                            .none { it.equalsOneOf(ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME) }
                    ) return@on
                    val area = packet.entries().find {
                        it.displayName?.string?.startsWithOneOf("Area: ", "Dungeon: ") == true
                    }?.displayName?.string ?: return@on
                    val newArea = Island.entries
                        .filter { area.contains(it.displayName, true) }
                        .maxByOrNull { it.displayName.length }
                        ?: Island.Unknown
                    if (newArea !== currentArea) {
                        currentArea = newArea
                        AreaEvent.Main(newArea).post()
                    }
                }

                is ClientboundSetObjectivePacket ->
                    if (!inSkyblock) inSkyblock = onHypixel && packet.objectiveName == "SBScoreboard" || DungeonOptions.forceSkyblock || onP3Sim

                is ClientboundSetPlayerTeamPacket -> {
                    val team = packet.parameters.orElse(null) ?: return@on
                    val text = (team.playerPrefix.string + team.playerSuffix.string).noControlCodes

                    if (packet.name.matches(teamRegex) && text.matches(subAreaRegex) && text.lowercase() != subarea) {
                        subarea = text.lowercase()
                        AreaEvent.Sub(text).post()
                    }

                    if (currentArea == Island.Unknown) serverIdRegex.find(text)?.groupValues?.getOrNull(1)?.let {
                        if (currentServer == it) return@let
                        previousServer = currentServer
                        currentServer = it
                    }
                }
            }
        }

        on<WorldEvent.Change>(Priority.LOW) {
            currentArea = Island.Unknown
            inSkyblock = DungeonOptions.forceSkyblock
            AreaEvent.Main(currentArea).post()

            if (subarea == null) return@on
            AreaEvent.Sub(null).post()
            subarea = null
        }

        on<ServerEvent.Connect> {
            if (mc.hasSingleplayerServer()) {
                currentArea = Island.SinglePlayer
                return@on
            }
            onP3Sim = mc.runCatching { ip.contains("p3sim", true) }.getOrDefault(false)
            onAlpha = mc.runCatching { ip == "alpha.hypixel.net" }.getOrDefault(false)
        }

        on<ServerEvent.Disconnect> {
            currentArea = Island.Unknown
            subarea = null
            currentServer = null
            previousServer = null
            inSkyblock = false
            onP3Sim = false
            onAlpha = false
        }
    }
}
