package com.customcosmetics.dungeon.utils.ui.screens

import com.customcosmetics.dungeon.DungeonClient.mc
import com.customcosmetics.dungeon.api.abobaui.AbobaUI
import com.customcosmetics.dungeon.api.events.GuiEvent
import com.customcosmetics.dungeon.api.events.RenderEvent
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.api.input.Mouse.mx
import com.customcosmetics.dungeon.api.input.Mouse.my
import com.customcosmetics.dungeon.utils.height
import com.customcosmetics.dungeon.utils.ui.rendering.UIRenderer
import com.customcosmetics.dungeon.utils.width

class UIOverlay(ui: AbobaUI.Instance) : UIHandler(ui) {

    constructor(ui: AbobaUI) : this(AbobaUI.Instance(ui))

    override val events = listOf(

        on<RenderEvent.Overlay>(register = false) {
            resize(width, height)
            ui.ctx = ctx
            if (!mc.mouseHandler.isMouseGrabbed) mouseMove(mx, my) // with a grabbed cursor nothing can be hovered
            ui.prepareFrame()
            UIRenderer.frame(ctx) {
                ui.render(true)
            }

            ui.render(false)
        },

        on<GuiEvent.Click>(register = false) {
            if (state) mouseClick(button) else mouseRelease(button)
        },

        on<GuiEvent.Key.Press>(register = false) {
            keyTyped(key)
        }
    )
}
