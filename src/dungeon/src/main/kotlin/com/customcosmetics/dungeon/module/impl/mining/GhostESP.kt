package com.customcosmetics.dungeon.module.impl.mining

import net.minecraft.world.entity.monster.Creeper
import com.customcosmetics.dungeon.api.colour.Colour
import com.customcosmetics.dungeon.api.colour.withAlpha
import com.customcosmetics.dungeon.api.events.RenderEvent
import com.customcosmetics.dungeon.api.events.EntityEvent
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.api.skyblock.location.Island
import com.customcosmetics.dungeon.module.Module
import com.customcosmetics.dungeon.utils.EntityUtils.getEntities
import com.customcosmetics.dungeon.utils.EntityUtils.interpolatedBox

object GhostESP : Module(
    "Ghost ESP",
    area = Island.DwarvenMines,
    subarea = "The Mist"
) {
    private val hideGhost by switch("Hide Ghost")

    private val highlight = highlight(
        colour = Colour.RGB(0, 200, 200),
        fillColour = Colour.RGB(0, 200, 200).withAlpha(0.5f),
    )

    init {
        on<EntityEvent.ForceGlow> {
            if (!hideGhost && entity is Creeper && isGhost(entity)) highlight.draw(this)
        }

        on<RenderEvent.Entity> {
            if (hideGhost && entity is Creeper && isGhost(entity)) cancel()
        }

        on<RenderEvent.World> {
            getEntities<Creeper>().filter(::isGhost).forEach { ghost ->
                highlight.draw(ctx, ghost.interpolatedBox)
            }
        }
    }

    @JvmStatic
    fun isGhost(creeper: Creeper): Boolean =
        creeper.y in 76.0..100.0 && creeper.isInvisible && creeper.isPowered && creeper.health != 20f
}
