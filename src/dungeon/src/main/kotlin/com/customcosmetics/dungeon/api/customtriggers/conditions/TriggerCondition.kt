package com.customcosmetics.dungeon.api.customtriggers.conditions

import com.customcosmetics.dungeon.api.customtriggers.Abobable
import com.customcosmetics.dungeon.api.customtriggers.TriggerContext
import com.customcosmetics.dungeon.config.TypeNamed

/**
 * Additional state check evaluated after a trigger matches.
 * All conditions in a rule must pass before its actions run.
 */
sealed class TriggerCondition : TypeNamed, Abobable {
    var expected: Boolean = true

    abstract fun matches(ctx: TriggerContext): Boolean

    /** Display text for the inverted check. */
    protected open fun invertedString(): String = "Not: ${displayString()}"

    /** Display text accounting for [expected]. */
    fun summary(): String = if (expected) displayString() else invertedString()
}
