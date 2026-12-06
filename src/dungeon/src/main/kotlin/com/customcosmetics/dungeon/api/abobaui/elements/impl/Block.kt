package com.customcosmetics.dungeon.api.abobaui.elements.impl

import com.customcosmetics.dungeon.api.abobaui.constraints.Constraint
import com.customcosmetics.dungeon.api.abobaui.constraints.Constraints
import com.customcosmetics.dungeon.api.abobaui.elements.Element
import com.customcosmetics.dungeon.api.abobaui.elements.ElementScope
import com.customcosmetics.dungeon.api.colour.Colour
import com.customcosmetics.dungeon.utils.ui.data.Gradient as GradientType
import com.customcosmetics.dungeon.utils.ui.data.Radii
import com.customcosmetics.dungeon.utils.ui.rendering.UIRenderer

open class Block(
    constraints: Constraints,
    colour: Colour,
    radii: Radii?
): Element(constraints, colour) {

    protected val radii = radii ?: EMPTY_RADIUS

    protected var outline: Colour? = null
    protected var thickness: Constraint.Measurement? = null

    override fun drawCustom() {
        UIRenderer.rect(x, y, width, height, colour!!.rgb, radii)
        if (thickness != null && outline != null) {
            val thickness = this.thickness!!.calculate(this)
            UIRenderer.hollowRect(x, y, width, height, thickness, outline!!.rgb, radii)
        }
    }

    companion object {

        @JvmField
        val EMPTY_RADIUS = Radii(0f, 0f, 0f, 0f)

        fun ElementScope<Block>.outline(colour: Colour, thickness: Constraint.Measurement): ElementScope<Block> {
            element.outline = colour
            element.thickness = thickness
            return this
        }
    }

    class Gradient(
        constraints: Constraints,
        colourStart: Colour,
        private var colourEnd: Colour,
        private val direction: GradientType,
        radius: Radii?
    ): Block(constraints, colourStart, radius) {
        override fun drawCustom() {
            UIRenderer.gradientRect(x, y, width, height, colour!!.rgb, colourEnd.rgb, direction, radii)
        }
    }
}
