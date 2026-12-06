package com.customcosmetics.dungeon.utils.ui.hud

import net.minecraft.client.gui.GuiGraphicsExtractor
import com.customcosmetics.dungeon.api.colour.Colour
import com.customcosmetics.dungeon.module.Module
import com.customcosmetics.dungeon.module.settings.UIComponent
import com.customcosmetics.dungeon.module.settings.impl.*
import com.customcosmetics.dungeon.utils.render.DrawContextUtils.withMatrix
import com.customcosmetics.dungeon.utils.scaledHeight
import com.customcosmetics.dungeon.utils.scaledWidth
import com.customcosmetics.dungeon.utils.sf
import com.customcosmetics.dungeon.utils.ui.data.Anchor
import com.customcosmetics.dungeon.utils.ui.data.TextAlignment
import com.customcosmetics.dungeon.utils.ui.hud.impl.ResizableHud
import com.customcosmetics.dungeon.utils.ui.hud.impl.TextHud
import com.customcosmetics.dungeon.utils.ui.inHudEditor

interface HudDSL {

    val hudModule: Module
        get() = this as Module

    fun <T : Hud> T.setting(desc: String = "") = HudComponent(name, this, desc)

    fun <T : Hud> T.withTransform(ctx: GuiGraphicsExtractor, block: GuiGraphicsExtractor.() -> Unit) {
        if (inHudEditor) return
        ctx.withMatrix(
            x = x.value / 100f * scaledWidth,
            y = y.value / 100f * scaledHeight,
            scale = scale.value / sf,
            block = { ctx.block() }
        )
    }

    fun hud(name: String, toggleable: Boolean = true, block: Hud.Scope.() -> Unit) =
        Hud(name, hudModule, toggleable, block)

    fun textHud(
        name: String,
        colour: Colour = Colour.WHITE,
        font: TextHud.HudFont? = TextHud.HudFont.Minecraft,
        anchor: Anchor? = Anchor.TopLeft,
        alignment: TextAlignment? = null,
        toggleable: Boolean = true,
        block: TextHud.Scope.() -> Unit
    ): TextHud {
        val colourSetting = ColourPickerComponent("Colour", colour)
        val shadowSetting = SwitchComponent("Shadow", true)
        val fontSetting = font?.let { SegmentedComponent("Font", it) }
        val anchorSetting = anchor?.let { SelectorComponent("Anchor", it) }
        val alignmentSetting = alignment?.let { SelectorComponent("Alignment", it) }

        val hud = TextHud(name, hudModule, toggleable, colourSetting, shadowSetting, fontSetting, anchorSetting, alignmentSetting, block)

        val settings = listOfNotNull<UIComponent<*>>(colourSetting, shadowSetting, fontSetting, anchorSetting, alignmentSetting).toTypedArray()
        hud.withSettings(*settings)
        return hud
    }

    fun resizableHud(
        name: String,
        width: Float = 100f,
        height: Float = 100f,
        colour: Colour = Colour.WHITE,
        outline: Colour? = null,
        thickness: Float = 2.0f,
        toggleable: Boolean = true,
        block: ResizableHud.Scope.() -> Unit
    ): ResizableHud {
        val width = SliderComponent("Width", width, 10f, 10000f, 1f).hide()
        val height = SliderComponent("Height", height, 10f, 10000f, 1f).hide()
        val colour = ColourPickerComponent("Colour", colour, allowAlpha = true)
        val outlineColour = outline?.let { ColourPickerComponent("Outline colour", it, allowAlpha = true) }
        val outlineThickness = outline?.let { SliderComponent("Outline thickness", thickness, 1f, 10f, increment = 0.5f) }

        val hud = ResizableHud(name, hudModule, toggleable, width, height, colour, outlineColour, outlineThickness, block)

        val settings = listOfNotNull<UIComponent<*>>(width, height, colour, outlineColour, outlineThickness).toTypedArray()
        hud.withSettings(*settings)
        return hud
    }
}