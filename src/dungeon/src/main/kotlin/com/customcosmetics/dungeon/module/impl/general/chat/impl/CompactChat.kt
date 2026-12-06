package com.customcosmetics.dungeon.module.impl.general.chat.impl

import com.customcosmetics.dungeon.api.events.ChatEvent
import com.customcosmetics.dungeon.api.events.core.Priority
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.module.impl.general.chat.Chat
import com.customcosmetics.dungeon.module.settings.group.ToggleableGroup
import com.customcosmetics.dungeon.utils.ChatUtils
import com.customcosmetics.dungeon.utils.ChatUtils.add
import com.customcosmetics.dungeon.utils.ChatUtils.literal
import com.customcosmetics.dungeon.utils.Scheduler

object CompactChat : ToggleableGroup(
    Chat,
    "Compact chat",
    desc = "Compacts message duplicates."
) {
    private val compactTime by slider("Compact time", 60, 5, 120, desc = "Time until compact chat no longer compacts the same message.", unit = "s")

    val chatList = mutableMapOf<String, Pair<Int, Long>>()

    init {
        on<ChatEvent.Receive> (Priority.LOWEST) {
            if (id != 0) return@on // don't compact messages with ids

            val msg = this.message.trim()
            if (msg.isEmpty()) return@on

            if (msg.all { it == '-' || it == '=' || it == '▬' }) return@on

            val data = chatList[msg]
            val lastTime = data?.second
            val id = msg.hashCode()

            if (lastTime != null && System.currentTimeMillis() - lastTime < compactTime * 1000) {
                chatList[msg] = Pair(data.first + 1, System.currentTimeMillis())
                this.cancel()

                Scheduler.scheduleTask {
                    val count = chatList[msg]?.first ?: return@scheduleTask
                    val scrollBefore = com.customcosmetics.dungeon.compat.GameAccess.hud().chat.chatScrollbarPos // without this scroll resets every time message gets compacted. visual bug: scroll bar changes colour for a split second. I can't be asked fixing it
                    ChatUtils.removeLines(id, msg)
                    com.customcosmetics.dungeon.compat.GameAccess.hud().chat.add(text.copy().append(literal(" &7($count)")), id)
                    com.customcosmetics.dungeon.compat.GameAccess.hud().chat.chatScrollbarPos = scrollBefore
                }

                return@on
            }
            chatList[msg] = Pair(1, System.currentTimeMillis())
        }
    }
}
