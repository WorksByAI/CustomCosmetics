package com.customcosmetics.dungeon.utils

import com.customcosmetics.dungeon.DungeonClient

interface Shortcuts {
    val Shortcuts.mc get() = DungeonClient.mc
    val Shortcuts.player get() = com.customcosmetics.dungeon.utils.player
    val Shortcuts.level get() = com.customcosmetics.dungeon.utils.level
    val Shortcuts.connection get() = com.customcosmetics.dungeon.utils.connection
    val Shortcuts.gameMode get() = com.customcosmetics.dungeon.utils.gameMode
    val Shortcuts.inGame get() = com.customcosmetics.dungeon.utils.inGame
}