package com.customcosmetics.dungeon.api.customtriggers.triggers

import com.customcosmetics.dungeon.api.abobaui.constraints.impl.size.Copying
import com.customcosmetics.dungeon.api.abobaui.dsl.*
import com.customcosmetics.dungeon.api.abobaui.elements.ElementScope
import com.customcosmetics.dungeon.api.customtriggers.TriggerContext
import com.customcosmetics.dungeon.api.customtriggers.optionalSliderField
import com.customcosmetics.dungeon.api.customtriggers.settingRow
import com.customcosmetics.dungeon.api.customtriggers.textField
import com.customcosmetics.dungeon.config.TypeName

@TypeName("sound_played")
class SoundTrigger(
    var soundName: String = "",
    var volume: Float? = null,
    var pitch: Float? = null
) : Trigger {
    override val eventKind get() = TriggerContext.Kind.SOUND

    override fun validationError(): String? = when {
        net.minecraft.resources.Identifier.tryParse(soundName) == null -> "Enter a valid sound ID."
        volume?.let { !it.isFinite() || it < 0f } == true -> "Volume must be non-negative."
        pitch?.let { !it.isFinite() || it < 0f } == true -> "Pitch must be non-negative."
        else -> null
    }

    override fun matches(ctx: TriggerContext): Boolean {
        if (ctx !is TriggerContext.Sound) return false

        if (ctx.name != net.minecraft.resources.Identifier.tryParse(soundName)?.toString()) return false
        if (volume != null && ctx.volume != volume) return false
        if (pitch != null && ctx.pitch != pitch) return false

        return true
    }

    override fun displayString() = buildString {
        append("Sound \"$soundName\"")

        val params = listOfNotNull(
            volume?.let { "volume = $it" },
            pitch?.let { "pitch = $it" }
        )

        if (params.isNotEmpty()) {
            append("(${params.joinToString(", ")})")
        }

        append(" played")
    }

    override fun ElementScope<*>.draw() = column(size(w = Copying), gap = 8.px) {
        textField("Sound ID", soundName) { soundName = it }
        settingRow(
            { optionalSliderField("Volume", ::volume, 10f) },
            { optionalSliderField("Pitch", ::pitch, 2f) }
        )
    }
}
