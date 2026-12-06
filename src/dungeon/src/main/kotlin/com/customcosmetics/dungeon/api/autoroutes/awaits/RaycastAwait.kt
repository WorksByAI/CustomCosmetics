package com.customcosmetics.dungeon.api.autoroutes.awaits

import com.customcosmetics.dungeon.api.autoroutes.RouteAwait
import com.customcosmetics.dungeon.api.autoroutes.RouteNode
import com.customcosmetics.dungeon.api.autoroutes.nodes.EtherwarpNode
import com.customcosmetics.dungeon.api.vec.MutableVec3
import com.customcosmetics.dungeon.config.TypeName

@TypeName("raycast")
class RaycastAwait : RouteAwait() {
    override fun check(pos: MutableVec3, node: RouteNode): Boolean {
        if (node !is EtherwarpNode) return true
        val ether = node.raycast(pos)
        return ether.succeeded && ether.pos != null
    }
}