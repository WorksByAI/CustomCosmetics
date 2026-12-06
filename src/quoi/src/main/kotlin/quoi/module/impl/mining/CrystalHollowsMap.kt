package quoi.module.impl.mining

import java.util.*
import com.customcosmetics.features.gameplay.dungeonapi.DungeonMenu.HudBounds
import com.customcosmetics.features.gameplay.dungeonapi.DungeonMenu.HollowsHud
import com.customcosmetics.features.gameplay.dungeonapi.DungeonMenu.HollowsPreview
import com.customcosmetics.features.gameplay.dungeonapi.HollowsMapOverlay
import quoi.utils.ChatUtils.literal
import quoi.utils.EntityUtils.renderX
import quoi.utils.EntityUtils.renderY
import quoi.utils.EntityUtils.renderZ
import quoi.utils.aabb
import quoi.utils.vec3
import quoi.utils.render.drawFilledBox
import quoi.utils.render.drawStyledBox
import quoi.utils.render.drawText
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.math.roundToInt
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.resources.Identifier
import quoi.QuoiMod.MOD_ID
import quoi.compat.GameAccess
import quoi.api.abobaui.dsl.px
import quoi.api.abobaui.dsl.size
import quoi.api.colour.Colour
import quoi.api.colour.withAlpha
import quoi.api.events.RenderEvent
import quoi.api.events.TickEvent
import quoi.api.events.WorldEvent
import quoi.api.events.core.EventListener
import quoi.api.events.core.on
import quoi.api.skyblock.location.Island
import quoi.module.Module
import quoi.module.impl.mining.CrystalHollowsScanner.foundRouteBlocks
import quoi.module.impl.mining.CrystalHollowsScanner.foundStructures
import quoi.module.impl.mining.CrystalHollowsScanner.scannedChunks
import quoi.module.settings.UIComponent.Companion.childOf
import quoi.module.settings.UIComponent.Companion.visibleIf
import quoi.utils.EntityUtils.playerEntities
import quoi.utils.StringUtils.width
import quoi.utils.WorldUtils
import quoi.utils.WorldUtils.worldToMap
import quoi.utils.rad
import quoi.utils.sf
import quoi.utils.ui.inHudEditor
import quoi.utils.render.DrawContextUtils.drawImage
import quoi.utils.render.DrawContextUtils.drawPlayerHead
import quoi.utils.render.DrawContextUtils.drawText
import quoi.utils.render.DrawContextUtils.rect
import quoi.utils.render.DrawContextUtils.withMatrix
import quoi.utils.ui.rendering.UIRenderer.image

