package com.customcosmetics.dungeon.module.settings.impl

import com.customcosmetics.dungeon.api.abobaui.constraints.impl.measurements.Undefined
import com.customcosmetics.dungeon.api.abobaui.constraints.impl.size.Copying
import com.customcosmetics.dungeon.api.abobaui.dsl.*
import com.customcosmetics.dungeon.api.abobaui.elements.ElementScope
import com.customcosmetics.dungeon.api.abobaui.elements.impl.Text.Companion.string
import com.customcosmetics.dungeon.module.settings.Saving
import com.customcosmetics.dungeon.module.settings.UIComponent
import com.customcosmetics.dungeon.utils.ThemeManager.theme
import com.customcosmetics.dungeon.utils.round
import com.customcosmetics.dungeon.utils.ui.elements.numberInput
import com.customcosmetics.dungeon.utils.ui.elements.slider
import com.customcosmetics.dungeon.utils.ui.watch
import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import com.customcosmetics.dungeon.utils.clean
import kotlin.math.floor
import kotlin.math.round

@Suppress("UNCHECKED_CAST")
class SliderComponent<E>(
    name: String,
    override val default: E = 1.0 as E,
    val min: E = -10000 as E,
    val max: E = 10000 as E,
    val increment: Number = 1,
    desc: String = "",
    val unit: String = "",
) : UIComponent<E>(name, desc), Saving where E : Number, E : Comparable<E> {

    override var value: E = default
    private var hidden = false

    val incrementD = increment.toDouble()
    private val minD = min.toDouble()
    private val maxD = max.toDouble()
    private val valueDouble get() = value.toDouble()

    private val text: String
        get() {
            val number = if (valueDouble - floor(valueDouble) == 0.0) value.toInt() else valueDouble.round(2)
            return "$number$unit"
        }

    fun set(new: Number) {
        val n = (round((new.toDouble() / incrementD) + 1e-9) * incrementD).coerceIn(minD, maxD).clean()

        value = when (default) {
            is Int -> n.toInt() as E
            is Float -> n.toFloat() as E
            is Long -> n.toLong() as E
            is Double -> n as E
            else -> throw Exception("no good number setting")
        }
    }

    override fun hide(): SliderComponent<E> {
        super.hide()
        hidden = true
        return this
    }

    override fun write(): JsonElement {
        return JsonPrimitive(value)
    }

    override fun read(element: JsonElement) {
        val text = (element as? JsonPrimitive)?.asString ?: return
        val number = text.toDoubleOrNull()?.takeIf { it.isFinite() } ?: return
        val integer = if (default is Long) text.toLongOrNull() else null
        if (hidden) {
            value = when (default) {
                is Int -> number.toInt() as E
                is Float -> number.toFloat() as E
                is Long -> (integer ?: number.toLong()) as E
                else -> number as E
            }
        } else if (integer != null && incrementD == 1.0) {
            value = (integer as E).coerceIn(min, max)
        } else if (number == default.toDouble() && default in min..max) {
            value = default
        } else {
            set(number)
        }
    }

    override fun ElementScope<*>.draw(asSub: Boolean): ElementScope<*> = column(size(Copying), gap = 5.px) {

        row(size(w = Copying), gap = 3.px) {
            text(
                string = name + if (asSub) ":" else "",
                size = theme.textSize,
                colour = theme.onSurfaceVariant
            )

            val input = numberInput(
                ::value,
                min = min,
                max = max,
                unit = unit,
                size = theme.textSize,
                colour = theme.onSurfaceVariant,
                pos = at(if (asSub) Undefined else 0.px.alignOpposite, y = 0.px)
            )

            watch(::value) {
                set(it)
                input.string = text
            }
        }

        slider(
            ::value,
            min = min,
            max = max,
            increment = increment,
            size = size(Copying, 8.px - if (asSub) 2.px else 0.px),
        )
    }
}