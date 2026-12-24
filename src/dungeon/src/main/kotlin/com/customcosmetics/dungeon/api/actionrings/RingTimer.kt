package com.customcosmetics.dungeon.api.actionrings

import com.customcosmetics.dungeon.utils.ChatUtils.modMessage
import com.customcosmetics.dungeon.utils.StringUtils.formatTime

/**
 * Shared by timer rings and `/csbdungeon timer`
 */
object RingTimer {
    internal var clock: () -> Long = System::nanoTime

    private var startedAt: Long? = null

    val running: Boolean get() = startedAt != null

    fun start() {
        startedAt = clock()
    }

    fun stop(): Long? = startedAt?.let { clock() - it }.also { startedAt = null }

    fun elapsed(): Long? = startedAt?.let { clock() - it }

    fun cancel() {
        startedAt = null
    }

    fun format(nanos: Long): String = formatTime(nanos / 1_000_000)

    fun stopAndPrint() {
        val elapsed = stop()
        if (elapsed == null) modMessage("&cThe timer is not running.")
        else modMessage("&aTimer: &f${format(elapsed)}")
    }
}
