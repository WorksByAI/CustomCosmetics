package com.customcosmetics.dungeon.api.customtriggers.conditions

import com.customcosmetics.dungeon.api.abobaui.dsl.*
import com.customcosmetics.dungeon.api.abobaui.elements.ElementScope
import com.customcosmetics.dungeon.api.customtriggers.*
import com.customcosmetics.dungeon.config.TypeName
import com.customcosmetics.dungeon.api.skyblock.location.Island
import com.customcosmetics.dungeon.api.skyblock.location.Location

@TypeName("location")
class LocationCondition(var island: Island = Island.Hub, var subarea: String = "") : TriggerCondition() {
    override fun matches(ctx: TriggerContext) = Location.currentArea == island &&
        (subarea.isBlank() || Location.subarea?.subareaName()?.equals(subarea.subareaName(), true) == true)
    override fun displayString() = "In ${island.displayName}${if (subarea.isBlank()) "" else ": $subarea"}"
    override fun invertedString() = "Not in ${island.displayName}${if (subarea.isBlank()) "" else ": $subarea"}"
    override fun ElementScope<*>.draw() = settingRow(
        { choiceField("Island", { island }, Island.entries, { it.displayName }) { island = it } },
        { textField("Subarea (optional)", subarea) { subarea = it } }
    )
}
