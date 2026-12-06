package com.customcosmetics.dungeon.module.impl.misc.dojo.impl

import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.Vec3
import com.customcosmetics.dungeon.api.abobaui.dsl.ms
import com.customcosmetics.dungeon.api.animations.Animation
import com.customcosmetics.dungeon.api.events.BlockEvent
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.module.impl.misc.dojo.Dojo
import com.customcosmetics.dungeon.module.impl.misc.dojo.DojoType
import com.customcosmetics.dungeon.module.settings.group.ToggleableGroup
import com.customcosmetics.dungeon.utils.Scheduler.scheduleTask
import com.customcosmetics.dungeon.utils.addVec
import com.customcosmetics.dungeon.utils.getDirection
import com.customcosmetics.dungeon.utils.skyblock.player.MovementUtils.cancelMovementTask
import com.customcosmetics.dungeon.utils.skyblock.player.MovementUtils.fullStop
import com.customcosmetics.dungeon.utils.skyblock.player.MovementUtils.moveTo
import com.customcosmetics.dungeon.utils.skyblock.player.RotationUtils.rotateSmoothly
import com.customcosmetics.dungeon.utils.center

// parkour shit

// todo fix it randomly stopping
object Swiftness : ToggleableGroup(Dojo, "Swiftness", subarea = "dojo arena") { // kinda rng but good enough for 2-3k
    private val fullStop by switch("Full stop", desc = "Fully stops after walking.") // doesn't really change anything lowkey
    private val magicNumber by slider("Magic number", 0.3, 0.0, 0.5, 0.05, desc = "Adjust it and maybe it will suck less.")
    private val magicNumber2 by slider("Magic number 2", 9, 4, 9, 0.5, desc = "Adjust it and maybe it will suck less 2.") // todo maybe get rid of these and fucking improve moveto.
    private val speed by slider("Rotation speed", 150, 0, 300, 50, desc = "Lower = better but less legit looking idk", unit = "ms")
    private val style by selector("Style", Animation.Style.Linear, desc = "Rotation style")

    private val blocks = ArrayDeque<Vec3>()
    private var moving = false

    private val centre = BlockPos(-207, 99, -598)

    init {
        on<BlockEvent.Update> {
            if (updated.block != com.customcosmetics.dungeon.compat.GameAccess.colored("WOOL", "lime")) return@on

            if (pos == centre) return@on

            val target = pos.center.addVec(y = 0.5)

            if (blocks.contains(target)) return@on

            val wasEmpty = blocks.isEmpty()
            blocks.add(target)

            if (wasEmpty && !moving) {
                move()
            }
        }
    }

    override fun onDisable() {
        blocks.clear()
        moving = false
        cancelMovementTask()
    }

    private fun move() {
        if (blocks.isEmpty()) {
            moving = false
            return
        }

        if (!player.onGround()) {
            moving = true
            scheduleTask(1) { move() }
            return
        }

        moving = true

        val pos = blocks.removeFirst()
        val dir = pos.subtract(player.position()).normalize()
        val to = pos.add(dir.scale(magicNumber))

        if (player.blockPosition().center.distanceToSqr(pos) > magicNumber2) {
            player.rotateSmoothly(getDirection(pos).withPitch(90), speed.ms, style = style.selected)
        }

        player.moveTo(to) {
            if (fullStop) player.fullStop()
            move()
        }
    }

    override val running: Boolean
        get() = super.running && Dojo.dojoType == DojoType.SWIFTNESS
}
