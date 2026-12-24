package com.customcosmetics.dungeon.api.actionrings.align

import net.minecraft.client.player.LocalPlayer
import com.customcosmetics.dungeon.api.input.MutableInput
import com.customcosmetics.dungeon.api.world.Direction
import com.customcosmetics.dungeon.utils.skyblock.player.RotationUtils
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.hypot

/** CSB ground movement controller. Recalculate from measured velocity after every input. */
class AlignController(
    private val x: Double, private val z: Double, private val tolerance: Double,
    private var remaining: Int, private val silent: Boolean, private val look: Direction?
) {
    enum class Result { RUNNING, DONE, FAILED }
    val failReason = "target not reached in time"

    fun tick(player: LocalPlayer, input: MutableInput): Result {
        input.stop()
        input.jump = false
        input.sprint = false
        player.isSprinting = false
        if (--remaining < 0) return Result.FAILED
        if (!player.onGround()) return Result.RUNNING
        val velocity = player.deltaMovement
        val dx = x - player.x
        val dz = z - player.z
        if (hypot(dx, dz) <= tolerance && velocity.horizontalDistanceSqr() < 0.00001) {
            look?.let {
                player.yRot = it.yaw
                player.yHeadRot = it.yaw
                player.xRot = it.pitch
            }
            return Result.DONE
        }

        // A ground impulse decays geometrically. Aim for the residual after coasting.
        val drag = 0.91 * 0.6
        val ax = dx * (1 - drag) - velocity.x
        val az = dz * (1 - drag) - velocity.z
        val residual = hypot(ax, az)
        if (residual <= tolerance * (1 - drag)) return Result.RUNNING
        input.shift = residual < player.speed
        val step = player.speed * 0.98 * (if (input.shift) 0.3 else 1.0)
        val yaw = Math.toDegrees(heading(ax, az, step)).toFloat()
        if (silent) RotationUtils.serverDirection = Direction(yaw, player.xRot)
        else {
            player.yRot = yaw
            player.yHeadRot = yaw
        }
        input.forward = true
        return Result.RUNNING
    }

    companion object {
        // For a sub-step displacement use two oblique steps whose lateral components cancel.
        internal fun heading(ax: Double, az: Double, step: Double): Double {
            val distance = hypot(ax, az)
            val turn = if (distance < step * 0.95) acos(distance / (2 * step)) else 0.0
            return atan2(-ax, az) + turn
        }
    }
}
