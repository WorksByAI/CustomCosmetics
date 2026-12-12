/* Adapted from Baity FancyDmgSplash, Copyright (C) 2025 raueyhs.
 * Modifications Copyright (C) 2026 CustomCosmetics contributors.
 * SPDX-License-Identifier: AGPL-3.0-or-later */
package com.customcosmetics.features.damage;

import com.customcosmetics.client.ModErrors;

import com.customcosmetics.config.ConfigManager;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.DisplaySlot;
import java.util.*;

/** Client-thread-only visual replacement. Does not remove entities or send any packets. */
public final class DamageSplash {
    private static final int MAX_LABELS = 256, MAX_SEEN = 2048;
    private static final Map<UUID, Seen> SEEN = new LinkedHashMap<>();
    private static final Map<UUID, Seen> REJECTED = new LinkedHashMap<>();
    private static final Deque<Label> LABELS = new ArrayDeque<>();
    private static final class RainbowStyles {
        static final Style[][] TABLE = rainbowStyles();
    }
    private static Object level;
    private static boolean allowed;
    private static int rejectedTicks;
    private record Seen(int id, String text) {}
    private record Label(Vec3 position, Component text, FormattedCharSequence visual, int characters,
                         boolean critical, long started, double driftX, double driftZ, double phase) {}
    private DamageSplash() {}
    public static void init() {
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> ModErrors.run(ModErrors.Key.DAMAGE,() -> render(context)));
    }

    public static boolean isSkyblock(Minecraft client) {
        if (client.level == null || client.player == null || client.hasSingleplayerServer()) return false;
        return com.customcosmetics.features.animations.PresenceWorld.isHypixel(client)
            && com.customcosmetics.features.animations.PresenceWorld.isSkyblock(client);
    }

    public static boolean active() {
        return allowed && ConfigManager.damageSplashEnabled
            && com.customcosmetics.config.FeatureModules.enabled(com.customcosmetics.config.FeatureModules.Feature.DAMAGE);
    }

    public static void tick(Minecraft client) {
        boolean next = (ConfigManager.damageSplashEnabled && com.customcosmetics.config.FeatureModules.enabled(com.customcosmetics.config.FeatureModules.Feature.DAMAGE)) && isSkyblock(client);
        if (level != client.level || (allowed && !next)) { SEEN.clear(); REJECTED.clear(); LABELS.clear(); rejectedTicks=0; }
        level = client.level; allowed = next;
        if (!next) return;
        // Negative results are only an optimization; age them out without scanning all NPCs each tick.
        if (++rejectedTicks >= 20) { REJECTED.clear(); rejectedTicks=0; }
        SEEN.entrySet().removeIf(entry -> {
            var entity = client.level.getEntity(entry.getValue().id());
            return entity == null || !entity.getUUID().equals(entry.getKey()) || !entity.hasCustomName()
                || !entity.getCustomName().getString().equals(entry.getValue().text());
        });
        long now = System.nanoTime();
        LABELS.removeIf(label -> progress(label.started(), now) >= 1);
    }

    public static boolean capture(ArmorStand stand) {
        if (!active() || stand.level() != level || !stand.isInvisible() || !stand.hasCustomName()) return false;
        String name = stand.getCustomName().getString();
        var previous = SEEN.get(stand.getUUID());
        if (previous != null && previous.text().equals(name)) return true;
        var rejected = REJECTED.get(stand.getUUID());
        if (rejected != null && rejected.id()==stand.getId() && rejected.text().equals(name)) return false;
        var hit = DamageText.parse(name);
        if (hit == null) {
            REJECTED.put(stand.getUUID(),new Seen(stand.getId(),name));
            if(REJECTED.size()>MAX_SEEN)REJECTED.remove(REJECTED.keySet().iterator().next());
            return false;
        }
        REJECTED.remove(stand.getUUID());
        SEEN.put(stand.getUUID(), new Seen(stand.getId(), name));
        if (SEEN.size() > MAX_SEEN) SEEN.remove(SEEN.keySet().iterator().next());
        var random = java.util.concurrent.ThreadLocalRandom.current();
        var text = styled(hit, originalColor(stand.getCustomName()), "gradient", 0);
        String plain = text.getString();
        LABELS.addLast(new Label(stand.position().add(0, stand.getBbHeight()+.5, 0), text, text.getVisualOrderText(), plain.codePointCount(0, plain.length()),
            hit.critical(), System.nanoTime(), random.nextDouble(-.6, .6), random.nextDouble(-.6, .6), random.nextDouble(Math.PI*2)));
        if (LABELS.size() > MAX_LABELS) LABELS.removeFirst();
        return true;
    }

    public static Component styled(DamageText.Hit hit, int originalColor) {
        return styled(hit, originalColor, ConfigManager.damageSplashColorMode, System.nanoTime() / 1_000_000_000.0);
    }

    private static Component styled(DamageText.Hit hit, int originalColor, String colorMode, double seconds) {
        var text = Component.empty();
        for (var glyph : DamageText.glyphs(hit, ConfigManager.damageSplashCompact, ConfigManager.damageSplashSeparator,
                ConfigManager.damageSplashSymbol, ConfigManager.damageSplashStyleNormal,
                ConfigManager.damageSplashStartColor, ConfigManager.damageSplashEndColor, originalColor,
                colorMode, seconds, ConfigManager.damageSplashRainbowSpeed))
            text.append(Component.literal(glyph.text()).withStyle(style -> style.withColor(glyph.color())
                .withBold(ConfigManager.damageSplashBold && (hit.critical() || ConfigManager.damageSplashStyleNormal))));
        return text;
    }

    private static Style[][] rainbowStyles() {
        var styles = new Style[2][DamageColors.PALETTE_SIZE];
        for (int bold = 0; bold < 2; bold++) for (int i = 0; i < DamageColors.PALETTE_SIZE; i++)
            styles[bold][i] = Style.EMPTY.withColor(DamageColors.rgb(i)).withBold(bold == 1);
        return styles;
    }

    /** The source component already contains the cached number formatting and bold setting. */
    public static FormattedCharSequence coloredSequence(FormattedCharSequence visual, int count, boolean critical, double seconds) {
        if (!"rainbow".equals(DamageColors.normalize(ConfigManager.damageSplashColorMode))
                || !(critical || ConfigManager.damageSplashStyleNormal)) return visual;
        int phase = DamageColors.phase(seconds, ConfigManager.damageSplashRainbowSpeed);
        return sink -> {
            int[] character = {0};
            return visual.accept((index, style, code) -> sink.accept(index,
                RainbowStyles.TABLE[style.isBold() ? 1 : 0][DamageColors.index(character[0]++, count, phase)], code));
        };
    }

    private static int originalColor(Component text) {
        return text.<Integer>visit((style, value) -> value.isEmpty() || style.getColor() == null ? Optional.empty() : Optional.of(style.getColor().getValue()), net.minecraft.network.chat.Style.EMPTY).orElse(0xFFFFFF);
    }
    private static double progress(long start, long now) { return (now-start)/1_000_000_000.0/DamageAnimation.bounded(ConfigManager.damageSplashDuration, 1.2, .3, 3); }
    private static void render(LevelRenderContext context) {
        if (!(ConfigManager.damageSplashEnabled && com.customcosmetics.config.FeatureModules.enabled(com.customcosmetics.config.FeatureModules.Feature.DAMAGE)) || !allowed || level != Minecraft.getInstance().level || LABELS.isEmpty()) return;
        var client = Minecraft.getInstance();
        var camera = context.levelState().cameraRenderState;
        long now = System.nanoTime();
        var pose = new PoseStack();
        var rotation = new org.joml.Matrix4f().rotation(camera.orientation);
        for (var label : LABELS) {
            double p = progress(label.started(), now);
            if (p >= 1 || label.position().distanceToSqr(camera.pos) > 128*128) continue;
            var frame = DamageAnimation.frame(ConfigManager.damageSplashStyle, p, label.critical(), label.driftX(), label.driftZ(), label.phase());
            if (frame.alpha() <= .01f) continue;
            var position = label.position().add(frame.x(), frame.y(), frame.z());
            // Text ignores entity depth, but a block can still hide the label's anchor.
            if (client.level.clip(new ClipContext(camera.pos, position, ClipContext.Block.VISUAL,
                    ClipContext.Fluid.NONE, client.getCameraEntity())).getType() != HitResult.Type.MISS) continue;
            pose.pushPose();
            pose.translate(position.x - camera.pos.x, position.y - camera.pos.y, position.z - camera.pos.z);
            pose.mulPose(rotation);
            float scale = (float) (.0325*DamageAnimation.bounded(ConfigManager.damageSplashSize, 1, .25, 3)*frame.scale());
            pose.scale(scale, -scale, scale);
            context.submitNodeCollector().submitText(pose, -client.font.width(label.text())/2f, 0, coloredSequence(label.visual(), label.characters(), label.critical(), now / 1_000_000_000.0),
                ConfigManager.damageSplashShadow, Font.DisplayMode.SEE_THROUGH, 0xF000F0, ((int) (frame.alpha()*255) << 24) | 0xFFFFFF, 0, 0);
            pose.popPose();
        }
    }
}
