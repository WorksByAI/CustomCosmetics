package com.customcosmetics.dungeon.api.commands

import com.customcosmetics.dungeon.api.commands.internal.BaseCommand
import com.customcosmetics.dungeon.utils.ChatUtils.modMessage
import com.customcosmetics.dungeon.utils.StringUtils.formatTime

object TimerCommands {
    private fun format(nanos: Long) = formatTime(nanos / 1_000_000)

    fun addTo(command: BaseCommand) {
        val timer = command.sub("timer").description("Starts and stops the timer.")

        timer.sub("start") {
            DungeonTimer.start()
            modMessage("&7Timer started.")
        }.description("Starts the timer, or restarts it when it is running.")

        timer.sub("stop") {
            val elapsed = DungeonTimer.stop() ?: return@sub modMessage("&cThe timer is not running.")
            modMessage("&aTimer: &f${format(elapsed)}")
        }.description("Stops the timer and prints its time.")

        timer.sub("time") {
            val elapsed = DungeonTimer.elapsed() ?: return@sub modMessage("&7The timer is not running.")
            modMessage("&eTimer &f${format(elapsed)}")
        }.description("Shows the current time without stopping.")

        timer.sub("cancel") {
            DungeonTimer.cancel()
            modMessage("Timer cancelled.")
        }.description("Stops the timer without printing its time.")
    }
}
