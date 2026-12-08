package com.customcosmetics.dungeon.module.impl.dungeon.puzzlesolvers.impl

import net.minecraft.core.BlockPos
import net.minecraft.world.entity.decoration.ArmorStand
import net.minecraft.world.level.block.ButtonBlock
import net.minecraft.world.level.block.state.properties.AttachFace
import net.minecraft.world.phys.BlockHitResult
import com.customcosmetics.dungeon.api.colour.Colour
import com.customcosmetics.dungeon.api.colour.withAlpha
import com.customcosmetics.dungeon.api.events.*
import com.customcosmetics.dungeon.api.events.core.Event
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.api.skyblock.dungeon.Dungeon
import com.customcosmetics.dungeon.module.impl.dungeon.autoclear.executor.ClearExecutor
import com.customcosmetics.dungeon.module.impl.dungeon.puzzlesolvers.PuzzleSolvers
import com.customcosmetics.dungeon.module.settings.UIComponent.Companion.childOf
import com.customcosmetics.dungeon.module.settings.group.SettingGroup
import com.customcosmetics.dungeon.utils.EntityUtils.getEntities
import com.customcosmetics.dungeon.utils.StringUtils.startsWithOneOf
import com.customcosmetics.dungeon.utils.aabb
import com.customcosmetics.dungeon.utils.render.drawFilledBox
import com.customcosmetics.dungeon.utils.skyblock.player.interact.AuraManager
import com.customcosmetics.dungeon.utils.vec3

/**
 * modified OdinFabric (BSD 3-Clause)
 * copyright (c) 2025-2026 odtheking
 * original: https://github.com/odtheking/Odin/blob/main/src/main/kotlin/com/odtheking/odin/features/impl/dungeon/puzzlesolvers/QuizSolver.kt
 */
object QuizSolver : SettingGroup(PuzzleSolvers, "Quiz") {
    private val solver by switch("Solver", desc = "Solver for the trivia puzzle.")
    private val colour by colourPicker("Colour", Colour.MINECRAFT_GREEN.withAlpha(0.75f), true, desc = "Color for the quiz solver.").childOf(::solver)
    private val depth by switch("Depth", desc = "Depth check for the trivia puzzle.").childOf(::solver)
    private val auto by switch("Auto").asParent()
    private val triggerbot by switch("Triggerbot", desc = "Clicks the correct answer block or an attached button when you look at it.").asParent()
    private var answers: Map<String, List<String>> = PuzzleSolvers.loadSolution("quizAnswers.json", emptyMap())
    private var triviaAnswers: List<String>? = null

    private var lastClick = 0L

    private var triviaOptions = List(3) { TriviaAnswer(null, false) }

    init {

        on<ChatEvent.Packet> {
            if (!solver && !auto && !triggerbot) return@on
            handleMessage(unformatted.trim())
        }

        on<DungeonEvent.Room.Enter> {
            if (room?.name != "Quiz") return@on
            triviaOptions[0].pos = room.getRealCoords(BlockPos(20, 70, 6))
            triviaOptions[1].pos = room.getRealCoords(BlockPos(15, 70, 9))
            triviaOptions[2].pos = room.getRealCoords(BlockPos(10, 70, 6))
        }

        on<RenderEvent.World> {
            if (!solver || triviaAnswers == null) return@on
            triviaOptions.forEach { answer ->
                if (!answer.correct) return@forEach
                answer.pos?.below()?.let {
                    ctx.drawFilledBox(it.aabb, colour, depth = depth)
                }
            }
        }

        on<TickEvent.End> {
            if ((!auto && !triggerbot) || ClearExecutor.active || PuzzleSolvers.screenBlocksAuto) return@on
            if (System.currentTimeMillis() - lastClick < 500L) return@on
            if (getEntities<ArmorStand>(20.0) { it.name.string.contains("ⓒ") }.isEmpty()) return@on

            val answerPos = triviaOptions.firstOrNull { it.correct }?.pos ?: return@on
            if (!auto) {
                val hitPos = (mc.hitResult as? BlockHitResult)?.blockPos ?: return@on
                val answerBlock = answerPos.below()
                if (hitPos != answerPos && hitPos != answerBlock) {
                    val state = level.getBlockState(hitPos)
                    if (state.block !is ButtonBlock) return@on
                    val attachedTo = when (state.getValue(ButtonBlock.FACE)) {
                        AttachFace.FLOOR -> hitPos.below()
                        AttachFace.CEILING -> hitPos.above()
                        AttachFace.WALL -> hitPos.relative(state.getValue(ButtonBlock.FACING).opposite)
                    }
                    if (attachedTo != answerBlock && attachedTo != answerPos) return@on
                }
                if (PuzzleSolvers.triggerBlock(hitPos)) lastClick = System.currentTimeMillis()
                return@on
            }
            if (player.eyePosition.distanceToSqr(answerPos.vec3) > 36) return@on

            AuraManager.interactBlock(answerPos)
            lastClick = System.currentTimeMillis()
        }

        on<WorldEvent.Change> {
            reset()
        }
    }

    override fun shouldHandle(event: Event): Boolean {
        if (event is WorldEvent.Change) return true
        if (!super.shouldHandle(event)) return false

        if (event is DungeonEvent.Room.Enter) return true

        return Dungeon.currentRoom?.name == "Quiz"
    }

    private fun reset() {
        triviaOptions = List(3) { TriviaAnswer(null, false) }
        triviaAnswers = null
        lastClick = 0L
    }

    private fun handleMessage(msg: String) {
        if (msg.startsWith("[STATUE] Oruo the Omniscient: ") && msg.endsWith("correctly!")) {
            if (msg.contains("answered the final question")) reset()
            else if (msg.contains("answered Question #")) triviaOptions.forEach { it.correct = false }
            return
        }

        if (msg.startsWithOneOf("ⓐ", "ⓑ", "ⓒ", ignoreCase = true) && triviaAnswers?.any { msg.endsWith(it) } == true) {
            when (msg[0]) {
                'ⓐ' -> triviaOptions[0].correct = true
                'ⓑ' -> triviaOptions[1].correct = true
                'ⓒ' -> triviaOptions[2].correct = true
            }
        }

        triviaAnswers = when {
            msg == "What SkyBlock year is it?" -> listOf("Year ${(((System.currentTimeMillis() / 1000) - 1560276000) / 446400).toInt() + 1}")
            else -> answers.entries.find { msg.contains(it.key) }?.value ?: return
        }
    }

    private data class TriviaAnswer(var pos: BlockPos?, var correct: Boolean)
}