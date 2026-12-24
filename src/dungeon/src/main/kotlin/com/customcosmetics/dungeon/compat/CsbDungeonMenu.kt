package com.customcosmetics.dungeon.compat

import com.customcosmetics.features.hud.HudViewport

import com.customcosmetics.features.gameplay.dungeonapi.DungeonMenu
import com.customcosmetics.features.gameplay.dungeonapi.DungeonMenu.*
import java.util.function.BiConsumer
import java.util.function.Function
import java.util.function.Predicate
import net.minecraft.client.gui.screens.Screen
import com.customcosmetics.dungeon.DungeonClient
import com.customcosmetics.dungeon.api.colour.Colour
import com.customcosmetics.dungeon.api.colour.toHSB
import com.customcosmetics.dungeon.config.Config
import com.customcosmetics.dungeon.config.DungeonOptions
import com.customcosmetics.dungeon.module.ModuleManager
import com.customcosmetics.dungeon.module.impl.general.LoadoutKeybinds
import com.customcosmetics.dungeon.module.impl.general.PetKeybinds
import com.customcosmetics.dungeon.module.impl.general.SlotBinds
import com.customcosmetics.dungeon.module.impl.mining.CrystalHollowsMap
import com.customcosmetics.dungeon.module.impl.misc.AutoLasso
import com.customcosmetics.dungeon.module.impl.render.SlayerNametags
import com.customcosmetics.dungeon.module.settings.Saving
import com.customcosmetics.dungeon.module.settings.Setting
import com.customcosmetics.dungeon.module.settings.UIComponent
import com.customcosmetics.dungeon.module.settings.impl.*
import com.customcosmetics.dungeon.utils.ui.hud.HudManager
import com.customcosmetics.dungeon.utils.ui.hud.impl.TextHud
import kotlin.math.roundToInt

object CsbDungeonMenu : DungeonMenu {
    private var toggleNotifier: BiConsumer<String, Boolean>? = null
    private var editorFactory: Function<Screen,Screen>? = null
    private var editorPreview: Predicate<Screen>? = null
    private val entries by lazy {
        val options by lazy { controls(DungeonOptions.settings) }
        ModuleManager.modules.map { module ->
            val settings by lazy { controls(module.settings) }
            val category = when (module) {
                LoadoutKeybinds, PetKeybinds, SlotBinds, com.customcosmetics.dungeon.module.impl.general.ActionRings -> Category.GENERAL
                AutoLasso, CrystalHollowsMap -> Category.OTHER
                SlayerNametags -> Category.RENDER
                else -> Category.DUNGEON
            }
            Entry(module.name, module.desc, category, { module.enabled }, module::toggleByUser, { settings }) {
                reset(module.settings)
                module.resetModuleControls()
            }
        } + Entry("Dungeon Options", "", Category.DUNGEON, null, null, { options }) { reset(DungeonOptions.settings) }
    }

    override fun modules(): List<Entry> {
        DungeonClient.ensureDungeonModules()
        return entries
    }

    override fun setHudEditor(factory: Function<Screen,Screen>, preview: Predicate<Screen>) {
        editorFactory = factory
        editorPreview = preview
    }

    fun openHudEditor() {
        val screen = GameAccess.screen() ?: return
        val editor = editorFactory?.apply(screen) ?: return
        GameAccess.setScreen(editor)
    }

    fun previewsHuds(): Boolean = GameAccess.screen()?.let { editorPreview?.test(it) } == true

