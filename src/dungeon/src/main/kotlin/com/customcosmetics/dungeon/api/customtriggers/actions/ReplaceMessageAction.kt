package com.customcosmetics.dungeon.api.customtriggers.actions

import com.customcosmetics.dungeon.api.abobaui.constraints.impl.size.Copying
import com.customcosmetics.dungeon.api.abobaui.dsl.*
import com.customcosmetics.dungeon.api.abobaui.elements.ElementScope
import com.customcosmetics.dungeon.api.customtriggers.*
import com.customcosmetics.dungeon.config.TypeName
import com.customcosmetics.dungeon.utils.ChatUtils

@TypeName("replace_message")
class ReplaceMessageAction(var replacement: String = "") : TriggerAction {
    override val requiredEvent get() = TriggerContext.Kind.CHAT
    override val allowsDelay get() = false
    override fun execute(ctx: TriggerContext) {
        if (ctx !is TriggerContext.Chat) return
        ctx.cancelled = true
        ChatUtils.modMessage(ctx.expand(replacement), prefix = "")
    }
    override fun displayString() = "Replace message: $replacement"
    override fun ElementScope<*>.draw() = column(size(w = Copying)) {
        textField("Replacement", replacement) { replacement = it }
        text(string = "Supports %0% and named captures", size = 14.px, colour = com.customcosmetics.dungeon.utils.ThemeManager.theme.onSurfaceVariant)
    }
}
