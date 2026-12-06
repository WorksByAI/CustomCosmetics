package com.customcosmetics.dungeon.config

import com.google.gson.*
import com.customcosmetics.features.gameplay.dungeonapi.DeviceConfig
import com.customcosmetics.dungeon.DungeonClient.logger
import com.customcosmetics.dungeon.api.events.GameEvent
import com.customcosmetics.dungeon.api.events.core.EventListener
import com.customcosmetics.dungeon.api.events.core.once
import com.customcosmetics.dungeon.module.ModuleManager
import com.customcosmetics.dungeon.module.impl.dungeon.autoclear.impl.InteractiveMap
import com.customcosmetics.dungeon.module.impl.floor7.Terminals
import com.customcosmetics.dungeon.module.settings.Saving
import java.io.File
import kotlin.math.roundToInt

/**
 * This class handles loading and saving Modules and their settings.
 *
 * @author Stivais
 */
object Config : EventListener {

    private val gson = GsonBuilder().setPrettyPrinting().create()
    private var loaded = false

    private val configFile = File(configPath, "settings.json").apply {
        try {
            parentFile?.mkdirs()
            createNewFile()
        } catch (e: Exception) {
            println("Error initializing module config\n${e.message}")
            logger.error("Error initializing module config", e)
        }
    }

    init {
        once<GameEvent.Unload> { save() }
    }

    fun load(source: String? = null) {
        loaded = false
        try {
            with(source ?: configFile.bufferedReader().use { it.readText() }) {
                val jsonElement = if (isBlank()) JsonArray() else JsonParser.parseString(this)
                val jsonArray = if (jsonElement.isJsonArray) jsonElement.asJsonArray else error("Expected module array")
                var migrateDevice = false
                if (source == null) {
                    try {
                        val device = DeviceConfig.read(configFile.toPath().parent.parent)
                        val legacy = DeviceConfig.takeDungeon(jsonArray)
                        for ((name, value) in legacy.entrySet()) if (!device.has(name)) device.add(name, value)
                        DeviceConfig.restoreDungeon(jsonArray, device)
                        migrateDevice = legacy.size() != 0
                    } catch (e: Exception) {
                        logger.error("Could not read Device settings", e)
                    }
                }
                migrateHollowsScanner(jsonArray)
                migrateMapAppearance(jsonArray)

                for (entry in jsonArray) {
                    val moduleObj = entry as? JsonObject ?: continue
                    val name = (moduleObj.get("name") as? JsonPrimitive)?.takeIf { it.isString }?.asString ?: continue
                    val module = if (name == DungeonOptions.name) DungeonOptions else ModuleManager.getModuleByName(name) ?: continue
                    val enabled = (moduleObj.get("enabled") as? JsonPrimitive)
                        ?.asString?.lowercase()?.toBooleanStrictOrNull() ?: module.enabled
                    if (enabled != module.enabled) module.toggle()
                    val settingsElement = moduleObj.get("settings") ?: continue
                    if (module === Terminals) migrateTerminalLeapDelay(settingsElement)

                    when {
                        settingsElement.isJsonArray -> {
                            for (j in settingsElement.asJsonArray) {
                                val settingObj = (j as? JsonObject)?.entrySet() ?: continue
                                val setting = module.getSettingByName(settingObj.firstOrNull()?.key) ?: continue
                                if (setting is Saving) setting.read(settingObj.first().value)
                            }
                        }

                        settingsElement.isJsonObject -> {
                            val settingObj = settingsElement.asJsonObject.entrySet()
                            for ((key, value) in settingObj) {
                                val setting = module.getSettingByName(key) ?: continue
                                if (setting is Saving) setting.read(value)
                            }
                        }
                    }
                }
                loaded = true
                if (migrateDevice) save()
            }
        } catch (e: Exception) {
            println("Error loading config.\n${e.message}")
            logger.error("Error initializing module config", e)
            if (source != null) throw e
        }
    }

