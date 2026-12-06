package com.customcosmetics.dungeon.module.impl.dungeon.puzzlesolvers

import com.google.gson.reflect.TypeToken
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import net.minecraft.core.BlockPos
import net.minecraft.world.InteractionHand
import net.minecraft.world.level.block.ButtonBlock
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import com.customcosmetics.dungeon.DungeonClient.logger
import com.customcosmetics.dungeon.api.skyblock.dungeon.Dungeon
import com.customcosmetics.dungeon.api.skyblock.location.Island
import com.customcosmetics.dungeon.api.skyblock.location.invoke
import com.customcosmetics.dungeon.config.ConfigSystem.gson
import com.customcosmetics.dungeon.module.Module
import com.customcosmetics.dungeon.module.impl.dungeon.autoclear.executor.ClearExecutor
import com.customcosmetics.dungeon.module.impl.dungeon.autoclear.impl.InteractiveMap
import com.customcosmetics.dungeon.module.impl.dungeon.puzzlesolvers.impl.BlazeSolver
import com.customcosmetics.dungeon.module.impl.dungeon.puzzlesolvers.impl.BoulderSolver
import com.customcosmetics.dungeon.module.impl.dungeon.puzzlesolvers.impl.CreeperBeamsSolver
import com.customcosmetics.dungeon.module.impl.dungeon.puzzlesolvers.impl.IceFillSolver
import com.customcosmetics.dungeon.module.impl.dungeon.puzzlesolvers.impl.IcePathSolver
import com.customcosmetics.dungeon.module.impl.dungeon.puzzlesolvers.impl.QuizSolver
import com.customcosmetics.dungeon.module.impl.dungeon.puzzlesolvers.impl.TeleportMazeSolver
import com.customcosmetics.dungeon.module.impl.dungeon.puzzlesolvers.impl.ThreeWeirdosSolver
import com.customcosmetics.dungeon.module.impl.dungeon.puzzlesolvers.impl.TicTacToeSolver
import com.customcosmetics.dungeon.module.impl.dungeon.puzzlesolvers.impl.WaterBoardSolver
import com.customcosmetics.dungeon.module.settings.UIComponent.Companion.childOf
import com.customcosmetics.dungeon.module.settings.UIComponent.Companion.visibleIf

@Suppress("unused_expression")
object PuzzleSolvers : Module(
    "Puzzle Solvers",
    desc = "Displays solutions and automatically completes dungeon puzzles: Ice Fill, Teleport Maze, Quiz, Three Weirdos, Tic Tac Toe, Water Board, Creeper Beams, Blaze, Ice Path, and Boulder.",
    area = Island.Dungeon(inClear = true)
) {
    init {
        IceFillSolver
        TeleportMazeSolver
        QuizSolver
        ThreeWeirdosSolver
        TicTacToeSolver
        WaterBoardSolver
        CreeperBeamsSolver
        BlazeSolver
        IcePathSolver
        BoulderSolver
    }

    private val bowDropdown by text("Bow settings").visibleIf { CreeperBeamsSolver.auto || CreeperBeamsSolver.triggerbot || BlazeSolver.auto || BlazeSolver.triggerbot || IcePathSolver.auto }
    val shootCd by slider("Shoot cooldown", 500L, 250L, 1000L, 50L, unit = "ms").childOf(::bowDropdown)
    val missCd by slider("Miss cooldown", 550L, 300L, 1050L, 50L, unit = "ms").childOf(::bowDropdown)

    val screenBlocksAuto: Boolean
        get() = com.customcosmetics.dungeon.compat.GameAccess.screen() != null && !InteractiveMap.mapOpen

    fun triggerBlock(pos: BlockPos): Boolean {
        if (com.customcosmetics.dungeon.compat.GameAccess.screen() != null || Dungeon.isDead || ClearExecutor.active) return false
        val hit = mc.hitResult as? BlockHitResult ?: return false
        if (hit.type != HitResult.Type.BLOCK || hit.blockPos != pos) return false
        val state = level.getBlockState(pos)
        if (state.block is ButtonBlock && state.getValue(ButtonBlock.POWERED)) return false
        val range = player.blockInteractionRange()
        if (player.eyePosition.distanceToSqr(hit.location) > range * range) return false
        if (!gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hit).consumesAction()) return false
        player.swing(InteractionHand.MAIN_HAND)
        return true
    }

    inline fun <reified T> loadSolution(file: String, fallback: T): T {
        val path = "/assets/csb_dungeon/puzzles/$file"
        return try {
            val isr = PuzzleSolvers::class.java.getResourceAsStream(path)?.let {
                InputStreamReader(
                    it,
                    StandardCharsets.UTF_8
                )
            }
            if (isr != null) {
                val text = isr.readText()
                isr.close()
                gson.fromJson(text, object : TypeToken<T>() {}.type) ?: fallback
            } else fallback
        } catch (e: Exception) {
            logger.error("Error loading $path", e)
            fallback
        }
    }
}
