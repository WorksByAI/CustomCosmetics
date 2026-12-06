package com.customcosmetics.dungeon.module.impl.mining

import com.customcosmetics.features.gameplay.dungeonapi.HollowsMapOverlay
import net.minecraft.client.multiplayer.ClientLevel
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap
import it.unimi.dsi.fastutil.ints.IntLinkedOpenHashSet
import it.unimi.dsi.fastutil.shorts.ShortArrayList
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.AbstractSkullBlock
import net.minecraft.world.level.chunk.LevelChunk
import com.customcosmetics.dungeon.module.impl.mining.enums.Structure
import com.customcosmetics.dungeon.utils.ChatUtils
import kotlin.math.abs

/** Consumes the World Scanner traversal on the client thread. Does not schedule chunk work. */
object CrystalHollowsScanner : HollowsMapOverlay {
    private data class Rule(val structure: Structure, val anchor: Int)
    val scannedChunks = HashSet<Long>()
    val foundStructures = mutableMapOf<Structure, MutableList<BlockPos>>()
    val foundRouteBlocks = mutableListOf<BlockPos>()
    private val byName = Structure.entries.associateBy { it.name }
    private val rules = HashMap<Block, MutableList<Rule>>()
    private var shared = emptySet<String>()
    private val probe = BlockPos.MutableBlockPos()
    private val base = BlockPos.MutableBlockPos()
    private val sides = arrayOf(Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST)
    private val glass by lazy { BuiltInRegistries.BLOCK.filter { BuiltInRegistries.BLOCK.getKey(it).path.contains("glass") }.toSet() }

    override fun requested() = CrystalHollowsMap.needsScan()
    override fun coverageRequested() = CrystalHollowsMap.needsCoverage()

    override fun anchors(sharedKeys: Set<String>): Set<Block> {
        shared = sharedKeys
        rules.clear()
        for (structure in Structure.entries) {
            if (structure.name in shared) continue
            val anchor = structure.blocks.indices.firstOrNull { i ->
                val block = structure.blocks[i]
                block != null && block != Blocks.STONE && block != Blocks.AIR && block != Blocks.SKELETON_SKULL
            } ?: structure.blocks.indexOfFirst { it != null }
            rules.getOrPut(structure.blocks[anchor]!!) { mutableListOf() }.add(Rule(structure, anchor))
        }
        return rules.keys + Blocks.COBBLESTONE
    }

    // Keep only candidate coordinates for disabled layers. Enabling a layer validates
    // those candidates under the same tick budget, without revisiting the section.
    private class DeferredChecks {
        val chunks = Int2ObjectOpenHashMap<ShortArrayList>()
        val ready = IntLinkedOpenHashSet()
        var enabled = false

        fun defer(pos: BlockPos) {
            val key = ((pos.x shr 4) shl 8) or (pos.z shr 4)
            var cells = chunks.get(key)
            if (cells == null) {
                cells = ShortArrayList()
                chunks.put(key, cells)
            }
            cells.add(((pos.y shl 8) or ((pos.z and 15) shl 4) or (pos.x and 15)).toShort())
        }

        fun update(wanted: Boolean) {
            if (wanted && !enabled) ready.addAll(chunks.keys)
            enabled = wanted
        }

        fun loaded(key: Int) {
            if (enabled && chunks.containsKey(key)) ready.add(key)
        }

        fun clear() {
            ready.clear()
            chunks.clear()
            enabled = false
        }

        inline fun drain(level: ClientLevel, deadline: Long, probe: BlockPos.MutableBlockPos,
                         visit: (LevelChunk, BlockPos.MutableBlockPos) -> Unit) {
            while (!ready.isEmpty() && enabled && System.nanoTime() < deadline) {
                val key = ready.firstInt()
                val cx = key shr 8
                val cz = key and 255
                val chunk = level.chunkSource.getChunkNow(cx, cz)
                if (chunk == null) {
                    ready.remove(key)
                    continue
                }
                val cells = chunks.get(key)
                repeat(minOf(32, cells.size)) {
                    val cell = cells.removeShort(cells.size - 1).toInt() and 0xffff
                    visit(chunk, probe.set(cx * 16 + (cell and 15), cell shr 8, cz * 16 + ((cell shr 4) and 15)))
                }
                if (cells.isEmpty()) {
                    chunks.remove(key)
                    ready.remove(key)
                }
            }
        }
    }

