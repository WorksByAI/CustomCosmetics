package com.customcosmetics.dungeon.api.customtriggers.actions

import com.customcosmetics.dungeon.api.customtriggers.TriggerContext
import com.customcosmetics.dungeon.utils.skyblock.player.container.task.ContainerTask

/**
 * Provides a [ContainerTask] that the engine waits for before continuing the sequence
 * Implement alongside [TriggerAction] so actions remain direct sealed subclasses for config discovery
 */
interface ContainerTaskAction {
    /**
     * Builds a fresh task without starting it
     * The engine submits the task and cancels it if the sequence is discarded
     */
    fun createTask(ctx: TriggerContext): ContainerTask
}
