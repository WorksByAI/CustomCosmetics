package com.customcosmetics.dungeon.api.commands

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DungeonTimerTest {
    private var now = 0L

    init {
        DungeonTimer.clock = { now }
    }

    @AfterEach
    fun reset() {
        DungeonTimer.cancel()
        DungeonTimer.clock = System::nanoTime
    }

    @Test
    fun `stop returns the time since start and ends the timer`() {
        DungeonTimer.start()
        now = 12_345_000_000
        assertEquals(12_345_000_000, DungeonTimer.stop())
        assertNull(DungeonTimer.stop())
    }

    @Test
    fun `start restarts a running timer`() {
        DungeonTimer.start()
        now = 5_000_000_000
        DungeonTimer.start()
        now = 7_000_000_000
        assertEquals(2_000_000_000L, DungeonTimer.elapsed())
        DungeonTimer.cancel()
        assertNull(DungeonTimer.elapsed())
    }
}
