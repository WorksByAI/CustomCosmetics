package com.customcosmetics.dungeon.api.autoroutes

import kotlinx.coroutines.launch
import net.minecraft.core.BlockPos
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket
import net.minecraft.world.phys.Vec3
import com.customcosmetics.dungeon.DungeonClient.mc
import com.customcosmetics.dungeon.api.autoroutes.RouteRegistry.nodeEntries
import com.customcosmetics.dungeon.api.autoroutes.RouteRegistry.nodeTypes
import com.customcosmetics.dungeon.api.autoroutes.awaits.RaycastAwait
import com.customcosmetics.dungeon.api.autoroutes.awaits.SecretAwait
import com.customcosmetics.dungeon.api.autoroutes.converters.LegacyConverter
import com.customcosmetics.dungeon.api.autoroutes.converters.RouteImport
import com.customcosmetics.dungeon.api.autoroutes.converters.RsaConverter
import com.customcosmetics.dungeon.api.autoroutes.nodes.BreakerNode
import com.customcosmetics.dungeon.api.commands.internal.BaseCommand
import com.customcosmetics.dungeon.api.commands.internal.GreedyString
import com.customcosmetics.dungeon.api.commands.internal.SubCommand
import com.customcosmetics.dungeon.api.commands.parsers.arg
import com.customcosmetics.dungeon.api.events.PacketEvent
import com.customcosmetics.dungeon.api.events.TickEvent
import com.customcosmetics.dungeon.api.events.WorldEvent
import com.customcosmetics.dungeon.api.events.DungeonEvent
import com.customcosmetics.dungeon.api.events.core.EventListener
import com.customcosmetics.dungeon.api.events.core.Subscription
import com.customcosmetics.dungeon.api.events.core.asyncScope
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.api.skyblock.dungeon.Dungeon.currentRoom
import com.customcosmetics.dungeon.api.skyblock.dungeon.Dungeon.inClear
import com.customcosmetics.dungeon.config.configPath
import com.customcosmetics.dungeon.config.typeName
import com.customcosmetics.dungeon.module.impl.dungeon.autoclear.impl.AutoRoutes
import com.customcosmetics.dungeon.module.impl.dungeon.autoclear.impl.AutoRoutes.breakerRing
import com.customcosmetics.dungeon.module.impl.dungeon.autoclear.impl.AutoRoutes.currentChain
import com.customcosmetics.dungeon.module.impl.dungeon.autoclear.impl.AutoRoutes.editMode
import com.customcosmetics.dungeon.module.impl.dungeon.autoclear.impl.AutoRoutes.routeNodes
import com.customcosmetics.dungeon.utils.*
import com.customcosmetics.dungeon.utils.ChatUtils.modMessage
import com.customcosmetics.dungeon.utils.skyblock.player.PlayerUtils.getEyeHeight
import java.io.File
import kotlin.math.floor

object AutoRoutesCommand : EventListener {
    private val ar = BaseCommand("route", "csbroute")
        .requires("&cEnable the module and be in a dungeon!") { AutoRoutes.active && inClear && currentRoom != null }

    private inline val room get() = currentRoom!!

    private val removedNodes = mutableListOf<List<RemovedNode>>()

    private var interactListener: Subscription<*>? = null
    private var tickListener: Subscription<*>? = null
    private var lastClickedBlock: BlockPos? = null

    init {
        on<WorldEvent.Change> { stopEditing() }
        on<DungeonEvent.Room.Enter> { stopEditing() }
    }

