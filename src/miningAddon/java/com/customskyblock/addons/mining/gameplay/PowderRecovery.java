// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientUiAccess;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;

public final class PowderRecovery {
    private static final long NO_PROGRESS = TimeUnit.SECONDS.toNanos(15);
    private static final long WARP_DELAY = TimeUnit.SECONDS.toNanos(4);
    private static final long TRANSFER_TIMEOUT = TimeUnit.SECONDS.toNanos(25);
    private static final long WALK_TIMEOUT = TimeUnit.MINUTES.toNanos(2);
    private static final long DIRECT_WALK_TIMEOUT = TimeUnit.SECONDS.toNanos(45);
    private static final long LAVA_ESCAPE_TIMEOUT = TimeUnit.SECONDS.toNanos(5);
    private static final long BREAK_CONFIRM_TIMEOUT = TimeUnit.SECONDS.toNanos(4);
    private static final long TAB_UPDATE_DELAY = TimeUnit.MILLISECONDS.toNanos(500);
    private static final int NEW_SITE_DISTANCE = 12;

    private enum Phase { MINING, LEAVING, WAIT_HUB, WAIT_NUCLEUS, RETURNING, FAILED }

    private static final Map<BlockPos, Long> pendingBreaks = new HashMap<>();
    private static final Set<UUID> blockingPlayers = new HashSet<>();
    private static Phase phase = Phase.MINING;
    private static Connection session;
    private static ClientLevel progressLevel;
    private static long lastProgress;
    private static long phaseStarted;
    private static long nucleusSeenAt;
    private static long lavaSince;
    private static boolean respawnSent;
    private static boolean startupPending = true;
    private static BlockPos oldSite;
    private static PowderWalkRegion destination;
    private static BlockPos exitHint;
    private static boolean passedExit;
    private static boolean directWalk;

    private PowderRecovery() {}

