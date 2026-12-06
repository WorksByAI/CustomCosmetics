package com.customcosmetics.dungeon.module

import com.customcosmetics.features.gameplay.dungeonapi.DeviceConfig.Part
import com.customcosmetics.dungeon.DungeonClient
import com.customcosmetics.dungeon.annotations.AlwaysActive
import com.customcosmetics.dungeon.api.commands.DungeonCommands
import com.customcosmetics.dungeon.api.events.core.AreaBoundListener
import com.customcosmetics.dungeon.api.events.core.removeAsyncScope
import com.customcosmetics.dungeon.api.input.Keybinds
import com.customcosmetics.dungeon.api.skyblock.location.Area
import com.customcosmetics.dungeon.module.settings.Setting
import com.customcosmetics.dungeon.module.settings.SettingsDSL
import com.customcosmetics.dungeon.module.settings.impl.Keybinding
import com.customcosmetics.dungeon.utils.ChatUtils.modMessage
import com.customcosmetics.dungeon.utils.Shortcuts
import com.customcosmetics.dungeon.utils.ui.hud.HudDSL

abstract class Module(
    val name: String,
    override val area: Area? = null,
    override val subarea: String? = null,
    val key: Int = Keybinds.KEY_NONE,
    @Transient val desc: String = "",
    toggled: Boolean = false,
    val tag: Tag = Tag.NONE
) : SettingsDSL(), HudDSL, Shortcuts, AreaBoundListener {

    private val devicePart = Part.forDungeonName(name) != null
    private var deviceRunning = false

    override val running: Boolean
        get() = (enabled || alwaysActive) && DungeonClient.allowed && (!devicePart || DungeonClient.deviceEnabled)

    inline val active: Boolean
        get() = running && inEnvironment()

    @Transient
    val category: Category = getCategory(this::class.java) ?: Category.RENDER

    val keybinding: Keybinding = Keybinding(key).apply { onPress = ::onKeybind }  // todo on press/release/hold

    var enabled: Boolean = toggled
        private set
    private val defaultEnabled = toggled

    protected inline val command get() = DungeonCommands.command

    @Transient
    val alwaysActive = this::class.java.isAnnotationPresent(AlwaysActive::class.java)

    val settings: ArrayList<Setting<*>> = ArrayList()

    open fun onEnable() {}

    open fun onDisable() {}

    open fun onKeybind() {
        if (com.customcosmetics.dungeon.compat.GameAccess.screen() != null) return
        toggleByUser()
    }

    fun toggleByUser() {
        toggle()
        if (!com.customcosmetics.dungeon.compat.CsbDungeonMenu.notifyToggle(name, enabled)) {
            modMessage("$name ${if (enabled) "§aenabled" else "§cdisabled"}§r.", name.hashCode())
        }
    }

    fun toggle() {
        enabled = !enabled
        if (devicePart) syncDeviceGate()
        else updateLifecycle(enabled)
    }

    fun syncDeviceGate() {
        if (!devicePart) return
        val next = enabled && DungeonClient.deviceEnabled
        if (next == deviceRunning) return
        deviceRunning = next
        updateLifecycle(next)
    }

    private fun updateLifecycle(running: Boolean) {
        if (running) onEnable()
        else {
            removeAsyncScope()
            onDisable()
        }
    }

    fun resetModuleControls() {
        keybinding.clear()
        keybinding.key = key
        if (enabled != defaultEnabled) toggle()
    }

    fun addSettings(vararg setArray: Setting<*>) {
        setArray.forEach {
            settings.add(it)
        }
    }

    override fun <K : Setting<T>, T> register(setting: K): K {
        addSettings(setting)
        return setting
    }

    fun getSettingByName(name: String?): Setting<*>? =
        settings.firstOrNull { it.jsonName.equals(name, true) }

    enum class Tag(val desc: String = "") {
        NONE,
        LEGACY("A rewrite is currently planned. This module is no longer updated."),
        BETA("This feature is in beta. Issues may occur; no need to report bugs.")
    }

    private companion object {
        private fun getCategory(clazz: Class<out Module>): Category? =
            Category.entries.find { clazz.`package`.name.contains(it.name, true) }
    }
}