    fun register() {
        ar.sub("em") {
            editMode = !editMode
            modMessage("Edit mode ${if (editMode) "&aenabled" else "&cdisabled"}&r!")
            stopEditing()
        }.description("Toggles edit mode.")

        ar.sub("add") { type: String, args: GreedyString? ->
            val factory = nodeEntries.find { it.first.equals(type, true) }?.second
                ?: return@sub modMessage("&cUnknown type: $type. Options: $nodeTypes")

            var (x, y, z) = room.getRelativeCoords(player.position())
            x = floor(x) + 0.5
            z = floor(z) + 0.5

            val args = parseArgs(type, args)

            val chainName = args.chain ?: currentChain

            var routeChain: RouteChain? = null

            if (chainName != null) {
                val nodes = routeNodes[room.name]?.filter { it.chain?.name == chainName } ?: emptyList()

                val next = if (nodes.isEmpty()) 0 else nodes.maxOf { it.chain?.index ?: 0 } + 1
                val i = (args.index ?: next).coerceIn(0, next)
                routeChain = RouteChain(chainName, i)
            }

            val base = factory().apply {
                relative = Vec3(x, y, z)
                radius = args.radius
                height = args.height
                start = args.start
                unsneak = args.unsneak
                awaits = if (args.awaits.isEmpty()) null else args.awaits.toMutableList()
                chain = routeChain
            }

            val node = base.create(room) ?: return@sub modMessage("&cCould not create &e$type&c at this position.")

            routeChain?.let { shiftChain(room.name, it.name, it.index, 1) }

            val nodes = routeNodes.getOrPut(room.name) { mutableListOf() }
            nodes.add(node)

            modMessage("Added &e$type&r!")
            save()
        }.suggests("type", nodeTypes).suggestArgs()

        ar.sub("rm") { type: String? ->
            val nodes = routeNodes[room.name]

            if (nodes.isNullOrEmpty()) return@sub modMessage("&cNo nodes in this room!")

            val lower = type?.lowercase()
            if (type != null && lower != "last" && lower !in nodeTypes) {
                return@sub modMessage("&cUnknown type &e$type&c. Options: $nodeTypes")
            }

            if (lower == "last") {
                val removed = nodes.removeAt(nodes.size - 1)
                removed.chain?.let { shiftChain(room.name, it.name, it.index + 1, -1) }
                removedNodes.add(listOf(RemovedNode(room.name, removed)))
                modMessage("Removed last node &e${removed.typeName}&r!")
                save()
                return@sub
            }

            val toRm = nodes.filter {
                val intersects = player.boundingBox.inflate(5.0).intersects(it.aabb)
                val matches = type == null || it.typeName.equals(type, true)

                intersects && matches
            }.minByOrNull { it.pos.distanceToSqr(player.position()) } ?: return@sub modMessage("&cNo nodes around!")

            toRm.chain?.let { shiftChain(room.name, it.name, it.index + 1, -1) }

            nodes.remove(toRm)
            removedNodes.add(listOf(RemovedNode(room.name, toRm)))
            modMessage("Removed &e${toRm.typeName}&r!")
            save()
        }.suggests("type", listOf("last") + nodeTypes)

        ar.sub("restore") {
            val entries = removedNodes.removeLastOrNull() ?: return@sub modMessage("&cNo nodes to restore!")

            entries.sortedBy { it.node.chain?.index }.forEach { entry ->
                entry.node.chain?.let { shiftChain(entry.room, it.name, it.index, 1) }
            }
            entries.forEach { entry ->
                routeNodes.getOrPut(entry.room) { mutableListOf() }.add(entry.node)
            }
            save()
            modMessage("Restored &e${if (entries.size == 1) entries[0].node.typeName else "${entries.size} &rnodes"}&r!")
        }

        ar.sub("clear") {
            val nodes = routeNodes[room.name] ?: return@sub modMessage("${room.name}&c has no nodes!")
            if (nodes.isEmpty()) return@sub modMessage("${room.name} &chas no nodes to clear.")

            val toRm = nodes.toList()
            removedNodes.add(toRm.map { RemovedNode(room.name, it) })

            nodes.clear()
            save()
            modMessage("Cleared &e${toRm.size}&r rings in &e${room.name}! &7(Use /route restore to undo)")
        }.description("Clears all nodes in the current room.")

        ar.sub("edit") { type: String, args: GreedyString ->
            val node = routeNodes[room.name]?.firstOrNull { it.inside() && it.typeName.equals(type, true) }
                ?: return@sub modMessage("&cNo &e$type&c ring found!")
            editNode(node, args)
        }.description("Modifies arguments of ring you're standing in.").suggestArgs(true)
            .suggests("type") { routeNodes[room.name]?.filter { it.inside() }?.map { it.typeName } ?: emptyList<String>() }

        ar.sub("editdb") {
            if (breakerRing == null) {
                val ring = routeNodes[room.name]?.firstOrNull { it.inside() && it is BreakerNode }
                    ?: return@sub modMessage("&cYou need to stand in a &edungeon_breaker&c ring!")
                editDBRing(ring as BreakerNode)
            } else {
                stopEditing()
                modMessage("Breaker editor &cdisabled&r.")
            }
        }

        ar.sub("chain") { name: String? ->
            if (name != null) {
                currentChain = name
                modMessage("Active chain set to &e$name&r!")
            } else if (currentChain != null) {
                currentChain = null
                modMessage("Chaining &cdisabled&r.")
            } else {
                modMessage("Usage: /chain <name>")
            }
        }.description("Sets the chain for newly placed rings.")
            .suggests { routeNodes[room.name]?.mapNotNull { it.chain?.name }?.distinct() ?: emptyList<String>() }

        ar.sub("import") { name: GreedyString ->
            val filename = name.string.trim().removeSurrounding("\"")
            if (filename != File(filename).name || !filename.endsWith(".json", true))
                return@sub modMessage("&cEnter a route JSON file name.")
            val file = File(configPath, filename)
            if (!file.isFile) return@sub modMessage("&cPlace the route JSON file in config/customcosmetics/dungeon.")
            importRoutes(file) { RouteImport.read(file) }
        }.description("Imports a route JSON file from config/customcosmetics/dungeon.")

        ar.sub("convert") { from: String ->
            val name = when (from) {
                "legacy" -> "auto_routes.json"
                "rsa" -> "rsa.json"
                else -> return@sub modMessage("legacy or rsa only")
            }
            val file = File(configPath, name)
            if (!file.isFile) return@sub modMessage("&cPlace $name in config/customcosmetics/dungeon.")
            importRoutes(file) {
                if (from == "legacy") LegacyConverter.convert(file) else RsaConverter.convert(file)
            }
        }.description("Converts auto_routes.json or rsa.json from config/customcosmetics/dungeon.")
            .suggests("from", "legacy", "rsa")

        ar.sub("reload") {
            stopEditing()
            routeNodes.reload()
            AutoRoutes.updateCache(room)
            modMessage("Reloaded")
        }

        ar.register()
    }

