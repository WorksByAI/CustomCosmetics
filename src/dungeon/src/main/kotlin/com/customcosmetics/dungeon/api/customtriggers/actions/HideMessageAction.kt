package com.customcosmetics.dungeon.api.customtriggers.actions

import com.customcosmetics.dungeon.api.abobaui.constraints.impl.size.Copying
import com.customcosmetics.dungeon.api.abobaui.dsl.size
import com.customcosmetics.dungeon.api.abobaui.elements.ElementScope
import com.customcosmetics.dungeon.api.customtriggers.TriggerContext
import com.customcosmetics.dungeon.config.TypeName
import com.customcosmetics.dungeon.utils.ThemeManager.theme

@TypeName("hide_message")
class HideMessageAction : TriggerAction {
    override val requiredEvent get() = TriggerContext.Kind.CHAT
    override val allowsDelay get() = false

    override fun execute(ctx: TriggerContext) {
        if (ctx is TriggerContext.Chat) ctx.cancelled = true
    }

    override fun displayString() = "Hide message"

    override fun ElementScope<*>.draw() = column(size(w = Copying)) {
        text(
            string = "Hides message",
            size = theme.textSize,
            colour = theme.onSurfaceVariant,
        )
    }
}