package com.customcosmetics.dungeon.api.customtriggers

import java.io.File
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket
import net.minecraft.network.protocol.game.ClientboundSoundPacket
import com.customcosmetics.dungeon.DungeonClient.logger
import com.customcosmetics.dungeon.DungeonClient.mc
import com.customcosmetics.dungeon.api.customtriggers.actions.TriggerAction
import com.customcosmetics.dungeon.api.customtriggers.conditions.TriggerCondition
import com.customcosmetics.dungeon.api.customtriggers.triggers.Trigger
import com.customcosmetics.dungeon.api.events.*
import com.customcosmetics.dungeon.api.events.core.EventListener
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.api.skyblock.location.Location
import com.customcosmetics.dungeon.config.ConfigMap
import com.customcosmetics.dungeon.config.ConfigSystem
import com.customcosmetics.dungeon.config.configPath
import com.customcosmetics.dungeon.config.typedEntries
import com.customcosmetics.dungeon.module.impl.misc.CustomTriggers
import com.customcosmetics.dungeon.utils.ChatUtils.modMessage
import com.customcosmetics.dungeon.utils.StringUtils.noControlCodes
import com.customcosmetics.dungeon.utils.inGame

/**
 * Connects game events to [TriggerEngine] and manages saved rules and editor previews.
 */
object TriggerManager : EventListener {
    private val store = TriggerStore(File(configPath, "custom_triggers.json"), ConfigSystem.gson) { message, error ->
        logger.warn(message, error)
    }
    val triggers: ConfigMap<String, MutableList<TriggerRule>> get() = store.triggers
    val triggerEntries by lazy { typedEntries<Trigger>().sortedBy { it.first } }
    val conditionEntries by lazy { typedEntries<TriggerCondition>().sortedBy { it.first } }
    val actionEntries by lazy { typedEntries<TriggerAction>().sortedBy { it.first } }

    private val engine = TriggerEngine(
        triggers = { triggers.values.flatten() },
        isActive = { canRun },
        onError = { trigger, error ->
            logger.error("Custom trigger '${trigger.name}' failed", error)
            modMessage("&cCustom trigger '${trigger.name}' stopped: ${error.message}. Reopen the editor to retry.")
        },
        onRun = { trigger -> runs.getOrPut(trigger.id) { RunStats() }.record() }
    )

    /** Action starts in this game session, excluding editor tests. */
    class RunStats(var count: Int = 0, var lastMillis: Long = 0L) {
        fun record() {
            count++
            lastMillis = System.currentTimeMillis()
        }
    }

    private val runs = hashMapOf<String, RunStats>()

    fun runStats(trigger: TriggerRule): RunStats? = runs[trigger.id]
    private var previewTrigger: TriggerRule? = null
    private val previewEngine = TriggerEngine(
        triggers = { listOfNotNull(previewTrigger) },
        isActive = { editing && canRunInWorld },
        onError = { _, error ->
            logger.error("Custom trigger preview failed", error)
            modMessage("&cTrigger preview failed: ${error.message}")
        }
    )
    private var initialized = false
    var editing = false
        set(value) {
            field = value
            reset()
        }

    private val canRunInWorld get() = CustomTriggers.active && Location.inSkyblock && inGame
    private val canRun get() = canRunInWorld && !editing

