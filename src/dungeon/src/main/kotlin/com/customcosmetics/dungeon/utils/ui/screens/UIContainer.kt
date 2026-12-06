
package com.customcosmetics.dungeon.utils.ui.screens

import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.protocol.game.ClientboundContainerClosePacket
import com.customcosmetics.dungeon.DungeonClient.mc
import com.customcosmetics.dungeon.api.abobaui.AbobaUI
import com.customcosmetics.dungeon.api.events.GuiEvent
import com.customcosmetics.dungeon.api.events.PacketEvent
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.api.input.Keyboard.Modifier.isCtrlDown
import com.customcosmetics.dungeon.api.input.Mouse.mx
import com.customcosmetics.dungeon.api.input.Mouse.my
import com.customcosmetics.dungeon.api.input.Keybinds
import com.customcosmetics.dungeon.utils.equalsOneOf
import com.customcosmetics.dungeon.utils.height
import com.customcosmetics.dungeon.utils.width
import com.customcosmetics.dungeon.utils.ui.rendering.UIRenderer

class UIContainer(ui: AbobaUI.Instance, val cancelling: Boolean = true) : UIHandler(ui) {

    constructor(ui: AbobaUI, cancelling: Boolean = true) : this(AbobaUI.Instance(ui), cancelling)

    private var open = false
    private var ownerScreen: Screen? = null

    override fun open() {
        if (open) return
        ownerScreen = com.customcosmetics.dungeon.compat.GameAccess.screen() ?: return
        open = true
        super.open()
    }

    override fun close() {
        if (!open) return
        open = false
        ownerScreen = null
        super.close()
    }

    private fun render(ctx: GuiGraphicsExtractor, cancel: () -> Unit) {
        resize(width, height)

        ui.ctx = ctx
        mouseMove(mx, my)

        ui.prepareFrame()
        UIRenderer.frame(ctx) {
            ui.render(true)
        }
        ui.render(false)
        if (cancelling) cancel()
    }

    override val events = listOf(

        if (cancelling)
            on<GuiEvent.Draw>(register = false) { render(ctx, ::cancel) }
        else
            on<GuiEvent.DrawTooltip>(register = false) { render(ctx, ::cancel) },

        on<GuiEvent.Click>(register = false) {
            if (state) mouseClick(button) else mouseRelease(button)
            if (cancelling) cancel()
        },

        on<GuiEvent.Key.Press>(register = false) {
            keyTyped(key)

            val ctrlHotkeys = mapOf(
                Keybinds.KEY_V to 'v',
                Keybinds.KEY_C to 'c',
                Keybinds.KEY_W to 'w',
                Keybinds.KEY_X to 'x',
                Keybinds.KEY_A to 'a'
            )
            val shortcut = ctrlHotkeys[key]
            if (isCtrlDown && shortcut != null) {
                charTyped(shortcut)
            }

            if (!key.equalsOneOf(Keybinds.KEY_E, Keybinds.KEY_ESCAPE) && cancelling) cancel()
        },

        on<GuiEvent.Char>(register = false) {
            charTyped(char)
        },

        on<GuiEvent.Removed>(register = false) {
            if (screen === ownerScreen) close()
        },

        on<PacketEvent.Received>(register = false) {
            if (packet is ClientboundContainerClosePacket) close()
        },

        on<GuiEvent.DrawBackground>(register = false) {
            if (cancelling) cancel()
        }
    )
}
