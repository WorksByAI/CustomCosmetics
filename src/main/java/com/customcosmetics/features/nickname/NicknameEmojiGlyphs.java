// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.nickname;

import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.font.UnbakedGlyph;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.font.GlyphStitcher;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.gui.font.glyphs.EmptyGlyph;
import net.minecraft.client.gui.font.providers.BitmapProvider;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.RandomSource;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** Uses Minecraft's bitmap loader and atlas for individual nickname glyphs. */
public final class NicknameEmojiGlyphs implements GlyphSource, UnbakedGlyph.Stitcher {
    public static final NicknameEmojiGlyphs INSTANCE = new NicknameEmojiGlyphs();
    private static final float ADVANCE = 10;
    private static final GlyphInfo METRICS = GlyphInfo.simple(ADVANCE);
    private static final BakedGlyph PENDING = new EmptyGlyph(ADVANCE).bake(null);
    private static final Load IN_FLIGHT = new Load(null, Long.MAX_VALUE);

    private record Load(byte[] data, long retryAfter) {}

    private final Map<Integer, BakedGlyph> baked = new HashMap<>();
    private final Map<Integer, Load> loads = new ConcurrentHashMap<>();
    private final ThreadPoolExecutor downloads = new ThreadPoolExecutor(2, 2, 30, TimeUnit.SECONDS,
        new ArrayBlockingQueue<>(64), work -> Thread.ofVirtual().name("csb-nickname-emoji").unstarted(work));
    private GlyphStitcher atlas;

    private NicknameEmojiGlyphs() {
        downloads.allowCoreThreadTimeOut(true);
    }

    @Override public BakedGlyph getGlyph(int codepoint) {
        if (!RenderSystem.isOnRenderThread()) return PENDING;
        BakedGlyph ready = baked.get(codepoint);
        if (ready != null) return ready;
        var image = NicknameEmoji.image(codepoint);
        if (image == null) return PENDING;
        Load load = loads.get(codepoint);
        if (load != null && load.data() != null) {
            try {
                BakedGlyph glyph = bake(image, load.data());
                baked.put(codepoint, glyph);
                loads.remove(codepoint);
                return glyph;
            } catch (IOException | RuntimeException error) {
                retry(codepoint);
            }
        } else if (load == null || System.currentTimeMillis() >= load.retryAfter()) {
            request(image);
        }
        return PENDING;
    }

    @Override public BakedGlyph getRandomGlyph(RandomSource random, int codepoint) {
        return getGlyph(codepoint);
    }

    private void request(NicknameEmoji.Image image) {
        loads.put(image.glyph(), IN_FLIGHT);
        try {
            downloads.execute(() -> {
                var directory = FabricLoader.getInstance().getConfigDir()
                    .resolve("customcosmetics/cache/emoji").resolve(NicknameEmojiCache.VERSION);
                try {
                    byte[] data = NicknameEmojiCache.load(directory, image);
                    loads.put(image.glyph(), new Load(data, Long.MAX_VALUE));
                } catch (InterruptedException error) {
                    Thread.currentThread().interrupt();
                    retry(image.glyph());
                } catch (IOException | RuntimeException error) {
                    retry(image.glyph());
                }
            });
        } catch (RejectedExecutionException queueFull) {
            loads.put(image.glyph(), new Load(null, System.currentTimeMillis() + 1000));
        }
    }

    private void retry(int id) {
        loads.put(id, new Load(null, System.currentTimeMillis() + 60_000));
    }

    private BakedGlyph bake(NicknameEmoji.Image image, byte[] data) throws IOException {
        Identifier id = Identifier.fromNamespaceAndPath("customcosmetics", "emoji/" + image.key() + ".png");
        var definition = new BitmapProvider.Definition(id, 9, 8, new int[][]{{image.glyph()}});
        var loader = definition.unpack().left().orElseThrow();
        try (var provider = loader.load(new BitmapResource(data))) {
            return provider.getGlyph(image.glyph()).bake(this);
        }
    }

    @Override public BakedGlyph stitch(GlyphInfo info, com.mojang.blaze3d.font.GlyphBitmap bitmap) {
        if (atlas == null) atlas = new GlyphStitcher(Minecraft.getInstance().getTextureManager(),
            Identifier.fromNamespaceAndPath("customcosmetics", "font/nickname_emoji_live"));
        return atlas.stitch(METRICS, bitmap);
    }

    @Override public BakedGlyph getMissing() { return PENDING; }

    public void close() {
        downloads.shutdownNow();
        baked.clear();
        loads.clear();
        if (atlas != null) {
            atlas.close();
            atlas = null;
        }
    }

    private record BitmapResource(byte[] data) implements ResourceManager {
        @Override public Optional<Resource> getResource(Identifier id) {
            return Optional.of(new Resource(null, () -> new ByteArrayInputStream(data)));
        }
        @Override public Set<String> getNamespaces() { return Set.of("customcosmetics"); }
        @Override public List<Resource> getResourceStack(Identifier id) { return List.of(); }
        @Override public Map<Identifier, Resource> listResources(String path, Predicate<Identifier> filter) { return Map.of(); }
        @Override public Map<Identifier, List<Resource>> listResourceStacks(String path, Predicate<Identifier> filter) { return Map.of(); }
        @Override public Stream<PackResources> listPacks() { return Stream.empty(); }
    }
}
