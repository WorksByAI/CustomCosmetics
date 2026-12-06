package com.customcosmetics.dungeon.module.impl.general.inventory.impl

import kotlin.math.pow
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import com.customcosmetics.dungeon.api.abobaui.dsl.alignOpposite
import com.customcosmetics.dungeon.api.abobaui.dsl.at
import com.customcosmetics.dungeon.api.abobaui.dsl.constrain
import com.customcosmetics.dungeon.api.abobaui.dsl.focused
import com.customcosmetics.dungeon.api.abobaui.dsl.minus
import com.customcosmetics.dungeon.api.abobaui.dsl.onFocusChanged
import com.customcosmetics.dungeon.api.abobaui.dsl.percent
import com.customcosmetics.dungeon.api.abobaui.dsl.px
import com.customcosmetics.dungeon.api.abobaui.dsl.radius
import com.customcosmetics.dungeon.api.abobaui.dsl.toggle
import com.customcosmetics.dungeon.api.abobaui.elements.impl.Block.Companion.outline
import com.customcosmetics.dungeon.api.abobaui.elements.impl.Text.Companion.shadow
import com.customcosmetics.dungeon.api.abobaui.elements.impl.Text.Companion.string
import com.customcosmetics.dungeon.api.abobaui.elements.impl.TextInput.Companion.maxWidth
import com.customcosmetics.dungeon.api.abobaui.elements.impl.TextInput.Companion.onTextChanged
import com.customcosmetics.dungeon.api.colour.Colour
import com.customcosmetics.dungeon.api.colour.colour
import com.customcosmetics.dungeon.api.colour.multiply
import com.customcosmetics.dungeon.api.colour.toHSB
import com.customcosmetics.dungeon.api.colour.withAlpha
import com.customcosmetics.dungeon.api.events.GuiEvent
import com.customcosmetics.dungeon.api.events.TickEvent
import com.customcosmetics.dungeon.api.events.core.Priority
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.api.input.CursorShape
import com.customcosmetics.dungeon.module.impl.general.inventory.Inventory
import com.customcosmetics.dungeon.module.settings.group.SettingGroup
import com.customcosmetics.dungeon.module.settings.impl.HudComponent
import com.customcosmetics.dungeon.utils.StringUtils.toFixed
import com.customcosmetics.dungeon.utils.render.DrawContextUtils.rect
import com.customcosmetics.dungeon.utils.skyblock.item.ItemUtils.loreString
import com.customcosmetics.dungeon.utils.ui.cursor
import com.customcosmetics.dungeon.utils.ui.delegateClick
import com.customcosmetics.dungeon.utils.ui.hud.Hud
import com.customcosmetics.dungeon.utils.ui.inHudEditor

object InventorySearch : SettingGroup(Inventory, HudComponent("Search Bar", Hud("Search Bar", Inventory, false))) {
    private val bgColour by colourPicker("Background colour", Colour.GREY.withAlpha(100), allowAlpha = true)
    private val outlineColour by colourPicker("Outline colour", Colour.GREY.withAlpha(150), allowAlpha = true)
    private val nameColour by colourPicker("Name match", Colour.WHITE.withAlpha(200), allowAlpha = true)
    private val loreColour by colourPicker("Lore colour", Colour.MAGENTA.withAlpha(200), allowAlpha = true)

    private var searchText = ""
    private var queries: List<String> = emptyList()
    private var focused = false
    private val highlightSlots = mutableMapOf<Int, Colour>()

