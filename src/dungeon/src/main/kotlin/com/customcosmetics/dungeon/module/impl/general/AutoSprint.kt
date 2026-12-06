package com.customcosmetics.dungeon.module.impl.general

import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import com.customcosmetics.dungeon.api.events.TickEvent
import com.customcosmetics.dungeon.api.input.Keyboard
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.module.Module

object AutoSprint : Module(
    "Auto Sprint",
    desc = "Automatically sprints."
) {
    private var wasUnderWater = false
    private var sprintStateBeforeAutomation: Boolean? = null

    init {
        on<TickEvent.End> {
            if (sprintStateBeforeAutomation == null) sprintStateBeforeAutomation = mc.options.keySprint.isDown
            if (player.isInWater || player.isUnderWater) {
                if (!wasUnderWater) mc.options.keySprint.isDown = false
                wasUnderWater = true
            } else {
                mc.options.keySprint.isDown = true
                wasUnderWater = false
            }
        }
    }

    override fun onDisable() {
        val original = sprintStateBeforeAutomation ?: return
        val sprint = mc.options.keySprint
        val physical = !sprint.isUnbound && Keyboard.isKeyDown(KeyMappingHelper.getBoundKeyOf(sprint))
        sprint.isDown = physical || mc.options.toggleSprint().get() && original
        wasUnderWater = false
        sprintStateBeforeAutomation = null
    }
}
