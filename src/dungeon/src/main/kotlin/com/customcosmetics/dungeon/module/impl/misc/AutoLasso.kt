package com.customcosmetics.dungeon.module.impl.misc

import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.decoration.ArmorStand
import com.customcosmetics.dungeon.api.events.TickEvent
import com.customcosmetics.dungeon.api.events.WorldEvent
import com.customcosmetics.dungeon.api.events.core.Event
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.api.skyblock.location.Island
import com.customcosmetics.dungeon.api.skyblock.location.Location.currentArea
import com.customcosmetics.dungeon.compat.GameAccess
import com.customcosmetics.dungeon.module.Module
import com.customcosmetics.dungeon.utils.EntityUtils.distanceTo
import com.customcosmetics.dungeon.utils.EntityUtils.getEntities
import com.customcosmetics.dungeon.utils.StringUtils.noControlCodes
import com.customcosmetics.dungeon.utils.addVec
import com.customcosmetics.dungeon.utils.skyblock.item.ItemUtils.skyblockId
import com.customcosmetics.dungeon.utils.skyblock.player.PlayerUtils.interact

object AutoLasso : Module(
    "Auto Lasso",
    area = Island.Skyblock,
    desc = "Automatically reels in your Hunting Lasso on the REEL prompt.",
) {
    private val lassoIds = setOf("ABYSMAL_LASSO", "VINERIP_LASSO", "ENTANGLER_LASSO", "EVERSTRETCH_LASSO")
    private var reeledTarget: Mob? = null

    init {
        on<TickEvent.End> {
            if (player.mainHandItem.skyblockId !in lassoIds) return@on

            val target = getEntities<Mob>()
                .filter { it.isAlive && it.leashHolder === player }
                .minByOrNull { it.distanceToSqr(player) }
                ?.takeIf(::hasReelPrompt)
            if (target === reeledTarget) return@on
            reeledTarget = null
            if (target == null) return@on
            if (GameAccess.screen() != null || player.isUsingItem || player.isSpectator) return@on

            interact()
            reeledTarget = target
        }

        on<WorldEvent.Change> { reeledTarget = null }
    }

    override fun shouldHandle(event: Event): Boolean {
        if (event is WorldEvent.Change) return true
        return super.shouldHandle(event) && !currentArea.isArea(
            Island.Rift,
            Island.Safari,
            Island.Dungeon,
            Island.JerryWorkshop,
            Island.BackwaterBayou,
            Island.LotusAtoll,
        )
    }

    override fun onDisable() {
        reeledTarget = null
    }

    private fun hasReelPrompt(target: Mob): Boolean = getEntities<ArmorStand>(
        target.position().addVec(y = 2.0),
        2.0,
    ) {
        it.customName?.string.noControlCodes == "REEL"
    }.any { stand ->
        val mobPosition = stand.position().addVec(y = -2.0)
        val distance = target.distanceTo(mobPosition)
        getEntities<Mob>(mobPosition, distance + 1.0) {
            it !== target && it.isAlive && it.leashHolder != null && it.distanceTo(mobPosition) <= distance
        }.isEmpty()
    }
}
