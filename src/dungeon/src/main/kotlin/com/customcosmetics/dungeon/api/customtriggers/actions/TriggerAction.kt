package com.customcosmetics.dungeon.api.customtriggers.actions

import com.customcosmetics.dungeon.api.customtriggers.Abobable
import com.customcosmetics.dungeon.api.customtriggers.TriggerContext
import com.customcosmetics.dungeon.config.TypeNamed
import com.customcosmetics.dungeon.api.customtriggers.triggers.Trigger

/**
 * An action in a rule's ordered sequence.
 * The engine handles [DelayAction] and waits for [ContainerTaskAction] tasks
 * Other actions run through [execute]
 */
sealed interface TriggerAction : TypeNamed, Abobable {
    /**
     * Event type required by this action, or `null` for actions that support any trigger.
     */
    val requiredEvent: TriggerContext.Kind? get() = null
    /**
     * Whether this action can run after a delay or a container task.
     * Event edits must finish before the originating event returns.
     */
    val allowsDelay: Boolean get() = true
    fun supports(trigger: Trigger) = requiredEvent == null || requiredEvent == trigger.eventKind
    fun execute(ctx: TriggerContext)
}