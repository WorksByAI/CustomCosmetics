package com.customcosmetics.dungeon.api.abobaui.constraints.impl.measurements

import com.customcosmetics.dungeon.api.abobaui.constraints.Constraint
import com.customcosmetics.dungeon.api.abobaui.elements.Element

object Undefined : Constraint.Measurement {
    override fun calculate(element: Element, type: Int): Float {
        return when (type) {
            0 -> element.internalX
            1 -> element.internalY
            2 -> element.width
            else -> element.height
        }
    }

}