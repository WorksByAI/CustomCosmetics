package com.customcosmetics.dungeon.api.customtriggers.conditions

import com.customcosmetics.dungeon.api.abobaui.constraints.impl.size.Copying
import com.customcosmetics.dungeon.api.abobaui.dsl.*
import com.customcosmetics.dungeon.api.abobaui.elements.ElementScope
import com.customcosmetics.dungeon.api.customtriggers.*
import com.customcosmetics.dungeon.config.TypeName
import com.customcosmetics.dungeon.api.skyblock.dungeon.Dungeon
import com.customcosmetics.dungeon.api.skyblock.dungeon.enums.DungeonClass

@TypeName("dungeon_class")
class DungeonClassCondition(var clazz: DungeonClass = DungeonClass.Mage) : TriggerCondition() {
    override fun matches(ctx: TriggerContext) = Dungeon.inDungeons && Dungeon.currentDungeonPlayer.clazz == clazz
    override fun displayString() = "Dungeon class: ${clazz.name}"
    override fun invertedString() = "Not playing ${clazz.name}"
    override fun ElementScope<*>.draw() = column(size(w = Copying)) {
        choiceField("Class", { clazz }, DungeonClass.entries) { clazz = it }
    }
}
