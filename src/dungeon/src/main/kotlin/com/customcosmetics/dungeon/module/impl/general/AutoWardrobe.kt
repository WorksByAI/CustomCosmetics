package com.customcosmetics.dungeon.module.impl.general

import com.customcosmetics.dungeon.api.input.Keybinds
import com.customcosmetics.dungeon.module.Module
import com.customcosmetics.dungeon.module.settings.UIComponent.Companion.childOf
import com.customcosmetics.dungeon.module.settings.impl.KeybindComponent
import com.customcosmetics.dungeon.utils.skyblock.player.container.ContainerSettings
import com.customcosmetics.dungeon.utils.skyblock.player.container.task.containerTask
import com.customcosmetics.dungeon.utils.skyblock.player.container.task.presets.equipWardrobe

object AutoWardrobe : Module(
    "Auto Wardrobe",
    desc = "Automatically equips wardrobe slots through /csbdungeon wardrobe."
) {
    private val disableUnequip by switch("Disable unequip", desc = "Prevents clicking the currently equipped wardrobe slot.")
    private val containerSettings = ContainerSettings(this)
    private val keybinds by text("Keybinds")

    @Suppress("unused")
    private val wardrobeKeys = (1..9).map { i ->
        register(
            KeybindComponent("Slot $i", Keybinds.KEY_NONE, "Equips wardrobe slot $i.")
                .childOf(::keybinds)
                .onPress { onWardrobeKey(i) }
        )
    }

    private fun onWardrobeKey(slot: Int) {
        if (!enabled || com.customcosmetics.dungeon.compat.GameAccess.screen() != null) return
        containerTask(name = "Wardrobe $slot", settings = containerSettings) {
            equipWardrobe(slot, toggle = !disableUnequip, announce = true)
        }.run()
    }
}
