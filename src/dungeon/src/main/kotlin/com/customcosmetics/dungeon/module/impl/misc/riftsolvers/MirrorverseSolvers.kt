package com.customcosmetics.dungeon.module.impl.misc.riftsolvers

import com.customcosmetics.dungeon.module.Module
import com.customcosmetics.dungeon.module.impl.misc.riftsolvers.impl.CraftRoom
import com.customcosmetics.dungeon.module.impl.misc.riftsolvers.impl.LavaMaze
import com.customcosmetics.dungeon.module.impl.misc.riftsolvers.impl.LavaParkour
import com.customcosmetics.dungeon.module.impl.misc.riftsolvers.impl.RedGreen
import com.customcosmetics.dungeon.module.impl.misc.riftsolvers.impl.TinyDancer
import com.customcosmetics.dungeon.module.impl.misc.riftsolvers.impl.Tubulator

@Suppress("unused_expression")
object MirrorverseSolvers : Module(
    "Mirrorverse Solvers",
    desc = "Automatically completes Mirrorverse puzzles: Lava Maze, Lava Parkour, Craft Room, Red Green, Tiny Dancer, and Tubulator.",
    subarea = "Mirrorverse"
) {
    override fun onDisable() {
        LavaParkour.onDisable()
    }

    init {
        LavaMaze
        LavaParkour
        CraftRoom
        RedGreen
        TinyDancer
        Tubulator
    }
}