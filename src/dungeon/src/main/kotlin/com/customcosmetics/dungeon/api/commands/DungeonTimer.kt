package com.customcosmetics.dungeon.api.commands

internal object DungeonTimer {
    internal var clock: () -> Long = System::nanoTime

    private var startedAt: Long? = null

    fun start() {
        startedAt = clock()
    }

    fun stop(): Long? = elapsed().also { cancel() }

    fun elapsed(): Long? = startedAt?.let { clock() - it }

    fun cancel() {
        startedAt = null
    }
}
