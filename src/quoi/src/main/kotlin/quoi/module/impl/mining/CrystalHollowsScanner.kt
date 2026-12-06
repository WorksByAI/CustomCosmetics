package quoi.module.impl.mining

import com.customcosmetics.features.gameplay.dungeonapi.HollowsMapOverlay
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.AbstractSkullBlock
import net.minecraft.world.level.chunk.LevelChunk
import quoi.module.impl.mining.enums.Structure
import quoi.utils.ChatUtils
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

    override fun inspect(block: Block, chunk: LevelChunk, position: BlockPos.MutableBlockPos) {
        val x = position.x
        val y = position.y
        val z = position.z
        if (block == Blocks.COBBLESTONE && y <= 70 && sides.all { side ->
            probe.set(x + side.stepX, y + side.stepY, z + side.stepZ)
            val neighbor = if (probe.x shr 4 == x shr 4 && probe.z shr 4 == z shr 4) chunk
                else chunk.level.chunkSource.getChunkNow(probe.x shr 4, probe.z shr 4)
            val state = neighbor?.getBlockState(probe)
            state != null && (state.isAir || state.block in glass)
        }) foundRouteBlocks.add(position.immutable())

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
            ChatUtils.modMessage("Found ${structure.displayName} at ${pos.x}, ${pos.y}, ${pos.z}")
    }

    override fun finishedChunk(x: Int, z: Int) {
        scannedChunks.add((z.toLong() shl 32) or (x.toLong() and 0xffffffffL))
        CrystalHollowsMap.isDirty = true
    }

    override fun clear() {
        scannedChunks.clear()
        foundStructures.clear()
        foundRouteBlocks.clear()
        CrystalHollowsMap.isDirty = true
    }
}