    static void tick(Minecraft client, AddonConfig cfg) {
        ClientPacketListener listener = client.getConnection();
        if (!enabled(cfg) || session != null && (!session.isConnected()
            || listener != null && listener.getConnection() != session)) {
            reset();
        }
        if (!enabled(cfg)) {
            return;
        }
        if (!cfg.powderAvoidPlayers) {
            blockingPlayers.clear();
        }

        long now = System.nanoTime();
        LocalPlayer player = client.player;
        ClientLevel level = client.level;
        boolean connected = listener != null && listener.getConnection().isConnected();
        if (connected && player != null && player.isAlive() && !player.isSpectator()
            && escapingLava(player) && Region.isCrystalHollows(level)) {
            if (lavaSince == 0) {
                lavaSince = now;
            }
            lastProgress = now;
            pendingBreaks.clear();
            if (now - lavaSince >= LAVA_ESCAPE_TIMEOUT && ClientUiAccess.screen(client) == null) {
                if (phase == Phase.MINING) {
                    prepareTrip(player, cfg, player.blockPosition());
                }
                tell(player, "岩浆里无法脱困，正在传送到水晶核心。", "Could not escape lava. Warping to the Crystal Nucleus.");
                warpToNucleus(listener, now);
            }
            return;
        }
        lavaSince = 0;
        if (phase == Phase.MINING) {
            if (player == null || level == null || !connected) {
                lastProgress = now;
                pendingBreaks.clear();
                return;
            }
            PowderWalkRegion selected = selectedRegion(cfg);
            boolean inHollows = Region.isCrystalHollows(level);
            boolean atTarget = atMiningArea(level, player, selected);
            if (player.isDeadOrDying() && inHollows) {
                begin(player, cfg, now, true);
            } else if (startupPending || selected != PowderWalkRegion.ANY && inHollows && !atTarget) {
                if (!player.isAlive() || player.isSpectator() || ClientUiAccess.screen(client) != null || client.gui.overlay() != null
                    || !(inHollows || Region.hasSkyBlockSidebar(level) && Region.known())) {
                    return;
                }
                startupPending = false;
                session = listener.getConnection();
                if (!atTarget) {
                    enterMiningArea(player, cfg, now);
                }
            }
            if (phase == Phase.MINING) {
                checkMiningProgress(client, cfg, now);
            }
        }

        if (phase == Phase.MINING || phase == Phase.FAILED) {
            return;
        }
        long elapsed = now - phaseStarted;
        long timeout = phase == Phase.RETURNING ? (directWalk ? DIRECT_WALK_TIMEOUT : WALK_TIMEOUT) : TRANSFER_TIMEOUT;
        if (elapsed >= timeout) {
            switch (phase) {
                case LEAVING -> fail(player, "等待复活或回 Hub 超时。", "Timed out waiting to respawn or leave for Hub.");
                case WAIT_HUB -> fail(player, "未确认到达 Hub。", "Hub arrival was not confirmed.");
                case WAIT_NUCLEUS -> fail(player, "未确认到达水晶核心，请检查 /warp cn。", "Crystal Nucleus arrival was not confirmed. Check /warp cn.");
                case RETURNING -> {
                    if (directWalk && connected && player != null && player.isAlive()) {
                        if (ClientUiAccess.screen(client) == null) {
                            warpAfterDirectWalk(player, now);
                        }
                    } else {
                        fail(player, "未找到通往目标区域的新路线。", "Could not find a route to a new site in the target area.");
                    }
                }
                default -> { }
            }
            return;
        }
        if (player == null || level == null || !connected) {
            return;
        }

        switch (phase) {
            case LEAVING -> {
                if (player.isDeadOrDying()) {
                    if (!respawnSent) {
                        respawnSent = true;
                        player.respawn();
                    }
                } else if (ClientUiAccess.screen(client) == null || ClientUiAccess.screen(client) instanceof DeathScreen) {
                    enter(Phase.WAIT_HUB, now);
                    listener.sendCommand("hub");
                }
            }
            case WAIT_HUB -> {
                if (elapsed >= WARP_DELAY && ClientUiAccess.screen(client) == null && player.isAlive() && inHub(listener)) {
                    warpToNucleus(listener, now);
                }
            }
            case WAIT_NUCLEUS -> {
                if (player.isAlive() && player.onGround() && !player.isInLava()
                    && Region.inNucleus(level, player.getX(), player.getY(), player.getZ())) {
                    if (blockingPlayers.isEmpty()) {
                        startWalking(player, now);
                    } else if (nucleusSeenAt == 0) {
                        nucleusSeenAt = now;
                    } else if (now - nucleusSeenAt >= TAB_UPDATE_DELAY) {
                        if (lobbyContainsBlocker(listener, level)) {
                            switchLobbyAgain(player, now);
                        } else {
                            startWalking(player, now);
                        }
                    }
                } else {
                    nucleusSeenAt = 0;
                }
            }
            case RETURNING -> {
                if (!directWalk && player.onGround() && nearExit(player.blockPosition())) {
                    passedExit = true;
                }
                if (player.isDeadOrDying()) {
                    fail(player, "返程中死亡。", "Died on the way back.");
                } else if (lobbyContainsBlocker(listener, level)) {
                    switchLobbyAgain(player, now);
                } else if ((directWalk || passedExit || Region.reportedWalkRegion() == destination)
                    && player.onGround() && !nearOldSite(player.blockPosition())
                    && atMiningArea(level, player, destination) && ClientUiAccess.screen(client) == null) {
                    String area = destination.displayName();
                    enter(Phase.MINING, now);
                    progressLevel = level;
                    lastProgress = now;
                    blockingPlayers.clear();
                    tell(player, "已到达 " + area + "，恢复挖掘。", "Reached " + area + ". Mining resumed.");
                }
            }
            default -> { }
        }
    }

    static void observeMessage(Minecraft client, Component message) {
        AddonConfig cfg = AddonConfig.INSTANCE;
        LocalPlayer player = client.player;
        if (phase != Phase.MINING || !enabled(cfg) || player == null
            || !Region.isCrystalHollows(client.level)) {
            return;
        }
        String text = ChatFormatting.stripFormatting(message.getString()).strip();
        String name = player.getGameProfile().name();
        if (text.equals("You died!") || text.startsWith("☠ You ")
            || text.startsWith("☠ " + name + " ")) {
            begin(player, cfg, System.nanoTime(), true);
        }
    }

    static void observeBreak(LocalPlayer player, AddonConfig cfg, BlockPos pos) {
        if (enabled(cfg) && phase == Phase.MINING && Region.inCrystalHollows() && player.level() == progressLevel) {
            pendingBreaks.put(pos.immutable(), System.nanoTime());
        }
    }

    static boolean blocksMining() {
        return phase != Phase.MINING || startupPending && enabled(AddonConfig.INSTANCE);
    }

    static boolean blocksWalking() {
        return blocksMining() && phase != Phase.RETURNING;
    }

    static boolean returning() {
        return phase == Phase.RETURNING;
    }

