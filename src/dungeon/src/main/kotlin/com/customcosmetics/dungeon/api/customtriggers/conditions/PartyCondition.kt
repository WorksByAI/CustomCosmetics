package com.customcosmetics.dungeon.api.customtriggers.conditions

import com.customcosmetics.dungeon.api.abobaui.elements.ElementScope
import com.customcosmetics.dungeon.api.customtriggers.*
import com.customcosmetics.dungeon.config.TypeName
import com.customcosmetics.dungeon.utils.skyblock.PartyUtils

@TypeName("party")
class PartyCondition(var state: State = State.IN_PARTY, var member: String = "") : TriggerCondition() {
    enum class State(val label: String) { IN_PARTY("In a party"), LEADER("Party leader"), HAS_MEMBER("Has member") }
    override fun validationError() = if (state == State.HAS_MEMBER && member.isBlank()) "Enter a party member." else null
    override fun matches(ctx: TriggerContext): Boolean = when (state) {
        State.IN_PARTY -> PartyUtils.isInParty
        State.LEADER -> PartyUtils.partyLeader == com.customcosmetics.dungeon.DungeonClient.mc.player?.gameProfile?.name
        State.HAS_MEMBER -> PartyUtils.members.any { it.equals(member.trim(), true) }
    }
    override fun displayString() = if (state == State.HAS_MEMBER) "Party has $member" else state.label
    override fun invertedString() = when (state) {
        State.IN_PARTY -> "Not in a party"
        State.LEADER -> "Not party leader"
        State.HAS_MEMBER -> "Party does not have $member"
    }
    override fun ElementScope<*>.draw() = settingRow(
        { choiceField("State", { state }, State.entries, { it.label }) { state = it } },
        { textField("Member", member) { member = it } }
    )
}
