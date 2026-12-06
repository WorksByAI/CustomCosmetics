package com.customcosmetics.dungeon.api.autoroutes.awaits

import com.customcosmetics.dungeon.api.autoroutes.RouteAwait
import com.customcosmetics.dungeon.api.autoroutes.RouteNode
import com.customcosmetics.dungeon.api.vec.MutableVec3
import com.customcosmetics.dungeon.config.TypeName

@TypeName("secret")
class SecretAwait(var amount: Int = 1) : RouteAwait() {

    @Transient
    var current = 0

    override fun check(pos: MutableVec3, node: RouteNode): Boolean {
        return current >= amount
    }

    override fun reset() {
        current = 0
    }

    override fun onSecret() {
        current++
    }
}