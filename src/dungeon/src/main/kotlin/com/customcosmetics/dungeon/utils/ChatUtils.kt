package com.customcosmetics.dungeon.utils

import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.fabricmc.fabric.impl.command.client.ClientCommandInternals
import net.minecraft.client.gui.components.ChatComponent
import net.minecraft.client.multiplayer.chat.GuiMessage
import net.minecraft.client.multiplayer.chat.GuiMessageTag
import net.minecraft.network.chat.*
import net.minecraft.world.entity.player.ChatVisiblity
import com.customcosmetics.dungeon.DungeonClient.mc
import com.customcosmetics.dungeon.api.colour.Colour
import com.customcosmetics.dungeon.mixininterfaces.IChatComponent
import com.customcosmetics.dungeon.mixininterfaces.IGuiMessage
import com.customcosmetics.dungeon.utils.StringUtils.noControlCodes
import kotlin.math.floor

object ChatUtils {

    @Suppress("cast_never_succeeds")
    inline var GuiMessage.id: Int
        get() = (this as IGuiMessage).`csbDungeon$getId`()
        set(value) {
            (this as IGuiMessage).`csbDungeon$setId`(value)
        }

    fun ChatComponent.add(text: Component, id: Int) =
        (this as IChatComponent).`csbDungeon$add`(text, id)

    fun ChatComponent.toChatLineMX(x: Double): Double =
        x / scale - 4.0

    fun ChatComponent.toChatLineMY(y: Double): Double =
        (mc.window.guiScaledHeight - y - 40.0) / (scale * lineHeight)

    fun ChatComponent.getMessageLineIdx(chatLineX: Double, chatLineY: Double): Int = run {
        if (!isChatFocused || mc.options.chatVisibility().get() == ChatVisiblity.HIDDEN) return -1
        if (chatLineX < -4.0 || chatLineX > floor(width.toDouble() / scale)) return -1

        val lineCount = minOf(linesPerPage, trimmedMessages.size)
        if (chatLineY < 0.0 || chatLineY >= lineCount) return -1

        val idx = floor(chatLineY + chatScrollbarPos.toDouble()).toInt()
        idx.takeIf { it in trimmedMessages.indices } ?: -1
    }

    private val standardNotice by lazy {
        net.fabricmc.loader.api.FabricLoader.getInstance()
            .getEntrypoints("csb-dungeon-notice", com.customcosmetics.features.gameplay.dungeonapi.DungeonMenu.Notice::class.java).single()
    }

    fun literal(string: String): MutableComponent {
        return Component.literal(string.replace("&", "§"))
    }

    fun removeLines(id: Int, text: String): Boolean {
        return removeLines { it.id == id || it.content().string.noControlCodes == text }
    }

    fun removeLines(id: Int): Boolean {
        return removeLines { it.id == id }
    }

    fun removeLines(cb: (GuiMessage) -> Boolean): Boolean {
        var removedLine = false
        val messageList = com.customcosmetics.dungeon.compat.GameAccess.hud().chat.allMessages.listIterator()

        while (messageList.hasNext()) {
            val msg = messageList.next()
            if (!cb(msg)) continue

            messageList.remove()
            removedLine = true
        }

        if (removedLine) com.customcosmetics.dungeon.compat.GameAccess.hud().chat.refreshTrimmedMessages()

        return removedLine
    }

    fun editLines(id: Int, replaceWith: Component): Boolean {
        return editLines({ it.id == id }, replaceWith)
    }

    fun editLines(cb: (GuiMessage) -> Boolean, replaceWith: Component): Boolean {
        var editedLine = false
        val indicator =
            if (mc.hasSingleplayerServer()) GuiMessageTag.systemSinglePlayer()
            else GuiMessageTag.system()
        val messageList = com.customcosmetics.dungeon.compat.GameAccess.hud().chat.allMessages.listIterator()

        while (messageList.hasNext()) {
            val msg = messageList.next()
            if (!cb(msg)) continue

            editedLine = true
            messageList.remove()

            val line = GuiMessage(msg.addedTime(), replaceWith, null, msg.source(), indicator)
            line.id = msg.id
            messageList.add(line)
        }

        if (editedLine) com.customcosmetics.dungeon.compat.GameAccess.hud().chat.refreshTrimmedMessages()

        return editedLine
    }

    fun command(command: String, client: Boolean = false) {
        val cmd = command.removePrefix("/")
        if (!client) player.connection.sendCommand(cmd)
        else executeClientCommand(cmd)
    }

    fun commandAny(command: String) {
        if (!executeClientCommand(command)) command(command)
    }

    private fun executeClientCommand(command: String): Boolean {
        val source = mc.connection?.suggestionsProvider as? FabricClientCommandSource ?: return false
        //? if <26.2 {
        /*return ClientCommandInternals.executeCommand(command)
        *///?} else {
        return ClientCommandInternals.executeCommand(command, source, null)
        //?}
    }

    fun say(message: String) = connection.sendChat(message)

    fun button(text: String, command: String, hoverText: String? = null, action: ClickEvent.Action = ClickEvent.Action.RUN_COMMAND): MutableComponent {
        val literal = literal(text)

        val clickEvent = when (action) {
            ClickEvent.Action.RUN_COMMAND -> ClickEvent.RunCommand(command)
            ClickEvent.Action.SUGGEST_COMMAND -> ClickEvent.SuggestCommand(command)
            else -> null
        }

        clickEvent?.let {
            literal.style = Style.EMPTY.withClickEvent(it)
            hoverText?.let {
                literal.style = literal.style.withHoverEvent(HoverEvent.ShowText(literal(hoverText)))
            }
        }

        return literal
    }

    fun modMessage(message: Any?, id: Int? = null, prefix: Any? = null, chatStyle: Style? = null) {
        val body = if (message is Component) message.copy() else literal(message.toString())
        chatStyle?.let(body::setStyle)
        // An explicit prefix belongs to the user's chat replacement or custom trigger.
        val text = when (prefix) {
            null -> standardNotice.format(body)
            is Component -> Component.empty().append(prefix).append(" ").append(body)
            else -> if (prefix.toString().isEmpty()) body else literal("$prefix ").append(body)
        }

        mc.execute {
            id?.let { com.customcosmetics.dungeon.compat.GameAccess.hud().chat.add(text, it) } ?: com.customcosmetics.dungeon.compat.GameAccess.hud().chat.addClientSystemMessage(text)
        }
    }
}
