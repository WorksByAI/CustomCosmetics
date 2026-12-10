// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining;

import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.features.animations.PresenceWorld;
import com.customcosmetics.features.gameplay.CheatingAddon;
import com.customcosmetics.features.map.DungeonSidebarReader;
import com.customcosmetics.features.map.Freecam;
import com.customcosmetics.features.waypoint.Waypoints;
import com.customcosmetics.utils.MessageUtils;
import com.customskyblock.addons.mining.gameplay.AddonConfig;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

public final class NearbyMining implements CheatingAddon {
    private static final Set<String> MINING_ISLANDS = Set.of("mining_1","mining_2","mining_3","crystal_hollows","mineshaft","glacite_mineshaft");
    private static final Path SETTINGS = FabricLoader.getInstance().getConfigDir().resolve("customcosmetics/addons/nearby-mining.properties");
    private static final int MAX_TARGET_TICKS = 160;
    private static final Direction[] FACES = Direction.values();
    private final Map<BlockPos,Integer> skipped = new HashMap<>();
    private boolean enabled, ores = true, gems = true, ownsAttack, hasTurned;
    private LocalPlayer previousPlayer;
    private ClientLevel previousLevel;
    private Target target;
    private float lastYaw, lastPitch, yawStep, pitchStep;
    private int nextScan, targetSince;

    private record Target(BlockPos pos,BlockState state,Vec3 aim) {}

    @Override public String name() { return "Nearby Mining"; }