    private fun importRoutes(file: File, parse: () -> Map<String, List<RouteNode>>) {
        modMessage("Importing ${file.name}…")
        asyncScope.launch {
            try {
                val routes = parse()
                mc.execute {
                    if (!com.customcosmetics.dungeon.DungeonClient.allowed) return@execute
                    routeNodes.putAll(routes.mapValues { (roomName, nodes) ->
                        (routeNodes[roomName].orEmpty() + nodes).toMutableList()
                    })
                    AutoRoutes.updateCache(currentRoom)
                    modMessage("Imported ${routes.values.sumOf { it.size }} route nodes.")
                }
            } catch (e: Exception) {
                com.customcosmetics.dungeon.DungeonClient.logger.error("Could not import routes from {}", file.name, e)
                mc.execute { modMessage("&cCould not import ${file.name}. Check latest.log.") }
            }
        }
    }

    fun stopEditing() {
        interactListener?.unregister()
        interactListener = null
        tickListener?.unregister()
        tickListener = null
        breakerRing = null
        lastClickedBlock = null
    }

    private fun editDBRing(ring: BreakerNode) {
        if (interactListener != null) stopEditing()
        breakerRing = ring

        modMessage("Breaker editor &aenabled&r.")

        interactListener = on<PacketEvent.Sent, ServerboundUseItemOnPacket> {
            val editing = breakerRing ?: return@on
            val pos = packet.hitResult.blockPos
            val adding = !player.isCrouching

            if (lastClickedBlock == pos) return@on
            lastClickedBlock = pos

            val relativePos = room.getRelativeCoords(pos)

            val minY = editing.relative.y + getEyeHeight(true)
            val maxY = minY + (editing.height ?: 0.1f)
            val yPos = relativePos.y.toDouble().coerceIn(minY, maxY)

            if (relativePos.distToCenterSqr(editing.relative.x, yPos, editing.relative.z) > 36.0)
                return@on modMessage("&cBlock is too far!")


            val blocks = editing.blocks.toMutableList()

            if (adding) {
                if (blocks.contains(relativePos)) return@on
                if (blocks.size >= 20)
                    return@on modMessage("&cMaximum of 20 blocks reached for this ring!")

                blocks.add(relativePos)
            } else if (!blocks.remove(relativePos)) return@on

            editing.blocks = blocks
            breakerRing = editing
            save()
        }

        tickListener = on<TickEvent.Start> {
            lastClickedBlock = null
        }
    }