    private val routes = DeferredChecks()
    private val structures = DeferredChecks()
    private val replayPos = BlockPos.MutableBlockPos()

    override fun loadedChunk(x: Int, z: Int) {
        if (scannedChunks.add((z.toLong() shl 32) or (x.toLong() and 0xffffffffL))) CrystalHollowsMap.isDirty = true
        val key = (x shl 8) or z
        routes.loaded(key)
        structures.loaded(key)
    }

    override fun prepare(level: ClientLevel, deadline: Long) {
        val map = CrystalHollowsMap
        val active = map.active
        routes.update(active && map.routeScanner)
        structures.update(active && map.structureScanner)
        structures.drain(level, deadline, replayPos) { chunk, pos -> inspectStructure(chunk.getBlockState(pos).block, chunk, pos) }
        routes.drain(level, deadline, replayPos) { chunk, pos ->
            if (chunk.getBlockState(pos).block == Blocks.COBBLESTONE) inspectRoute(chunk, pos)
        }
    }

    override fun inspect(block: Block, chunk: LevelChunk, position: BlockPos.MutableBlockPos) {
        if (block == Blocks.COBBLESTONE && position.y <= 70) {
            if (routes.enabled) inspectRoute(chunk, position) else routes.defer(position)
        }
        if (rules.containsKey(block)) {
            if (structures.enabled) inspectStructure(block, chunk, position) else structures.defer(position)
        }
    }

    private fun inspectRoute(chunk: LevelChunk, position: BlockPos) {
        val x = position.x
        val y = position.y
        val z = position.z
        if (sides.all { side ->
            probe.set(x + side.stepX, y + side.stepY, z + side.stepZ)
            val neighbor = if ((probe.x shr 4) == (x shr 4) && (probe.z shr 4) == (z shr 4)) chunk
                else chunk.level.chunkSource.getChunkNow(probe.x shr 4, probe.z shr 4)
            val state = neighbor?.getBlockState(probe)
            state != null && (state.isAir || state.block in glass)
        }) foundRouteBlocks.add(position.immutable())
    }

    private fun inspectStructure(block: Block, chunk: LevelChunk, position: BlockPos) {
        val x = position.x
        val y = position.y
        val z = position.z
        val candidates = rules[block] ?: return
        for ((structure, anchor) in candidates) {
            if (!structure.canBeMultiple && structure in foundStructures) continue
            val bottom = y - anchor
            if (bottom < 30 || bottom + structure.blocks.size >= 180) continue
            base.set(x, bottom, z)
            if (!structure.quarter.test(base)) continue
            if (structure.blocks.withIndex().all { (i, expected) ->
                if (expected == null || i == anchor) true
                else {
                    val actual = chunk.getBlockState(probe.set(x, bottom + i, z)).block
                    actual == expected || expected == Blocks.SKELETON_SKULL && actual is AbstractSkullBlock
                }
            }) landmark(structure.name, base)
        }
    }

    fun worldMarkerVisible(structure: Structure) =
        structure.name in shared && HollowsMapOverlay.Link.worldMarkerVisible.test(structure.name)

    override fun landmark(key: String, base: BlockPos) {
        val structure = byName[key] ?: return
        val positions = foundStructures.getOrPut(structure) { mutableListOf() }
        val pos = base.offset(structure.xOffset, structure.yOffset, structure.zOffset)
        if (positions.isNotEmpty() && (!structure.canBeMultiple || positions.any {
            abs((it.x shr 4) - (pos.x shr 4)) <= 4 && abs((it.z shr 4) - (pos.z shr 4)) <= 4
        })) return
        positions.add(pos)
        if (CrystalHollowsMap.active && CrystalHollowsMap.structureScanner && !worldMarkerVisible(structure))
            ChatUtils.modMessage(HollowsMapOverlay.discovery(structure.displayName, pos))
    }

    override fun clear() {
        structures.clear()
        routes.clear()
        scannedChunks.clear()
        foundStructures.clear()
        foundRouteBlocks.clear()
        CrystalHollowsMap.isDirty = true
    }
}
