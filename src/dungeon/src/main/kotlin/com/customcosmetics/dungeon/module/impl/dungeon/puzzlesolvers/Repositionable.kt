package com.customcosmetics.dungeon.module.impl.dungeon.puzzlesolvers

import net.minecraft.core.BlockPos
import com.customcosmetics.dungeon.DungeonClient.mc
import com.customcosmetics.dungeon.utils.Ticker
import com.customcosmetics.dungeon.utils.player
import com.customcosmetics.dungeon.utils.skyblock.item.TeleportUtils.getEtherwarpDirection
import com.customcosmetics.dungeon.utils.skyblock.player.MovementUtils.isMoving
import com.customcosmetics.dungeon.utils.skyblock.player.PlayerUtils.at
import com.customcosmetics.dungeon.utils.skyblock.player.PlayerUtils.useItem
import com.customcosmetics.dungeon.utils.skyblock.player.SwapManager
import com.customcosmetics.dungeon.utils.ticker

interface Repositionable {
    var repositionTicker: Ticker?

    fun reposition(
        spot: BlockPos,
        bow: Boolean = true,
        stand: Boolean = false,
        awaitStand: Boolean = false,
        arrived: (() -> Boolean)? = null
    ) {
        if (repositionTicker != null) return
        if (stand && player.isMoving) return

        val dir = getEtherwarpDirection(spot) ?: return

        repositionTicker = ticker {
            val r = SwapManager.swapById("ASPECT_OF_THE_VOID", "ASPECT_OF_THE_END").success
            if (!mc.options.keyShift.isDown) {
                action { mc.options.keyShift.isDown = true }
                delay(2)
            }

            if (awaitStand) await { !player.isMoving }

            action {
                if (!r) cancel()
                player.useItem(dir)
            }
            await { arrived?.invoke() ?: player.at(spot) }

            if (bow) {
                action { SwapManager.swapByLore("Shortbow: Instantly shoots!") }
            } else {
                action { mc.options.keyShift.isDown = false }
                delay(2)
            }
            repositionTicker = null
        }
    }
}
