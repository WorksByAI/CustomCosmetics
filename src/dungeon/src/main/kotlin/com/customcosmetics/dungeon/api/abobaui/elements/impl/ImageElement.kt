package com.customcosmetics.dungeon.api.abobaui.elements.impl

import com.customcosmetics.dungeon.api.abobaui.constraints.Constraints
import com.customcosmetics.dungeon.api.abobaui.elements.Element
import com.customcosmetics.dungeon.api.colour.Colour
import com.customcosmetics.dungeon.utils.ui.data.Radii
import com.customcosmetics.dungeon.utils.ui.rendering.Image
import com.customcosmetics.dungeon.utils.ui.rendering.UIRenderer

class ImageElement(
    private val image: Image,
    constraints: Constraints,
    colour: Colour?,
    radius: Radii?,
) : Element(constraints, colour) {

    private val radius: Radii = radius ?: Block.EMPTY_RADIUS

    init {
//        registerEvent(Lifetime.Initialised) {
//            UIRenderer.createImage(image)
//            false
//        }
//        registerEvent(Lifetime.Uninitialised) {
//            UIRenderer.deleteImage(image)
//            false
//        }
    }

    override fun drawCustom() {
        UIRenderer.image(image, x, y, width, height, radius, colour?.rgb)
    }
}
