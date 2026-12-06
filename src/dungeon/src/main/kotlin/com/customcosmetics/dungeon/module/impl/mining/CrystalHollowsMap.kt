package com.customcosmetics.dungeon.module.impl.mining

import java.util.UUID
import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import com.customcosmetics.features.gameplay.dungeonapi.DungeonMenu.HudBounds
import com.customcosmetics.features.gameplay.dungeonapi.DungeonMenu.HollowsHud
import com.customcosmetics.features.gameplay.dungeonapi.DungeonMenu.HollowsPreview
import com.customcosmetics.features.gameplay.dungeonapi.HollowsMapOverlay
import com.customcosmetics.dungeon.utils.ChatUtils.literal
import com.customcosmetics.dungeon.utils.EntityUtils.renderX
import com.customcosmetics.dungeon.utils.EntityUtils.renderY
import com.customcosmetics.dungeon.utils.EntityUtils.renderZ
import com.customcosmetics.dungeon.utils.aabb
import com.customcosmetics.dungeon.utils.vec3
import com.customcosmetics.dungeon.utils.render.drawFilledBox
import com.customcosmetics.dungeon.utils.render.drawStyledBox
import com.customcosmetics.dungeon.utils.render.drawText
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.math.roundToInt
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.core.BlockPos
import net.minecraft.resources.Identifier
import com.customcosmetics.dungeon.DungeonClient.MOD_ID
import com.customcosmetics.dungeon.compat.GameAccess
import com.customcosmetics.dungeon.api.abobaui.dsl.px
import com.customcosmetics.dungeon.api.abobaui.dsl.size
import com.customcosmetics.dungeon.api.colour.Colour
import com.customcosmetics.dungeon.api.colour.withAlpha
import com.customcosmetics.dungeon.api.events.RenderEvent
import com.customcosmetics.dungeon.api.events.TickEvent
import com.customcosmetics.dungeon.api.events.WorldEvent
import com.customcosmetics.dungeon.api.events.core.EventListener
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.api.skyblock.location.Island
import com.customcosmetics.dungeon.module.Module
import com.customcosmetics.dungeon.module.impl.mining.CrystalHollowsScanner.foundRouteBlocks
import com.customcosmetics.dungeon.module.impl.mining.CrystalHollowsScanner.foundStructures
import com.customcosmetics.dungeon.module.impl.mining.CrystalHollowsScanner.scannedChunks
import com.customcosmetics.dungeon.module.settings.Setting.Companion.json
import com.customcosmetics.dungeon.module.settings.UIComponent.Companion.childOf
import com.customcosmetics.dungeon.module.settings.UIComponent.Companion.visibleIf
import com.customcosmetics.dungeon.module.settings.impl.SelectorComponent
import com.customcosmetics.dungeon.utils.StringUtils.width
import com.customcosmetics.dungeon.utils.WorldUtils.worldToMap
import com.customcosmetics.dungeon.utils.rad
import com.customcosmetics.dungeon.utils.sf
import com.customcosmetics.dungeon.utils.ui.inHudEditor
import com.customcosmetics.dungeon.utils.render.DrawContextUtils.drawImage
import com.customcosmetics.dungeon.utils.render.DrawContextUtils.drawPlayerHead
import com.customcosmetics.dungeon.utils.render.DrawContextUtils.drawText
import com.customcosmetics.dungeon.utils.render.DrawContextUtils.rect
import com.customcosmetics.dungeon.utils.render.DrawContextUtils.withMatrix
import com.customcosmetics.dungeon.utils.ui.rendering.UIRenderer.image

