package com.customcosmetics.dungeon.utils.skyblock.player.interact

import net.minecraft.core.BlockPos
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket
import net.minecraft.world.InteractionHand
import com.customcosmetics.dungeon.utils.WorldUtils.startPrediction
import com.customcosmetics.dungeon.utils.gameMode
import com.customcosmetics.dungeon.utils.getHitResult

class BlockInteract(private val pos: BlockPos, private val force: Boolean) {
    fun execute() {
        val hitResult = pos.getHitResult(force) ?: return

        gameMode.startPrediction { sequence ->
            ServerboundUseItemOnPacket(
                InteractionHand.MAIN_HAND,
                hitResult,
                sequence
            )
        }
    }
}