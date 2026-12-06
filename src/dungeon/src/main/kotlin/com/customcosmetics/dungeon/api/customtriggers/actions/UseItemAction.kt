package com.customcosmetics.dungeon.api.customtriggers.actions

import com.customcosmetics.dungeon.DungeonClient.mc
import com.customcosmetics.dungeon.api.abobaui.elements.ElementScope
import com.customcosmetics.dungeon.api.customtriggers.*
import com.customcosmetics.dungeon.config.TypeName
import com.customcosmetics.dungeon.utils.skyblock.player.PlayerUtils.interact

@TypeName("use_item")
class UseItemAction(var swing: Boolean = false) : TriggerAction {
    override fun execute(ctx: TriggerContext) {
        check(mc.player != null && mc.gameMode != null) { "Join a world to use an item" }
        interact(swing = swing)
    }

    override fun displayString() = "Use held item"

    override fun ElementScope<*>.draw() = toggleField("Swing hand", ::swing)
}
