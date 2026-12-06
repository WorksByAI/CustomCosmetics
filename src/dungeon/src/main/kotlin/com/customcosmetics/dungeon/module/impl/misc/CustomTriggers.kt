package com.customcosmetics.dungeon.module.impl.misc

import com.customcosmetics.dungeon.DungeonClient.mc
import com.customcosmetics.dungeon.api.customtriggers.TriggerManager
import com.customcosmetics.dungeon.api.customtriggers.ui.TriggerEditor
import com.customcosmetics.dungeon.compat.GameAccess
import com.customcosmetics.dungeon.module.Module
import com.customcosmetics.dungeon.utils.ui.screens.UIScreen

object CustomTriggers : Module(
    "Custom Triggers",
    desc = "Run configurable actions in SkyBlock when events and conditions match.",
    tag = Tag.BETA
) {
    @Suppress("unused")
    private val editor by button("Open editor") { openEditor() }

    init {
        TriggerManager.init()
        command.sub("ct") { openEditor() }.description("Opens Custom Triggers editor.")
    }

    private fun openEditor() {
        val parent = GameAccess.screen()
        mc.schedule { GameAccess.setScreen(UIScreen(TriggerEditor().build(), parent = parent)) }
    }

    override fun onDisable() = TriggerManager.reset()
}