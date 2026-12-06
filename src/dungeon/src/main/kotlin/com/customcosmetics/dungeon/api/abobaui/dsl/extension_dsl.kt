package com.customcosmetics.dungeon.api.abobaui.dsl

import com.customcosmetics.dungeon.api.abobaui.constraints.impl.measurements.Pixel
import com.customcosmetics.dungeon.api.abobaui.elements.Element
import com.customcosmetics.dungeon.api.abobaui.elements.ElementScope
import com.customcosmetics.dungeon.api.abobaui.elements.impl.Block
import com.customcosmetics.dungeon.api.animations.Animation
import com.customcosmetics.dungeon.api.colour.Colour
import com.customcosmetics.dungeon.api.colour.alpha
import com.customcosmetics.dungeon.api.colour.blue
import com.customcosmetics.dungeon.api.colour.colour
import com.customcosmetics.dungeon.api.colour.getRGBA
import com.customcosmetics.dungeon.api.colour.green
import com.customcosmetics.dungeon.api.colour.red
import com.customcosmetics.dungeon.api.colour.toHSB
import com.customcosmetics.dungeon.utils.ThemeManager.theme

inline fun ElementScope<*>.onDrag(button: Int = 0, crossinline block: () -> Boolean) {
    var pressed = false
    onClick(button) {
        pressed = true
        block.invoke()
    }
    onRelease(button) {
        pressed = false
    }
    onMouseMove {
        if (pressed) block.invoke() else false
    }
}

inline fun ElementScope<*>.onMouseDrag(crossinline block: (x: Float, y: Float) -> Boolean) {
    onDrag {
        block(
            ((ui.mx - element.x) / element.width).coerceIn(0f, 1f),
            ((ui.my - element.y) / element.height).coerceIn(0f, 1f),
        )
    }
}

fun ElementScope<*>.draggable(
    button: Int = 0,
    moves: Element = element,
    coerce: Boolean = true,
) {
    var initialized = false
    val px: Pixel = 0.px
    val py: Pixel = 0.px

    var clickedX = 0f
    var clickedY = 0f

    onClick(button) {
        if (!initialized) {
            initialized = true
            px.pixels = moves.internalX
            py.pixels = moves.internalY
            moves.constraints.x = px
            moves.constraints.y = py
        }
        clickedX = ui.mx - moves.internalX
        clickedY = ui.my - moves.internalY
        moves.moveToTop()
    }
    onDrag(button) {
        var newX = ui.mx - clickedX
        var newY = ui.my - clickedY
        if (coerce) {
            val maxWidth = ui.main.width - moves.screenWidth()
            val maxHeight = ui.main.height - moves.screenHeight()

            if (maxWidth > 0) {
                newX = newX.coerceIn(0f, maxWidth)
            }
            if (maxHeight > 0) {
                newY = newY.coerceIn(0f, maxHeight)
            }
        }
        px.pixels = newX
        py.pixels = newY
        redraw()
        false
    }
}

fun ElementScope<Block>.tonalHover(
    contentColour: Colour? = null,
    duration: Float = 0.2.seconds,
    style: Animation.Style = Animation.Style.Linear
) {
    val before = element.colour!!

    val anim = Colour.Animated(
        from = before,
        to = colour {
            val b = before.rgb
            val t = theme

            val col = contentColour ?: when (b) {
                t.surface.rgb,
                t.surfaceContainerLow.rgb,
                t.surfaceContainer.rgb,
                t.surfaceContainerHigh.rgb,
                t.surfaceContainerHighest.rgb,
                t.background.rgb -> t.onSurface

                t.surfaceVariant.rgb -> t.onSurfaceVariant

                t.primary.rgb -> t.onPrimary
                t.primaryContainer.rgb -> t.onPrimaryContainer

                t.secondary.rgb -> t.onSecondary
                t.secondaryContainer.rgb -> t.onSecondaryContainer

                t.tertiary.rgb -> t.onTertiary
                t.tertiaryContainer.rgb -> t.onTertiaryContainer

                t.error.rgb -> t.onError
                t.errorContainer.rgb -> t.onErrorContainer

                else -> if (before.toHSB().brightness < 0.5f) {
                    if (theme.isDark) theme.onSurface else theme.onPrimary
                } else {
                    if (theme.isDark) theme.onPrimary else theme.onSurface
                }
            }

            val c = col.rgb
            getRGBA(
                (b.red + (c.red - b.red) * 0.08f).toInt(),
                (b.green + (c.green - b.green) * 0.08f).toInt(),
                (b.blue + (c.blue - b.blue) * 0.08f).toInt(),
                b.alpha
            )
        }
    )

    element.colour = anim
    onMouseEnterExit { anim.animate(duration, style) }
}
