package com.customcosmetics.dungeon.module.settings.impl

import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import com.customcosmetics.dungeon.api.abobaui.constraints.impl.positions.Centre
import com.customcosmetics.dungeon.api.abobaui.constraints.impl.size.Bounding
import com.customcosmetics.dungeon.api.abobaui.constraints.impl.size.Copying
import com.customcosmetics.dungeon.api.abobaui.dsl.*
import com.customcosmetics.dungeon.api.abobaui.elements.ElementScope
import com.customcosmetics.dungeon.api.abobaui.elements.impl.Block.Companion.outline
import com.customcosmetics.dungeon.api.abobaui.elements.impl.Popup
import com.customcosmetics.dungeon.api.abobaui.elements.impl.Text.Companion.string
import com.customcosmetics.dungeon.api.animations.Animation
import com.customcosmetics.dungeon.api.colour.Colour
import com.customcosmetics.dungeon.api.input.CursorShape
import com.customcosmetics.dungeon.module.settings.Saving
import com.customcosmetics.dungeon.module.settings.UIComponent
import com.customcosmetics.dungeon.utils.ThemeManager.theme
import com.customcosmetics.dungeon.utils.ui.cursor
import com.customcosmetics.dungeon.utils.ui.elements.selector
import com.customcosmetics.dungeon.utils.ui.popupX
import com.customcosmetics.dungeon.utils.ui.popupY

open class SelectorComponent<T>(
    name: String,
    val defaultSelected: T,
    var options: List<T>,
    desc: String = ""
) : UIComponent<SelectorComponent<T>>(name, desc), Saving {

    override val default: SelectorComponent<T> = this

    override var value: SelectorComponent<T>
        get() = this
        set(value) { index = value.index }

    open var index: Int = optionIndex(defaultSelected)
        set(value) {
            field = if (options.isEmpty()) 0
            else if (value > options.size - 1) 0
            else if (value < 0) options.size - 1
            else value
        }

    var selected: T
        get() = if (options.isNotEmpty()) options[index] else defaultSelected
        set(value) {
            index = optionIndex(value)
        }

    private val selectedName get() = nameOf(selected)

    private fun nameOf(item: T) =
        if (item is Enum<*>) item.name.replace(Regex("(?<=[a-z])(?=[A-Z])"), " ") else item.toString()

    private fun optionIndex(value: T): Int = options.indexOf(value).coerceAtLeast(0)

    override fun write(): JsonElement = JsonPrimitive(selectedName)

    override fun read(element: JsonElement) {
        element.asString?.let { str ->
            val found = options.find { nameOf(it).equals(str, ignoreCase = true) }
            if (found != null) selected = found
        }
    }

    override fun hashCode(): Int = index

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SelectorComponent<*>) return false
        return name == other.name && options == other.options
    }

    var popup: Popup? = null
    override fun ElementScope<*>.draw(asSub: Boolean): ElementScope<*> = group(size(w = Copying)) { // will suck with long names..
        text(
            string = name,
            size = theme.textSize,
            colour = theme.onSurfaceVariant,
            pos = at(x = 0.px, y = Centre)
        )

        val outlineCol = Colour.Animated(
            from = theme.outline,
            to = theme.primary
        )

        block(
            constrain(x = 0.px.alignOpposite, w = Bounding + 5.px, h = if (asSub) Bounding else 20.px),
            colour = theme.surfaceContainerHighest,
            if (asSub) 4.radius() else 5.radius()
        ) {
            outline(outlineCol, thickness = 2.px)
            cursor(CursorShape.HAND)

            text(
                string = selectedName,
                size = theme.textSize,
                colour = theme.onSurface
            ) {
                onValueChanged {
                    string = selectedName
                }
            }

            onMouseEnterExit {
                outlineCol.animate(0.25.seconds, Animation.Style.Linear)
            }

            onClick {
                popup?.closePopup()
                val (x, y) = popupX(gap = -130f) to popupY(gap = 5f, corner = true)
                popup = selector(
                    entries = options,
                    selected = index,
                    displayString = { nameOf(it) },
                    pos = at(x, y)
                ) { new ->
                    selected = new
                }
                true
            }

            onClick(button = 1) {
                index++
                true
            }
        }
    }
}

inline fun <reified E : Enum<E>> SelectorComponent(name: String, default: E, desc: String = ""): SelectorComponent<E> =
    SelectorComponent(name, default, default.declaringJavaClass.enumConstants.toList(), desc)
