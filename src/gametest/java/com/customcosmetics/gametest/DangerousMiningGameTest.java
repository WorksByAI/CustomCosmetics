// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gametest;

import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.config.ConfigManager;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockDestructionPacket;
import net.minecraft.world.level.block.Blocks;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import java.util.regex.Pattern;

public final class DangerousMiningGameTest implements FabricClientGameTest {
    private static final String ADDON = "com.customskyblock.addons.mining.gameplay.";
    private static final List<BlockPos> TARGETS = List.of(new BlockPos(-2, -59, -2), new BlockPos(0, -59, -3),
        new BlockPos(2, -59, -2));
    private static final Pattern START = Pattern.compile("tick=(\\d+) event=OUT pos=(\\S+) action=START_DESTROY_BLOCK");

    @Override
    public void runTest(ClientGameTestContext context) {
        if (FabricLoader.getInstance().getModContainer("customcosmetics").orElseThrow()
                .findPath("com/customcosmetics/features/gameplay/CheatingAddon.class").isEmpty()) {
            throw new AssertionError("Mining addon mixins require the Cheating host classes");
        }
        context.runOnClient(client -> {
            ConfigManager.offlineMode = true;
            ConfigManager.syncEnabled = false;
        });
        try (var world = context.worldBuilder().create()) {
            var server = world.getServer();
            server.runCommand("fill -7 -60 -7 7 -55 7 air");
            server.runCommand("fill -7 -61 -7 7 -61 7 stone");
            server.runCommand("tp @a 0.5 -60 0.5 0 0");
            server.runCommand("gamemode survival @a");
            server.runCommand("item replace entity @a weapon.mainhand with diamond_pickaxe");
            for (var pos : TARGETS) {
                server.runCommand("setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " coal_block");
            }
            context.waitTicks(8);
            context.runOnClient(client -> {
                var type = Class.forName(ADDON + "AddonConfig");
                var config = type.getField("INSTANCE").get(null);
                var batchSize = type.getField("dangerousMiningBatchSize");
                int defaultSize = batchSize.getInt(type.getConstructor().newInstance());
                if (defaultSize != 2) throw new AssertionError("Expected a default mining batch of two");
                batchSize.setInt(config, defaultSize);
                type.getField("oreMiner").setBoolean(config, false);
                type.getField("dangerousMiningDebug").setBoolean(config, true);
            });
            context.waitTicks(2);
            context.runOnClient(client -> {
                assertChat(client, "Waiting for a miner");
                for (var pos : TARGETS) {
                    if (!client.level.getBlockState(pos).is(Blocks.COAL_BLOCK)) throw new AssertionError("Missing ore at " + pos);
                }
                var type = Class.forName(ADDON + "AddonConfig");
                var config = type.getField("INSTANCE").get(null);
                type.getField("oreMiner").setBoolean(config, true);
                type.getField("oreNuker").setBoolean(config, true);
                type.getField("oreDangerousMode").setBoolean(config, true);
                type.getField("oreMinerRadius").setDouble(config, 4.0);
                type.getField("miningTargetOutline").setBoolean(config, true);
                type.getField("crystalMiningSpeed").setInt(config, 720);
            });
            context.waitTicks(6);
            context.runOnClient(client -> {
                var attempts = Class.forName(ADDON + "CrystalMiner").getDeclaredField("dangerousAttempts");
                attempts.setAccessible(true);
                if (((Map<?, ?>) attempts.get(null)).size() != 2) throw new AssertionError("Expected two active mining targets");
                assertChat(client, "OUT pos=");
                var config = Class.forName(ADDON + "AddonConfig");
                var instance = config.getField("INSTANCE").get(null);
                var pause = config.getField("oreStopMiningMidAir");
                var tick = Class.forName(ADDON + "CrystalMiner").getMethod("onTick", Minecraft.class);
                var update = Class.forName(ADDON + "MiningLanding").getDeclaredMethod("update", Minecraft.class);
                update.setAccessible(true);
                for (String miner : List.of("powder", "soft", "dwarven", "gem", "ore", "metal")) {
                    if (config.getField(miner + "LandingDelayTenths").getInt(config.getConstructor().newInstance()) != 10) {
                        throw new AssertionError("Wrong default landing delay for " + miner);
                    }
                }
                config.getField("oreLandingDelayTenths").setInt(instance, 10);
                boolean grounded = client.player.onGround();
                try {
                    client.player.setOnGround(false);
                    update.invoke(null, client);
                    pause.setBoolean(instance, false);
                    tick.invoke(null, client);
                    if (((Map<?, ?>) attempts.get(null)).size() != 2) throw new AssertionError("Unexpected mid-air pause");
                    pause.setBoolean(instance, true);
                    tick.invoke(null, client);
                    tick.invoke(null, client);
                    if (!((Map<?, ?>) attempts.get(null)).isEmpty()) throw new AssertionError("Mining continued in mid-air");
                    client.player.setOnGround(true);
                    update.invoke(null, client);
                    tick.invoke(null, client);
                    if (!((Map<?, ?>) attempts.get(null)).isEmpty()) throw new AssertionError("Ignored landing delay");
                } finally {
                    client.player.setOnGround(grounded);
                    update.invoke(null, client);
                }
            });
            context.waitTicks(26);
            context.runOnClient(client -> {
                var attempts = Class.forName(ADDON + "CrystalMiner").getDeclaredField("dangerousAttempts");
                attempts.setAccessible(true);
                if (((Map<?, ?>) attempts.get(null)).size() != 2) throw new AssertionError("Mining did not resume after landing delay");
                var config = Class.forName(ADDON + "AddonConfig");
                config.getField("oreStopMiningMidAir").setBoolean(config.getField("INSTANCE").get(null), false);
                var outlines = Class.forName(ADDON + "MiningTargetOutline$Source");
                var crystal = outlines.getEnumConstants()[2];
                var size = outlines.getDeclaredMethod("batchSize");
                size.setAccessible(true);
                if (!size.invoke(crystal).equals(TARGETS.size())) throw new AssertionError("Missing simultaneous target outlines");

                // Vanilla does not send the miner its own crack packets. Send controlled server packets
                // through the integrated connection to exercise the production receive hook.
                sendCracks(client.getSingleplayerServer(), 2);
            });
            context.waitTicks(4);
            context.runOnClient(client -> {
                assertChat(client, "CRACK pos=");
                sendCracks(client.getSingleplayerServer(), 5);
            });
            context.waitTicks(150);
            context.runOnClient(client -> {
                for (var pos : TARGETS) {
                    if (!client.level.isEmptyBlock(pos)) throw new AssertionError("Server did not break " + pos);
                }
                var fallback = Class.forName(ADDON + "CrystalMiner").getDeclaredField("dangerousSingleTarget");
                fallback.setAccessible(true);
                if (!fallback.getBoolean(null)) throw new AssertionError("Expected single-target fallback for vanilla server");
                if (Math.abs(client.player.getYRot()) > 0.01 || Math.abs(client.player.getXRot()) > 0.01) {
                    throw new AssertionError("Nuker rotated the camera");
                }
                var config = Class.forName(ADDON + "AddonConfig");
                var instance = config.getField("INSTANCE").get(null);
                config.getField("dangerousMiningDebug").setBoolean(instance, false);
                config.getField("oreMiner").setBoolean(instance, false);
                System.out.println("DANGEROUS_MINING_BATCH_OUTLINES_AND_BREAKS_OK");
            });
            context.waitTicks(2);
            context.runOnClient(client -> sendCracks(client.getSingleplayerServer(), 8));
            context.waitTicks(2);
            verifyTrace();
            for (var pos : TARGETS) {
                server.runCommand("setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " coal_block");
            }
            context.waitTicks(4);
            context.runOnClient(client -> {
                var type = Class.forName(ADDON + "AddonConfig");
                var config = type.getField("INSTANCE").get(null);
                type.getField("dangerousMiningBatchSize").setInt(config, 3);
                type.getField("dangerousMiningDebug").setBoolean(config, true);
                type.getField("oreMiner").setBoolean(config, true);
            });
            context.waitTicks(6);
            assertBatch(entries(2), 3);
            context.runOnClient(client -> {
                var type = Class.forName(ADDON + "AddonConfig");
                var config = type.getField("INSTANCE").get(null);
                if (type.getField("vanillaMining").getBoolean(type.getConstructor().newInstance())) {
                    throw new AssertionError("Vanilla mining must be opt-in");
                }
                type.getField("oreMiner").setBoolean(config, false);
                type.getField("dangerousMiningDebug").setBoolean(config, false);
                type.getField("oreDangerousMode").setBoolean(config, false);
                type.getField("oreNuker").setBoolean(config, false);
                type.getField("oreTurnCamera").setBoolean(config, false);
                type.getField("vanillaMining").setBoolean(config, true);
            });
            context.waitTicks(3);
            server.runCommand("setblock 0 -59 3 coal_block");
            context.waitTicks(3);
            context.runOnClient(client -> {
                var type = Class.forName(ADDON + "AddonConfig");
                type.getField("oreMiner").setBoolean(type.getField("INSTANCE").get(null), true);
            });
            context.waitTicks(7);
            context.runOnClient(client -> {
                if (!client.gameMode.isDestroying() || client.options.keyAttack.isDown()) {
                    throw new AssertionError("Expected a vanilla block attack without pressing the attack key");
                }
                client.player.setYRot(90);
            });
            context.waitTicks(4);
            context.runOnClient(client -> {
                if (client.gameMode.isDestroying() || client.player.getYRot() != 90) {
                    throw new AssertionError("Manual aim was not released");
                }
                client.player.setYRot(0);
            });
            context.waitTicks(38);
            context.runOnClient(client -> {
                if (!client.level.isEmptyBlock(new BlockPos(0, -59, 3)) || client.player.getYRot() != 0) {
                    throw new AssertionError("Manual vanilla mining did not break the target");
                }
                var type = Class.forName(ADDON + "AddonConfig");
                type.getField("oreMiner").setBoolean(type.getField("INSTANCE").get(null), false);
                type.getField("oreTurnCamera").setBoolean(type.getField("INSTANCE").get(null), true);
                type.getField("maxHeadRotationAngle").setInt(type.getField("INSTANCE").get(null), 360);
            });
            context.waitTicks(3);
            server.runCommand("setblock 0 -59 2 coal_block");
            server.runCommand("setblock 0 -59 3 coal_block");
            server.runCommand("setblock 1 -59 2 coal_block");
            context.waitTicks(3);
            context.runOnClient(client -> {
                // The ray hits both blocks off-center. A neighboring ore would otherwise require a turn.
                client.player.setYRot(6);
                var type = Class.forName(ADDON + "AddonConfig");
                type.getField("oreMiner").setBoolean(type.getField("INSTANCE").get(null), true);
            });
            boolean cleared = false;
            for (int i = 0; i < 85; i++) {
                context.waitTicks(1);
                if (context.computeOnClient(client -> {
                    if (client.player.getYRot() != 6 || client.player.getXRot() != 0) {
                        throw new AssertionError("Unnecessary rotation while mining aligned blocks");
                    }
                    return client.level.isEmptyBlock(new BlockPos(0, -59, 2))
                        && client.level.isEmptyBlock(new BlockPos(0, -59, 3));
                })) {
                    cleared = true;
                    break;
                }
            }
            if (!cleared) throw new AssertionError("Did not mine both aligned blocks");
            System.out.println("ALIGNED_MINING_NO_TURN_OK");
            context.waitTicks(110);
            context.runOnClient(client -> {
                if (TARGETS.stream().noneMatch(client.level::isEmptyBlock)) throw new AssertionError("Rotating vanilla mining failed");
                var type = Class.forName(ADDON + "AddonConfig");
                type.getField("vanillaMining").setBoolean(type.getField("INSTANCE").get(null), false);
                type.getField("oreMiner").setBoolean(type.getField("INSTANCE").get(null), false);
                System.out.println("VANILLA_MINING_MANUAL_AND_ROTATING_OK");
            });
            context.waitTicks(3);
            server.runCommand("setblock 0 -59 2 coal_block");
            server.runCommand("setblock 0 -59 3 coal_block");
            server.runCommand("setblock 1 -59 2 coal_block");
            context.waitTicks(4);
            context.runOnClient(client -> {
                client.player.setYRot(6);
                client.player.setXRot(0);
                var type = Class.forName(ADDON + "AddonConfig");
                var config = type.getField("INSTANCE").get(null);
                type.getField("oreMiner").setBoolean(config, true);
                type.getField("crystalLeadTicks").setInt(config, 15);
                type.getField("headRotationTimeMax").setInt(config, 750);
            });
            context.waitTicks(15);
            context.runOnClient(client -> {
                var lead = Class.forName(ADDON + "CrystalMiner").getDeclaredField("pendingAim");
                lead.setAccessible(true);
                if (!lead.getBoolean(null)) throw new AssertionError("Expected a side target queued for early rotation");
                assertPacketTarget(client, 2);
            });
            // Simulate the server confirming the first packet-mined block.
            server.runCommand("setblock 0 -59 2 air");
            context.waitTicks(3);
            context.runOnClient(client -> {
                assertPacketTarget(client, 3);
                var type = Class.forName(ADDON + "AddonConfig");
                type.getField("oreMiner").setBoolean(type.getField("INSTANCE").get(null), false);
                System.out.println("ALIGNED_PACKET_MINING_NO_TURN_OK");
            });
            context.waitTicks(3);
            server.runCommand("fill -4 -59 -4 4 -59 4 air");
            server.runCommand("setblock 1 -59 3 coal_block");
            server.runCommand("setblock -1 -59 1 coal_block");
            context.waitTicks(4);
            context.runOnClient(client -> {
                var type = Class.forName(ADDON + "AddonConfig");
                var config = type.getField("INSTANCE").get(null);
                client.player.setYRot(0);
                client.player.setXRot(0);
                type.getField("maxHeadRotationAngle").setInt(config, 60);
                type.getField("oreMiner").setBoolean(config, true);
                var pick = Class.forName(ADDON + "CrystalMiner").getDeclaredMethod("pickNext", Minecraft.class,
                    net.minecraft.client.player.LocalPlayer.class, type, BlockPos.class);
                pick.setAccessible(true);
                var progress = Class.forName(ADDON + "MiningProgress");
                var touch = progress.getDeclaredMethod("touch", net.minecraft.client.multiplayer.ClientLevel.class, BlockPos.class);
                touch.setAccessible(true);
                var crack = progress.getMethod("crack", net.minecraft.client.multiplayer.ClientLevel.class, int.class, BlockPos.class, int.class);
                var smallTurn = new BlockPos(1, -59, 3);
                var largeTurn = new BlockPos(-1, -59, 1);
                touch.invoke(null, client.level, largeTurn);
                // About 18 vs 45 degrees. One crack stage offsets 6 degrees with a 60 degree limit.
                for (int stage : new int[]{-1, 0, 6}) {
                    if (stage >= 0) crack.invoke(null, client.level, 700, largeTurn, stage);
                    var chosen = pick.invoke(null, client, client.player, config, null);
                    var expected = stage == 6 ? largeTurn : smallTurn;
                    if (!expected.equals(chosen)) throw new AssertionError("Wrong target at crack stage " + stage + ": " + chosen);
                }
                System.out.println("MINING_CRACK_AND_ANGLE_ORDER_OK");
                type.getField("headRotationTimeMin").setInt(config, 150);
                type.getField("headRotationTimeMax").setInt(config, 150);
                type.getField("crystalLeadTicks").setInt(config, 0);
            });
            // The 45-degree target is already under the crosshair after two ticks.
            // Sample four render fractions per tick to catch a truncated final turn.
            var samples = new java.util.ArrayList<Float>();
            var miner = Class.forName(ADDON + "CrystalMiner");
            var smoothing = miner.getMethod("viewSmoothingActive");
            var yaw = miner.getMethod("smoothYaw", float.class, float.class);
            for (int i = 0; i < 9 && samples.size() < 12; i++) {
                context.waitTicks(1);
                context.runOnClient(client -> {
                    if (!(boolean) smoothing.invoke(null)) return;
                    for (int frame = 1; frame <= 4; frame++) {
                        samples.add((float) yaw.invoke(null, client.player.getYRot(), frame / 4f));
                    }
                });
            }
            if (samples.size() != 12) throw new AssertionError("Interrupted turn: " + samples);
            for (int i = 0; i < samples.size(); i++) {
                float t = (i + 1) / 12f;
                float expected = 45 * t * t * (3 - 2 * t);
                if (Math.abs(samples.get(i) - expected) > .05f) throw new AssertionError("Uneven turn: " + samples);
            }
            System.out.println("SMOOTH_MINING_TURN_OK " + samples);
            context.runOnClient(client -> {
                var type = Class.forName(ADDON + "AddonConfig");
                type.getField("oreMiner").setBoolean(type.getField("INSTANCE").get(null), false);
            });
            context.waitTicks(3);
            server.runCommand("fill -4 -59 -4 4 -59 4 air");
            server.runCommand("tp @a 0.5 -60 0.75 0 -50");
            server.runCommand("setblock 0 -56 0 coal_block");
            context.waitTicks(4);
            context.runOnClient(client -> {
                var type = Class.forName(ADDON + "AddonConfig");
                type.getField("oreMiner").setBoolean(type.getField("INSTANCE").get(null), true);
            });
            for (int i = 0; i < 8; i++) {
                context.waitTicks(1);
                context.runOnClient(client -> {
                    if (Math.abs(client.player.getYRot()) > .05f) throw new AssertionError("Overhead yaw drift " + client.player.getYRot());
                });
            }
            context.runOnClient(client -> {
                var sent = miner.getDeclaredField("sent");
                sent.setAccessible(true);
                if (!sent.getBoolean(null) || client.player.getXRot() > -80) throw new AssertionError("Missed overhead ore");
                System.out.println("OVERHEAD_MINING_OK yaw=" + client.player.getYRot() + " pitch=" + client.player.getXRot());
                var type = Class.forName(ADDON + "AddonConfig");
                type.getField("oreMiner").setBoolean(type.getField("INSTANCE").get(null), false);
            });
        } catch (ReflectiveOperationException | IOException error) {
            throw new AssertionError("Could not verify the mining addon", error);
        }
    }

    private static void assertPacketTarget(Minecraft client, int z) throws ReflectiveOperationException {
        var miner = Class.forName(ADDON + "CrystalMiner");
        var target = miner.getDeclaredField("target");
        var sent = miner.getDeclaredField("sent");
        target.setAccessible(true);
        sent.setAccessible(true);
        if (!new BlockPos(0, -59, z).equals(target.get(null)) || !sent.getBoolean(null)
                || client.player.getYRot() != 6 || client.player.getXRot() != 0) {
            throw new AssertionError("Expected aligned packet target z=" + z + ", got " + target.get(null)
                + " yaw=" + client.player.getYRot() + " pitch=" + client.player.getXRot());
        }
    }

    private static void sendCracks(net.minecraft.server.MinecraftServer server, int stage) {
        server.execute(() -> {
            var listener = server.getPlayerList().getPlayers().getFirst().connection;
            for (int i = 0; i < TARGETS.size(); i++) {
                listener.send(new ClientboundBlockDestructionPacket(700 + i, TARGETS.get(i), stage));
            }
            listener.send(new ClientboundBlockDestructionPacket(799, BlockPos.ZERO, stage));
        });
    }

    private static void verifyTrace() throws IOException {
        var entries = entries(1);
        if (entries.isEmpty() || !entries.getFirst().contains("event=BEGIN") || !entries.getLast().contains("event=END")) {
            throw new AssertionError("Missing trace session markers");
        }
        var initialTargets = assertBatch(entries, 2);
        if (entries.stream().filter(line -> line.contains("action=ABORT_DESTROY_BLOCK")).count() != 2) {
            throw new AssertionError("Expected one mid-air cancellation per active target");
        }
        for (int i = 0; i < TARGETS.size(); i++) {
            var pos = TARGETS.get(i);
            String coordinateKey = pos.getX() + "," + pos.getY() + "," + pos.getZ();
            String coordinates = " pos=" + coordinateKey;
            String crack = "event=CRACK" + coordinates + " breaker=" + (700 + i);
            for (String expected : List.of("event=OUT" + coordinates + " action=START_DESTROY_BLOCK",
                    "event=OUT" + coordinates + " action=STOP_DESTROY_BLOCK")) {
                if (entries.stream().noneMatch(line -> line.contains(expected))) throw new AssertionError("Missing " + expected);
            }
            for (int stage : new int[]{2, 5}) {
                boolean logged = entries.stream().anyMatch(line -> line.contains(crack + " stage=" + stage));
                if (logged != initialTargets.contains(coordinateKey)) throw new AssertionError("Wrong crack trace for " + coordinates);
            }
        }
        if (entries.stream().anyMatch(line -> line.contains("breaker=799") || line.contains(" stage=8"))) {
            throw new AssertionError("Logged an untracked target or a packet received after disabling debug mode");
        }
    }

    private static List<String> entries(int session) throws IOException {
        return Files.readAllLines(Path.of("logs", "latest.log")).stream()
            .filter(line -> line.contains("CSB_MINING_DEBUG session=" + session + " ")).toList();
    }

    private static Set<String> assertBatch(List<String> entries, int size) {
        var starts = new HashSet<String>();
        String tick = null;
        for (var line : entries) {
            var match = START.matcher(line);
            if (!match.find()) continue;
            if (tick == null) tick = match.group(1);
            if (!tick.equals(match.group(1))) break;
            if (!starts.add(match.group(2))) throw new AssertionError("Duplicate start in one mining batch");
        }
        if (starts.size() != size) throw new AssertionError("Expected " + size + " starts in one tick, got " + starts);
        return starts;
    }

    private static void assertChat(Minecraft client, String expected) throws ReflectiveOperationException {
        var chat = ClientUiAccess.chat(client);
        var field = chat.getClass().getDeclaredField("allMessages");
        field.setAccessible(true);
        for (Object message : (List<?>) field.get(chat)) {
            String text = ((GuiMessage) message).content().getString();
            if (text.startsWith("[csb] ") && text.contains(expected)) return;
        }
        throw new AssertionError("Missing local mining debug message: " + expected);
    }
}
