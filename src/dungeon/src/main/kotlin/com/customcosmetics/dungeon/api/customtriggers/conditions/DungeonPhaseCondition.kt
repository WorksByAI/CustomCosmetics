package com.customcosmetics.dungeon.api.customtriggers.conditions

import com.customcosmetics.dungeon.api.abobaui.elements.ElementScope
import com.customcosmetics.dungeon.api.customtriggers.TriggerContext
import com.customcosmetics.dungeon.api.customtriggers.choiceField
import com.customcosmetics.dungeon.api.customtriggers.settingRow
import com.customcosmetics.dungeon.api.skyblock.dungeon.Floor7
import com.customcosmetics.dungeon.api.skyblock.dungeon.enums.Phase
import com.customcosmetics.dungeon.config.TypeName

@TypeName("dungeon_phase")
class DungeonPhaseCondition(var phase: Phase = Phase.P3) : TriggerCondition() {
    var mode: DungeonCheckMode = DungeonCheckMode.STATE

    override fun matches(ctx: TriggerContext) = when (mode) {
        DungeonCheckMode.STATE -> Floor7.inPhase(phase)
        DungeonCheckMode.POSITION -> Floor7.inPhaseAt(phase)
    }
    override fun displayString() = "${mode.label}: phase ${phase.name}"
    override fun invertedString() = "${mode.label}: not phase ${phase.name}"
    override fun ElementScope<*>.draw() = settingRow(
        { choiceField("Check", { mode }, DungeonCheckMode.entries, { it.label }) { mode = it } },
        { choiceField("Phase", { phase }, Phase.entries.filter { it != Phase.Unknown }) { phase = it } }
    )
}
