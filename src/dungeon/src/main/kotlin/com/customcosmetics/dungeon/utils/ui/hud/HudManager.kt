package com.customcosmetics.dungeon.utils.ui.hud

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import com.customcosmetics.dungeon.DungeonClient.mc
import com.customcosmetics.dungeon.api.abobaui.constraints.Constraint
import com.customcosmetics.dungeon.api.abobaui.constraints.Positions
import com.customcosmetics.dungeon.api.abobaui.constraints.impl.measurements.Animatable
import com.customcosmetics.dungeon.api.abobaui.constraints.impl.size.Bounding
import com.customcosmetics.dungeon.api.abobaui.constraints.impl.size.Copying
import com.customcosmetics.dungeon.api.abobaui.dsl.*
import com.customcosmetics.dungeon.api.abobaui.elements.Element
import com.customcosmetics.dungeon.api.abobaui.elements.ElementScope
import com.customcosmetics.dungeon.api.abobaui.elements.Layout
import com.customcosmetics.dungeon.api.abobaui.elements.Layout.Companion.divider
import com.customcosmetics.dungeon.api.abobaui.elements.Layout.Companion.section
import com.customcosmetics.dungeon.api.abobaui.elements.impl.Block.Companion.outline
import com.customcosmetics.dungeon.api.abobaui.elements.impl.Popup
import com.customcosmetics.dungeon.api.abobaui.elements.impl.Text.Companion.textSupplied
import com.customcosmetics.dungeon.api.abobaui.elements.impl.popup
import com.customcosmetics.dungeon.api.animations.Animation
import com.customcosmetics.dungeon.api.colour.Colour
import com.customcosmetics.dungeon.api.colour.withAlpha
import com.customcosmetics.dungeon.api.events.GuiEvent
import com.customcosmetics.dungeon.api.events.WorldEvent
import com.customcosmetics.dungeon.api.events.core.EventListener
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.module.settings.UIComponent
import com.customcosmetics.dungeon.module.settings.impl.ColourPickerComponent
import com.customcosmetics.dungeon.utils.Scheduler.scheduleTask
import com.customcosmetics.dungeon.utils.ThemeManager.theme
import com.customcosmetics.dungeon.utils.ui.screens.UIContainer
import com.customcosmetics.dungeon.utils.ui.screens.UIOverlay
import com.customcosmetics.dungeon.utils.ui.screens.UIScreen.Companion.open

object HudManager : EventListener {
    override val running: Boolean get() = com.customcosmetics.dungeon.DungeonClient.allowed
    val huds = arrayListOf<Hud>()
    var stupid = false

    private var overlay: UIOverlay? = null
    private var reinitGeneration = 0
    private var container: UIContainer? = null


    init {
        on<GuiEvent.Open.Post> {
            if (screen !is AbstractContainerScreen<*>) return@on

            if (container == null) {
                container = UIContainer(aloba {
                    huds.forEach { hud ->
                        if (!hud.inContainer) return@forEach
                        val element = hud.Element()
                        hud.element = element
                        element.add()
                        val scope = Hud.Scope(element, preview = false)
                        hud.scope = scope
                        hud.builder(scope)
                    }
                }, cancelling = false).apply { open() }
            }

            container?.open()
        }

        on<WorldEvent.Load.Start> { // fixes visibleIf {} shit. todo find an actual fix
            reinit()
        }
    }

    @Suppress("SENSELESS_COMPARISON") // Minecraft can leave font unset during startup.
    fun init() {
        if (!running || mc.player == null) return
        stupid = true
        if (mc.font == null) {
            scheduleTask { init() }
            return
        }
        if (!mc.isSameThread) {
            mc.execute { init() }
            return
        }

        overlay?.close()
        overlay = UIOverlay(aloba {
            huds.forEach { hud ->
                if (hud.inContainer) return@forEach
                val element = hud.Element()
                hud.element = element
                element.add()
                val scope = Hud.Scope(element, preview = false)
                hud.scope = scope
                hud.builder(scope)
            }
        }).apply { open() }
    }

    fun reinit(immediately: Boolean = true) {
        val generation = ++reinitGeneration
        overlay?.close()
        overlay = null
        if (immediately) mc.execute {
            if (generation == reinitGeneration) init()
        }
        else scheduleTask {
            mc.execute {
                if (generation == reinitGeneration) init()
            }
        }
    }

    var hudSettings: Popup? = null

