package com.customcosmetics.dungeon.api.events

import com.customcosmetics.dungeon.api.events.core.CancellableEvent
import com.customcosmetics.dungeon.api.events.core.Event
import com.customcosmetics.dungeon.api.input.MutableInput
import net.minecraft.world.entity.player.Input as ClientInput

abstract class KeyEvent {
    class Press(val key: Int, val scanCode: Int, val modifiers: Int) : CancellableEvent()
    class Release(val key: Int, val scanCode: Int, val modifiers: Int) : CancellableEvent()
    class Input(val clientInput: ClientInput, var input: MutableInput) : Event()
}