package com.customcosmetics.dungeon.api.autoroutes

import com.customcosmetics.dungeon.api.vec.MutableVec3
import com.customcosmetics.dungeon.config.TypeNamed

abstract class RouteAwait : TypeNamed {

    abstract fun check(pos: MutableVec3, node: RouteNode): Boolean

    open fun reset() { }

    open fun onSecret() { }
}