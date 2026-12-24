package com.customcosmetics.dungeon.module.impl.general

import net.minecraft.world.phys.Vec3
import com.customcosmetics.dungeon.api.actionrings.ActionRing
import com.customcosmetics.dungeon.api.actionrings.RingRegistry
import com.customcosmetics.dungeon.api.actionrings.RingRunner
import com.customcosmetics.dungeon.api.actionrings.WorldKey
import com.customcosmetics.dungeon.api.actionrings.ui.RingEditor
import com.customcosmetics.dungeon.api.colour.Colour
import com.customcosmetics.dungeon.api.colour.withAlpha
import com.customcosmetics.dungeon.api.events.KeyEvent
import com.customcosmetics.dungeon.api.events.RenderEvent
import com.customcosmetics.dungeon.api.events.TickEvent
import com.customcosmetics.dungeon.api.events.WorldEvent
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.api.input.Keybinds
import com.customcosmetics.dungeon.config.ConfigMap
import com.customcosmetics.dungeon.config.configMap
import com.customcosmetics.dungeon.config.typeName
import com.customcosmetics.dungeon.module.Module
import com.customcosmetics.dungeon.utils.ChatUtils.literal
import com.customcosmetics.dungeon.utils.ChatUtils.modMessage
import com.customcosmetics.dungeon.utils.StringUtils.noControlCodes
import com.customcosmetics.dungeon.utils.StringUtils.width
import com.customcosmetics.dungeon.utils.render.DrawContextUtils.drawText
import com.customcosmetics.dungeon.utils.render.drawCylinder
import com.customcosmetics.dungeon.utils.render.drawFilledBox
import com.customcosmetics.dungeon.utils.render.drawText
import com.customcosmetics.dungeon.utils.render.drawWireFrameBox
import com.customcosmetics.dungeon.utils.scaledHeight
import com.customcosmetics.dungeon.utils.scaledWidth
import com.customcosmetics.dungeon.utils.sq

