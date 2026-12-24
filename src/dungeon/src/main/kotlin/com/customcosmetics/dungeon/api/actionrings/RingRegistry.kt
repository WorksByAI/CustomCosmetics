package com.customcosmetics.dungeon.api.actionrings

import com.customcosmetics.dungeon.api.actionrings.rings.AlignRing
import com.customcosmetics.dungeon.api.actionrings.rings.CommandRing
import com.customcosmetics.dungeon.api.actionrings.rings.EdgeJumpRing
import com.customcosmetics.dungeon.api.actionrings.rings.EtherwarpRing
import com.customcosmetics.dungeon.api.actionrings.rings.JumpRing
import com.customcosmetics.dungeon.api.actionrings.rings.RotateRing
import com.customcosmetics.dungeon.api.actionrings.rings.SneakRing
import com.customcosmetics.dungeon.api.actionrings.rings.StopRing
import com.customcosmetics.dungeon.api.actionrings.rings.SwapRing
import com.customcosmetics.dungeon.api.actionrings.rings.TimerRing
import com.customcosmetics.dungeon.api.actionrings.rings.UseItemRing
import com.customcosmetics.dungeon.api.actionrings.rings.WalkRing
import com.customcosmetics.dungeon.config.ConfigSystem
import com.customcosmetics.dungeon.config.TypeName
import kotlin.reflect.full.createInstance
import kotlin.reflect.full.findAnnotation

object RingRegistry {
    val ringClasses = listOf(
        WalkRing::class,
        JumpRing::class,
        EdgeJumpRing::class,
        StopRing::class,
        RotateRing::class,
        AlignRing::class,
        UseItemRing::class,
        CommandRing::class,
        SneakRing::class,
        SwapRing::class,
        EtherwarpRing::class,
        TimerRing::class,
    )

    val entries: List<Pair<String, () -> ActionRing>> by lazy {
        ringClasses.map { kClass ->
            val name = kClass.findAnnotation<TypeName>()?.value ?: error("${kClass.simpleName} needs @TypeName")
            name to { kClass.createInstance() }
        }
    }

    val types: List<String> by lazy { entries.map { it.first } }

    fun create(type: String): ActionRing? = entries.firstOrNull { it.first.equals(type, true) }?.second?.invoke()

    fun copy(ring: ActionRing): ActionRing =
        ConfigSystem.gson.fromJson(ConfigSystem.gson.toJson(ring, ActionRing::class.java), ActionRing::class.java)
}
