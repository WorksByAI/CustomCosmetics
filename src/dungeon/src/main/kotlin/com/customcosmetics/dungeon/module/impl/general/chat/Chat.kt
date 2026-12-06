package com.customcosmetics.dungeon.module.impl.general.chat

import com.customcosmetics.dungeon.module.Module
import com.customcosmetics.dungeon.module.impl.general.chat.impl.*

@Suppress("unused_expression")
object Chat : Module(
    "Chat",
    desc = "Various chat related tweaks."
) {
    init {
        ChatBypass
        ChatPeek
        CompactChat
        CopyChat
        NoChatLimit
        KeepChatHistory
        NoAutoScroll
        AutoDialogue
        ChatReplacements
    }
}
