package com.customcosmetics.dungeon.module.impl.misc.dojo.impl

import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.monster.zombie.Zombie
import net.minecraft.world.item.Items
import com.customcosmetics.dungeon.api.events.EntityEvent
import com.customcosmetics.dungeon.api.events.RenderEvent
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.module.impl.misc.dojo.Dojo
import com.customcosmetics.dungeon.module.impl.misc.dojo.DojoType
import com.customcosmetics.dungeon.module.settings.group.ToggleableGroup
import com.customcosmetics.dungeon.utils.EntityUtils.colourFromDistance
import com.customcosmetics.dungeon.utils.EntityUtils.getEntities
import com.customcosmetics.dungeon.utils.EntityUtils.helmet
import com.customcosmetics.dungeon.utils.EntityUtils.interpolatedBox
import com.customcosmetics.dungeon.utils.equalsOneOf
import com.customcosmetics.dungeon.utils.skyblock.player.SwapManager

// sword shit
object Discipline : ToggleableGroup(Dojo, "Discipline", subarea = "dojo arena") { // maybe add timers when mobs will despawn..

    private val highlight by switch("Highlight correct", /*desc = "Highlights mobs based on held weapon."*/)
    private val style = highlight(glow = false).childOf(::highlight)
    private val tracer = tracer(customColour = true, distance = null).childOf(::highlight) // kinda useless

    private val block by switch("Block wrong", desc = "Blocks attacks on wrong mobs.")
    private val swap by switch("Auto swap", desc = "Automatically swaps to correct weapon.")

    private val stupid = mapOf(
        Items.WOODEN_SWORD to Items.LEATHER_HELMET,
        Items.IRON_SWORD to Items.IRON_HELMET,
        Items.GOLDEN_SWORD to Items.GOLDEN_HELMET,
        Items.DIAMOND_SWORD to Items.DIAMOND_HELMET
    )

    init {
        on<RenderEvent.World> {
            if (!highlight) return@on
            val held = player.mainHandItem.item
            getEntities<Zombie>(Dojo.centre, radius = 16.0) { it.helmet.item == stupid[held] }.forEach { // todo use entity spawn event
                style.draw(ctx, it.interpolatedBox)
                tracer.draw(ctx, it, it.colourFromDistance)
            }
        }

        on<EntityEvent.Attack> {
            if (entity !is LivingEntity || (!block && !swap)) return@on

            val held = player.mainHandItem.item
            val helmet = entity.helmet.item

            val sword = stupid.entries.find { it.value == helmet }?.key ?: return@on

            if (block && held.equalsOneOf(stupid.keys) && stupid[held] != helmet) {
                cancel()
            }

            if (swap && held != sword) {
                val slot = player.inventory.nonEquipmentItems.indexOfFirst { it.item == sword }
                SwapManager.swapToSlot(slot)
            }
        }
    }

    override val running: Boolean
        get() = super.running && Dojo.dojoType == DojoType.DISCIPLINE
}