object CrystalHollowsMap : Module(
    "Crystal Hollows Map",
    area = Island.CrystalHollows
) {
    private val iconScale by slider("Icon scale", 2.0f, 0.1f, 5.0f, 0.1f, "Size of player and structure markers on this map.")
    private const val OFF = "Off"
    private const val SELF = "Self only"
    private const val ALL = "All players"
    private val mapPlayers = mutableMapOf<UUID, MapPlayer>()
    private val drawPlayers by object : SelectorComponent<String>("Draw players", ALL, listOf(OFF, SELF, ALL)) {
        override var index: Int
            get() = super.index
            set(value) {
                super.index = value
                if (selected != ALL) mapPlayers.clear()
            }
        override fun read(element: JsonElement) {
            if (element is JsonPrimitive && element.isBoolean) selected = if (element.asBoolean) ALL else OFF
            else super.read(element)
        }
        override fun reset() { selected = ALL }
    }
    private val showOtherPlayers get() = drawPlayers.selected == ALL
    private val drawOutOfRange by switch("Draw out of range").visibleIf { showOtherPlayers }
    private val drawNames by switch("Draw names").visibleIf { showOtherPlayers }

    val structureScanner by switch("Structure scanner")
    val routeScanner by switch("Route scanner")
    private val style by selector("Route box style", "Box", listOf("Box", "Filled box")).json("Style").visibleIf { routeScanner }
    private val distCols by switch("Distance colours").visibleIf { routeScanner }
    val colour by colourPicker("Route outline colour", Colour.WHITE, allowAlpha = true, desc = "Colours route outlines and map dots. Distance colours keep this opacity.").json("Colour").visibleIf { routeScanner }
    private val fillDistCols by switch("Fill distance colours").visibleIf { style.selected == "Filled box" && routeScanner }
    private val fillColour by colourPicker("Route fill colour", Colour.WHITE.withAlpha(0.33f), allowAlpha = true, desc = "Fill inside world route boxes. Distance colours keep this opacity.").json("Fill colour").visibleIf { style.selected == "Filled box" && routeScanner }
    private val thickness by slider("Route thickness", 4f, 1f, 8f, 1f, "Width of world route outlines and size of map route dots.").json("Thickness").visibleIf { routeScanner }

    private val other by text("Map layers")
    private val drawChunks by switch("Draw loaded chunks").childOf(::other)
    private val chunksCol by colourPicker("Loaded chunks colour", Colour.PURPLE.withAlpha(0.33f), allowAlpha = true).childOf(::other) { drawChunks }
    private val drawRouteBlocks by switch("Draw route blocks").childOf(::other) { routeScanner }
    private val drawStructures by switch("Draw structures").childOf(::other) { structureScanner }
    private val structureOutline by slider("Structure outline thickness", 1, 0, 4).childOf(::other) { structureScanner && drawStructures }
    private val structureOpacity by slider("Structure opacity", 100, 0, 100, unit = "%").childOf(::other) { structureScanner && drawStructures }
    private val textScale by slider("Text scale", 2.0f, 0.1f, 5.0f, 0.1f, "Size of structure and player names on this map.")
        .visibleIf { (structureScanner && drawStructures) || (showOtherPlayers && drawNames) }

    private val hollowsMap by hud("Hollows map", toggleable = false) { // todo add more stuff
        if (preview) image(
            "crystalhollowsmap.png".image(),
            size(MAP_SIZE.px, MAP_SIZE.px)
        )
    }.withSettings(
        ::iconScale, ::drawPlayers, ::drawOutOfRange, ::drawNames, ::textScale,
        ::other, ::drawChunks, ::chunksCol, ::drawRouteBlocks, ::drawStructures, ::structureOutline, ::structureOpacity
    ).setting()

    const val X_MIN = 202
    const val X_MAX = 823
    const val Z_MIN = 202
    const val Z_MAX = 823
    const val MAP_SIZE = 621

    internal fun needsScan() = active && (structureScanner || routeScanner)
    internal fun needsCoverage() = active && drawChunks

    private val GREEN_MARKER = Identifier.fromNamespaceAndPath(MOD_ID, "green_marker.png")
    private val WHITE_MARKER = Identifier.fromNamespaceAndPath(MOD_ID, "white_marker.png")
    private val MAP_IMAGE = Identifier.fromNamespaceAndPath(MOD_ID, "ui/images/crystalhollowsmap.png")

    private val Number.mapX get() = worldToMap(this, X_MIN, X_MAX, 0, MAP_SIZE).toFloat()
    private val Number.mapZ get() = worldToMap(this, Z_MIN, Z_MAX, 0, MAP_SIZE).toFloat()

    private var meshedChunks = listOf<MeshedChunk>()

    var isDirty = false

    private const val GRID_SIZE = 64
    private const val CHUNK_OFFSET = X_MIN shr 4
    data class MeshedChunk(val x: Int, val z: Int, val width: Int, val height: Int)

    override fun onDisable() { mapPlayers.clear() }

    init {
        HollowsMapOverlay.Link.overlay = CrystalHollowsScanner

        // Clear the previous instance even when the module or its island filter is inactive.
        val lifecycle = object : EventListener {}
        lifecycle.on<WorldEvent.Change> {
            mapPlayers.clear()
            meshedChunks = emptyList()
        }

        on<TickEvent.End> {
            if (!showOtherPlayers) return@on
            val local = mc.player ?: return@on
            val level = mc.level ?: return@on
            val now = System.currentTimeMillis()
            mapPlayers.values.forEach { it.inRange = false }
            for (other in level.players()) {
                if (other.uuid == local.uuid || other.uuid.version() != 4) continue
                val entry = mapPlayers.getOrPut(other.uuid) { MapPlayer(other.uuid) }
                entry.name = other.name.string
                entry.x = other.x
                entry.z = other.z
                entry.yHeadRot = other.yHeadRot
                entry.lastSeen = now
                entry.inRange = true
            }
            val connection = mc.connection
            mapPlayers.values.removeIf {
                !it.inRange && (now - it.lastSeen > 60_000 || connection?.getPlayerInfo(it.uuid) == null)
            }
        }

        on<RenderEvent.World> {
            if (structureScanner) foundStructures.forEach { (structure, positions) ->
                if (CrystalHollowsScanner.worldMarkerVisible(structure)) return@forEach
                positions.forEach { blockPos ->
                    val pos = blockPos.vec3
                    val dist = pos.distanceToSqr(player.renderX, player.renderY, player.renderZ)
                    val scale = (0.5 + dist.pow(0.5) / 10.0).toFloat()
                    ctx.drawFilledBox(pos.aabb, Colour.WHITE)
                    ctx.drawText(literal(structure.displayName).withColor(structure.colour.rgb), pos, scale = scale)
                }
            }

            if (routeScanner) foundRouteBlocks.forEach { pos ->
                val outline = routeOutlineColour(pos)
                val fill = if (style.selected == "Filled box" && fillDistCols) {
                    if (distCols) outline.withAlpha(fillColour.alpha) else routeDistanceColour(pos, fillColour)
                } else fillColour
                ctx.drawStyledBox(style.selected, pos.aabb, outline, fill, thickness, distanceScaledWidth = false)
            }
        }

        on<RenderEvent.Overlay> {
            if (!inHudEditor && (GameAccess.screen() as? HollowsPreview)?.previewsHollowsMap() != true) {
                drawHud(ctx, live = true)
            }
        }
    }

    private fun routeOutlineColour(pos: BlockPos): Colour =
        if (distCols) routeDistanceColour(pos, colour) else colour

    private fun routeDistanceColour(pos: BlockPos, tint: Colour.HSB): Colour {
        val viewer = mc.player ?: return tint
        val distance = sqrt(viewer.distanceToSqr(pos.x + 0.5, pos.y + 0.5, pos.z + 0.5))
        val hue = (1f - (distance / 64.0).coerceAtMost(1.0).toFloat()) / 3f
        return Colour.HSB(hue, 1f, 1f, tint.alpha)
    }

    internal val hudEditorMap: HollowsHud = object : HollowsHud {
        override fun enabled(): Boolean = this@CrystalHollowsMap.enabled
        override fun bounds(width: Int, height: Int): HudBounds = hudBounds(width, height)
        override fun scale(): Float = hollowsMap.scale.value
        override fun setScale(scale: Float) { hollowsMap.scale.value = scale }
        override fun move(xFraction: Float, yFraction: Float) {
            hollowsMap.x.value = xFraction * 100f
            hollowsMap.y.value = yFraction * 100f
        }
        override fun reset() {
            hollowsMap.x.reset()
            hollowsMap.y.reset()
            hollowsMap.scale.reset()
        }
        override fun drawPreview(graphics: GuiGraphicsExtractor) = drawHud(graphics, live = active)
    }

    private fun hudBounds(width: Int, height: Int): HudBounds {
        val size = (MAP_SIZE * hollowsMap.scale.value / sf).roundToInt().coerceIn(1, minOf(width, height).coerceAtLeast(1))
        val x = (width * hollowsMap.x.value / 100f).roundToInt().coerceIn(0, (width - size).coerceAtLeast(0))
        val y = (height * hollowsMap.y.value / 100f).roundToInt().coerceIn(0, (height - size).coerceAtLeast(0))
        return HudBounds(x, y, size)
    }

    private fun drawHud(graphics: GuiGraphicsExtractor, live: Boolean) {
        val bounds = hudBounds(graphics.guiWidth(), graphics.guiHeight())
        graphics.withMatrix(x = bounds.x(), y = bounds.y(), scale = bounds.size().toFloat() / MAP_SIZE) {
            if (live) graphics.renderMap(bounds.size())
            else graphics.drawImage(MAP_IMAGE, 0, 0, MAP_SIZE, MAP_SIZE)
        }
    }

    private fun GuiGraphicsExtractor.renderMap(size: Int) {
        drawImage(MAP_IMAGE, 0, 0, MAP_SIZE, MAP_SIZE)

        if (drawChunks) {
            if (isDirty) rebuildMeshedChunks()

            val col = chunksCol.rgb

            meshedChunks.forEach { chunk ->
                rect(
                    x = (chunk.z shl 4).mapZ,
                    y = (chunk.x shl 4).mapX,
                    width = chunk.height,
                    height = chunk.width,
                    colour = col
                )
            }
        }

        if (routeScanner && drawRouteBlocks && colour.alpha > 0f) {
            val diameter = 1 + thickness.roundToInt()
            for (pos in foundRouteBlocks) {
                rect(pos.x.mapX - diameter * .5f, pos.z.mapZ - diameter * .5f,
                    diameter, diameter, routeOutlineColour(pos).rgb)
            }
        }
        if (structureScanner && drawStructures && structureOpacity > 0 && size >= 8) {
            withMatrix(scale = MAP_SIZE.toFloat() / size) { drawStructureMarkers(size) }
        }
        if (drawPlayers.selected != OFF) drawPlayers()
    }

    // Draw in GUI pixels so a compact HUD still has legible names and distinct points.
    private fun GuiGraphicsExtractor.drawStructureMarkers(size: Int) {
        val pixelsPerBlock = size.toFloat() / MAP_SIZE
        val radius = (iconScale * maxOf(1.25f, 3f * pixelsPerBlock)).roundToInt().coerceIn(1, size / 4)
        val border = structureOutline.coerceAtMost(size / 2 - radius)
        val extent = radius + border
        val nameScale = textScale * maxOf(.5f, 2f * pixelsPerBlock)
        val alpha = (255 * structureOpacity + 50) / 100
        val white = (alpha shl 24) or 0xffffff
        val background = (alpha * 3 / 4) shl 24
        for ((structure, positions) in foundStructures) {
            val label = structure.displayName
            val width = mc.font.width(label)
            val scale = minOf(nameScale, size.toFloat() / (width + 4), size.toFloat() / (mc.font.lineHeight + 2))
            val labelWidth = (width + 4) * scale
            val labelHeight = (mc.font.lineHeight + 2) * scale
            val tint = (alpha shl 24) or (structure.colour.rgb and 0xffffff)
            for (pos in positions) {
                val cx = ((pos.x - X_MIN) * pixelsPerBlock).roundToInt().coerceIn(extent, size - extent)
                val cy = ((pos.z - Z_MIN) * pixelsPerBlock).roundToInt().coerceIn(extent, size - extent)
                if (border > 0) fill(cx - extent, cy - extent, cx + extent, cy + extent, background)
                fill(cx - radius, cy - radius, cx + radius, cy + radius, tint)
                val x = (cx - labelWidth / 2f).coerceIn(0f, (size - labelWidth).coerceAtLeast(0f))
                val below = (cy + extent + 1).toFloat()
                val y = if (below + labelHeight <= size) below else (cy - extent - 1 - labelHeight).coerceAtLeast(0f)
                withMatrix(x, y, scale) {
                    fill(0, 0, width + 4, mc.font.lineHeight + 2, background)
                    drawText(label, 2, 1, white, shadow = false)
                }
            }
        }
    }

    private fun GuiGraphicsExtractor.drawPlayers() {
        val local = mc.player ?: return
        if (showOtherPlayers) {
            for (p in mapPlayers.values) if (p.inRange || drawOutOfRange) drawMapPlayer(p)
        }
        withMatrix(local.x.mapX, local.z.mapZ) {
            pose().rotate((local.yHeadRot - 180f).rad)
            pose().scale(iconScale, iconScale)
            drawImage(GREEN_MARKER, -4, -5, 7, 10)
        }
    }

    private fun GuiGraphicsExtractor.drawMapPlayer(p: MapPlayer) {
        drawName(p.name, p.x, p.z)

        withMatrix(p.x.mapX, p.z.mapZ) {
            pose().rotate((p.yHeadRot - 180f).rad)
            pose().scale(iconScale, iconScale)

            if (p.inRange) {
                rect(-6, -6, 12, 12, Colour.BLACK.rgb)
                pose().scale(-1f, -1f)
                drawPlayerHead(p.uuid, -6, -6, 12)
            } else {
                drawImage(WHITE_MARKER, -4, -5, 7, 10)
            }
        }
    }

    private fun GuiGraphicsExtractor.drawName(name: String, x: Double, z: Double) {
        if (!drawNames) return
        withMatrix(x.mapX, z.mapZ, textScale) {
            pose().translate(0f, 10f)

            drawText(name, -name.width() / 2f, 0)
        }
    }

    /**
     * I'm so pro
     * MESHED: 20
     * SCANNED: 565
     *
     * https://0fps.net/2012/06/30/meshing-in-a-minecraft-game/ + some ai
     */
    private fun rebuildMeshedChunks() {
        val grid = Array(GRID_SIZE) { BooleanArray(GRID_SIZE) }

        scannedChunks.forEach { chunkKey ->
            val cx = (chunkKey shr 32).toInt() - CHUNK_OFFSET
            val cz = chunkKey.toInt() - CHUNK_OFFSET
            if (cx in 0 until GRID_SIZE && cz in 0 until GRID_SIZE) {
                grid[cx][cz] = true
            }
        }

        val chunks = mutableListOf<MeshedChunk>()

        for (x in 0 until GRID_SIZE) {
            for (z in 0 until GRID_SIZE) {
                if (grid[x][z]) {
                    var width = 1
                    while (x + width < GRID_SIZE && grid[x + width][z]) {
                        width++
                    }

                    var height = 1
                    var canExpand = true
                    while (canExpand && z + height < GRID_SIZE) {
                        for (k in 0 until width) {
                            if (!grid[x + k][z + height]) {
                                canExpand = false
                                break
                            }
                        }
                        if (canExpand) height++
                    }

                    chunks.add(MeshedChunk(x + CHUNK_OFFSET, z + CHUNK_OFFSET, width shl 4, height shl 4))

                    for (dX in 0 until width) {
                        for (dZ in 0 until height) {
                            grid[x + dX][z + dZ] = false
                        }
                    }
                }
            }
        }
        meshedChunks = chunks
        isDirty = false
    }

    private class MapPlayer(
        val uuid: UUID,
        var name: String = "",
        var x: Double = 0.0,
        var z: Double = 0.0,
        var yHeadRot: Float = 0f,
        var lastSeen: Long = 0L,
        var inRange: Boolean = false
    )
}
