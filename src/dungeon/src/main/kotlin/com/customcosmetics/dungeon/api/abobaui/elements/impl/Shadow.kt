package com.customcosmetics.dungeon.api.abobaui.elements.impl

import com.customcosmetics.dungeon.api.abobaui.constraints.Constraints
import com.customcosmetics.dungeon.api.abobaui.elements.Element
import com.customcosmetics.dungeon.api.colour.Colour
import com.customcosmetics.dungeon.utils.ui.data.Radii
import com.customcosmetics.dungeon.utils.ui.rendering.UIRenderer

class Shadow(
    constraints: Constraints,
    colour: Colour,
    private val blur: Float,
    private val spread: Float,
    private val offsetX: Float,
    private val offsetY: Float,
    radii: Radii?,
) : Element(constraints, colour) {

    private val radii = radii ?: Block.EMPTY_RADIUS

    override fun drawCustom() {
        UIRenderer.dropShadow(x + offsetX, y + offsetY, width, height, blur, spread, radii, colour!!.rgb)
    }
}
