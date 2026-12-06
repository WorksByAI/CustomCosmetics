package com.customcosmetics.dungeon.api.customtriggers.conditions

import com.customcosmetics.dungeon.api.abobaui.dsl.*
import com.customcosmetics.dungeon.api.abobaui.elements.ElementScope
import com.customcosmetics.dungeon.api.customtriggers.*
import com.customcosmetics.dungeon.config.TypeName
import com.customcosmetics.dungeon.DungeonClient.mc
import com.customcosmetics.dungeon.utils.skyblock.item.ItemUtils.cleanName
import com.customcosmetics.dungeon.utils.skyblock.item.ItemUtils.skyblockId

@TypeName("holding_item")
class HoldingItemCondition(
    var field: Field = Field.NAME,
    var matcher: TextMatcher = TextMatcher()
) : TriggerCondition() {
    enum class Field(val label: String) { NAME("Item name"), SKYBLOCK_ID("SkyBlock ID") }
    override fun validationError() = matcher.validationError()
    fun matchesItem(name: String, id: String) = matcher.matches(if (field == Field.NAME) name else id)
    override fun matches(ctx: TriggerContext): Boolean {
        val stack = mc.player?.mainHandItem ?: return false
        return !stack.isEmpty && matchesItem(stack.cleanName, stack.skyblockId.orEmpty())
    }
    override fun displayString() = "Holding ${matcher.pattern}"
    override fun invertedString() = "Not holding ${matcher.pattern}"
    override fun ElementScope<*>.draw() = settingRow(
        { choiceField("Compare", { field }, Field.entries, { it.label }) { field = it } },
        { choiceField("Match", { matcher.mode }, TextMatchMode.entries, { if (it == TextMatchMode.INCLUDES) "Contains" else it.label }) { matcher.mode = it } },
        { textField("Value", matcher.pattern) { matcher.pattern = it } },
    )
}