    override fun hudTargets(): List<PositionHud> {
        DungeonClient.ensureDungeonModules()
        return HudManager.huds.map { hud ->
            object : PositionHud {
                override fun name(): String = "${hud.module.name} · ${hud.name}"
                override fun scale(): Float = hud.scale.value
                private fun rawWidth(width: Int) = hud.element?.width?.takeIf { it > 0 } ?: minOf(100, width).toFloat()
                private fun rawHeight(height: Int) = hud.element?.height?.takeIf { it > 0 } ?: minOf(20, height).toFloat()

                override fun bounds(width: Int, height: Int): HudRectangle {
                    val rawWidth = rawWidth(width)
                    val rawHeight = rawHeight(height)
                    val w = (rawWidth * scale()).roundToInt().coerceAtLeast(1)
                    val h = (rawHeight * scale()).roundToInt().coerceAtLeast(1)
                    val anchor = (hud as? TextHud)?.anchorSetting?.selected
                    val x = (width * hud.x.value / 100f - rawWidth * (anchor?.x ?: 0f)).roundToInt()
                    val y = (height * hud.y.value / 100f - rawHeight * (anchor?.y ?: 0f)).roundToInt()
                    return HudRectangle(HudViewport.clamp(x, width, w), HudViewport.clamp(y, height, h), w, h)
                }

                override fun setScale(scale: Float) {
                    hud.scale.set(scale.toDouble())
                    hud.rebuild()
                }

                override fun reset() {
                    hud.x.reset()
                    hud.y.reset()
                    hud.scale.reset()
                }

                override fun move(x: Int, y: Int, width: Int, height: Int) {
                    val anchor = (hud as? TextHud)?.anchorSetting?.selected
                    hud.x.value = (x + rawWidth(width) * (anchor?.x ?: 0f)) * 100f / width
                    hud.y.value = (y + rawHeight(height) * (anchor?.y ?: 0f)) * 100f / height
                }
            }
        }
    }
    override fun hollowsHud(): HollowsHud {
        DungeonClient.ensureDungeonModules()
        return CrystalHollowsMap.hudEditorMap
    }
    override fun save() { Config.save(); HudManager.reinit() }
    override fun snapshotConfig(): String { DungeonClient.ensureDungeonModules(); return Config.snapshot() }
    override fun loadConfig(json: String) { Config.load(json); Config.save() }
    override fun deviceGateChanged() { ModuleManager.modules.forEach { it.syncDeviceGate() } }
    private fun reset(settings: List<Setting<*>>) {
        for (setting in settings) {
            if (setting is Saving && setting is UIComponent<*>) setting.editFromMenu(setting::reset)
        }
    }
    override fun setToggleNotifier(notifier: BiConsumer<String, Boolean>) { toggleNotifier = notifier }
    fun notifyToggle(name: String, enabled: Boolean): Boolean {
        val notifier = toggleNotifier ?: return false
        notifier.accept(name, enabled)
        return true
    }

    private fun controls(settings: List<Setting<*>>, changed: () -> Unit = {}): List<Control> = settings
        .filterIsInstance<UIComponent<*>>()
        .filter { component -> settings.none { it === component.parent } }
        .map { control(it, changed) }

    private fun control(setting: UIComponent<*>, changed: () -> Unit): Control {
        fun edit(action: () -> Unit) {
            setting.editFromMenu(action)
            changed()
        }
        fun row(name: String, input: Input) = Control(name, setting.description, { true }, input, emptyList())
        val children = setting.children.map { control(it, changed) }.toMutableList()
        val input: Input = when (setting) {
            is SwitchComponent -> Toggle({ setting.value }) { edit { setting.value = !setting.value } }
            is SliderComponent<*> -> Number({ setting.value.toDouble() }, setting.min.toDouble(), setting.max.toDouble(), setting.incrementD) {
                edit { setting.set(it) }
            }
            is RangeSliderComponent<*> -> {
                val min = setting.min.toDouble()
                val max = setting.max.toDouble()
                children += row("Min", Number({ setting.value.first.toDouble() }, min, max, setting.incrementD) {
                    edit { setting.set(it, setting.value.second) }
                })
                children += row("Max", Number({ setting.value.second.toDouble() }, min, max, setting.incrementD) {
                    edit { setting.set(setting.value.first, it) }
                })
                Group()
            }
            is SelectorComponent<*> -> Choice(setting.options.map(::optionName), { setting.index }) { edit { setting.index = it } }
            is SegmentedComponent<*> -> Choice(setting.options.map(::optionName), { setting.index }) { edit { setting.index = it } }
            is MultiSelectComponent<*> -> {
                children += setting.options.mapIndexed { i, option ->
                    row(optionName(option), Toggle({ setting.isSelected(i) }) { edit { setting.toggle(i) } })
                }
                Group()
            }
            is ColourPickerComponent -> Color({ setting.value.rgb }, { color ->
                edit { setting.value = Colour.RGB(color).toHSB() }
            }, setting.allowAlpha, { setting.rainbow }, { edit(setting::toggleRainbow) })
            is KeybindComponent -> Key(setting::getKeyName, setting::bindFromMenu) { setting.value.clear() }
            is TextInputComponent -> Text({ setting.value }, { text -> edit { setting.value = text } }, setting.length, setting.placeholder)
            is ButtonComponent -> Button { edit(setting.value) }
            is HudComponent<*> -> {
                val hud = setting.value
                children += controls(hud.settings, hud::rebuild)
                if (hud.toggleable) Toggle({ hud.enabled }) { hud.enabled = !hud.enabled } else Group()
            }
            else -> Group()
        }
        return Control(setting.name, setting.description, { setting.isLocallyVisible }, input, children)
    }

    private fun optionName(option: Any?): String = if (option is Enum<*>) {
        option.name.replace(Regex("(?<=[a-z])(?=[A-Z])"), " ")
    } else option.toString()
}
