package com.customcosmetics.dungeon.api.customtriggers.conditions

import com.customcosmetics.dungeon.api.abobaui.elements.ElementScope
import com.customcosmetics.dungeon.api.customtriggers.TriggerContext
import com.customcosmetics.dungeon.api.customtriggers.choiceField
import com.customcosmetics.dungeon.api.customtriggers.settingRow
import com.customcosmetics.dungeon.api.skyblock.dungeon.Floor7
import com.customcosmetics.dungeon.api.skyblock.dungeon.enums.Stage
import com.customcosmetics.dungeon.config.TypeName

@TypeName("dungeon_stage")
class DungeonStageCondition(var stage: Stage = Stage.S1) : TriggerCondition() {
    var mode: DungeonCheckMode = DungeonCheckMode.STATE

    override fun matches(ctx: TriggerContext) = when (mode) {
        DungeonCheckMode.STATE -> Floor7.inStage(stage)
        DungeonCheckMode.POSITION -> Floor7.getStageAt() == stage
    }
    override fun displayString() = "${mode.label}: stage ${stage.name}"
    override fun invertedString() = "${mode.label}: not stage ${stage.name}"
    override fun ElementScope<*>.draw() = settingRow(
        { choiceField("Check", { mode }, DungeonCheckMode.entries, { it.label }) { mode = it } },
        { choiceField("Stage", { stage }, Stage.entries.filter { it != Stage.Unknown }) { stage = it } }
    )
}
