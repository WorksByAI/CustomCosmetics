package com.customcosmetics.dungeon.module.impl.dungeon

import com.customcosmetics.dungeon.api.events.ChatEvent
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.api.skyblock.dungeon.Dungeon.currentDungeonPlayer
import com.customcosmetics.dungeon.api.skyblock.dungeon.Dungeon.isDead
import com.customcosmetics.dungeon.api.skyblock.dungeon.enums.DungeonClass
import com.customcosmetics.dungeon.api.skyblock.location.Island
import com.customcosmetics.dungeon.api.skyblock.location.invoke
import com.customcosmetics.dungeon.module.Module

// Kyleen
object DungeonAbilities : Module(
    "Dungeon Abilities",
    desc = "Automatically uses abilities.",
    area = Island.Dungeon(inBoss = true)
) {
    private val ultTriggers = mapOf(
        "[BOSS] Goldor: You have done it, you destroyed the factory…" to setOf(DungeonClass.Healer),
        "⚠ Maxor is enraged! ⚠" to setOf(
            DungeonClass.Healer,
            DungeonClass.Tank
        ),
        "[BOSS] Sadan: My giants! Unleashed!" to setOf(
            DungeonClass.Healer,
            DungeonClass.Tank,
            DungeonClass.Archer,
            DungeonClass.Berserk,
            DungeonClass.Mage
        ),
        "[BOSS] Livid: I respect you for making it to here, but I'll be your undoing." to setOf(
            DungeonClass.Healer,
            DungeonClass.Tank
        ),
    )

    init {
        on<ChatEvent.Packet> {
            if (isDead) return@on

            val classes = ultTriggers[unformatted] ?: return@on
            val playerClass = currentDungeonPlayer.clazz

            if (playerClass !in classes) return@on

            player.drop(false)
        }
    }
}
