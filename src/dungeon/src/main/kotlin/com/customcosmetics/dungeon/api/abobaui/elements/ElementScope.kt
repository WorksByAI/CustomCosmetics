@file:Suppress("nothing_to_inline")
package com.customcosmetics.dungeon.api.abobaui.elements

import com.customcosmetics.dungeon.api.abobaui.AbobaUI
import com.customcosmetics.dungeon.api.abobaui.constraints.Constraint
import com.customcosmetics.dungeon.api.abobaui.constraints.Constraints
import com.customcosmetics.dungeon.api.abobaui.constraints.Positions
import com.customcosmetics.dungeon.api.abobaui.constraints.impl.measurements.Undefined
import com.customcosmetics.dungeon.api.abobaui.constraints.impl.size.Bounding
import com.customcosmetics.dungeon.api.abobaui.dsl.at
import com.customcosmetics.dungeon.api.abobaui.dsl.copies
import com.customcosmetics.dungeon.api.abobaui.dsl.percent
import com.customcosmetics.dungeon.api.abobaui.dsl.size
import com.customcosmetics.dungeon.api.abobaui.elements.impl.*
import com.customcosmetics.dungeon.api.abobaui.elements.impl.layout.Column
import com.customcosmetics.dungeon.api.abobaui.elements.impl.layout.Grid
import com.customcosmetics.dungeon.api.abobaui.elements.impl.layout.Row
import com.customcosmetics.dungeon.api.abobaui.events.AbobaEvent
import com.customcosmetics.dungeon.api.abobaui.operations.Operation
import com.customcosmetics.dungeon.api.abobaui.transforms.Transform
import com.customcosmetics.dungeon.api.colour.Colour
import com.customcosmetics.dungeon.utils.ui.data.Gradient
import com.customcosmetics.dungeon.utils.ui.data.Radii
import com.customcosmetics.dungeon.utils.ui.rendering.Font
import com.customcosmetics.dungeon.utils.ui.rendering.Image
import com.customcosmetics.dungeon.utils.ui.rendering.UIRenderer

open class ElementScope<E : Element>(val element: E) {

    inline val ui: AbobaUI
        get() = element.ui

    inline var enabled: Boolean
        get() = element.enabled
        set(value) {
            element.enabled = value
        }

    inline fun redraw() {
        val element = element.parent ?: element
        element.redraw()
    }

    inline fun block(
        constraints: Constraints,
        colour: Colour,
        radius: Radii? = null,
        block: ElementScope<Block>.() -> Unit = {}
    ) = Block(constraints, colour, radius).scope(block)

    inline fun block(
        constraints: Constraints,
        colours: Pair<Colour, Colour>,
        gradient: Gradient,
        radius: Radii? = null,
        block: ElementScope<Block.Gradient>.() -> Unit = {}
    ) = Block.Gradient(constraints, colours.first, colours.second, gradient, radius).scope(block)

    inline fun text(
        string: String,
        font: Font = UIRenderer.defaultFont,
        colour: Colour = Colour.WHITE,
        pos: Positions = at(Undefined, Undefined),
        size: Constraint.Size = 50.percent,
        block: ElementScope<Text>.() -> Unit = {}
    ) = Text(string, font, colour, pos, size).scope(block)

    inline fun column(
        constraints: Constraints = size(Bounding, Bounding),
        gap: Constraint.Size? = null,
        block: ElementScope<Column>.() -> Unit = {}
    ) = Column(constraints, gap).scope(block)

    inline fun row(
        constraints: Constraints = size(Bounding, Bounding),
        gap: Constraint.Size? = null,
        block: ElementScope<Row>.() -> Unit = {}
    ) = Row(constraints, gap).scope(block)

    inline fun grid(
        constraints: Constraints = size(Bounding, Bounding),
        padding: Constraint.Size? = null,
        block: ElementScope<Grid>.() -> Unit = {}
    ) = Grid(constraints, padding).scope(block)

    inline fun group(
        constraints: Constraints = size(Bounding, Bounding),
        block: ElementScope<Group>.() -> Unit = {}
    ) = Group(constraints).scope(block)

    inline fun scrollable(
        constraints: Constraints = size(Bounding, Bounding),
        block: ElementScope<Scrollable>.() -> Unit
    ) = Scrollable(constraints).scope(block)

    inline fun textInput(
        string: String = "",
        placeholder: String = "",
        font: Font = UIRenderer.defaultFont,
        colour: Colour = Colour.WHITE,
        placeHolderColour: Colour = Colour.WHITE,
        caretColour: Colour = Colour.WHITE,
        pos: Positions = at(Undefined, Undefined),
        size: Constraint.Size = 50.percent,
        block: ElementScope<TextInput>.() -> Unit
    ) = TextInput(string, placeholder, font, colour, placeHolderColour, caretColour, pos, size).scope(block)

    inline fun dropShadow(
        constraints: Constraints = copies(),
        colour: Colour = Colour.BLACK,
        blur: Float,
        spread: Float,
        offsetX: Float = 0f,
        offsetY: Float = 0f,
        radius: Radii? = null,
    ) {
        val shadow = Shadow(constraints, colour, blur, spread, offsetX, offsetY, radius)
        element.addShadow(shadow)
        element.init()
    }

    inline fun image(
        image: Image,
        constraints: Constraints,
        colour: Colour? = null,
        radius: Radii? = null,
        block: ElementScope<ImageElement>.() -> Unit = {}
    ) = ImageElement(image, constraints, colour, radius).scope(block)

    inline fun <E : Element> E.scope(block: ElementScope<E>.() -> Unit) = createScope(this, block)

    inline fun <E : Element> createScope(element: E, block: ElementScope<E>.() -> Unit): ElementScope<E> {
        this.element.addElement(element)
        val scope = ElementScope(element)
        scope.block()
        element.init()
        return scope
    }

    inline fun onEvent(event: AbobaEvent, crossinline block: () -> Boolean) {
        element.registerEvent(event) {
            block()
        }
    }

    inline fun <E : AbobaEvent> onEvent(event: E, crossinline block: (E) -> Boolean) {
        element.registerEvent(event) { e ->
            block(e)
        }
    }

    inline fun <E : Element> E.add() {
        element.addElement(this)
        element.init()
    }

    fun operation(operation: Operation) = element.ui.addOperation(operation)

    fun transform(transform: Transform) = element.addTransform(transform)
}