    private val searchBar = textHud("Search bar", font = null, anchor = null) {
        block(
            constrain(w = 360.px, h = 40.px),
            colour = bgColour,
            10.radius()
        ) {
            outline(outlineColour, thickness = 2.px)

            val calcText = text(
                string = "",
                pos = at(x = 3.percent.alignOpposite),
                colour = colour
            ).toggle()

            val input = textInput(
                string = searchText,
                placeholder = "Search",
                colour = colour,
                placeHolderColour = colour { colour.rgb.multiply(0.8f) },
                caretColour = if (bgColour.toHSB().brightness < 0.6f) Colour.WHITE else Colour.BLACK,
                pos = at(x = 3.percent)
            ) {

                shadow = this@textHud.shadow

                onTextChanged { (string) ->
                    searchText = string
                    queries = string.lowercase().split(",").map { it.trim() }

                    calculate(string)?.let { result ->
                        val str = result.toFixed(4).trimEnd('0').trimEnd('.')
                        calcText.string = "= $str"
                        maxWidth(93.percent - calcText.element.getTextWidth().px)
                        calcText.enabled = true
                    } ?: run {
                        calcText.enabled = false
                        maxWidth(93.percent)
                    }
                }

                onFocusChanged {
                    focused = !focused()
                }
            }

            if (!inHudEditor) {
                cursor(CursorShape.IBEAM)
                delegateClick(input)
            }
        }
    }.container().withSettings(::bgColour, ::outlineColour, ::nameColour, ::loreColour)

    override val running: Boolean
        get() = super.running && searchBar.enabled

    init {
        @Suppress("unchecked_cast")
        (component as HudComponent<Hud>).hud = searchBar

        on<TickEvent.End> {
            if (com.customcosmetics.dungeon.compat.GameAccess.screen() !is AbstractContainerScreen<*>) return@on
            if (searchText.isEmpty()) {
                if (highlightSlots.isNotEmpty()) highlightSlots.clear()
                return@on
            }

            highlightSlots.clear()

            player.containerMenu.items.forEachIndexed { i, stack ->
                if (stack.isEmpty) return@forEachIndexed
                val name = stack.hoverName.string.lowercase().trim()
                val lore = stack.loreString?.lowercase()?.trim().orEmpty()
                if (name.isEmpty() && lore.isEmpty()) return@forEachIndexed
                queries.forEach { query ->
                    matchType(name, lore, query)?.let { lore ->
                        highlightSlots[i] = if (lore) loreColour else nameColour
                    }
                }
            }
        }

        on<GuiEvent.Slot.Draw> {
            val colour = highlightSlots[slot.index]?.rgb ?: return@on
            ctx.rect(slot.x, slot.y, 16, 16, colour)
        }

        on<GuiEvent.Key.Press> (Priority.LOW) {
            if (focused) cancel()
        }
    }

    private fun matchType(name: String, lore: String, string: String) = when {
        string.isEmpty() -> null
        name.contains(string, true) -> false
        lore.contains(string, true) -> true
        else -> null
    }

    private fun calculate(string: String): Double? {
        var s = string.replace(",", "")

        Regex("""\(([^()]+)\)""").find(s)?.let {
            val inner = calculate(it.groupValues[1]) ?: return null
            return calculate(s.replaceRange(it.range, inner.toString()))
        }

        listOf("\\^", "[*x/%]", "[+\\-]").forEach { operators ->
            val eqRegex = Regex("""(?<!\d)([+-]?[\d.]+(?:[eE][+-]?\d+)?)\s*($operators)\s*([+-]?[\d.]+(?:[eE][+-]?\d+)?)""")

            var match = eqRegex.find(s)
            while (match != null) {
                val (n1, op, n2) = match.destructured

                val num1 = n1.toDoubleOrNull() ?: return null
                val num2 = n2.toDoubleOrNull() ?: return null

                val result = equationMap.getValue(op)(num1, num2).toString()
                s = s.replaceRange(match.range, result)
                match = eqRegex.find(s)
            }
        }

        return s.toDoubleOrNull()
    }

    private val equationMap: Map<String, (Double, Double) -> Double> = mapOf(
        "x" to Double::times,
        "*" to Double::times,
        "/" to Double::div,
        "+" to Double::plus,
        "-" to Double::minus,
        "%" to Double::rem,
        "^" to Double::pow
    )
}