    static boolean mayEscapeLava() {
        return phase == Phase.MINING || phase == Phase.RETURNING;
    }

    static boolean escapingLava(LocalPlayer player) {
        return mayEscapeLava() && (player.isInLava() || lavaSince != 0 && !player.onGround());
    }

    static void noReturnPath(LocalPlayer player) {
        if (returning() && directWalk) {
            warpAfterDirectWalk(player, System.nanoTime());
        } else if (returning()) {
            fail(player, "找不到可走的出口，请先走到通道附近。", "No walkable exit found. Move near the tunnel before retrying.");
        }
    }

    static boolean canLeaveForPlayer(AddonConfig cfg) {
        return enabled(cfg) && cfg.powderAvoidPlayers && !startupPending
            && (phase == Phase.MINING || phase == Phase.RETURNING);
    }

    static void leaveForPlayer(LocalPlayer player, AddonConfig cfg, UUID blocker) {
        if (phase == Phase.MINING) {
            prepareTrip(player, cfg, player.blockPosition());
        }
        blockingPlayers.add(blocker);
        respawnSent = false;
        enter(Phase.LEAVING, System.nanoTime());
        tell(player, "有玩家挡路，正在换大厅。", "A player is blocking the route. Switching lobbies.");
    }

    private static boolean lobbyContainsBlocker(ClientPacketListener listener, ClientLevel level) {
        return !blockingPlayers.isEmpty() && (listener.getListedOnlinePlayers().stream()
            .anyMatch(info -> blockingPlayers.contains(info.getProfile().id()))
            || level.players().stream().anyMatch(player -> !player.isRemoved() && blockingPlayers.contains(player.getUUID())));
    }

    private static void switchLobbyAgain(LocalPlayer player, long now) {
        respawnSent = false;
        enter(Phase.LEAVING, now);
        tell(player, "挡路的玩家还在这个大厅，继续换大厅。", "The blocking player is still in this lobby. Switching again.");
    }

    public static boolean keepsRunningOnFocusLoss(Minecraft client) {
        return enabled(AddonConfig.INSTANCE) && blocksMining() && phase != Phase.FAILED
            && ClientUiAccess.screen(client) == null;
    }

    static BlockPos exitHint() {
        if (!passedExit || directWalk) {
            return exitHint;
        }
        return exitHint.offset(exitHint.getX() < 513 ? -12 : 12, 0, exitHint.getZ() < 513 ? -12 : 12);
    }

    static boolean returnRouteGoal(BlockPos pos) {
        return directWalk || passedExit ? destination.allows(pos) && !nearOldSite(pos) : nearExit(pos);
    }

    private static boolean nearExit(BlockPos pos) {
        return Math.abs(pos.getY() - exitHint.getY()) <= 3
            && Math.abs(pos.getX() - exitHint.getX()) + Math.abs(pos.getZ() - exitHint.getZ()) <= 6;
    }

    private static boolean nearOldSite(BlockPos pos) {
        if (oldSite == null) {
            return false;
        }
        long dx = pos.getX() - oldSite.getX();
        long dz = pos.getZ() - oldSite.getZ();
        return dx * dx + dz * dz < NEW_SITE_DISTANCE * NEW_SITE_DISTANCE;
    }

    private static void checkMiningProgress(Minecraft client, AddonConfig cfg, long now) {
        if (client.level != progressLevel) {
            progressLevel = client.level;
            pendingBreaks.clear();
            lastProgress = now;
        }
        for (Iterator<Map.Entry<BlockPos, Long>> it = pendingBreaks.entrySet().iterator(); it.hasNext();) {
            Map.Entry<BlockPos, Long> entry = it.next();
            BlockPos pos = entry.getKey();
            if (now - entry.getValue() > BREAK_CONFIRM_TIMEOUT || !client.level.hasChunkAt(pos)) {
                it.remove();
            } else if (!PowderNuker.isTargetBlock(client.level.getBlockState(pos))) {
                it.remove();
                lastProgress = now;
            }
        }
        if (cfg.nukesPerTick <= 0 || PowderDrillFuel.blocksWork() || !PowderAutoWalk.canWalk(client)) {
            lastProgress = now;
        } else if (now - lastProgress >= NO_PROGRESS) {
            begin(client.player, cfg, now, false);
        }
    }

