package com.customcosmetics.dungeon.api.abobaui.constraints.impl.measurements

import com.customcosmetics.dungeon.api.abobaui.constraints.Constraint
import com.customcosmetics.dungeon.api.abobaui.elements.Element

class Pixel(var pixels: Float) : Constraint.Measurement {

    override fun calculate(element: Element, type: Int): Float {
        return pixels
    }
}