package com.customcosmetics.dungeon.api.abobaui.dsl

import com.customcosmetics.dungeon.api.abobaui.constraints.Constraint
import com.customcosmetics.dungeon.api.abobaui.constraints.Constraints
import com.customcosmetics.dungeon.api.abobaui.elements.ElementScope
import com.customcosmetics.dungeon.api.abobaui.elements.impl.Block
import com.customcosmetics.dungeon.api.abobaui.elements.impl.Block.Companion.outline
import com.customcosmetics.dungeon.api.colour.Colour
import com.customcosmetics.dungeon.utils.ui.data.Radii

inline fun ElementScope<*>.outlineBlock(
    constraints: Constraints,
    colour: Colour,
    thickness: Constraint.Measurement,
    radius: Radii? = null,
    block: ElementScope<Block>.() -> Unit = {}
) = block(constraints, Colour.TRANSPARENT, radius, block).outline(colour, thickness)