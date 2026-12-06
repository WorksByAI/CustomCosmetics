package com.customcosmetics.dungeon.module.impl.dungeon.secrets

import com.customcosmetics.dungeon.api.skyblock.location.Island
import com.customcosmetics.dungeon.module.Module
import com.customcosmetics.dungeon.module.impl.dungeon.secrets.impl.*

@Suppress("UnusedExpression")
object Secrets : Module(
    "Secrets",
    Island.Dungeon,
    desc = "Highlights and automatically collects dungeon secrets."
) {
    init {
        SecretHighlights
        SecretAura
        SecretTriggerbot
        AutoCloseChest
        FullBlock
    }
}
