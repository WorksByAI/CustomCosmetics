package com.customcosmetics.dungeon

import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CoroutineScope
import net.fabricmc.api.ClientModInitializer
import net.minecraft.client.Minecraft
import org.apache.logging.log4j.LogManager
import org.apache.logging.log4j.Logger
import com.customcosmetics.dungeon.api.commands.DungeonCommands
import com.customcosmetics.dungeon.api.events.core.EventListener
import com.customcosmetics.dungeon.config.Config
import com.customcosmetics.dungeon.module.ModuleManager
import com.customcosmetics.dungeon.utils.ui.hud.HudManager

// todo add docs to some utils and apis
object DungeonClient : ClientModInitializer, EventListener {

    const val MOD_ID = "csb_dungeon"
    private val confirmation by lazy {
        net.fabricmc.loader.api.FabricLoader.getInstance()
            .getEntrypoints("csb-dungeon-confirmed", java.util.function.BooleanSupplier::class.java).single()
    }
    val allowed: Boolean get() = confirmation.asBoolean
    private val deviceGate by lazy {
        net.fabricmc.loader.api.FabricLoader.getInstance()
            .getEntrypoints("csb-dungeon-device-enabled", java.util.function.BooleanSupplier::class.java).singleOrNull()
    }
    val deviceEnabled: Boolean get() = deviceGate?.asBoolean == true
    val mc: Minecraft get() = Minecraft.getInstance()
    val scope = CoroutineScope(EmptyCoroutineContext)
    val logger: Logger = LogManager.getLogger("CustomSkyBlock/Dungeon")

    @Suppress("UNUSED_EXPRESSION")
    override fun onInitializeClient() {
        ModuleManager.initialise()
        // Load the shared services and their upstream event subscriptions in dependency order.
        com.customcosmetics.dungeon.api.events.core.EventDispatcher
        com.customcosmetics.dungeon.api.skyblock.location.Location
        com.customcosmetics.dungeon.api.skyblock.dungeon.Dungeon
        com.customcosmetics.dungeon.api.skyblock.dungeon.Floor7
        com.customcosmetics.dungeon.api.skyblock.dungeon.dragons.DragonUtils
        com.customcosmetics.dungeon.api.skyblock.dungeon.terminals.TerminalUtils
        com.customcosmetics.dungeon.api.skyblock.SkyblockPlayer
        com.customcosmetics.dungeon.utils.EntityUtils
        com.customcosmetics.dungeon.utils.skyblock.PartyUtils
        com.customcosmetics.dungeon.utils.skyblock.player.SwapManager
        com.customcosmetics.dungeon.utils.skyblock.player.PetUtils
        com.customcosmetics.dungeon.utils.skyblock.player.LeapManager
        com.customcosmetics.dungeon.utils.skyblock.player.MovementUtils
        com.customcosmetics.dungeon.utils.skyblock.player.RotationUtils
        com.customcosmetics.dungeon.utils.skyblock.player.simulation.PlayerSimulation
        com.customcosmetics.dungeon.utils.skyblock.player.interact.AuraManager
        com.customcosmetics.dungeon.utils.skyblock.player.container.ContainerUtils
        com.customcosmetics.dungeon.utils.skyblock.player.container.task.ContainerManager
        com.customcosmetics.dungeon.utils.skyblock.item.BreakerUtils
        com.customcosmetics.dungeon.module.impl.dungeon.autoclear.executor.ClearExecutor
        DungeonCommands.init()
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STARTED
            .register { ensureDungeonModules() }
    }

    private var initialized = false

    @OptIn(com.customcosmetics.dungeon.annotations.Internal::class)
    fun ensureDungeonModules() {
        if (initialized || !allowed) return
        HudManager.init()
        listOf(com.customcosmetics.dungeon.config.VisualsSettings, com.customcosmetics.dungeon.config.PathSettings, com.customcosmetics.dungeon.config.DungeonData)
        Config.load()
        initialized = true
    }
}
