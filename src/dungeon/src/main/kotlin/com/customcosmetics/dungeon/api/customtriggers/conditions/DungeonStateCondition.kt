package com.customcosmetics.dungeon.api.customtriggers.conditions

import com.customcosmetics.dungeon.api.abobaui.elements.ElementScope
import com.customcosmetics.dungeon.api.customtriggers.TriggerContext
import com.customcosmetics.dungeon.api.customtriggers.choiceField
import com.customcosmetics.dungeon.api.skyblock.dungeon.Dungeon
import com.customcosmetics.dungeon.config.TypeName

@TypeName("dungeon_state")
class DungeonStateCondition(var state: State = State.IN_DUNGEON) : TriggerCondition() {
    enum class State(val label: String, val inverted: String) {
        IN_DUNGEON("In dungeon", "Not in a dungeon"),
        CLEAR("In clear", "Not in clear"),
        BOSS("In boss", "Not in boss"),
        TERMINAL("In terminal", "Not in a terminal"),
        DEAD("Player is dead", "Player is not dead"),
    }
    override fun matches(ctx: TriggerContext) = when (state) {
        State.IN_DUNGEON -> Dungeon.inDungeons
        State.CLEAR -> Dungeon.inClear
        State.BOSS -> Dungeon.inBoss
        State.TERMINAL -> Dungeon.inTerminal
        State.DEAD -> Dungeon.inDungeons && Dungeon.isDead
    }
    override fun displayString() = state.label
    override fun invertedString() = state.inverted
    override fun ElementScope<*>.draw() = choiceField("State", { state }, State.entries, { it.label }) { state = it }
}
