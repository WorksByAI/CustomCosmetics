package com.customcosmetics.dungeon.utils.ui

import kotlin.reflect.KProperty0
import kotlin.reflect.jvm.isAccessible
import com.customcosmetics.dungeon.DungeonClient.mc
import com.customcosmetics.dungeon.api.abobaui.constraints.Constraint
import com.customcosmetics.dungeon.api.abobaui.constraints.Positions
import com.customcosmetics.dungeon.api.abobaui.dsl.*
import com.customcosmetics.dungeon.api.abobaui.elements.Element
import com.customcosmetics.dungeon.api.abobaui.elements.ElementScope
import com.customcosmetics.dungeon.api.abobaui.elements.impl.Text.Companion.shadow
import com.customcosmetics.dungeon.api.abobaui.elements.impl.Text.Companion.textSupplied
import com.customcosmetics.dungeon.api.abobaui.elements.impl.TextInput
import com.customcosmetics.dungeon.api.colour.Colour
import com.customcosmetics.dungeon.api.input.Mouse
import com.customcosmetics.dungeon.api.input.CursorShape
import com.customcosmetics.dungeon.module.settings.UIComponent
import com.customcosmetics.dungeon.utils.ui.rendering.Font
import com.customcosmetics.dungeon.utils.ui.rendering.UIRenderer.minecraftFont

inline val inHudEditor get() = com.customcosmetics.dungeon.compat.GameAccess.screen()?.title?.string == "Dungeon HUD Editor"

inline fun ElementScope<*>.onHover(duration: Float, crossinline block: () -> Unit) {
    var generation = 0
    onMouseExit { generation++ }

    onMouseEnter {
        val current = ++generation
        val time = System.nanoTime()
        operation {
            if (current != generation || !element.renders) return@operation true
            if (System.nanoTime() - time >= duration) {
                block()
                return@operation true
            }
            false
        }
    }
}

fun ElementScope<*>.cursor(shape: Long) {
    onMouseEnter {
        Mouse.setCursor(shape)
    }

    onMouseExit {
        Mouse.setCursor(CursorShape.NORMAL)
    }

    onRemove {
        Mouse.setCursor(CursorShape.NORMAL)
    }
}

fun ElementScope<*>.delegateClick(input: ElementScope<TextInput>) {
    onClick {
        if (!input.focused()) {
            ui.focus(input.element)
        }
        true
    }
}

inline fun <T> ElementScope<*>.watch(
    crossinline supplier: () -> T,
    immediate: Boolean = false,
    crossinline block: (T) -> Unit,
) {
    var previous = supplier()
    if (immediate) block(previous)
    operation {
        supplier().let { current ->
            if (current != previous) {
                previous = current
                block(current)
            }
        }
        false
    }
}

inline fun <T> ElementScope<*>.watch(property: KProperty0<T>, immediate: Boolean = false, crossinline block: (T) -> Unit) =
    watch(property::get, immediate, block)

inline fun ElementScope<*>.textPair(
    string: String,
    crossinline supplier: () -> Any?,
    labelColour: Colour,
    valueColour: Colour = Colour.WHITE,
    shadow: Boolean,
    font: Font = minecraftFont,
    pos: Positions = at(),
    size: Constraint.Size = 18.px
) = row(pos) {
    text(
        string = "$string ",
        font = font,
        size = size,
        colour = labelColour
    ).shadow = shadow
    textSupplied(
        supplier = supplier,
        font = font,
        size = size,
        colour = valueColour
    ).shadow = shadow
}

fun ElementScope<*>.popupX(gap: Float = 5f): Constraint.Position {
    return object : Constraint.Position {
        override fun calculatePos(element: Element, horizontal: Boolean): Float {
            val x = this@popupX.element.x
            val sw = this@popupX.element.screenWidth()

            return if (x + sw + element.width + gap * 2 >= ui.main.width) {
                x - gap - element.width
            } else {
                x + sw + gap
            }
        }
    }
}

fun ElementScope<*>.popupY(gap: Float = 0f, corner: Boolean = false): Constraint.Position {
    return object : Constraint.Position {
        override fun calculatePos(element: Element, horizontal: Boolean): Float {
            val y = this@popupY.element.y
            val sh = this@popupY.element.screenHeight()

            return if (y + element.screenHeight() + gap * 2 > ui.main.height) {
                y - gap - element.height + if (corner) 0f else sh
            } else {
                y + gap + if (corner) sh else 0f
            }
        }
    }
}

fun settingFromK0(property: KProperty0<*>): UIComponent<*> {
    property.isAccessible = true
    return property.getDelegate() as? UIComponent<*> ?: throw Exception("no good")
}
