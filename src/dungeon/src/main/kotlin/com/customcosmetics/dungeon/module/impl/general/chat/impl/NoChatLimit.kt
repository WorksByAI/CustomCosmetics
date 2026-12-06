package com.customcosmetics.dungeon.module.impl.general.chat.impl

import com.customcosmetics.dungeon.module.impl.general.chat.Chat
import com.customcosmetics.dungeon.module.settings.group.ToggleableGroup

object NoChatLimit : ToggleableGroup(
    Chat,
    "Infinite chat limit",
    desc = "Keeps all chat messages instead of trimming chat history at 100 messages."
) {
    @JvmStatic
    fun keepChat(): Boolean = running
}
