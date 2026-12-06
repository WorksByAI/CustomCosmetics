package com.customcosmetics.dungeon.api.pathfinding.context

import net.minecraft.core.BlockPos
import com.customcosmetics.dungeon.api.pathfinding.TeleportPathNode
import com.customcosmetics.dungeon.api.pathfinding.util.Raycasts

open class TeleportContext(
    goal: BlockPos,
    val dist: Double,
    val hWeight: Double,
    val raycasts: Raycasts,
    timeout: Long
) : PathContext<TeleportPathNode>(goal, timeout)