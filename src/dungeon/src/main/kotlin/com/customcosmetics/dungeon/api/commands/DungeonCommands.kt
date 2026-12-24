package com.customcosmetics.dungeon.api.commands

import com.customcosmetics.dungeon.api.commands.internal.BaseCommand

object DungeonCommands {
    val command = BaseCommand("csbdungeon") {}
    val devCommand = BaseCommand("csbdungeon-debug")

    fun init() {
        TimerCommands.addTo(command)
        command.requires("Open Cheating and confirm the warning first.") { com.customcosmetics.dungeon.DungeonClient.allowed }.register()
    }
}
