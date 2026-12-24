package com.customcosmetics.dungeon.api.actionrings.rings

import net.minecraft.client.player.LocalPlayer
import net.minecraft.world.phys.Vec3
import com.customcosmetics.dungeon.api.actionrings.ActionRing
import com.customcosmetics.dungeon.api.actionrings.RingArgs
import com.customcosmetics.dungeon.api.actionrings.RingRunner
import com.customcosmetics.dungeon.api.colour.Colour
import com.customcosmetics.dungeon.config.TypeName
import com.customcosmetics.dungeon.module.impl.general.ActionRings
import com.customcosmetics.dungeon.utils.getDirection
import com.customcosmetics.dungeon.utils.rayCastVec
import com.customcosmetics.dungeon.utils.skyblock.player.PlayerUtils.eyePosition
import com.customcosmetics.dungeon.utils.skyblock.player.PlayerUtils.useItem
import com.customcosmetics.dungeon.utils.skyblock.player.RotationUtils.rotate
import com.customcosmetics.dungeon.utils.skyblock.player.SwapManager
import com.customcosmetics.dungeon.utils.skyblock.player.SwapResult

@TypeName("etherwarp")
class EtherwarpRing : ActionRing() {
    var target: Vec3 = Vec3.ZERO

    /**
     * Also turns the camera when silent rotations are on
     */
    var look = false

    override val colour: Colour get() = Colour.RGB(70, 150, 255)
    override val priority: Int get() = 45

    override val args get() = listOf(
        "look",
    )

    override fun capture(player: LocalPlayer): String? {
        val hit = rayCastVec()
        if (!hit.succeeded) return "Look at the block to etherwarp to."
        target = hit.vec
        return null
    }

    override fun validate(): String? = if (target == Vec3.ZERO) "Look at the block to etherwarp to." else null

    override fun applyOwnArg(arg: RingArgs.Arg): String? = when (arg.key) {
        "look" -> flagArg(arg) { look = it }
        else -> unknown(arg)
    }

    override fun ownArgValue(key: String): String? = when (key) {
        "look" -> look.toString()
        else -> null
    }

    override fun execute(runner: RingRunner): Boolean {
        val swap = SwapManager.swapById(ITEM)
        if (swap == SwapResult.NOT_FOUND) return true
        if (!swap.already) return false
        // the server has to see the sneak before the click
        if (!player.lastSentInput.shift()) {
            runner.sneak(SNEAK_TICKS)
            return false
        }

        val direction = getDirection(player.eyePosition(true), target)
        if (look || !ActionRings.silent) player.rotate(direction)
        player.useItem(direction)
        return true
    }

    override fun describe() = "to ${target.x.toInt()}, ${target.y.toInt()}, ${target.z.toInt()}"

    private companion object {
        const val ITEM = "ASPECT_OF_THE_VOID"
        const val SNEAK_TICKS = 3
    }
}
