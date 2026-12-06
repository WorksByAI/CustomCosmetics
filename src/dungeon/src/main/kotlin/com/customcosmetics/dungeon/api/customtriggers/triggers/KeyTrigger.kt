package com.customcosmetics.dungeon.api.customtriggers.triggers

import com.google.gson.annotations.JsonAdapter
import com.google.gson.annotations.SerializedName
import com.customcosmetics.dungeon.api.abobaui.constraints.impl.size.Copying
import com.customcosmetics.dungeon.api.abobaui.dsl.*
import com.customcosmetics.dungeon.api.abobaui.elements.ElementScope
import com.customcosmetics.dungeon.api.customtriggers.TriggerContext
import com.customcosmetics.dungeon.api.abobaui.elements.impl.Text.Companion.textSupplied
import com.customcosmetics.dungeon.api.input.Mouse
import com.customcosmetics.dungeon.api.input.CursorShape
import com.customcosmetics.dungeon.utils.ui.cursor
import com.customcosmetics.dungeon.api.input.Keyboard
import com.customcosmetics.dungeon.api.input.Keybinds
import com.customcosmetics.dungeon.config.TypeName
import com.customcosmetics.dungeon.config.KeyCodeAdapter
import com.customcosmetics.dungeon.utils.ThemeManager.theme

@TypeName("key_pressed")
class KeyTrigger(
    @field:SerializedName("keyName")
    @field:JsonAdapter(KeyCodeAdapter::class)
    var key: Int = Keybinds.KEY_NONE
) : Trigger {
    override val eventKind get() = TriggerContext.Kind.KEY

    override fun validationError() = if (key == Keybinds.KEY_NONE) "Choose a key or mouse button." else null

    override fun matches(ctx: TriggerContext): Boolean {
        return ctx is TriggerContext.Key && ctx.key == key
    }

    private fun keyName() = when {
        key == Keybinds.KEY_NONE -> "None"
        key < -1 -> Mouse.getButtonName(key + 100)
        else -> Keyboard.getKeyName(key) ?: "Unknown"
    }

    override fun displayString() = "Key [${keyName()}] pressed"

    override fun ElementScope<*>.draw() = column(size(w = Copying), gap = 8.px) {
        block(size(280.px.coerceAtMost(Copying), 32.px), colour = theme.surfaceContainerHighest, radius = 5.radius()) {
            textSupplied(supplier = { if (ui.eventManager.focused == element) "Press a key or mouse button..." else keyName() },
                size = theme.textSize, colour = theme.onSurface)
            cursor(CursorShape.HAND)
            onClick(nonSpecific = true) { (button) ->
                if (ui.eventManager.focused == element) {
                    key = button - 100
                    ui.unfocus()
                } else ui.focus(element)
                true
            }
            onKeyPressed { (pressed, _) ->
                key = if (pressed == Keybinds.KEY_ESCAPE) Keybinds.KEY_NONE else pressed
                ui.unfocus()
                true
            }
        }
    }
}
