package com.customcosmetics.dungeon.module.impl.floor7.autoleap.impl

import com.customcosmetics.dungeon.api.skyblock.dungeon.enums.Phase
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeathSignalsTest {
    @Test fun maxorRequiresP1AndLessThanOnePercentOncePerRun() {
        val signals = DeathSignals()
        assertFalse(signals.maxor(Phase.P2, "Maxor", 0f))
        assertFalse(signals.maxor(Phase.P1, "Storm", 0f))
        assertFalse(signals.maxor(Phase.P1, "Maxor", 0.01f))
        assertTrue(signals.maxor(Phase.P1, "MAXOR", 0.009f))
        assertFalse(signals.maxor(Phase.P1, "Maxor", 0f))
        assertTrue(DeathSignals().maxor(Phase.P1, "Maxor", 0f))
    }

    @Test fun necronRequiresM7StunAndMatchingSoundInP4() {
        val signals = DeathSignals()
        signals.stun(false, Phase.P4)
        signals.stun(true, Phase.P3)
        assertFalse(signals.necron(Phase.P4, 15f, 1f))
        signals.stun(true, Phase.P4)
        assertFalse(signals.necron(Phase.P5, 15f, 1f))
        assertFalse(signals.necron(Phase.P4, 14f, 1f))
        assertFalse(signals.necron(Phase.P4, 15f, 0.5f))
        assertTrue(signals.necron(Phase.P4, 15f, 1f))
        signals.stun(true, Phase.P4)
        assertFalse(signals.necron(Phase.P4, 15f, 1f))
        assertFalse(DeathSignals().necron(Phase.P4, 15f, 1f))
    }
}