    @Override public void init() {
        try {
            if (Files.isRegularFile(SETTINGS)) {
                var values = new Properties();
                try (var input = Files.newInputStream(SETTINGS)) { values.load(input); }
                ores = !values.getProperty("ores","true").equals("false");
                gems = !values.getProperty("gemstones","true").equals("false");
            }
        } catch (IOException | IllegalArgumentException failure) {
            LoggerFactory.getLogger("CustomSkyBlock/NearbyMining").warn("Could not load addon settings",failure);
        }
        var key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.csb_nearby_mining.toggle",
            InputConstants.UNKNOWN.getValue(),KeyMapping.Category.MISC));
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            while (key.consumeClick()) if (ClientUiAccess.screen(client) == null) setEnabled(!enabled);
            tick(client);
        });
    }

    @Override public List<Option> options() {
        return List.of(new Option("Enable Nearby Mining",() -> enabled,this::setEnabled),
            new Option("Mine Ores",() -> ores,value -> { ores = value; clearTarget(Minecraft.getInstance()); save(); }),
            new Option("Mine Gemstones",() -> gems,value -> { gems = value; clearTarget(Minecraft.getInstance()); save(); }));
    }

    private void setEnabled(boolean value) {
        enabled = value;
        clearTarget(Minecraft.getInstance());
        skipped.clear();
        nextScan = 0;
    }

    private void save() {
        try {
            Files.createDirectories(SETTINGS.getParent());
            var temp = Files.createTempFile(SETTINGS.getParent(),"nearby-mining-",".tmp");
            try {
                Files.writeString(temp,"ores=" + ores + "\ngemstones=" + gems + "\n");
                try { Files.move(temp,SETTINGS,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING); }
                catch (java.nio.file.AtomicMoveNotSupportedException unsupported) {
                    Files.move(temp,SETTINGS,StandardCopyOption.REPLACE_EXISTING);
                }
            } finally { Files.deleteIfExists(temp); }
        } catch (IOException failure) {
            LoggerFactory.getLogger("CustomSkyBlock/NearbyMining").warn("Could not save addon settings",failure);
            MessageUtils.sendMessage("Could not save Nearby Mining settings.");
        }
    }

    private void tick(Minecraft client) {
        var player = client.player;
        if (previousPlayer != player || previousLevel != client.level) {
            if (previousPlayer != null) setEnabled(false);
            previousPlayer = player;
            previousLevel = client.level;
        }
        if (!enabled) return;
        var gameplay = AddonConfig.INSTANCE;
        if (gameplay.enableFeature && (gameplay.powderNuker || gameplay.softBlockNuker || gameplay.dwarvenMiner
                || gameplay.gemMiner || gameplay.oreMiner || gameplay.metalMiner)) {
            clearTarget(client);
            return;
        }
        if (player == null || client.level == null || client.gameMode == null || !player.isAlive()
                || player.isSpectator() || player.isPassenger() || client.gameMode.getPlayerMode().isCreative()
                || !client.isWindowActive() || !client.mouseHandler.isMouseGrabbed() || ClientUiAccess.screen(client) != null || ClientUiAccess.hasOverlay(client)
                || client.getCameraEntity() != player || Freecam.active()
                || client.options.keyUse.isDown() || !ownsAttack && client.options.keyAttack.isDown() || !hasTool(player)) {
            clearTarget(client);
            return;
        }
        String area = client.hasSingleplayerServer() ? "" : Waypoints.currentIslandMode();
        if (!client.hasSingleplayerServer() && (!PresenceWorld.isHypixel(client) || !MINING_ISLANDS.contains(area))) {
            clearTarget(client);
            return;
        }
        int tick = player.tickCount;
        if (hasTurned && (Math.abs(Mth.wrapDegrees(player.getYRot()-lastYaw)) > 1.5f
                || Math.abs(player.getXRot()-lastPitch) > 1.5f)) {
            clearTarget(client);
            nextScan = tick + 8;
            return;
        }
        double reach = Math.min(player.blockInteractionRange(),6);
        Vec3 eye = player.getEyePosition();
        if (target != null) {
            if (!client.level.hasChunkAt(target.pos()) || client.level.getBlockState(target.pos()) != target.state()
                    || eye.distanceToSqr(target.aim()) > reach*reach) clearTarget(client);
            else if (tick-targetSince >= MAX_TARGET_TICKS || !visible(client,eye,target.aim(),target.pos())) {
                skipped.put(target.pos(),tick+40);
                clearTarget(client);
            }
        }
        if (target == null && tick >= nextScan) {
            skipped.values().removeIf(until -> tick >= until);
            nextScan = tick + 4;
            target = select(client,eye,reach,area);
            targetSince = tick;
        }
        if (target == null) return;
        if (!turnTowards(player,target.aim().subtract(eye)) || !crosshairOn(client,reach,target.pos())) {
            releaseAttack(client);
            return;
        }
        client.options.keyAttack.setDown(true);
        ownsAttack = true;
    }

    private Target select(Minecraft client,Vec3 eye,double reach,String area) {
        boolean shaft = area.equals("mineshaft") || area.equals("glacite_mineshaft");
        boolean dwarven = area.equals("mining_3");
        boolean tunnels = dwarven && DungeonSidebarReader.read(client).rows().stream().anyMatch(s -> s.contains("Glacite Tunnels"));
        boolean gemstoneArea = shaft || tunnels || area.equals("crystal_hollows");
        double best = reach*reach;
        Target result = null;
        int radius = (int)Math.ceil(reach);
        BlockPos origin = BlockPos.containing(eye);
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-radius,-radius,-radius),origin.offset(radius,radius,radius))) {
            if (pos.distToCenterSqr(eye) > reach*reach+2 || skipped.containsKey(pos) || !client.level.hasChunkAt(pos)) continue;
            var state = client.level.getBlockState(pos);
            if (state.isAir() || !MiningTargets.mineable(BuiltInRegistries.BLOCK.getKey(state.getBlock()),ores,gems,
                    dwarven || area.equals("crystal_hollows"),gemstoneArea,shaft || tunnels)) continue;
            Vec3 center = Vec3.atCenterOf(pos);
            Vec3 aim = visible(client,eye,center,pos) ? center : null;
            if (aim == null) for (Direction face : FACES) {
                Vec3 point = center.add(face.getStepX()*.42,face.getStepY()*.42,face.getStepZ()*.42);
                if (eye.distanceToSqr(point)<best && visible(client,eye,point,pos)) { aim = point; break; }
            }
            if (aim == null) continue;
            double distance = eye.distanceToSqr(aim);
            if (distance >= best) continue;
            best = distance;
            result = new Target(pos.immutable(),state,aim);
        }
        return result;
    }

    private static boolean visible(Minecraft client,Vec3 eye,Vec3 point,BlockPos pos) {
        var hit = client.level.clip(new ClipContext(eye,point,ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,client.player));
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos);
    }

    private static boolean crosshairOn(Minecraft client,double reach,BlockPos pos) {
        return client.hitResult instanceof BlockHitResult crosshair && crosshair.getType() == HitResult.Type.BLOCK
            && crosshair.getBlockPos().equals(pos) && client.player.pick(reach,1,false) instanceof BlockHitResult aim
            && aim.getType() == HitResult.Type.BLOCK && aim.getBlockPos().equals(pos);
    }

    private boolean turnTowards(LocalPlayer player,Vec3 delta) {
        float yaw = (float)Math.toDegrees(Math.atan2(delta.z,delta.x))-90;
        float pitch = (float)-Math.toDegrees(Math.atan2(delta.y,Math.hypot(delta.x,delta.z)));
        float fromYaw = player.getYRot();
        float fromPitch = player.getXRot();
        float yawDelta = Mth.wrapDegrees(yaw-fromYaw);
        float pitchDelta = pitch-fromPitch;
        yawStep = step(yawDelta,yawStep);
        pitchStep = step(pitchDelta,pitchStep);
        player.setYRot(fromYaw+yawStep);
        player.setXRot(Mth.clamp(fromPitch+pitchStep,-90,90));
        lastYaw = player.getYRot();
        lastPitch = player.getXRot();
        hasTurned = true;
        MiningCamera.record(player,fromYaw,fromPitch,lastYaw,lastPitch);
        return Math.abs(yawDelta) <= 1 && Math.abs(pitchDelta) <= 1;
    }

    private static float step(float delta,float previous) {
        if (Math.abs(delta) <= 1) return delta;
        float desired = Mth.clamp(delta*.42f,-12,12);
        float steered = previous+Mth.clamp(desired-previous,-3.5f,3.5f);
        return Mth.clamp(steered,Math.min(0,delta),Math.max(0,delta));
    }

    private static boolean hasTool(LocalPlayer player) {
        var held = player.getMainHandItem();
        if (held.is(ItemTags.PICKAXES)) return true;
        String label = held.getHoverName().getString().toLowerCase(Locale.ROOT);
        return label.contains("drill") || label.contains("gemstone gauntlet") || label.contains("pickaxe");
    }

    private void clearTarget(Minecraft client) {
        target = null;
        hasTurned = false;
        yawStep = pitchStep = 0;
        MiningCamera.clear();
        releaseAttack(client);
    }

    private void releaseAttack(Minecraft client) {
        if (ownsAttack) client.options.keyAttack.setDown(false);
        ownsAttack = false;
    }
}
