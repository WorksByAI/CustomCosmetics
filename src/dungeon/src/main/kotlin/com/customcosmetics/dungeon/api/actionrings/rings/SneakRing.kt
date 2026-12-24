package com.customcosmetics.dungeon.api.actionrings.rings

import com.customcosmetics.dungeon.api.actionrings.ActionRing
import com.customcosmetics.dungeon.api.actionrings.RingArgs
import com.customcosmetics.dungeon.api.actionrings.RingRunner
import com.customcosmetics.dungeon.api.colour.Colour
import com.customcosmetics.dungeon.config.TypeName

/**
 * [ticks] 0 holds sneak until a stop ring
 */
@TypeName("sneak")
class SneakRing : ActionRing() {
    var ticks = 0
    var off = false

    override val colour: Colour get() = Colour.RGB(170, 90, 255)
    override val priority: Int get() = 70

    override val args get() = listOf(
        "ticks",
        "off",
    )

    override fun applyOwnArg(arg: RingArgs.Arg): String? = when (arg.key) {
        "ticks" -> ticksArg(arg, 0) { ticks = it }
        "off" -> flagArg(arg) { off = it }
        else -> unknown(arg)
    }

    override fun ownArgValue(key: String): String? = when (key) {
        "ticks" -> ticks.toString()
        "off" -> off.toString()
        else -> null
    }

    override fun execute(runner: RingRunner): Boolean {
        if (off) runner.unsneak() else runner.sneak(ticks)
        return true
    }

    override fun describe() = when {
        off -> "stop sneaking"
        ticks > 0 -> ticksText(ticks)
        else -> "until stopped"
    }
}
