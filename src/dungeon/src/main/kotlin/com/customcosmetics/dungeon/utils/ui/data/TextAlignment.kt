package com.customcosmetics.dungeon.utils.ui.data

import com.customcosmetics.dungeon.api.abobaui.constraints.Constraint
import com.customcosmetics.dungeon.api.abobaui.constraints.impl.positions.Alignment
import com.customcosmetics.dungeon.api.abobaui.constraints.impl.positions.Centre as CentrePos
import com.customcosmetics.dungeon.api.abobaui.dsl.px

enum class TextAlignment(val position: Constraint.Position) {
    Left(0.px),
    Centre(CentrePos),
    Right(Alignment.Opposite(0.px));
}