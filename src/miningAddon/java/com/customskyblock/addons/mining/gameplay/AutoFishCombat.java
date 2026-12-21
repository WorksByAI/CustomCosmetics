// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.features.animations.PresenceWorld;
import com.customcosmetics.features.blocking.SwordItems;
import com.customcosmetics.features.gameplay.GameplayFeatures;
import com.customskyblock.addons.mining.MiningCamera;
import com.customskyblock.addons.mining.MiningRotation;
import com.customskyblock.addons.mining.gameplay.mixin.FishingClientInputAccessor;
import com.customskyblock.addons.mining.gameplay.mixin.FishingTextDisplayAccessor;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class AutoFishCombat {
    public enum Attack {
        LEFT_CLICK("Left Click"), RIGHT_CLICK("Right Click");

        final String label;
        Attack(String label) { this.label = label; }
    }

    private enum Weapon {
        HYPERION, FLAMING_FLAY, SOUL_WHIP;

        static Weapon from(ItemStack stack) {
            return switch (SwordItems.skyblockId(stack).orElse("")) {
                case "HYPERION" -> HYPERION;
                case "FLAMING_FLAY" -> FLAMING_FLAY;
                case "SOUL_WHIP" -> SOUL_WHIP;
                default -> null;
            };
        }
    }

    private static final Logger LOGGER = LoggerFactory.getLogger("CustomSkyBlock/AutoFish");
    private static final long CATCH_WAIT_MS = 2000;
    private static final long REELED_CHAT_GRACE_MS = 300;
    private static final long SPAWN_WAIT_MS = 1500;
    private static final long FIGHT_LIMIT_MS = 10_000;
    private static final long SPECIAL_MELEE_LIMIT_MS = 24_000;
    private static final long SLOT_NOTICE_INTERVAL_MS = 10_000;
    private static final double SPAWN_RADIUS = 4.5;
    private static final double RIGHT_CLICK_RANGE = 10;
    private static final double WITHER_IMPACT_RANGE = 6;
    private static final Object FISHING_VIEW = new Object();
    private static final Object WEAPON_CAST_VIEW = new Object();
    private static Session session;
    private static ClientLevel batchLevel;
    private static final Map<LivingEntity, CatchTraits> batch = new LinkedHashMap<>();
    private static UUID lastNoticePlayer;
    private static String lastSlotNotice;
    private static long lastSlotNoticeAt;

    private AutoFishCombat() {}

    static Attack attack(AddonConfig cfg) {
        return cfg.autoFishAttack == Attack.RIGHT_CLICK ? Attack.RIGHT_CLICK : Attack.LEFT_CLICK;
    }

    static int batchSize(AddonConfig cfg) {
        return Math.clamp(cfg.autoFishBatchSize, 2, 10);
    }

    private record CatchTraits(boolean directHits, boolean highMagicResistance) {}

    private record AttackPlan(int slot, Attack attack, boolean meleeOverride) {}

    public static void beforeRodUse(Player user, InteractionHand hand) {
        var cfg = AddonConfig.INSTANCE;
        if (!cfg.autoFish || !(cfg.autoFishAutoKill || cfg.autoFishCastOnReel) || hand != InteractionHand.MAIN_HAND) return;
        var client = Minecraft.getInstance();
        if (client.player != user || client.level == null || client.player.fishing == null
                || !client.player.fishing.isAlive() || user.isSpectator()
                || !AutoFish.isFishingRod(user.getMainHandItem())) return;
        if (PresenceWorld.isHypixel(client) && PresenceWorld.isSkyblock(client)) beforeReel(client, client.player.fishing);
    }

    static void beforeReel(Minecraft client, FishingHook hook) {
        if (session != null && session.level == client.level && session.hookId == hook.getId()) return;
        var cfg = AddonConfig.INSTANCE;
        var player = client.player;
        int rodSlot = player.getInventory().getSelectedSlot();
        session = new Session(player, client.level, hook, rodSlot, cfg);
    }

    // The original system message is observed before other mods shorten or suppress it.
    public static void onSystemMessage(Component message) {
        var current = session;
        if (current == null || current.castOnReel || current.targets != null || Util.getMillis() >= current.findUntil) return;
        String text = message.getString();
        if (AddonConfig.INSTANCE.autoFishBatchKill && SeaCreatureCatalog.isCatchLimit(text)) {
            current.caughtAtLimit = true;
            return;
        }
        var result = SeaCreatureCatalog.parseCatch(text);
        if (result == null) return;
        if (result.doubleHook()) current.expected = 2;
        if (result.creature() != null && current.caught == null) {
            current.caught = result.creature();
            current.findUntil = Util.getMillis() + SPAWN_WAIT_MS;
            current.resolveAfter = Util.getMillis() + 50;
        }
    }

    static boolean active(Minecraft client) {
        return session != null && (session.returning ? session.canReturn(client) : session.canContinue(client));
    }

    static boolean tick(Minecraft client) {
        var cfg = AddonConfig.INSTANCE;
        if (batchLevel != client.level || !cfg.autoFish || !cfg.autoFishAutoKill || !cfg.autoFishBatchKill || cfg.autoFishCastOnReel
            || client.player == null || !client.player.isAlive()) {
            batch.clear();
            batchLevel = null;
        } else {
            batch.keySet().removeIf(AutoFishCombat::gone);
        }
        var current = session;
        if (current == null) return false;
        if (current.returning) {
            if (current.canReturn(client) && !current.turn(FISHING_VIEW, current.rodYaw, current.rodPitch)) return true;
        } else if (current.canContinue(client)) {
            if (current.tick(client, Util.getMillis()) || current.startReturn(client)) return true;
        } else {
            current.restoreRod(client);
        }
        session = null;
        return false;
    }

    static boolean usableWeapon(ItemStack stack, Attack attack) {
        return stack.isEmpty() ? attack == Attack.LEFT_CLICK : Weapon.from(stack) != null;
    }

    private static boolean usesFlay(Attack attack, Weapon weapon) {
        return attack == Attack.RIGHT_CLICK && (weapon == Weapon.FLAMING_FLAY || weapon == Weapon.SOUL_WHIP);
    }

    private static boolean gone(LivingEntity entity) {
        return !entity.isAlive() || entity.isRemoved();
    }

    private static void warnWeaponSlot(LocalPlayer player, int slot, ItemStack stack, Attack attack, String setting, long now) {
        String reason = stack.isEmpty() ? "is empty" : "contains " + stack.getHoverName().getString();
        String notice = "[csb] Auto Fish skipped %s. Hotbar slot %d %s. Set %s to Hyperion, Flaming Flay, or Soul Whip%s."
            .formatted(attack.label, slot + 1, reason, setting, attack == Attack.LEFT_CLICK ? ", or leave it empty to punch" : "");
        if (player.getUUID().equals(lastNoticePlayer) && notice.equals(lastSlotNotice) && now - lastSlotNoticeAt < SLOT_NOTICE_INTERVAL_MS) return;
        lastNoticePlayer = player.getUUID();
        lastSlotNotice = notice;
        lastSlotNoticeAt = now;
        player.sendSystemMessage(Component.literal(notice).withStyle(ChatFormatting.YELLOW));
    }

    private static final class Session {
        private final LocalPlayer player;
        private final ClientLevel level;
        private final int hookId;
        private final Vec3 bobber, reelEnd;
        private final AABB spawnArea;
        private final Set<Integer> existing = new HashSet<>();
        private final List<Vec3> otherBobbers;
        private final MiningRotation rotation = new MiningRotation();
        private final int rodSlot, defaultSlot, meleeSlot;
        private final Attack defaultAttack;
        private final boolean selectMelee, castOnReel;
        private int weaponSlot;
        private Attack attack;
        private Weapon weapon;
        private ItemStack reelCastWeapon = ItemStack.EMPTY;
        private int expected = 1;
        private SeaCreatureCatalog.Creature caught;
        private long findUntil = Util.getMillis() + CATCH_WAIT_MS;
        private long reelConfirmedAt = -1, resolveAfter, fightUntil, nextAttack;
        private Set<LivingEntity> targets;
        private final Map<LivingEntity, CatchTraits> queued = new LinkedHashMap<>();
        private LivingEntity focusTarget;
        private boolean switched, aimed, meleeLabel, returning, imploded, flayOpeningSwing;
        private boolean caughtAtLimit, clearingBatch;
        private float rodYaw, rodPitch, lastYaw, lastPitch;
        private boolean keepCurrentView;
        private float impactPitch;
        private double impactTurnResponse;

        Session(LocalPlayer player, ClientLevel level, FishingHook hook, int rodSlot, AddonConfig cfg) {
            this.player = player;
            this.level = level;
            hookId = hook.getId();
            this.rodSlot = rodSlot;
            defaultSlot = Math.clamp(cfg.autoFishWeaponSlot, 1, 9) - 1;
            meleeSlot = cfg.autoFishMeleeSlot <= 0 ? defaultSlot : Math.clamp(cfg.autoFishMeleeSlot, 1, 9) - 1;
            defaultAttack = attack(cfg);
            selectMelee = cfg.autoFishSelectMelee;
            castOnReel = cfg.autoFishCastOnReel;
            bobber = hook.position();
            reelEnd = player.position();
            spawnArea = new AABB(bobber, reelEnd).inflate(SPAWN_RADIUS, 6, SPAWN_RADIUS);
            if (castOnReel) {
                otherBobbers = List.of();
            } else {
                level.getEntities(player, spawnArea, Session::isCandidate)
                    .forEach(entity -> existing.add(entity.getId()));
                otherBobbers = level.getEntitiesOfClass(FishingHook.class, spawnArea.inflate(3), other -> other != hook && other.isAlive())
                    .stream().map(Entity::position).toList();
            }
        }

        boolean canContinue(Minecraft client) {
            return canControl(client) && (!switched || !client.options.keyUse.isDown())
                && player.getInventory().getSelectedSlot() == (switched ? weaponSlot : rodSlot)
                && (!switched && targets == null || sameWeapon());
        }

        private boolean sameWeapon() {
            ItemStack stack = player.getInventory().getItem(weaponSlot);
            if (castOnReel) return ItemStack.isSameItemSameComponents(stack, reelCastWeapon);
            return weapon == null ? stack.isEmpty() : Weapon.from(stack) == weapon;
        }

        private boolean canControl(Minecraft client) {
            var cfg = AddonConfig.INSTANCE;
            return cfg.autoFish && (castOnReel ? cfg.autoFishCastOnReel : cfg.autoFishAutoKill && !cfg.autoFishCastOnReel)
                && client.player == player && client.level == level
                && client.gameMode != null && player.isAlive() && !player.isSpectator() && client.getCameraEntity() == player
                && ClientUiAccess.screen(client) == null && !ClientUiAccess.hasOverlay(client)
                && !client.options.keyAttack.isDown()
                && AutoFish.isFishingRod(player.getInventory().getItem(rodSlot))
                && (!aimed || unchangedAim());
        }

        boolean canReturn(Minecraft client) {
            return canControl(client) && !client.options.keyUse.isDown() && player.getInventory().getSelectedSlot() == rodSlot;
        }

        boolean tick(Minecraft client, long now) {
            if (castOnReel) return tickReelCast(client, now);
            if (targets == null) {
                var cfg = AddonConfig.INSTANCE;
                if (cfg.autoFishBatchKill && caughtAtLimit && !batch.isEmpty()) {
                    beginBatch();
                } else if (caught == null) {
                    if (reelConfirmedAt < 0 && reelFinished()) {
                        reelConfirmedAt = now;
                    }
                    long deadline = reelConfirmedAt < 0 || expected > 1 ? findUntil : Math.min(findUntil, reelConfirmedAt + REELED_CHAT_GRACE_MS);
                    return now < deadline;
                } else {
                    if (caught.shouldSkip()) return false;
                    if (now < resolveAfter) return true;
                    meleeLabel = false;
                    Set<LivingEntity> matches = findFreshTargets();
                    if (matches.size() != expected && now < findUntil) return true;
                    if (matches.isEmpty() || matches.size() > expected) {
                        LOGGER.info("Could not match caught sea creature {} to a unique new target ({} found, {} expected)", caught.names(), matches.size(), expected);
                        return false;
                    }
                    var traits = new CatchTraits(meleeLabel || caught.prefersDirectHits(), caught.highMagicResistance());
                    if (cfg.autoFishBatchKill) {
                        if (batchLevel != level) batch.clear();
                        batchLevel = level;
                        matches.forEach(target -> batch.put(target, traits));
                        if (batch.size() < batchSize(cfg)) return false;
                        beginBatch();
                    } else {
                        matches.forEach(target -> queued.put(target, traits));
                    }
                }
                if (!nextFight(now)) return false;
            }
            targets.removeIf(AutoFishCombat::gone);
            if (targets.isEmpty() || now >= fightUntil || (imploded && now >= nextAttack)) return nextFight(now);
            if (imploded) return true;
            if (focusTarget == null || !targets.contains(focusTarget) || !canAttack(focusTarget)) {
                focusTarget = targets.stream().filter(this::canAttack)
                    .min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
            }
            var target = focusTarget;
            if (target == null || client.options.keyUse.isDown()) return true;
            boolean castAtFeet = usesWitherImpact();
            if (!switched) switchToWeapon();
            boolean flay = usesFlay(attack, weapon);
            if (flay && now < nextAttack) return true;
            if (flay && !flayOpeningSwing) {
                // Give the first swing time to land before aiming at a survivor.
                if (click(client)) {
                    flayOpeningSwing = true;
                    nextAttack = now + 500;
                }
                return true;
            }
            boolean aimedAtCast;
            if (castAtFeet) {
                if (impactTurnResponse == 0) pickWeaponPitch();
                aimedAtCast = aimWeaponCast();
            } else {
                var box = target.getBoundingBox();
                var center = box.getCenter();
                // Flay's sweep rises in flight. Aim at the lower part of the mob as it is reeled in.
                Vec3 aim = flay
                    ? new Vec3(center.x, Mth.lerp(.23, box.minY, box.maxY), center.z) : center;
                Vec3 offset = aim.subtract(player.getEyePosition());
                float yaw = (float) (Math.atan2(offset.z, offset.x) * Mth.RAD_TO_DEG) - 90;
                float pitch = (float) (-Math.atan2(offset.y, offset.horizontalDistance()) * Mth.RAD_TO_DEG);
                aimedAtCast = turn(target, yaw, pitch);
            }
            if (!aimedAtCast || now < nextAttack) return true;
            if (!click(client)) return true;
            nextAttack = now + (attack == Attack.LEFT_CLICK ? 300 : 500);
            imploded = castAtFeet && !clearingBatch;
            if (castAtFeet && clearingBatch) pickWeaponPitch();
            return true;
        }

        private boolean tickReelCast(Minecraft client, long now) {
            if (imploded) return false;
            if (!switched) {
                if (now >= findUntil) return false;
                if (!reelFinished() || client.options.keyUse.isDown()) return true;
                ItemStack stack = player.getInventory().getItem(defaultSlot);
                if (defaultSlot == rodSlot || stack.isEmpty() || AutoFish.isFishingRod(stack)) return false;
                weaponSlot = defaultSlot;
                reelCastWeapon = stack.copy();
                attack = Attack.RIGHT_CLICK;
                switchToWeapon();
                pickWeaponPitch();
                fightUntil = now + MiningRotation.maximumTurnTicks() * 50L + 250;
            }
            if (now >= fightUntil) return false;
            if (aimWeaponCast()) imploded = click(client);
            return true;
        }

        private boolean reelFinished() {
            var hook = player.fishing;
            return hook == null || !hook.isAlive() || hook.getId() != hookId;
        }

        private void switchToWeapon() {
            rodYaw = player.getYRot();
            rodPitch = player.getXRot();
            player.getInventory().setSelectedSlot(weaponSlot);
            switched = true;
        }

        private void beginBatch() {
            queued.putAll(batch);
            batch.clear();
            clearingBatch = true;
        }

        private AttackPlan plan(CatchTraits traits) {
            boolean flay = usesFlay(defaultAttack, Weapon.from(player.getInventory().getItem(defaultSlot)));
            boolean melee = selectMelee && (traits.directHits() || (traits.highMagicResistance() && !flay));
            return melee ? new AttackPlan(meleeSlot, Attack.LEFT_CLICK, true) : new AttackPlan(defaultSlot, defaultAttack, false);
        }

        private boolean nextFight(long now) {
            queued.keySet().removeIf(AutoFishCombat::gone);
            while (!queued.isEmpty()) {
                var next = plan(queued.values().iterator().next());
                var group = new LinkedHashSet<LivingEntity>();
                queued.entrySet().removeIf(entry -> {
                    if (!next.equals(plan(entry.getValue()))) return false;
                    group.add(entry.getKey());
                    return true;
                });
                ItemStack stack = player.getInventory().getItem(next.slot());
                if (next.slot() == rodSlot || !usableWeapon(stack, next.attack())) {
                    String setting = next.meleeOverride() && meleeSlot != defaultSlot ? "Melee Slot" : "Weapon Slot";
                    warnWeaponSlot(player, next.slot(), stack, next.attack(), setting, now);
                    continue;
                }
                lastSlotNotice = null;
                weaponSlot = next.slot();
                attack = next.attack();
                weapon = Weapon.from(stack);
                targets = group;
                focusTarget = null;
                imploded = false;
                flayOpeningSwing = false;
                impactTurnResponse = 0;
                fightUntil = now + (next.meleeOverride() ? SPECIAL_MELEE_LIMIT_MS : FIGHT_LIMIT_MS);
                if (switched) player.getInventory().setSelectedSlot(weaponSlot);
                return true;
            }
            return false;
        }

        private void pickWeaponPitch() {
            var random = ThreadLocalRandom.current();
            var cfg = AddonConfig.INSTANCE;
            int minTilt = cfg.minimumFishWeaponTilt();
            int maxTilt = cfg.maximumFishWeaponTilt();
            float tilt = minTilt == maxTilt ? minTilt : random.nextFloat(minTilt, maxTilt);
            keepCurrentView = tilt == 0;
            float pitch = player.getXRot();
            // Positive Minecraft pitch looks down, so negative tilt moves toward +90.
            impactPitch = Mth.lerp(Math.abs(tilt) / 100f, pitch, tilt < 0 ? 90f : -90f);
            impactTurnResponse = random.nextDouble(.8, 1.25);
            rotation.reset();
        }

        private boolean aimWeaponCast() {
            return keepCurrentView || player.getXRot() == impactPitch || turn(WEAPON_CAST_VIEW, player.getYRot(), impactPitch);
        }

        private boolean click(Minecraft client) {
            if (!(client instanceof GameplayFeatures.ClickActions clicks) || player.isHandsBusy() || player.isUsingItem()) return false;
            var input = (FishingClientInputAccessor) client;
            input.csb$fishingPick(1);
            if (attack == Attack.LEFT_CLICK) {
                if (!(client.hitResult instanceof EntityHitResult hit) || !targets.contains(hit.getEntity())) return false;
                clicks.csb$attack();
                return true;
            }
            if (input.csb$fishingRightClickDelay() > 0 || client.gameMode.isDestroying()
                || player.getCooldowns().isOnCooldown(player.getMainHandItem())) return false;
            clicks.csb$use();
            return input.csb$fishingRightClickDelay() > 0;
        }

        private Set<LivingEntity> findFreshTargets() {
            var entities = level.getEntities(player, spawnArea, entity -> entity.isAlive()
                && isCandidate(entity) && !existing.contains(entity.getId()) && belongsNearReel(entity.position()));
            var mobs = entities.stream().filter(entity -> entity instanceof LivingEntity && attackable(entity))
                .map(LivingEntity.class::cast).toList();
            Set<LivingEntity> matches = new LinkedHashSet<>();
            List<NearbyNameplate> overlapping = new ArrayList<>();
            for (var mob : mobs) {
                var label = mob.getCustomName();
                if (!caught.matches(label)) continue;
                matches.add(mob);
                meleeLabel |= caught.useMeleeForLabel(label);
            }
            for (var entity : entities) {
                Component label = switch (entity) {
                    case ArmorStand stand -> stand.getCustomName();
                    case Display.TextDisplay text -> ((FishingTextDisplayAccessor) text).csb$getText();
                    default -> null;
                };
                if (!caught.matches(label)) continue;
                var nameplate = new AABB(entity.position(), entity.position()).inflate(.5, 0, .5).expandTowards(0, -3.5, 0);
                var nearby = mobs.stream().filter(mob -> nameplate.intersects(mob.getBoundingBox())
                    && (!mob.hasCustomName() || caught.matches(mob.getCustomName()))).toList();
                if (nearby.size() == 1) {
                    matches.add(nearby.getFirst());
                    meleeLabel |= caught.useMeleeForLabel(label);
                } else if (expected == 2 && nearby.size() > 1) {
                    overlapping.add(new NearbyNameplate(nearby, caught.useMeleeForLabel(label)));
                }
            }
            matchOverlappingDoubleHook(matches, overlapping);
            return matches;
        }

        private record NearbyNameplate(List<LivingEntity> bodies, boolean useMelee) {}

        private void matchOverlappingDoubleHook(Set<LivingEntity> matches, List<NearbyNameplate> overlapping) {
            if (matches.size() + overlapping.size() < 2 || matches.size() >= 2 || overlapping.isEmpty()) return;
            // Both nameplates can cover both new mobs. Resolve the pair only when no third body fits.
            var pair = new LinkedHashSet<>(matches);
            overlapping.forEach(plate -> pair.addAll(plate.bodies()));
            if (pair.size() != 2) return;
            var bodies = List.copyOf(pair);
            if (bodies.getFirst().getType() != bodies.getLast().getType()) return;
            matches.addAll(pair);
            meleeLabel |= overlapping.stream().anyMatch(NearbyNameplate::useMelee);
        }

        private boolean belongsNearReel(Vec3 position) {
            double dx = reelEnd.x - bobber.x;
            double dz = reelEnd.z - bobber.z;
            double lengthSquared = dx * dx + dz * dz;
            double along = lengthSquared == 0 ? 0 : Mth.clamp(((position.x - bobber.x) * dx + (position.z - bobber.z) * dz) / lengthSquared, 0, 1);
            Vec3 nearest = bobber.lerp(reelEnd, along);
            double distance = horizontalDistanceSquared(nearest, position);
            return Math.abs(position.y - nearest.y) <= 6 && distance <= SPAWN_RADIUS * SPAWN_RADIUS
                && otherBobbers.stream().noneMatch(other -> Math.abs(other.y - bobber.y) <= 3 && horizontalDistanceSquared(other, position) <= distance);
        }

        private static double horizontalDistanceSquared(Vec3 first, Vec3 second) {
            double dx = first.x - second.x;
            double dz = first.z - second.z;
            return dx * dx + dz * dz;
        }

        private static boolean isCandidate(Entity entity) {
            return entity instanceof LivingEntity || entity instanceof Display.TextDisplay;
        }

        private static boolean attackable(Entity entity) {
            return !(entity instanceof Player) && !(entity instanceof ArmorStand) && entity.isAttackable() && entity.isPickable();
        }

        private boolean canAttack(LivingEntity target) {
            double range = usesWitherImpact() ? WITHER_IMPACT_RANGE : RIGHT_CLICK_RANGE;
            return player.hasLineOfSight(target) && (attack == Attack.LEFT_CLICK
                ? player.isWithinEntityInteractionRange(target, 0)
                : player.distanceToSqr(target) <= range * range);
        }

        private boolean usesWitherImpact() {
            return attack == Attack.RIGHT_CLICK && weapon == Weapon.HYPERION;
        }

        private boolean unchangedAim() {
            return Math.abs(Mth.wrapDegrees(player.getYRot() - lastYaw)) < 1 && Math.abs(player.getXRot() - lastPitch) < 1;
        }

        private boolean turn(Object target, float yaw, float pitch) {
            float previousYaw = player.getYRot();
            float previousPitch = player.getXRot();
            boolean settled = rotation.aim(player, target, yaw, pitch, 180, target == WEAPON_CAST_VIEW ? impactTurnResponse : 1);
            lastYaw = player.getYRot();
            lastPitch = player.getXRot();
            aimed = true;
            if (lastYaw != previousYaw || lastPitch != previousPitch) {
                MiningCamera.record(player, previousYaw, previousPitch, lastYaw, lastPitch);
            }
            return settled;
        }

        private boolean startReturn(Minecraft client) {
            if (!restoreRod(client) || !aimed || !canReturn(client)) return false;
            returning = true;
            rotation.reset();
            return true;
        }

        private boolean restoreRod(Minecraft client) {
            if (client.player != player || client.level != level || !switched
                    || player.getInventory().getSelectedSlot() != weaponSlot
                    || !AutoFish.isFishingRod(player.getInventory().getItem(rodSlot))) return false;
            player.getInventory().setSelectedSlot(rodSlot);
            return true;
        }
    }
}
