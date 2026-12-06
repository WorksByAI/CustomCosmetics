package com.customcosmetics.dungeon.module.impl.general

import com.customcosmetics.dungeon.api.input.Keybinds
import com.customcosmetics.dungeon.module.Module
import com.customcosmetics.dungeon.module.settings.UIComponent.Companion.childOf
import com.customcosmetics.dungeon.module.settings.impl.KeybindComponent
import com.customcosmetics.dungeon.utils.ChatUtils.modMessage
import com.customcosmetics.dungeon.utils.skyblock.player.container.ContainerSettings
import com.customcosmetics.dungeon.utils.skyblock.player.container.task.containerTask
import com.customcosmetics.dungeon.utils.skyblock.player.container.task.presets.equipLoadout

object AutoLoadout : Module(
    "Auto Loadout",
) {
    private val containerSettings = ContainerSettings(this)
    private val keybinds by text("Keybinds")

    @Suppress("unused")
    private val loadoutKeys = (1..12).map { i ->
        register(
            KeybindComponent("Slot $i", Keybinds.KEY_NONE, "Equips loadout slot $i.")
                .childOf(::keybinds)
                .onPress { onLoadoutKey(i) }
        )
    }

    private fun onLoadoutKey(slot: Int) {
        if (!enabled || com.customcosmetics.dungeon.compat.GameAccess.screen() != null) return
        containerTask(name = "Loadout $slot", settings = containerSettings) {
            equipLoadout(slot)
            onComplete { modMessage("&aEquipped loadout &f$slot") }
        }.run()
    }
}
