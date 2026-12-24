package com.customcosmetics.dungeon.api.actionrings.rings

import com.customcosmetics.dungeon.api.actionrings.ActionRing
import com.customcosmetics.dungeon.api.actionrings.RingArgs
import com.customcosmetics.dungeon.api.actionrings.RingRunner
import com.customcosmetics.dungeon.api.colour.Colour
import com.customcosmetics.dungeon.config.TypeName

@TypeName("jump")
class JumpRing : ActionRing() {
    var wait = 10

    override val colour: Colour get() = Colour.RGB(235, 80, 235)
    override val priority: Int get() = 20

    override val args get() = listOf("wait")

    override fun applyOwnArg(arg: RingArgs.Arg): String? = when (arg.key) {
        "wait" -> ticksArg(arg, 1) { wait = it }
        else -> unknown(arg)
    }

    override fun ownArgValue(key: String): String? = when (key) {
        "wait" -> wait.toString()
        else -> null
    }

    override fun execute(runner: RingRunner): Boolean {
        runner.jump(wait)
        return true
    }
}
