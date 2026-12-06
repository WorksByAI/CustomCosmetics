package com.customcosmetics.dungeon.module.impl.dungeon.autoclear.executor

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext
import net.minecraft.world.phys.Vec3
import com.customcosmetics.dungeon.api.colour.Colour
import com.customcosmetics.dungeon.api.colour.withAlpha
import com.customcosmetics.dungeon.api.vec.MutableVec3
import com.customcosmetics.dungeon.api.world.RaycastResult
import com.customcosmetics.dungeon.module.impl.dungeon.autoclear.executor.nodes.ClearEtherNode
import com.customcosmetics.dungeon.utils.ChatUtils.modMessage
import com.customcosmetics.dungeon.utils.aabb
import com.customcosmetics.dungeon.utils.equalsOneOf
import com.customcosmetics.dungeon.utils.player
import com.customcosmetics.dungeon.utils.render.drawFilledBox
import com.customcosmetics.dungeon.utils.render.drawLine
import com.customcosmetics.dungeon.utils.skyblock.item.ItemUtils.skyblockId
import com.customcosmetics.dungeon.utils.skyblock.player.PlayerUtils.getEyeHeight
import com.customcosmetics.dungeon.utils.skyblock.player.SwapManager

abstract class ClearNode(
    val pos: Vec3,
    val yaw: Float,
    val pitch: Float,
    val colour: Colour,
    val points: List<Vec3>,
) {
    open val priority: Int = 0

    abstract fun execute(playerPos: MutableVec3): Boolean

    fun inside(playerPos: MutableVec3): Boolean {
        return playerPos.distanceToSqr(pos) <= 0.1
    }

    open fun render(ctx: LevelRenderContext) {
        val eye = getEyeHeight(this is ClearEtherNode).toDouble()
        ctx.drawFilledBox(pos.aabb(0.1).setMinY(pos.y + 0.1).setMaxY(pos.y + eye), colour = colour.withAlpha(100), depth = true)
        ctx.drawFilledBox(pos.aabb(0.5).setMaxY(pos.y + 0.1).setMinY(pos.y), colour = Colour.GREEN.withAlpha(100), depth = true)
        ctx.drawLine(points, colour = colour, depth = true)
    }

    fun cancel(): Boolean {
        ClearExecutor.cancel()
        return false
    }

    protected fun doTeleport(
        playerPos: MutableVec3,
        items: Array<String> = arrayOf("ASPECT_OF_THE_VOID"),
        sneak: Boolean = false,
        yOff: Double = 1.0,
        block: (Vec3) -> RaycastResult
    ): Boolean {
        if (player.lastSentInput.shift != sneak) return false

        if (!player.mainHandItem.skyblockId.equalsOneOf(*items)) {
            if (!SwapManager.swapById(*items).success) return cancel()
        }

        val from = Vec3(playerPos.x, playerPos.y + getEyeHeight(sneak), playerPos.z)
        val res = block(from)

        if (!res.succeeded || res.pos == null) {
            modMessage("""
                    &cInteractive Map: Etherwarp failed
                    &eFrom&7:&f $from
                    &eYaw&7:&r $yaw
                    &ePitch&7:&r $pitch
                    &eResult&7:&r $res
                """.trimIndent())
            return cancel()
        }

        ClearExecutor.queueInteract(yaw, pitch)

        playerPos.x = res.pos.x + 0.5
        playerPos.y = res.pos.y + yOff
        playerPos.z = res.pos.z + 0.5
        return true
    }

}