object ActionRings : Module(
    "Action Rings",
    area = null,
    desc = "Runs actions such as walk, jump, align or commands when you enter rings placed in the ring editor.",
    tag = Tag.BETA
) {
    @Suppress("unused")
    private val editorButton by button("Open editor", desc = "Place and edit the rings of this world.") {
        if (inGame) {
            switchWorld(WorldKey.current())
            RingEditor.open()
        }
    }

    @Suppress("unused")
    private val editorKey by keybind("Editor", Keybinds.KEY_NONE, desc = "Opens the ring editor.")
        .onPress { if (enabled && inGame && com.customcosmetics.dungeon.compat.GameAccess.screen() == null) RingEditor.open() }

    @Suppress("unused")
    private val editModeKey by keybind(
        "Edit mode",
        Keybinds.KEY_NONE,
        desc = "Toggles edit mode. Rings do not run while it is on."
    )
        .onPress { if (enabled && inGame && com.customcosmetics.dungeon.compat.GameAccess.screen() == null) toggleEditMode() }

    val silent by switch(
        "Silent rotations",
        true,
        desc = "Align, walk, item and etherwarp rings turn only the server rotation instead of your camera."
    )
    val cancelOnInput by switch(
        "Cancel on input",
        true,
        desc = "Pressing a movement key stops walking, aligning, braking and sneaking."
    )
    private val style by selector("Style", "Box", listOf("Box", "Filled box", "Cylinder"))

    private val typeColours = RingRegistry.entries.associate { (type, factory) -> type to factory().colour }

    val rings: ConfigMap<String, MutableList<ActionRing>> by configMap("action_rings.json")

    var editMode = false
        set(value) {
            field = value
            stopAll()
            armRingsAtPlayer()
        }

    var worldKey: String? = null
        private set

    private class Pending(val ring: ActionRing, var wait: Int, var ticks: Int = 0)

    private val queue = ArrayDeque<Pending>()
    private var lastPos: Vec3? = null

    val worldRings: List<ActionRing>
        get() = worldKey?.let { rings[it] }.orEmpty()

    init {
        on<TickEvent.Start> {
            if (!inGame) return@on
            val key = WorldKey.current()
            if (key != worldKey) switchWorld(key)
            if (com.customcosmetics.dungeon.compat.GameAccess.screen() != null) return@on

            val pos = player.position()
            if (!editMode) {
                trigger(pos)
                process()
            }
            lastPos = pos
        }

        on<KeyEvent.Input> {
            if (editMode || com.customcosmetics.dungeon.compat.GameAccess.screen() != null) return@on
            RingRunner.onInput(this)
        }

        on<WorldEvent.Change> {
            stopAll()
            worldKey = null
            lastPos = null
        }

        on<RenderEvent.World> {
            val rings = worldRings
            if (rings.isEmpty()) return@on
            val eye = player.position()
            val maxSq = RENDER_DISTANCE.sq
            // the panel would cover the labels
            val showLabels = editMode && !RingEditor.isOpen

            rings.forEach { ring ->
                if (ring.pos.distanceToSqr(eye) > maxSq) return@forEach
                val editing = ring === RingEditor.highlighted
                if (editing) {
                    // drawn through blocks so it stays visible behind the panel
                    ctx.drawFilledBox(ring.aabb, colourOf(ring).withAlpha(0.35f), false)
                    ctx.drawWireFrameBox(ring.aabb, Colour.WHITE, THICKNESS * 2, false)
                    return@forEach
                }
                val active = ring.triggered && !editMode && !RingEditor.isOpen
                val col = if (active) Colour.WHITE else colourOf(ring)
                when (style.selected) {
                    "Filled box" -> {
                        ctx.drawFilledBox(ring.aabb, col.withAlpha(0.25f), true)
                        ctx.drawWireFrameBox(ring.aabb, col, THICKNESS, true)
                    }

                    "Cylinder" -> ctx.drawCylinder(
                        ring.pos,
                        ring.radius,
                        ring.height,
                        col,
                        thickness = THICKNESS,
                        depth = true
                    )
                    else -> ctx.drawWireFrameBox(ring.aabb, col, THICKNESS, true)
                }
                if (showLabels) {
                    val detail = ring.describe().takeIf { it.isNotEmpty() }?.let { " &7$it" }.orEmpty()
                    ctx.drawText(
                        literal("&f${ring.typeName}$detail"),
                        ring.pos.add(0.0, ring.height + 0.35, 0.0),
                        scale = 0.8f,
                        depth = true
                    )
                }
            }
        }

        on<RenderEvent.Overlay> {
            if (!editMode) return@on
            val text = "&eRing edit mode"
            ctx.drawText(text, (scaledWidth - text.noControlCodes.width()) / 2f, scaledHeight / 2f + 22)
        }
    }

    private fun trigger(pos: Vec3) {
        val rings = worldRings
        rings.forEach { if (it.triggered && !it.contains(pos)) it.triggered = false }

        if (rings.isEmpty()) return
        val entered = rings.filter { !it.triggered && it.entered(lastPos, pos) }
            .sortedByDescending { it.priority }
        for (ring in entered) {
            ring.triggered = true
            if (ring.validate() != null) continue
            if (ring.instant && ring.delay == 0 && !ring.ground) ring.execute(RingRunner)
            else queue.addLast(Pending(ring, ring.delay))
        }
    }

    private fun process() {
        while (queue.isNotEmpty()) {
            if (RingRunner.busy) return
            val head = queue.first()
            if (head.wait > 0) {
                head.wait--
                return
            }
            if (head.ring.ground && !player.onGround()) {
                if (++head.ticks > GROUND_WAIT_TICKS) queue.removeFirst()
                return
            }
            if (!head.ring.execute(RingRunner)) {
                if (++head.ticks > RETRY_TICKS) {
                    queue.removeFirst()
                    modMessage("&cThe &e${head.ring.typeName}&c ring could not run.")
                }
                return
            }
            queue.removeFirst()
        }
    }

    fun stopAll() {
        queue.clear()
        RingRunner.reset()
    }

    /**
     * Arms rings the player already stands in, so joining doesn't trigger them
     */
    private fun switchWorld(key: String?) {
        stopAll()
        lastPos = null
        worldKey = key
        worldRings.forEach { it.triggered = false }
        armRingsAtPlayer()
    }

    fun armRingsAtPlayer() {
        if (!inGame) return
        val pos = player.position()
        lastPos = pos
        worldRings.forEach { it.triggered = it.contains(pos) }
    }

    override fun onEnable() {
        worldKey = null
    }

    override fun onDisable() {
        stopAll()
        editMode = false
        worldKey = null
    }

    fun colourOf(ring: ActionRing): Colour = colourOfType(ring.typeName)

    fun colourOfType(type: String): Colour = typeColours[type] ?: Colour.WHITE

    fun toggleEditMode() {
        editMode = !editMode
        modMessage("Ring edit mode ${if (editMode) "&aon&r. Rings do not run." else "&coff&r."}")
    }

    private const val THICKNESS = 3f
    private const val RENDER_DISTANCE = 64.0
    private const val GROUND_WAIT_TICKS = 40
    private const val RETRY_TICKS = 40
}
