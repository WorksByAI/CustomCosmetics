package com.customcosmetics.dungeon.module.impl.render

import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import net.minecraft.world.phys.Vec3
import com.customcosmetics.dungeon.api.colour.Colour
import com.customcosmetics.dungeon.api.events.RenderEvent
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.api.skyblock.dungeon.Dungeon.dungeonTeammatesNoSelf
import com.customcosmetics.dungeon.api.skyblock.dungeon.Dungeon.inDungeons
import com.customcosmetics.dungeon.module.Module
import com.customcosmetics.dungeon.module.settings.Setting.Companion.json
import com.customcosmetics.dungeon.module.settings.UIComponent.Companion.childOf
import com.customcosmetics.dungeon.utils.ChatUtils.literal
import com.customcosmetics.dungeon.utils.EntityUtils.colourFromDistance
import com.customcosmetics.dungeon.utils.EntityUtils.distanceToCamera
import com.customcosmetics.dungeon.utils.EntityUtils.playerEntitiesNoSelf
import com.customcosmetics.dungeon.utils.EntityUtils.renderPos
import com.customcosmetics.dungeon.utils.EntityUtils.renderX
import com.customcosmetics.dungeon.utils.EntityUtils.renderY
import com.customcosmetics.dungeon.utils.EntityUtils.renderZ
import com.customcosmetics.dungeon.utils.StringUtils.toFixed
import com.customcosmetics.dungeon.utils.render.drawText
import kotlin.math.sqrt

/**
 * TODO:
 *  - make this this less ugly or smth
 */

@Suppress("UNNECESSARY_SAFE_CALL")
object NameTags : Module(
    "Name Tags",
    desc = "Customisable nametags for entities."
) {
    private val customTag by switch("Custom nametag").json("Custom nametags toggle")
    private val dungeonsOnly by switch("Dungeons only").childOf(::customTag)
    private val simpleTag by switch("Simple tag").childOf(::customTag)
    private val customTagBgColour by colourPicker("Background colour", Colour.RGB(0, 0, 0, 0.33f), allowAlpha = true).json("Custom tag background colour").childOf(::customTag)
    private val customTagShadow by switch("Shadow").json("Custom tag shadow").childOf(::customTag)
    private val heightOffset by slider("Height offset", 0.0, -2.2, 1.0, 0.1).childOf(::customTag)
    private val distanceText by switch("Distance").childOf(::customTag)
    private val customCol by switch("Custom colour").childOf(::distanceText)
    private val distanceColour by colourPicker("Colour", Colour.WHITE).json("Distance colour").childOf(::customCol)

    private val vanillaTagDropDown by text("Vanilla nametags")
    @JvmStatic val customBg by switch("Custom background").childOf(::vanillaTagDropDown)
    @JvmStatic val bgColour by colourPicker("Background colour", Colour.RGB(0, 0, 0, 0.33f), allowAlpha = true).childOf(::customBg)
    @JvmStatic val shadow by switch("Shadow").childOf(::vanillaTagDropDown)

    private val SIMPLE_TAG_REGEX = Regex("\\[\\d+]\\s+(\\S+)")

    init {
        on<RenderEvent.World> {
            if (!shouldCancelTag) return@on
            val pos = player.renderPos
            val inDungeon = inDungeons
            playerEntitiesNoSelf.forEach { entity ->
                val name = entity.displayName?.let { displayName ->
                    when {
                        inDungeon -> dungeonTeammatesNoSelf.firstOrNull { it.name == entity.name.string }
                            ?.let { literal("&${it.clazz.colourCode}${it.name}") }
                            ?: if (simpleTag) displayName.simple else displayName
                        simpleTag -> displayName.simple
                        else -> displayName
                    }
                } ?: return@forEach
                val renderX = entity.renderX
                val renderY = entity.renderY
                val renderZ = entity.renderZ
                val dist = pos.distanceToSqr(renderX, renderY, renderZ)
                if (distanceText) { // fixme
                    val distance = entity.distanceToCamera
                    (name as MutableComponent)
                        .append(
                            literal(" ${distance.toFixed(1)}")
                                .withColor((if (customCol) distanceColour else colourFromDistance(distance)).rgb)
                        )
                }
                val scale = (0.5 + sqrt(dist) / 10.0).toFloat()

                ctx.drawText(name, Vec3(renderX, renderY + (2.2 + heightOffset), renderZ), customTagBgColour, customTagShadow, scale, false)
            }
        }
    }

    private val Component.simple: Component // fixme
        get() = SIMPLE_TAG_REGEX.find(string)?.groupValues?.get(1)?.let { name -> // "[145] aboba ♲" "[67] aloba"
            literal(name)
                .withStyle { it.withColor(style.color) }
                .append(if (string.contains("♲")) literal(" &7♲") else Component.empty())
        } ?: this

    @JvmStatic
    val shouldCancelTag get() = this.enabled && customTag && (!dungeonsOnly || inDungeons)
}