    fun ElementScope<*>.settings(pos: Positions, hud: Hud, onClose: () -> Unit, hudElement: Element? = null, onValue: () -> Unit = {}) = popup(copies(), smooth = false) {
        if (hud.settings.size == 4) return@popup

        onClick {
            closePopup()
            onClose()
        }

        group(
            constrain(
                x = pos.x, y = pos.y,
                w = 260.px, h = GroupHeight
            )
        ) {

            column {
                onClick {
                    true
                }

                dropShadow(
                    colour = Colour.BLACK.withAlpha(0.25f),
                    blur = 10f,
                    spread = 5f,
                    radius = 6.radius()
                )

                block(
                    size(260.px, 35.px),
                    colour = theme.surfaceContainerLow,
                    radius(tl = 6, tr = 6)
                ) {
                    text(
                        string = hud.name,
                        size = 70.percent,
                        colour = theme.onSurface
                    )
                }

                column(size(w = Copying), gap = 5.px) {
                    block(
                        copies(),
                        colour = theme.surface.withAlpha(0.7f)
                    )
                    column(constrain(x = 5.px, w = Copying - 10.px, h = ColumnHeight), gap = 5.px) { // fixme
                        divider(5.px)
                        hud.settings.forEach { setting ->
                            if (setting !is UIComponent) return@forEach
                            if (setting.parent != null && setting.parent as UIComponent in hud.settings) return@forEach

                            var wasRainbow = (setting as? ColourPickerComponent)?.rainbow ?: false

                            val dummy = hud.settings.first() as UIComponent<*>
                            val asSub = setting in dummy.children && setting.children.isNotEmpty() && !setting.forceParent
                            setting.render(this, asSub).onEvent(setting.valueUpdated) {
                                val cs = setting as? ColourPickerComponent
                                val rainbow = cs?.rainbow ?: false
                                if (cs != null && rainbow && wasRainbow) return@onEvent true
                                wasRainbow = rainbow
                                onValue()
                                true
                            }
                        }
                    }
                    section(size = 40.px) {
                        val thickness = Animatable(from = 2.px, to = 3.px)
                        val outlineCol = Colour.Animated(from = theme.outline, to = theme.primary)
                        block(
                            size(w = 90.percent, h = 70.percent),
                            colour = theme.surfaceContainerHigh,
                            5.radius()
                        ) {
                            outline(outlineCol, thickness = thickness)

                            text(
                                string = "Reset",
                                size = 70.percent,
                                colour = theme.onSurface
                            )

                            onMouseEnterExit {
                                outlineCol.animate(0.2.seconds, Animation.Style.EaseInOutQuint)
                            }

                            onClick(button = 0) {
                                hud.settings.drop(if (hudElement == null) 0 else 3).forEach { // schizo, idc
                                    it.reset()
                                }
                                onValue()
                                thickness.animate(0.25.seconds, style = Animation.Style.EaseInOutQuint)?.onFinish {
                                    scheduleTask { thickness.animate(0.25.seconds, style = Animation.Style.EaseInOutQuint) }
                                }

                                true
                            }
                        }
                    }
                }

                block(
                    size(260.px, 10.px),
                    colour = theme.surfaceContainerLow,
                    radius(bl = 6, br = 6)
                )
            }
        }
    }
}

// temporary fix for "wobble" on visibility setting change.... I am an idiot sandwich and idk how to fix Bounding...
private val ColumnHeight = object : Constraint.Size {
    override fun calculateSize(element: Element, horizontal: Boolean): Float {
        if (horizontal) return Bounding.calculateSize(element, true)

        val layout = element as? Layout ?: return Bounding.calculateSize(element, false)

        val gap = layout.gap?.calculateSize(layout, false) ?: 0f
        var totalHeight = 0f

        layout.children?.forEach { child ->
            if (child.enabled) {
                val childH = child.constraints.height.calculateSize(child, false)
                val gap = if (child is Layout.Divider) 0f else gap
                val actualGap = if (childH < gap) childH else gap

                totalHeight += childH + actualGap
            }
        }
        return totalHeight
    }

    override fun reliesOnChildren() = true
}

val GroupHeight = object : Constraint.Size {
    override fun calculateSize(element: Element, horizontal: Boolean): Float {
        if (horizontal) return Bounding.calculateSize(element, true)

        var value = 0f
        element.children?.forEach {
            if (it.enabled) {
                val new = it.constraints.height.calculateSize(it, false)
                if (new > value) value = new
            }
        }
        return value
    }

    override fun reliesOnChildren() = true
}
