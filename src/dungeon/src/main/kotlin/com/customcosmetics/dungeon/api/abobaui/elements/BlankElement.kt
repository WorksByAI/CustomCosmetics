package com.customcosmetics.dungeon.api.abobaui.elements

import com.customcosmetics.dungeon.api.abobaui.constraints.Constraints

abstract class BlankElement(constraints: Constraints) : Element(constraints) {
    final override fun draw() {  }
}