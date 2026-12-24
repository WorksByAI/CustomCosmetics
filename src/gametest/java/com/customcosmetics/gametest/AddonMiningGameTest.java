// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gametest;

import com.customcosmetics.config.ConfigManager;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

public final class AddonMiningGameTest implements FabricClientGameTest {
    private static final String ADDON = "com.customskyblock.addons.mining.gameplay.";
    private static final List<BlockPos> TARGETS = List.of(new BlockPos(-2, -59, -2), new BlockPos(0, -59, -3),
        new BlockPos(2, -59, -2));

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
                type.getField("oreMiner").setBoolean(config, false);
            });
            context.waitTicks(2);
            context.runOnClient(client -> {
                for (var pos : TARGETS) {
                    if (!client.level.getBlockState(pos).is(Blocks.COAL_BLOCK)) throw new AssertionError("Missing ore at " + pos);
                }
                var type = Class.forName(ADDON + "AddonConfig");
                var config = type.getField("INSTANCE").get(null);
                type.getField("oreMiner").setBoolean(config, true);
                type.getField("oreNuker").setBoolean(config, true);
                type.getField("oreMinerRadius").setDouble(config, 4.0);
                type.getField("miningTargetOutline").setBoolean(config, true);
                type.getField("crystalMiningSpeed").setInt(config, 720);
            });
            context.waitTicks(6);
            context.runOnClient(client -> {
                var target = Class.forName(ADDON + "CrystalMiner").getDeclaredField("target");
                target.setAccessible(true);
                if (target.get(null) == null) throw new AssertionError("Expected a Nuker target");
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
                    if (target.get(null) == null) throw new AssertionError("Unexpected mid-air pause");
                    pause.setBoolean(instance, true);
                    tick.invoke(null, client);
                    tick.invoke(null, client);
                    if (target.get(null) != null) throw new AssertionError("Mining continued in mid-air");
                    client.player.setOnGround(true);
                    update.invoke(null, client);
                    tick.invoke(null, client);
                    if (target.get(null) != null) throw new AssertionError("Ignored landing delay");
                } finally {
                    client.player.setOnGround(grounded);
                    update.invoke(null, client);
                }
            });
            context.waitTicks(26);
            context.runOnClient(client -> {
                var config = Class.forName(ADDON + "AddonConfig");
                config.getField("oreStopMiningMidAir").setBoolean(config.getField("INSTANCE").get(null), false);
                var outlines = Class.forName(ADDON + "MiningTargetOutline$Source");
                var crystal = outlines.getEnumConstants()[2];
                var selected = outlines.getDeclaredField("target");
                selected.setAccessible(true);
                if (selected.get(crystal) == null) throw new AssertionError("Missing Nuker outline after landing");
                System.out.println("NUKER_LANDING_AND_OUTLINE_OK");
            });
            for (var pos : TARGETS) {
                server.runCommand("setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ() + " coal_block");
            }
            context.runOnClient(client -> {
                var type = Class.forName(ADDON + "AddonConfig");
                var config = type.getField("INSTANCE").get(null);
                if (type.getField("vanillaMining").getBoolean(type.getConstructor().newInstance())) {
                    throw new AssertionError("Vanilla mining must be opt-in");
                }
                type.getField("oreMiner").setBoolean(config, false);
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
        } catch (ReflectiveOperationException error) {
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
}
