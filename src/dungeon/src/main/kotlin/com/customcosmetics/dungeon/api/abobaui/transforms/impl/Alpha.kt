package com.customcosmetics.dungeon.api.abobaui.transforms.impl

import com.customcosmetics.dungeon.api.abobaui.elements.Element
import com.customcosmetics.dungeon.api.abobaui.transforms.Transform
import com.customcosmetics.dungeon.utils.ui.rendering.UIRenderer

class Alpha(override var amount: Float) : Transform.Mutable {
    override fun apply(element: Element) {
        if (element.ui.customPass) UIRenderer.globalAlpha(amount)
    }

    /**
     * # Alpha.Animated
     *
     * This transformation changes the alpha of an element by an amount, which can be animated.
     */
    class Animated(
        from: Float,
        to: Float,
    ) : Transform.Animated(from, to) {
        override fun apply(element: Element) {
            if (element.ui.customPass) UIRenderer.globalAlpha(get())
        }
    }
}
