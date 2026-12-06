package com.customcosmetics.dungeon.module.settings.impl

import com.customcosmetics.dungeon.api.abobaui.constraints.impl.positions.Centre
import com.customcosmetics.dungeon.api.abobaui.constraints.impl.size.Copying
import com.customcosmetics.dungeon.api.abobaui.dsl.at
import com.customcosmetics.dungeon.api.abobaui.dsl.constrain
import com.customcosmetics.dungeon.api.abobaui.dsl.px
import com.customcosmetics.dungeon.api.abobaui.dsl.size
import com.customcosmetics.dungeon.api.abobaui.elements.ElementScope
import com.customcosmetics.dungeon.module.settings.UIComponent
import com.customcosmetics.dungeon.utils.ThemeManager.theme
import com.customcosmetics.dungeon.utils.ui.rendering.UIRenderer
import com.customcosmetics.dungeon.utils.ui.rendering.UIRenderer.defaultFont

class TextComponent(
    override val default: String,
    desc: String = "",
) : UIComponent<String>(default, desc) {

    override var value: String = default

    override fun ElementScope<*>.draw(asSub: Boolean): ElementScope<*> = group(size(w = Copying)) {

        if (children.isEmpty()) {
            val lines = UIRenderer.wrapText(name, this@draw.element.width, theme.textSize.pixels, defaultFont)

            column(constrain(x = 0.px, y = Centre, w = Copying)) {
                lines.forEach {
                    text(
                        string = it,
                        size = theme.textSize,
                        colour = theme.onSurfaceVariant,
                    )
                }
            }
            return@group
        }

        text(
            string = name,
            size = theme.textSize,
            colour = theme.onSurfaceVariant,
            pos = at(x = 0.px, y = Centre)
        )
    }
}
