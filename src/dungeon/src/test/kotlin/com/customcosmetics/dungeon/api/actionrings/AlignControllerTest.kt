package com.customcosmetics.dungeon.api.actionrings

import com.customcosmetics.dungeon.api.actionrings.align.AlignController
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals

class AlignControllerTest {
    @Test fun smallOffsetsUseTwoStepsWithoutOvershoot() {
        for (angle in -3..3) {
            val x = 0.02 * sin(angle.toDouble())
            val z = 0.02 * cos(angle.toDouble())
            val first = AlignController.heading(x, z, 0.03)
            val second = AlignController.heading(x + 0.03 * sin(first), z - 0.03 * cos(first), 0.03)
            assertEquals(x, -0.03 * (sin(first) + sin(second)), 1e-8)
            assertEquals(z, 0.03 * (cos(first) + cos(second)), 1e-8)
        }
    }
}