    fun init() {
        if (initialized) return
        initialized = true
        if (triggers.isEmpty()) triggers["General"] = mutableListOf()

        on<TickEvent.End> {
            if (editing) previewEngine.tick()
            else if (!canRun) reset()
            else engine.tick()
        }
        on<TickEvent.Server> {
            if (editing) previewEngine.tick(server = true)
            else if (canRun) engine.tick(server = true)
        }
        on<ChatEvent.Receive> {
            if (!canRun) return@on
            val context = TriggerContext.Chat(message.noControlCodes)
            engine.handle(context)
            if (context.cancelled) cancel()
        }
        on<ChatEvent.Sent> {
            if (!canRun || !isCommand) return@on
            val context = TriggerContext.Command(message.removePrefix("/"))
            engine.handle(context)
            if (context.cancelled) cancel()
        }
        on<KeyEvent.Press> {
            if (canRun && com.customcosmetics.dungeon.compat.GameAccess.screen() == null) engine.handle(TriggerContext.Key(key))
        }
        on<MouseEvent.Click> {
            if (canRun && com.customcosmetics.dungeon.compat.GameAccess.screen() == null && state) engine.handle(TriggerContext.Key(button - 100))
        }
        on<PacketEvent.ReceivedPost> {
            if (!canRun) return@on
            val context = when (val sound = packet) {
                is ClientboundSoundPacket -> TriggerContext.Sound(sound.sound.registeredName, sound.volume, sound.pitch)
                is ClientboundSoundEntityPacket -> TriggerContext.Sound(sound.sound.registeredName, sound.volume, sound.pitch)
                else -> return@on
            }
            engine.handle(context)
        }
        on<AreaEvent.Main> {
            if (canRun) engine.handle(TriggerContext.Area(area, Location.subarea))
        }
        on<AreaEvent.Sub> {
            if (canRun) engine.handle(TriggerContext.Area(Location.currentArea, subarea))
        }
        on<DungeonEvent.Enter> {
            if (canRun) engine.handle(TriggerContext.Dungeon(TriggerContext.Dungeon.Event.ENTER, floor = floor))
        }
        on<DungeonEvent.Start> {
            if (canRun) engine.handle(TriggerContext.Dungeon(TriggerContext.Dungeon.Event.START, floor = com.customcosmetics.dungeon.api.skyblock.dungeon.Dungeon.floor))
        }
        on<DungeonEvent.PhaseComplete> {
            if (canRun) engine.handle(TriggerContext.Dungeon(TriggerContext.Dungeon.Event.PHASE_COMPLETE, phase = phase))
        }
        on<DungeonEvent.StageComplete> {
            if (canRun) engine.handle(TriggerContext.Dungeon(TriggerContext.Dungeon.Event.STAGE_COMPLETE, stage = stage))
        }
        on<PartyEvent.Message> {
            if (canRun) engine.handle(TriggerContext.PartyMessage(sender, content))
        }
        on<ContainerEvent.Open> {
            if (canRun) engine.handle(TriggerContext.Container(container.title))
        }
        on<WorldEvent.Change> { reset() }
        on<ServerEvent.Disconnect> { reset() }
    }

    fun reset() {
        engine.reset()
        previewEngine.reset()
        previewTrigger = null
    }

    /**
     * @return why [test] cannot run, or `null` if it can start
     */
    fun testError(trigger: TriggerRule): String? {
        if (!CustomTriggers.enabled) return "Turn on the Custom Triggers module first."
        if (!editing || mc.player == null || mc.level == null) return "Join a world to run actions."
        if (!Location.inSkyblock) return "Actions only run in SkyBlock."
        trigger.validationError()?.let { return it }
        if (trigger.actions.any { it.requiredEvent != null }) return "Hide and replace actions need a real chat message."
        return null
    }

    fun testRunning(trigger: TriggerRule) = previewTrigger?.id == trigger.id && previewEngine.busy

    /**
     * Tests the actions of a rule while the editor is open.
     * Event-editing actions require a real event and cannot be previewed.
     *
     * @return an error message if the preview cannot start, otherwise `null`
     */
    fun test(trigger: TriggerRule): String? {
        testError(trigger)?.let { return it }
        val snapshot = ConfigSystem.gson.fromJson(ConfigSystem.gson.toJson(trigger), TriggerRule::class.java)
            .copy(enabled = true)
        reset()
        previewTrigger = snapshot
        previewEngine.preview(snapshot)
        return null
    }

    fun addTrigger(group: String, trigger: TriggerRule) {
        triggers.getOrPut(group) { mutableListOf() }.add(trigger)
        triggers.save()
    }

    val saveError get() = store.saveError

    fun unsupportedCount(group: String) = store.unsupportedCount(group)

    fun addGroup(): String {
        val name = generateSequence(1) { it + 1 }.map { "Group $it" }.first { it !in triggers }
        triggers[name] = mutableListOf()
        return name
    }

    fun deleteGroup(name: String) {
        reset()
        triggers.remove(name)
        triggers.save()
    }

    fun renameGroup(old: String, name: String): Boolean {
        val new = name.trim()
        if (new.isEmpty() || new.length > 40 || new in triggers) return false
        if (old !in triggers) return false
        store.renameGroup(old, new)
        return true
    }
}