    private fun editNode(node: RouteNode, input: GreedyString?) {
        val str = input?.string?.lowercase()?.trim() ?: ""
        val new = parseArgs(node.typeName, input, edit = true)

        val keys = str.split(Regex("\\s+")).map { it.substringBefore(":") }.toSet()
        if ("radius" in keys) node.radius = new.radius
        if ("height" in keys) node.height = new.height
        if ("start" in keys) node.start = new.start
        if ("unsneak" in keys) node.unsneak = new.unsneak
        if ("await" in keys) node.awaits = new.awaits.takeIf { it.isNotEmpty() }?.toMutableList()

        val newName = if ("chain" in keys) new.chain?.takeIf { it.isNotEmpty() } else node.chain?.name
        val index = "index" in keys
        val chain = "chain" in keys

        if (index || chain) {
            val old = node.chain

            node.chain = null
            old?.let { shiftChain(room.name, it.name, it.index + 1, -1) }

            if (newName != null) {
                val nodes = routeNodes[room.name]?.filter { it.chain?.name == newName } ?: emptyList()

                val next = if (nodes.isEmpty()) 0 else nodes.maxOf { it.chain?.index ?: 0 } + 1

                val i = // new chain then force index to 0 else use curr/new index
                    if (chain && !index && nodes.isEmpty()) 0
                    else (new.index ?: old?.index ?: next).coerceIn(0, next)

                shiftChain(room.name, newName, i, 1)
                node.chain = RouteChain(newName, i)
            } else {
                node.chain = null
            }
        }

        save()
        modMessage("Updated &e${node.typeName}&r!")
    }

    private fun parseArgs(type: String, input: GreedyString?, edit: Boolean = false): NodeArgs {
        val str = input?.string?.trim()
        if (str.isNullOrBlank()) return NodeArgs()
        val ether = type.equals("etherwarp", true)

        var radius: Float? = null
        var height: Float? = null
        var start: Boolean? = null
        var unsneak: Boolean? = null
        var chain: String? = null
        var index: Int? = null
        val awaits = mutableListOf<RouteAwait>()

        str.split(Regex("\\s+")).forEach { arg ->
            val parts = arg.split(":", limit = 2)
            val key = parts[0].lowercase()
            val value = parts.getOrNull(1) ?: ""

            when (key) {
                "radius" -> radius = value.toFloatOrNull()?.takeIf { it.isFinite() && it > 0 }
                "height" -> height = value.toFloatOrNull()?.takeIf { it.isFinite() && it > 0 }
                "start" -> start = value.isEmpty() || value.equals("true", true)
                "unsneak" -> unsneak = !ether && (value.isEmpty() || value.equals("true", true))
                "chain" -> chain = value
                "index" -> index = value.toIntOrNull()
                "await" -> {
                    when (value.lowercase()) {
                        "" if (edit && parts.size == 2) -> Unit
                        "raycast" if (ether) -> awaits.add(RaycastAwait())
                        else -> awaits.add(SecretAwait((value.toIntOrNull() ?: 1).coerceAtLeast(0)))
                    }
                }
            }
        }
        return NodeArgs(radius, height, start, unsneak, chain, index, awaits)
    }

    private fun SubCommand.suggestArgs(edit: Boolean = false) = suggestsCtx("args") { ctx ->
        val type = if (edit) {
            if (ctx.arg(1) in nodeTypes) ctx.arg(1) else "edit"
        } else ctx.arg(0)

        val input = ctx.input.removePrefix("/route add $type ")
        val args = input.split(" ")
        val currentArg = args.lastOrNull().orEmpty()

        val providers = mapOf(
            "radius" to { listOf("1", "0.5", "4") },
            "height" to { listOf("0.1", "1", "4.1") },
            "await" to {
                val a = listOf("2", "3", "4")
                if (type == "etherwarp") a + "raycast" else a
            },
            "chain" to { routeNodes[room.name]?.mapNotNull { it.chain?.name }?.distinct() ?: emptyList() },
            "index" to { listOf("0", "1", "2", "3") }
        )

        val flags = listOf("start")

        val parts = currentArg.split(":", limit = 2)

        if (parts.size == 2) {
            val (key, value) = parts
            val suggestions = providers[key]?.invoke() ?: emptyList()

            suggestions.filter { it.contains(value, ignoreCase = true) }.map { "$key:$it" }
        } else {
            val usedAgrs = args.dropLast(1).map { it.substringBefore(":") }
            val available = (providers.keys + flags)
            available.filter { it !in usedAgrs && it.startsWith(currentArg, ignoreCase = true) }
        }
    }

    private fun save() {
        breakerRing?.let { if (it !in routeNodes[room.name].orEmpty()) stopEditing() }
        AutoRoutes.updateCache(room)
        routeNodes.save()
    }

    private fun shiftChain(room: String, chain: String, from: Int, amount: Int) {
        routeNodes[room]?.forEach {
            val c = it.chain
            if (c != null && c.name == chain && c.index >= from) {
                c.index += amount
            }
        }
    }

    private data class RemovedNode(val room: String, val node: RouteNode)

    private data class NodeArgs(
        val radius: Float? = null,
        val height: Float? = null,
        val start: Boolean? = null,
        val unsneak: Boolean? = null,
        val chain: String? = null,
        val index: Int? = null,
        val awaits: List<RouteAwait> = emptyList()
    )
}
