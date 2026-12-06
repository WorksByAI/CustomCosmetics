package com.customcosmetics.dungeon.module.impl.floor7

import net.minecraft.world.InteractionHand
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import com.customcosmetics.dungeon.api.events.TickEvent
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.api.skyblock.dungeon.Dungeon.isDead
import com.customcosmetics.dungeon.api.skyblock.dungeon.Floor7
import com.customcosmetics.dungeon.api.skyblock.dungeon.enums.Phase
import com.customcosmetics.dungeon.api.skyblock.location.Island
import com.customcosmetics.dungeon.api.skyblock.location.invoke
import com.customcosmetics.dungeon.module.Module
import com.customcosmetics.dungeon.utils.skyblock.player.SwapManager
import com.customcosmetics.dungeon.utils.skyblock.player.SwapResult

// Kyleen
object BarrierBoom : Module(
    "Barrier Boom",
    desc = "Automatically blows up Goldor fight gates.",
    area = Island.Dungeon(7, inBoss = true, phase = Phase.P3)
) {
    private var hasClickedBarrier = false

    init {
        on<TickEvent.Start> {
            val currentStage = Floor7.getStage()
            if (com.customcosmetics.dungeon.compat.GameAccess.screen() != null || isDead || currentStage.number !in 1..3 || currentStage.gate) return@on

            val result = mc.hitResult
            if (result is BlockHitResult && result.type == HitResult.Type.BLOCK) {
                val state = level.getBlockState(result.blockPos)

                if (state.block == Blocks.BARRIER && !hasClickedBarrier) {
                    val swap = SwapManager.swapById("INFINITE_SUPERBOOM_TNT", "SUPERBOOM_TNT")

                    if (swap == SwapResult.SUCCESS || swap == SwapResult.ALREADY_SELECTED) {
                        gameMode.startDestroyBlock(result.blockPos, result.direction)
                        player.swing(InteractionHand.MAIN_HAND)
                        hasClickedBarrier = true
                    }
                }
            } else {
                hasClickedBarrier = false
            }
        }
    }
}
