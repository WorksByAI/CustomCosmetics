package com.customcosmetics.dungeon.api.customtriggers.actions

import com.customcosmetics.dungeon.api.abobaui.constraints.impl.size.Copying
import com.customcosmetics.dungeon.api.abobaui.dsl.*
import com.customcosmetics.dungeon.api.abobaui.elements.impl.refreshableGroup
import com.customcosmetics.dungeon.api.abobaui.elements.ElementScope
import com.customcosmetics.dungeon.api.customtriggers.*
import com.customcosmetics.dungeon.config.TypeName
import com.customcosmetics.dungeon.api.skyblock.dungeon.enums.DungeonClass
import com.customcosmetics.dungeon.utils.skyblock.player.LeapManager
import com.customcosmetics.dungeon.utils.skyblock.player.container.CONTAINER_MENU
import com.customcosmetics.dungeon.utils.skyblock.player.container.IContainerSettings

@TypeName("leap")
class LeapAction(
    var name: String = "",
    var dungeonClass: DungeonClass = DungeonClass.Unknown,
    var blockInput: Boolean = false,
    var swapBack: Boolean = false,
) : TriggerAction {
    override fun validationError() =
        if (dungeonClass == DungeonClass.Unknown && name.isBlank()) "Enter a player name or select a class." else null

    override fun execute(ctx: TriggerContext) {
        val settings = object : IContainerSettings by CONTAINER_MENU {
            override val blockInput = this@LeapAction.blockInput
        }
        if (dungeonClass == DungeonClass.Unknown) {
            LeapManager.leap(ctx.expand(name).trim(), settings = settings, swapBack = swapBack)
        } else {
            LeapManager.leap(dungeonClass, settings = settings, swapBack = swapBack)
        }
    }

    override fun displayString() = "Leap to ${if (dungeonClass == DungeonClass.Unknown) name else dungeonClass.name}"

    override fun ElementScope<*>.draw() = column(size(w = Copying), gap = 8.px) {
        var selectedClass = dungeonClass.takeUnless { it == DungeonClass.Unknown } ?: DungeonClass.Mage
        refreshableGroup(size(w = Copying)) {
            val targetFields = element
            settingRow(
                {
                    choiceField("Target by", { dungeonClass != DungeonClass.Unknown }, listOf(false, true), { if (it) "Class" else "Name" }) { byClass ->
                        ui.unfocus()
                        dungeonClass = if (byClass) selectedClass else DungeonClass.Unknown
                        targetFields.refresh()
                    }
                },
                {
                    if (dungeonClass == DungeonClass.Unknown) {
                        textField("Player name", name) { name = it }
                    } else {
                        choiceField("Class", { dungeonClass }, DungeonClass.entries.filter { it != DungeonClass.Unknown }) {
                            dungeonClass = it
                            selectedClass = it
                        }
                    }
                },
                { toggleField("Block inputs", ::blockInput) },
                { toggleField("Swap back", ::swapBack) },
            )
        }
    }
}
