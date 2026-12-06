package com.customcosmetics.dungeon.api.autoroutes.nodes

import com.customcosmetics.dungeon.api.autoroutes.RouteNode
import com.customcosmetics.dungeon.api.colour.Colour
import com.customcosmetics.dungeon.api.skyblock.dungeon.odonscanning.tiles.OdonRoom
import com.customcosmetics.dungeon.api.vec.MutableVec3
import com.customcosmetics.dungeon.config.TypeName
import com.customcosmetics.dungeon.utils.skyblock.player.RotationUtils.pitch
import com.customcosmetics.dungeon.utils.skyblock.player.RotationUtils.rotate
import com.customcosmetics.dungeon.utils.skyblock.player.RotationUtils.yaw

@TypeName("rotate")
class RotateNode : RouteNode() {
    var yaw = 0f
    var pitch = 0f

    @Transient
    private var realYaw = 0f

    override val colour: Colour
        get() = Colour.YELLOW

    override fun update(room: OdonRoom) {
        super.update(room)
        realYaw = room.getRealYaw(yaw)
    }

    override fun execute(pos: MutableVec3): Boolean {
        player.rotate(realYaw, pitch)
        return true
    }

    override fun create(room: OdonRoom): RouteNode {
        yaw = room.getRelativeYaw(player.yaw)
        pitch = player.pitch
        return this
    }
}