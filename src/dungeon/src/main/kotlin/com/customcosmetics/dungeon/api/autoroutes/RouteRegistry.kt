package com.customcosmetics.dungeon.api.autoroutes

import com.customcosmetics.dungeon.api.autoroutes.awaits.RaycastAwait
import com.customcosmetics.dungeon.api.autoroutes.awaits.SecretAwait
import com.customcosmetics.dungeon.api.autoroutes.nodes.BoomNode
import com.customcosmetics.dungeon.api.autoroutes.nodes.BreakerNode
import com.customcosmetics.dungeon.api.autoroutes.nodes.EtherwarpNode
import com.customcosmetics.dungeon.api.autoroutes.nodes.RotateNode
import com.customcosmetics.dungeon.api.autoroutes.nodes.UseItemNode
import com.customcosmetics.dungeon.config.TypeName
import kotlin.error
import kotlin.reflect.full.createInstance
import kotlin.reflect.full.findAnnotation

object RouteRegistry {
    val _nodeTypes = listOf(
        RotateNode::class,
        BoomNode::class,
        BreakerNode::class,
        UseItemNode::class,
        EtherwarpNode::class
    )

    val awaitTypes = listOf(
        SecretAwait::class,
        RaycastAwait::class
    )

    val nodeEntries by lazy { getNodeEntries() }
    val nodeTypes by lazy { nodeEntries.map { it.first } }

    @JvmName("getNodeEntries_")
    private fun getNodeEntries(): List<Pair<String, () -> RouteNode>> =
        _nodeTypes.map { kClass ->
            val name = kClass.findAnnotation<TypeName>()?.value ?: error("this should never happen")
            val instance = {
                runCatching {
                    kClass.createInstance()
                }.getOrNull() ?: error("no good. ensure all constructors have default params (x: Int = 0, etc)")
            }
            name to instance
        }
}
