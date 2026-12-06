package com.customcosmetics.dungeon.module.impl.dungeon.secrets.impl

import net.minecraft.core.BlockPos
import net.minecraft.world.InteractionHand
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import com.customcosmetics.dungeon.api.events.TickEvent
import com.customcosmetics.dungeon.api.events.WorldEvent
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.api.skyblock.dungeon.Dungeon
import com.customcosmetics.dungeon.api.skyblock.dungeon.Dungeon.inBoss
import com.customcosmetics.dungeon.api.skyblock.location.Island
import com.customcosmetics.dungeon.module.impl.dungeon.secrets.Secrets
import com.customcosmetics.dungeon.module.settings.UIComponent.Companion.childOf
import com.customcosmetics.dungeon.module.settings.group.ToggleableGroup
import com.customcosmetics.dungeon.utils.Ticker
import com.customcosmetics.dungeon.utils.equalsOneOf
import com.customcosmetics.dungeon.utils.skyblock.player.SwapManager
import com.customcosmetics.dungeon.utils.skyblock.player.SwapResult
import com.customcosmetics.dungeon.utils.ticker

// Kyleen
object SecretTriggerbot : ToggleableGroup(
    Secrets,
    "Triggerbot",
    desc = "Automatically collects secrets when looking at them.",
    area = Island.Dungeon
) {
    private val itemSwapping by switch("Item swapping", desc = "Swaps to the configured hotbar slot before clicking.")
    private val swapSlot by slider("Swap slot", 1, 1, 9, 1, desc = "Hotbar slot to swap to (1-9).").childOf(::itemSwapping)
    private val swapBack by switch("Swap back", desc = "Swaps back to original slot after clicking.").childOf(::itemSwapping)
    private val reactionDelay by slider("Interact delay", 0, 0, 5, 1, desc = "Ticks to wait before triggering.")

    private val clickedBlocks = HashSet<BlockPos>()

    override fun onDisable() {
        clickedBlocks.clear()
        tBotTicker = null
    }

    init {
        on<WorldEvent.Change> {
            clickedBlocks.clear()
        }

        on<TickEvent.End> {
            if (com.customcosmetics.dungeon.compat.GameAccess.screen() != null) return@on
            if (Dungeon.currentRoom?.name.equalsOneOf("Water Board", "Three Weirdos")) {
                tBotTicker = null
                return@on
            }

            tBotTicker?.let {
                if (it.tick()) tBotTicker = null
                return@on
            }

            val result = mc.hitResult
            if (result !is BlockHitResult || result.type != HitResult.Type.BLOCK) return@on

            val pos = result.blockPos
            val state = level.getBlockState(pos)
            val isTriggerable = if (inBoss) {
                Dungeon.isBossLever(pos, state)
            } else {
                Dungeon.isSecret(state, pos)
            }

            if (isTriggerable && !clickedBlocks.contains(pos)) {
                tBotTicker = triggerBotTicker(pos)
            }

        }
    }

    private var tBotTicker: Ticker? = null

    fun triggerBotTicker(pos: BlockPos) = ticker {
        val desiredSlot = swapSlot - 1
        val originalSlot = player.inventory.selectedSlot
        delay(reactionDelay)
        if (itemSwapping) {
            await {
                if (player.inventory.selectedSlot == desiredSlot) return@await true
                val result = SwapManager.swapToSlot(desiredSlot)
                result.equalsOneOf(SwapResult.ALREADY_SELECTED, SwapResult.SUCCESS)
            }
        }
        action {
            val result = mc.hitResult
            if (result is BlockHitResult && result.blockPos == pos) {
                gameMode.useItemOn(player, InteractionHand.MAIN_HAND, result)
                player.swing(InteractionHand.MAIN_HAND)
                clickedBlocks.add(pos)
            }
        }

        if (itemSwapping && swapBack) {
            await {
                if (originalSlot == -1 || originalSlot !in 0..8) return@await true
                if (player.inventory.selectedSlot == originalSlot) return@await true

                val result = SwapManager.swapToSlot(originalSlot)
                result.equalsOneOf(SwapResult.ALREADY_SELECTED, SwapResult.SUCCESS)
            }
        }
    }
}
