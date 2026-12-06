package com.customcosmetics.dungeon.module.impl.dungeon.secrets.impl

import net.minecraft.core.BlockPos
import net.minecraft.world.entity.item.ItemEntity
import com.customcosmetics.dungeon.api.colour.Colour
import com.customcosmetics.dungeon.api.colour.withAlpha
import com.customcosmetics.dungeon.api.events.ChatEvent
import com.customcosmetics.dungeon.api.events.DungeonEvent
import com.customcosmetics.dungeon.api.events.RenderEvent
import com.customcosmetics.dungeon.api.events.WorldEvent
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.api.skyblock.dungeon.Dungeon.dungeonItemDrops
import com.customcosmetics.dungeon.api.skyblock.location.Island
import com.customcosmetics.dungeon.module.impl.dungeon.secrets.Secrets
import com.customcosmetics.dungeon.module.settings.Setting.Companion.json
import com.customcosmetics.dungeon.module.settings.UIComponent.Companion.childOf
import com.customcosmetics.dungeon.module.settings.group.ToggleableGroup
import com.customcosmetics.dungeon.utils.EntityUtils.interpolatedBox
import com.customcosmetics.dungeon.utils.Scheduler.scheduleTask
import com.customcosmetics.dungeon.utils.StringUtils.containsOneOf
import com.customcosmetics.dungeon.utils.aabb
import com.customcosmetics.dungeon.utils.render.drawFilledBox
import com.customcosmetics.dungeon.utils.render.drawWireFrameBox

// https://github.com/Noamm9/CatgirlAddons/blob/main/src/main/kotlin/catgirlroutes/module/impl/dungeons/Secrets.kt
object SecretHighlights : ToggleableGroup(
    Secrets,
    "Highlights",
    desc = "Highlights collected secrets.",
    area = Island.Dungeon
) {
    private val secretClicks by switch("Clicks", desc = "Highlights the secret on click.")
    private val outline by switch("Outline", desc = "Draws the outline.").childOf(::secretClicks)
    private val thickness by slider("Thickness", 3f, 1f, 6f).childOf(::outline)
    private val clickColour by colourPicker("Click colour", Colour.GREEN, allowAlpha = true).childOf(::secretClicks)
    private val lockedColour by colourPicker("Locked colour", Colour.RED, allowAlpha = true, desc = "Locked secret colour.").childOf(::secretClicks)
    private val secretChime by switch("Play sound", desc = "Plays a sound on secret click.").json("Secret chime").childOf(::secretClicks)
    private val clickSound = sound("Secret sound").childOf(::secretClicks) { secretChime }

    private val itemHighlight by switch("Item", desc = "Highlights secret items.")
    private val closeColour by colourPicker("Close colour", Colour.GREEN, allowAlpha = true, desc = "Highlight colour when the player is near the item.").childOf(::itemHighlight)
    private val farColour by colourPicker("Far colour", Colour.RED, allowAlpha = true, desc = "Highlight colour when the player is far from the item.").childOf(::itemHighlight)
    private val sizeOffset by slider("Size offset", 0.0, -1.0, 1.0, 0.05, desc = "Changes box size offset.").childOf(::itemHighlight)
    private val playSound by switch("Play sound", desc = "Plays a sound when the player is near the item.").childOf(::itemHighlight)
    private val itemSound = sound("Item sound").childOf(::playSound)

    private data class Secret(val blockPos: BlockPos, var isLocked: Boolean = false)

    private val clickedSecrets = mutableListOf<Secret>()
    private val itemEntities = mutableSetOf<ItemEntity>()

    override fun onDisable() {
        clickedSecrets.clear()
        itemEntities.clear()
    }

    init {
        on<DungeonEvent.Secret.Interact> {
            secretHighlight(blockPos)
            if (secretChime) clickSound.play(10)
        }

        on<DungeonEvent.Secret.Item> {
            if (secretChime) clickSound.play(10) // dropSound
        }

        on<DungeonEvent.Secret.Bat> {
            if (secretChime) clickSound.play(10) // dropSound?
        }

        on<ChatEvent.Packet> {
            if (secretClicks && unformatted == "That chest is locked!") {
                clickedSecrets.lastOrNull()?.isLocked = true
            }
        }

        on<RenderEvent.World> {
            clickedSecrets.forEach { (blockPos, locked) ->
                val colour = if (locked) lockedColour else clickColour
                val aabb = blockPos.aabb
                ctx.drawFilledBox(aabb, colour)
                if (outline && colour.alpha != 1.0f) ctx.drawWireFrameBox(aabb, colour.withAlpha(1.0f), thickness = thickness)
            }
            itemEntities.removeIf { item ->
                if (!item.isAlive) return@removeIf true
                var colour = farColour

                if (item.distanceTo(player) <= 3.5) {
                    if (playSound) itemSound.play(20)
                    colour = closeColour
                }
                ctx.drawFilledBox(item.interpolatedBox.inflate(sizeOffset), colour)
                false
            }
        }

        on<RenderEvent.Entity> {
            if (!itemHighlight) return@on
            val itemEntity = entity as? ItemEntity ?: return@on
            if (itemEntity.item.hoverName.string.containsOneOf(dungeonItemDrops, true)) {
                itemEntities.add(itemEntity)
                cancel()
            }
        }

        on<WorldEvent.Change> {
            clickedSecrets.clear()
            itemEntities.clear()
        }
    }

    private fun secretHighlight(blockPos: BlockPos) {
        if (!secretClicks || clickedSecrets.any { it.blockPos == blockPos }) return
        clickedSecrets.add(Secret(blockPos))
        scheduleTask(20) { clickedSecrets.removeFirstOrNull() }
    }
}
