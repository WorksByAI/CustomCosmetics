package com.customcosmetics.dungeon.module.impl.mining

import net.minecraft.sounds.SoundEvents
import com.customcosmetics.dungeon.api.events.ChatEvent
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.api.skyblock.location.Island
import com.customcosmetics.dungeon.module.Module
import com.customcosmetics.dungeon.utils.StringUtils.formattedString
import com.customcosmetics.dungeon.utils.skyblock.player.PlayerUtils

object AbilityAlert : Module(
    "Ability Alert",
    area = Island.Mining,
    desc = "Shows an alert when your mining ability is available again."
) {
    init {
        on<ChatEvent.Packet> {
            val formatted = text.formattedString
            if (!formatted.startsWith("§6") || !formatted.endsWith("§ais now available!")) return@on

            val ability = unformatted.removeSuffix(" is now available!")
            if (ability.isEmpty()) return@on

            PlayerUtils.setTitle(
                title = "§6${ability.uppercase()}!",
                playSound = true,
                sound = SoundEvents.EXPERIENCE_ORB_PICKUP,
                pitch = 0f,
                stayAlive = 50,
                fadeOut = 10,
            )
        }
    }
}