    private static boolean inHub(ClientPacketListener listener) {
        if (Region.inCrystalHollows()) {
            return false;
        }
        return Region.area().equalsIgnoreCase("Hub") || Region.area().equalsIgnoreCase("Village")
            || listener.getListedOnlinePlayers().stream().anyMatch(info -> {
                Component display = info.getTabListDisplayName();
                return display != null && ChatFormatting.stripFormatting(display.getString()).strip().equalsIgnoreCase("Area: Hub");
            });
    }

    private static boolean enabled(AddonConfig cfg) {
        return cfg != null && cfg.powderNuker && cfg.powderAutoWalk && cfg.powderAutoRecover;
    }

    private static void begin(LocalPlayer player, AddonConfig cfg, long now, boolean death) {
        prepareTrip(player, cfg, player.blockPosition());
        respawnSent = false;
        enter(Phase.LEAVING, now);
        if (death) {
            tell(player, "检测到死亡，开始重进。", "Death detected. Starting recovery.");
        } else {
            tell(player, "15 秒没有挖掉方块，开始重进。", "No blocks mined for 15 seconds. Starting recovery.");
        }
    }

    private static boolean atMiningArea(ClientLevel level, LocalPlayer player, PowderWalkRegion selected) {
        return Region.isInWalkRegion(level, selected, player.position())
            && !Region.inNucleus(level, player.getX(), player.getY(), player.getZ());
    }

    private static PowderWalkRegion selectedRegion(AddonConfig cfg) {
        return cfg.powderWalkRegion == null ? PowderWalkRegion.ANY : cfg.powderWalkRegion;
    }

    private static void enterMiningArea(LocalPlayer player, AddonConfig cfg, long now) {
        prepareTrip(player, cfg, null);
        if (player.level() instanceof ClientLevel level && Region.isCrystalHollows(level)) {
            if (Region.inNucleus(level, player.getX(), player.getY(), player.getZ())) {
                startWalking(player, now);
                return;
            }
            if (destination != PowderWalkRegion.ANY) {
                exitHint = Region.walkEntryHint(destination, player.blockPosition());
                passedExit = false;
                directWalk = true;
                enter(Phase.RETURNING, now);
                tell(player, "开始步行前往 " + destination.displayName(),
                    "Walking to " + destination.displayName() + " from the current area.");
                return;
            }
        }
        tell(player, "启动挖掘，正在传送到水晶核心。", "Starting mining. Warping to the Crystal Nucleus.");
        warpToNucleus(player.connection, now);
    }

    private static void prepareTrip(LocalPlayer player, AddonConfig cfg, BlockPos previousSite) {
        session = player.connection.getConnection();
        oldSite = previousSite;
        destination = selectedRegion(cfg);
        startupPending = false;
        pendingBreaks.clear();
    }

    private static void warpToNucleus(ClientPacketListener listener, long now) {
        nucleusSeenAt = 0;
        directWalk = false;
        enter(Phase.WAIT_NUCLEUS, now);
        listener.sendCommand("warp cn");
    }

    private static void warpAfterDirectWalk(LocalPlayer player, long now) {
        tell(player, "未找到通往锁定区的步行路线，正在传送到水晶核心。",
            "Could not reach the target area on foot. Warping to the Crystal Nucleus.");
        warpToNucleus(player.connection, now);
    }

    private static void startWalking(LocalPlayer player, long now) {
        if (destination == PowderWalkRegion.ANY) {
            destination = PowderWalkRegion.nearestNucleusExit(player.blockPosition());
        }
        exitHint = destination.nucleusExit();
        passedExit = false;
        directWalk = false;
        enter(Phase.RETURNING, now);
        tell(player, "已到水晶核心，开始前往 " + destination.displayName(),
            "At the Crystal Nucleus. Walking to " + destination.displayName());
    }

    private static void enter(Phase next, long now) {
        phase = next;
        phaseStarted = now;
    }

    private static void fail(LocalPlayer player, String chinese, String english) {
        phase = Phase.FAILED;
        if (player != null) {
            tell(player, chinese + "重进已停止，重新开启自动重进可重试。",
                english + " Recovery stopped. Toggle Auto Rejoin to retry.");
        }
    }

    private static void tell(LocalPlayer player, String chinese, String english) {
        player.sendSystemMessage(Component.literal("[Mudong] " + Lang.s(chinese, english)));
    }

    private static void reset() {
        phase = Phase.MINING;
        lavaSince = 0;
        startupPending = true;
        directWalk = false;
        session = null;
        progressLevel = null;
        lastProgress = 0;
        oldSite = null;
        destination = null;
        exitHint = null;
        pendingBreaks.clear();
        blockingPlayers.clear();
    }
}
