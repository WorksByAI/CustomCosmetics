package com.customcosmetics.dungeon.api.customtriggers.actions

import com.customcosmetics.dungeon.api.abobaui.elements.ElementScope
import com.customcosmetics.dungeon.api.customtriggers.*
import com.customcosmetics.dungeon.config.TypeName
import com.customcosmetics.dungeon.utils.skyblock.player.container.CONTAINER_MENU
import com.customcosmetics.dungeon.utils.skyblock.player.container.IContainerSettings
import com.customcosmetics.dungeon.utils.skyblock.player.container.task.containerTask
import com.customcosmetics.dungeon.utils.skyblock.player.container.task.presets.equipWardrobe

@TypeName("wardrobe")
class WardrobeAction(
    var slot: Int = 1,
    var preventMove: Boolean = true,
    var blockInput: Boolean = false,
    var disableUnequip: Boolean = true,
) : TriggerAction, ContainerTaskAction {
    override fun validationError() = if (slot !in 1..9) "Wardrobe slot must be between 1 and 9." else null

    override fun execute(ctx: TriggerContext) {
        createTask(ctx).run()
    }

    override fun createTask(ctx: TriggerContext) =
        containerTask(
            name = "Wardrobe $slot",
            reportErrors = false,
            settings = object : IContainerSettings by CONTAINER_MENU {
                override val invWalk = !preventMove
                override val blockInput = this@WardrobeAction.blockInput
            },
        ) {
            equipWardrobe(slot, toggle = !disableUnequip)
        }

    override fun displayString() = "Equip wardrobe slot $slot"

    override fun ElementScope<*>.draw() = settingRow(
        { intSliderField("Slot", ::slot, 1, 9) },
        { toggleField("Block inputs", ::blockInput) },
        { toggleField("Prevent moving", ::preventMove) },
        { toggleField("Disable unequip", ::disableUnequip) },
    )
}
