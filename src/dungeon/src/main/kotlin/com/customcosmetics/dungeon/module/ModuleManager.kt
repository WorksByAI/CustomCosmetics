package com.customcosmetics.dungeon.module

import com.customcosmetics.dungeon.DungeonClient.logger
import com.customcosmetics.dungeon.api.events.GuiEvent
import com.customcosmetics.dungeon.api.events.KeyEvent
import com.customcosmetics.dungeon.api.events.MouseEvent
import com.customcosmetics.dungeon.api.events.core.EventListener
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.api.input.Keybinds
import com.customcosmetics.dungeon.module.settings.impl.KeybindComponent

object ModuleManager : EventListener {
    val modules = mutableListOf<Module>()

    fun initialise() {
        modules += listOf(
            com.customcosmetics.dungeon.module.impl.general.LoadoutKeybinds,
            com.customcosmetics.dungeon.module.impl.general.PetKeybinds,
            com.customcosmetics.dungeon.module.impl.general.SlotBinds,
            com.customcosmetics.dungeon.module.impl.render.SlayerNametags,
            com.customcosmetics.dungeon.module.impl.mining.CrystalHollowsMap,
            com.customcosmetics.dungeon.module.impl.misc.AutoLasso,
            com.customcosmetics.dungeon.module.impl.misc.CustomTriggers,
            com.customcosmetics.dungeon.module.impl.dungeon.AutoBloodRush,
            com.customcosmetics.dungeon.module.impl.dungeon.autoclear.impl.AutoRoutes,
            com.customcosmetics.dungeon.module.impl.dungeon.autoclear.impl.InteractiveMap,
            com.customcosmetics.dungeon.module.impl.dungeon.AutoCroesus,
            com.customcosmetics.dungeon.module.impl.dungeon.AutoDoorOpener,
            com.customcosmetics.dungeon.module.impl.dungeon.BloodCamp,
            com.customcosmetics.dungeon.module.impl.dungeon.DungeonAbilities,
            com.customcosmetics.dungeon.module.impl.dungeon.DungeonBreaker,
            com.customcosmetics.dungeon.module.impl.dungeon.DungeonESP,
            com.customcosmetics.dungeon.module.impl.dungeon.puzzlesolvers.PuzzleSolvers,
            com.customcosmetics.dungeon.module.impl.dungeon.secrets.Secrets,
            com.customcosmetics.dungeon.module.impl.floor7.ArrowAlign,
            com.customcosmetics.dungeon.module.impl.floor7.AutoInvincibility,
            com.customcosmetics.dungeon.module.impl.floor7.autoleap.Leaps,
            com.customcosmetics.dungeon.module.impl.floor7.BarrierBoom,
            com.customcosmetics.dungeon.module.impl.floor7.Crystals,
            com.customcosmetics.dungeon.module.impl.floor7.LightsDevice,
            com.customcosmetics.dungeon.module.impl.floor7.Relics,
            com.customcosmetics.dungeon.module.impl.floor7.SimonSays,
            com.customcosmetics.dungeon.module.impl.floor7.Terminals,
            com.customcosmetics.dungeon.module.impl.floor7.WitherCloak
        ).sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

        modules.filter { it.alwaysActive }.forEach { it.onEnable() }

        modules.forEach { module ->
            module.keybinding.let {
                module.register(KeybindComponent("Key bind", it, desc = "Toggles the module"))
            }
        }

        logger.info("Loaded ${modules.size} modules.")

        on<KeyEvent.Press> { invokeKeybind(key, true) }
        on<KeyEvent.Release> { invokeKeybind(key, false) }
        on<MouseEvent.Click> { invokeKeybind(button - 100, state) }

        on<GuiEvent.Key.Press> { invokeKeybind(key, true) }
        on<GuiEvent.Key.Release> { invokeKeybind(key, false) }
        on<GuiEvent.Click> { invokeKeybind(button - 100, state) }
    }

    private fun invokeKeybind(key: Int, pressed: Boolean) {
        if (key == Keybinds.KEY_NONE || !com.customcosmetics.dungeon.DungeonClient.allowed) return

        modules.forEach { module ->
            module.settings.filterIsInstance<KeybindComponent>()
                .filter { it.value.key == key && it.value.isModifierDown() }
                .forEach { component ->
                    if (pressed) component.value.onPress?.invoke()
                    else component.value.onRelease?.invoke()
                }
        }
    }

    fun getModuleByName(name: String?): Module? = modules.firstOrNull { it.name.equals(name, true) }
}
