package com.customcosmetics.dungeon.module.impl.dungeon.autoclear.executor

import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import net.minecraft.core.BlockPos
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket
import com.customcosmetics.dungeon.DungeonClient.mc
import com.customcosmetics.dungeon.DungeonClient.scope
import com.customcosmetics.dungeon.annotations.Init
import com.customcosmetics.dungeon.api.events.*
import com.customcosmetics.dungeon.api.events.core.EventListener
import com.customcosmetics.dungeon.api.events.core.on
import com.customcosmetics.dungeon.api.pathfinding.PathConfig
import com.customcosmetics.dungeon.api.pathfinding.impl.EtherwarpPathfinder
import com.customcosmetics.dungeon.api.vec.MutableVec3
import com.customcosmetics.dungeon.api.world.Direction
import com.customcosmetics.dungeon.module.impl.dungeon.autoclear.executor.nodes.ClearEtherNode
import com.customcosmetics.dungeon.module.impl.dungeon.autoclear.impl.AutoRoutes
import com.customcosmetics.dungeon.module.impl.dungeon.autoclear.toEther
import com.customcosmetics.dungeon.utils.ChatUtils.modMessage
import com.customcosmetics.dungeon.utils.player
import com.customcosmetics.dungeon.utils.skyblock.player.PlayerUtils.at
import com.customcosmetics.dungeon.utils.skyblock.player.PlayerUtils.useItem

@Init
object ClearExecutor : EventListener {
    private var nodes: MutableList<ClearNode>? = null

    private var syncDelay = 0
    private var compDelay = 0

    var active = false
        private set

    var owner: Any? = null
        private set

    val routing: Boolean
        get() = pathJob?.isActive == true || !nodes.isNullOrEmpty() || pendingInteract != null || active || pendingCompletion != null

    private var pathJob: Job? = null
    private var pendingInteract: Direction? = null
    private var pendingRouteLanding: MutableVec3? = null
    private var position: MutableVec3? = null
    private var activeNode: ClearNode? = null
    private var onComplete: (() -> Unit)? = null
    private var pendingCompletion: (() -> Unit)? = null

    init {
        on<PacketEvent.Received, ClientboundPlayerPositionPacket> {
            if (syncDelay == 1) syncDelay = 2
        }

        on<TickEvent.Server> {
            if (syncDelay < 2) return@on
            if (syncDelay++ > 9) {
                syncDelay = 0
                val callback = pendingCompletion
                if (callback != null) mc.submit {
                    if (pendingCompletion === callback) {
                        pendingCompletion = null
                        callback()
                    }
                }
            }
        }

        on<TickEvent.Start> {
            doInteract()
            updateDelays()

            if (!canNext()) return@on

            if (position == null) position = MutableVec3(player.position())

            handleQueue(position!!, nodes!!)
        }

        on<RenderEvent.World> {
            if (nodes.isNullOrEmpty()) return@on
            nodes!!.forEach { it.render(ctx) }
        }

        on<KeyEvent.Input> {
            if (!active) return@on
            val curr = activeNode is ClearEtherNode
            val next = nodes?.firstOrNull() is ClearEtherNode

            if (curr || next) input.shift = true
        }

        on<WorldEvent.Change> {
            cancel()
            compDelay = 0
        }
    }

    fun etherPath(
        to: BlockPos,
        config: PathConfig = PathConfig(),
        owner: Any? = null,
        onComplete: (() -> Unit)? = null,
        onUnavailable: ((String) -> Unit)? = null,
    ) {
        cancel()
        if (player.at(to)) {
            onComplete?.invoke()
            if (onUnavailable == null) modMessage("Already there")
            return
        }

        this.owner = owner
        pathJob = scope.launch {
            val p = EtherwarpPathfinder.findDungeonPath(
                from = player.position(),
                to = to,
                config = config,
            )

            ensureActive()
            mc.submit {
                if (!isActive) return@submit
                if (p == null) {
                    this@ClearExecutor.owner = null
                    onUnavailable?.invoke("No travel path found.")
                } else {
                    clearPath(p.map { it.toEther() }, owner, onComplete)
                }
            }.join()
        }
    }

    fun clearPath(path: List<ClearNode>, owner: Any? = null, onComplete: (() -> Unit)? = null) {
        this.owner = owner
        nodes = path.toMutableList()
        position = null
        pendingInteract = null
        pendingRouteLanding = null
        this.onComplete = onComplete
        pendingCompletion = null
    }

    fun queueInteract(yaw: Float, pitch: Float) {
        pendingInteract = Direction(yaw, pitch)
    }

    fun cancel() {
        pathJob?.cancel()
        pathJob = null
        nodes = null
        position = null
        pendingInteract = null
        pendingRouteLanding = null
        owner = null
        syncDelay = 0
        compDelay = 2
        active = false
        activeNode = null
        onComplete = null
        pendingCompletion = null
    }

    private fun handleQueue(playerPos: MutableVec3, clearNodes: MutableList<ClearNode>) {
        val node = clearNodes.filter { it.inside(playerPos) }.maxByOrNull { it.priority } ?: run {
            position = null
            return
        }

        active = true
        activeNode = node

        if (node.execute(playerPos)) {
            clearNodes.remove(node)

            if (clearNodes.isEmpty()) {
                if (node is ClearEtherNode) pendingRouteLanding = playerPos
                nodes = null
                position = null
                compDelay = 2
                pendingCompletion = onComplete
                onComplete = null
                syncDelay = 1
            }
        }
    }

    private fun doInteract() {
        pendingInteract?.let {
            pendingRouteLanding?.let(AutoRoutes::expectMapEtherwarp)
            pendingRouteLanding = null
            player.useItem(it.yaw, it.pitch)
            pendingInteract = null
        }
    }

    private fun updateDelays() {
        if (compDelay > 0 && --compDelay == 0) {
            active = false
            activeNode = null
        }
    }

    private fun canNext(): Boolean {
        if (syncDelay != 0) return false
        if (nodes.isNullOrEmpty()) return false

        if (compDelay == 0) active = false

        return true
    }
}