    private fun migrateHollowsScanner(modules: JsonArray) {
        val old = modules.filterIsInstance<JsonObject>().firstOrNull {
            it.get("name")?.asString == "Crystal Hollows Scanner"
        } ?: return
        val map = modules.filterIsInstance<JsonObject>().firstOrNull {
            it.get("name")?.asString == "Crystal Hollows Map"
        } ?: JsonObject().also { it.addProperty("name", "Crystal Hollows Map"); modules.add(it) }
        fun settings(obj: JsonObject): JsonObject {
            val value = obj.get("settings")
            if (value is JsonObject) return value
            return JsonObject().also { result ->
                if (value is JsonArray) value.filterIsInstance<JsonObject>().forEach {
                    for ((key, item) in it.entrySet()) result.add(key, item)
                }
                obj.add("settings", result)
            }
        }
        val dest = settings(map)
        val enabled = old.get("enabled")?.asBoolean == true
        if (enabled) map.addProperty("enabled", true)
        for ((key, value) in settings(old).entrySet()) {
            if (key == "Key bind" || dest.has(key)) continue
            if (!enabled && (key == "Route scanner" || key == "Structure scanner")) dest.addProperty(key, false)
            else dest.add(key, value)
        }
        modules.remove(old)
    }

    private fun migrateMapAppearance(modules: JsonArray) {
        val legacy = modules.filterIsInstance<JsonObject>()
            .firstOrNull { (it.get("name") as? JsonPrimitive)?.asString == "Dungeon Map" } ?: return
        val settings = legacy.get("settings") as? JsonObject ?: return
        val hud = settings.get("Dungeon map") as? JsonObject ?: return
        for ((name, value) in hud.entrySet()) {
            (InteractiveMap.getSettingByName("Map appearance.$name") as? Saving)?.read(value)
        }
    }

    private fun migrateTerminalLeapDelay(settings: JsonElement) {
        val values = when {
            settings.isJsonObject -> settings.asJsonObject.asMap()
            settings.isJsonArray -> settings.asJsonArray.filterIsInstance<JsonObject>()
                .flatMap { it.entrySet() }.associate { it.key to it.value }
            else -> return
        }
        if ("Leap delay ticks" in values) return
        val enabled = values["Leap delay"] as? JsonPrimitive ?: return
        if (!enabled.isBoolean) return
        val seconds = (values["Leap delay time"] as? JsonPrimitive)
            ?.takeIf { it.isNumber }?.asDouble?.takeIf { it.isFinite() } ?: 0.5
        val ticks = if (enabled.asBoolean) (seconds * 20).coerceIn(0.0, 100.0).roundToInt() else 0
        (Terminals.getSettingByName("Leap delay ticks") as? Saving)?.read(JsonPrimitive(ticks))
    }

    private fun snapshotJson(): JsonArray = JsonArray().apply {
        for (module in ModuleManager.modules + DungeonOptions) {
            add(JsonObject().apply {
                add("name", JsonPrimitive(module.name))
                add("enabled", JsonPrimitive(module.enabled))
                add("settings", JsonObject().apply {
                    for (setting in module.settings) {
                        if (setting is Saving) add(setting.jsonName, setting.write())
                    }
                })
            })
        }
    }

    fun snapshot(): String = gson.toJson(snapshotJson())

    fun save() {
        if (!loaded) return
        try {
            val jsonArray = snapshotJson()
            val remaining = jsonArray.deepCopy()
            val config = try {
                DeviceConfig.merge(configFile.toPath().parent.parent, DeviceConfig.takeDungeon(remaining))
                remaining
            } catch (e: Exception) {
                logger.error("Could not save Device settings. Keeping device modules in the dungeon config.", e)
                jsonArray
            }
            writeConfigAtomically(configFile) { gson.toJson(config, it) }
        } catch (e: Exception) {
            println("Error saving config.\n${e.message}")
            logger.error("Error saving config.", e)
        }
    }
}
