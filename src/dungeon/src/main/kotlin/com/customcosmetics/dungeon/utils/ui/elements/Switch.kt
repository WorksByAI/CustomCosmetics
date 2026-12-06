package com.customcosmetics.dungeon.utils.ui.elements

import com.customcosmetics.dungeon.api.abobaui.constraints.Constraint
import com.customcosmetics.dungeon.api.abobaui.constraints.Positions
import com.customcosmetics.dungeon.api.abobaui.constraints.impl.measurements.Animatable
import com.customcosmetics.dungeon.api.abobaui.constraints.impl.positions.Centre
import com.customcosmetics.dungeon.api.abobaui.constraints.impl.size.AspectRatio
import com.customcosmetics.dungeon.api.abobaui.dsl.*
import com.customcosmetics.dungeon.api.abobaui.elements.ElementScope
import com.customcosmetics.dungeon.api.abobaui.elements.impl.Block.Companion.outline
import com.customcosmetics.dungeon.api.animations.Animation
import com.customcosmetics.dungeon.api.colour.Colour
import com.customcosmetics.dungeon.api.input.CursorShape
import com.customcosmetics.dungeon.utils.ThemeManager.theme
import com.customcosmetics.dungeon.utils.ui.cursor
import com.customcosmetics.dungeon.utils.ui.watch
import kotlin.getValue
import kotlin.reflect.KMutableProperty0
import kotlin.setValue

// https://m3.material.io/components/switch/specs
inline fun ElementScope<*>.switch(
    ref: KMutableProperty0<Boolean>,
    size: Constraint.Size = 16.px,
    colour: Colour = theme.primary,
    pos: Positions = at(),
    crossinline onToggle: () -> Unit = {},
): ElementScope<*> {

    var value by ref
    var renderedValue = value

    val trackCol = Colour.Animated(
        from = theme.surfaceContainerHighest,
        to = colour,
        swapIf = value
    )
    val outlineCol = Colour.Animated(
        from = theme.outline,
        to = colour,
        swapIf = value
    )
    val handleCol = Colour.Animated(
        from = theme.outline,
        to = theme.onPrimary,
        swapIf = value
    )
    val handlePos = Animatable(
        from = 13.5.percent ,
        to = 46.15.percent,
        swapIf = value
    )
    val handleSize = Animatable(
        from = 50.percent,
       to = 75.percent,
       swapIf = value
   )

    val syncState: (Boolean) -> Unit = { target ->
        if (renderedValue != target) {
            renderedValue = target
            trackCol.animate(0.35.seconds, Animation.Style.EaseInOutQuint)
            outlineCol.animate(0.35.seconds, Animation.Style.EaseInOutQuint)
            handleCol.animate(0.35.seconds, Animation.Style.EaseInOutQuint)
            handlePos.animate(0.35.seconds, Animation.Style.EaseInOutQuint)
            handleSize.animate(0.35.seconds, Animation.Style.EaseInOutQuint)
        }
    }

    return block(
        constrain(x = pos.x, y = pos.y, w = AspectRatio(1.625f), h = size),
        colour = trackCol,
        (size.pixels / 2f).radius()
    ) {
        outline(outlineCol, thickness = (size * 0.0625.px).coerceAtLeast(2.px))
        tonalHover()
        cursor(CursorShape.HAND)

        block(
            constrain(
                x = handlePos, y = Centre,
                w = AspectRatio(1.0f), h = handleSize
            ),
            colour = handleCol,
            (size.pixels * 0.375f).radius()
        )

        watch(ref) {
            syncState(it)
            redraw()
        }

        onClick {
            onToggle()
            value = !value
            syncState(value)
            redraw()
            true
        }
    }
}
