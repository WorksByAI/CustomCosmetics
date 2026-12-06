package com.customcosmetics.dungeon.api.customtriggers.conditions

import com.customcosmetics.dungeon.api.abobaui.elements.ElementScope
import com.customcosmetics.dungeon.api.customtriggers.TriggerContext
import com.customcosmetics.dungeon.api.customtriggers.choiceField
import com.customcosmetics.dungeon.api.skyblock.dungeon.Dungeon
import com.customcosmetics.dungeon.api.skyblock.dungeon.enums.Floor
import com.customcosmetics.dungeon.config.TypeName

@TypeName("dungeon_floor")
class DungeonFloorCondition(var floor: Floor = Floor.F7) : TriggerCondition() {
    override fun matches(ctx: TriggerContext) = Dungeon.inDungeons && Dungeon.floor == floor
    override fun displayString() = "Dungeon floor: ${floor.name}"
    override fun invertedString() = "Not on floor ${floor.name}"
    override fun ElementScope<*>.draw() = choiceField("Floor", { floor }, Floor.entries) { floor = it }
}