object CrystalHollowsMap : Module(
    "Crystal Hollows Map",
    area = Island.CrystalHollows
) {
    private val iconScale by slider("Icon scale", 2.0f, 0.1f, 5.0f, 0.1f)
    private val drawPlayers by switch("Draw players", true)
    private val drawOutOfRange by switch("Draw out of range").visibleIf { drawPlayers }
    private val drawNames by switch("Draw names").visibleIf { drawPlayers }
    private val textScale by slider("Text scale", 2.0f, 0.1f, 5.0f, 0.1f).visibleIf { drawPlayers && drawNames }

    val structureScanner by switch("Structure scanner")
    val routeScanner by switch("Route scanner")
    private val style by selector("Style", "Box", arrayListOf("Box", "Filled box"), desc = "Esp render style to be used.").visibleIf { routeScanner }
    private val distCols by switch("Distance colours").visibleIf { routeScanner }
    val colour by colourPicker("Colour", Colour.WHITE, allowAlpha = true).visibleIf { routeScanner && !distCols }
    private val fillDistCols by switch("Fill distance colours").visibleIf { style.selected == "Filled box" && routeScanner }
    private val fillColour by colourPicker("Fill colour", Colour.WHITE.withAlpha(0.33f), allowAlpha = true).visibleIf { style.selected == "Filled box" && routeScanner && !fillDistCols }
    private val thickness by slider("Thickness", 4f, 1f, 8f, 1f).visibleIf { routeScanner }

    private val other by text("Map layers")
    private val drawChunks by switch("Draw loaded chunks").childOf(::other)
    private val chunksCol by colourPicker("Loaded chunks colour", Colour.PURPLE.withAlpha(0.33f), allowAlpha = true).childOf(::other) { drawChunks }
    private val drawRouteBlocks by switch("Draw route blocks").childOf(::other) { routeScanner }
    private val drawStructures by switch("Draw structures").childOf(::other) { structureScanner }

    private val hollowsMap by hud("Hollows map", toggleable = false) { // todo add more stuff
        if (preview) image(
            "crystalhollowsmap.png".image(),
            size(MAP_SIZE.px, MAP_SIZE.px)
        )
    }.withSettings(
        ::iconScale, ::drawPlayers, ::drawOutOfRange, ::drawNames, ::textScale,
        ::other, ::drawChunks, ::chunksCol, ::drawRouteBlocks, ::drawStructures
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

    private val visiblePlayers = HashSet<UUID>()
    private val mapPlayers = mutableMapOf<String, MapPlayer>()

    init {
        HollowsMapOverlay.Link.overlay = CrystalHollowsScanner

        // Clear the previous instance even when the module or its island filter is inactive.
        val lifecycle = object : EventListener {}
        lifecycle.on<WorldEvent.Change> {
            visiblePlayers.clear()
            mapPlayers.clear()
            meshedChunks = emptyList()
        }

        on<TickEvent.End> {
            if (!drawPlayers) return@on

            mapPlayers.keys.retainAll(WorldUtils.players.map { it.profile.name }.toSet())

            visiblePlayers.clear()
            playerEntities.forEach {
                visiblePlayers.add(it.uuid)
                val name = it.name.string
                mapPlayers[name] = MapPlayer(it.uuid, name, it.x, it.z, it.yHeadRot)
            }

            val now = System.currentTimeMillis()
            mapPlayers.entries.removeIf {
                it.value.uuid != player.uuid && now - it.value.lastSeen > 60_000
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

            if (routeScanner) foundRouteBlocks.forEach { blockPos ->
                var currentDistCol: Colour? = null
                if (distCols || fillDistCols) {
                    val dist = sqrt(player.distanceToSqr(blockPos.x + 0.5, blockPos.y + 0.5, blockPos.z + 0.5))
                    val hue = (1f - (dist / 64f).coerceIn(0.0, 1.0)).toFloat() * 0.33f
                    currentDistCol = Colour.HSB(hue, 1f, 1f)
                }

                val c = if (distCols && currentDistCol != null) currentDistCol else colour
                val fc = if (fillDistCols && currentDistCol != null) currentDistCol.withAlpha(fillColour.alpha) else fillColour

                ctx.drawStyledBox(style.selected, blockPos.aabb, c, fc, thickness, false)
            }
        }

        on<RenderEvent.Overlay> {
            if (!inHudEditor && (GameAccess.screen() as? HollowsPreview)?.previewsHollowsMap() != true) {
                drawHud(ctx, live = true)
            }
        }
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
            if (live) graphics.renderMap()
            else graphics.drawImage(MAP_IMAGE, 0, 0, MAP_SIZE, MAP_SIZE)
        }
    }

    private fun GuiGraphicsExtractor.renderMap() {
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

        if (routeScanner && drawRouteBlocks) {
            foundRouteBlocks.forEach { pos ->
                rect(
                    x = pos.x.mapX,
                    y = pos.z.mapZ,
                    width = 5,
                    height = 5,
                    colour = colour.withAlpha(1.0f).rgb
                )
            }
        }
        if (structureScanner && drawStructures) drawStructures()
        if (drawPlayers) drawPlayers()
    }

    private fun GuiGraphicsExtractor.drawStructures() {
        foundStructures.forEach { (structure, positions) ->
            positions.forEach { pos ->
                rect(
                    x = pos.x.mapX - 3,
                    y = pos.z.mapZ - 3,
                    width = 6,
                    height = 6,
                    colour = structure.colour.rgb
                )
                withMatrix(pos.x.mapX, pos.z.mapZ, textScale) {
                    pose().translate(0f, 5f)
                    drawText(structure.displayName, -structure.displayName.width() / 2f, 0, structure.colour.rgb)
                }
            }
        }
    }

    private fun GuiGraphicsExtractor.drawPlayers() {
        for (p in mapPlayers.values) {
            if (p.uuid != player.uuid && (drawOutOfRange || p.uuid in visiblePlayers)) drawMapPlayer(p)
        }
        mapPlayers[player.name.string]?.let { drawMapPlayer(it) }
    }

    private fun GuiGraphicsExtractor.drawMapPlayer(p: MapPlayer) {
        val inRange = p.uuid in visiblePlayers
        if (p.uuid != player.uuid && (drawOutOfRange || inRange)) drawName(p.name, p.x, p.z)

        withMatrix(p.x.mapX, p.z.mapZ) {
            pose().rotate((p.yHeadRot - 180f).rad)
            pose().scale(iconScale, iconScale)

            if (p.uuid == player.uuid) {
                drawImage(GREEN_MARKER, -4, -5, 7, 10)
            } else if (inRange) {
                rect(-6, -6, 12, 12, Colour.BLACK.rgb)
                pose().scale(1f - 2f, 1f - 2f)
                drawPlayerHead(p.uuid, -6, -6, 12)
            } else if (drawOutOfRange) {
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

    private data class MapPlayer(
        val uuid: UUID,
        val name: String,
        var x: Double,
        var z: Double,
        var yHeadRot: Float,
        var lastSeen: Long = System.currentTimeMillis()
    )
}
