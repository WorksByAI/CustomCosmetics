// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import com.customcosmetics.client.CustomCosmeticsClient;
import com.customcosmetics.compatibility.UiFontAccess;
import com.customcosmetics.config.ConfigManager;
import com.mojang.blaze3d.font.GlyphInfo;
import com.mojang.blaze3d.font.GlyphBitmap;
import com.mojang.blaze3d.font.GlyphProvider;
import com.mojang.blaze3d.font.UnbakedGlyph;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GlyphSource;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.font.GlyphStitcher;
import net.minecraft.client.gui.font.glyphs.BakedGlyph;
import net.minecraft.client.gui.font.glyphs.EffectGlyph;
import net.minecraft.client.gui.font.glyphs.EmptyGlyph;
import net.minecraft.client.gui.font.providers.TrueTypeGlyphProviderDefinition;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.RandomSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** Uses Minecraft's FreeType provider and glyph atlas for local fonts. */
public final class UiFonts {
    private static final String ATLAS_PATH = "local_font/";
    private static final Identifier FILE = Identifier.fromNamespaceAndPath("customcosmetics", "local.ttf");
    public static final String BUILTIN_FONT = "csb-regular.ttf";
    static final String GAME_FONT = "csb-game-font";
    static final Path BUILTIN_PRESET = Path.of(BUILTIN_FONT);
    public static final int MAX_SAMPLING = 6;
    public static final int DEFAULT_SAMPLING = 4;
    public static final float DEFAULT_SHADOW = 0.5f;
    public enum Profile { DEFAULT, ENGLISH, CHINESE, SETTINGS }
    private static final Profile[] PROFILES = Profile.values();
    private static final Profile[] GAME_PROFILES = {Profile.DEFAULT, Profile.ENGLISH, Profile.CHINESE};
    private static final FontDescription.Resource LOCAL = new FontDescription.Resource(
        Identifier.fromNamespaceAndPath("customcosmetics", "local"));
    private static final FontDescription.Resource UNIFORM = new FontDescription.Resource(
        Identifier.withDefaultNamespace("uniform"));
    public record Style(float size, float spacing, int oversample, float baseline, float shadow,
                        boolean linearSampling, boolean fractionalMetrics) {
        public static final Style DEFAULT = new Style(9, 0, DEFAULT_SAMPLING, 0, DEFAULT_SHADOW, true, true);

        public Style(float size, float spacing, int oversample, float baseline, float shadow) {
            this(size, spacing, oversample, baseline, shadow, true, true);
        }

        public Style {
            size = bounded(size, 7, 12, 9);
            spacing = bounded(spacing, -1, 2, 0);
            oversample = Math.clamp(oversample, 1, MAX_SAMPLING);
            baseline = bounded(baseline, -2, 2, 0);
            shadow = bounded(shadow, 0, 2, DEFAULT_SHADOW);
        }

        private static float bounded(float value, float min, float max, float fallback) {
            return Float.isFinite(value) ? Math.clamp(value, min, max) : fallback;
        }
    }

    public record Preference(String path, Boolean bold, Style style) {
        public static final Preference EMPTY = new Preference("", null, Style.DEFAULT);

        public Preference {
            try {
                if (path == null || path.length() > 4096 || !path.isEmpty() && Path.of(path).getFileName() == null) path = "";
            } catch (java.nio.file.InvalidPathException invalid) {
                path = "";
            }
            if ("csb-work-sans-latin.ttf".equals(path)) path = BUILTIN_FONT;
            if (style == null) style = Style.DEFAULT;
        }
    }
    private record Prepared(GlyphProvider provider, GlyphProvider inlineBold,
                            LocalFontFaces.Family family, boolean bold) implements AutoCloseable {
        @Override public void close() {
            try {
                provider.close();
            } finally {
                if (inlineBold != null) inlineBold.close();
            }
        }
    }
    private static long request;
    private static Font base, view, settingsView;
    private static final EnumMap<Profile, Loaded> LOADED = new EnumMap<>(Profile.class);
    private static final long[] REQUESTS = new long[PROFILES.length];
    private static final IdentityHashMap<Object, LocalAtlas> ATLASES = new IdentityHashMap<>();
    private record LocalAtlas(Loaded owner, AbstractTexture texture) {}
    private static CoverageSelection fontCoverage;

    private record CoverageSelection(String mode, String characters, FontCoverage coverage) {}

    private UiFonts() {}

    private static boolean useLocalGlyph(int codepoint) {
        String mode = ConfigManager.uiFontCoverage;
        String characters = ConfigManager.uiFontCharacters;
        var selection = fontCoverage;
        if (selection == null || selection.mode != mode || selection.characters != characters) {
            selection = new CoverageSelection(mode, characters, new FontCoverage(mode, characters));
            fontCoverage = selection;
        }
        return selection.coverage.includes(codepoint);
    }

    public static boolean boldAvailable() { return boldAvailable(Profile.DEFAULT); }
    public static boolean boldActive() { return boldActive(Profile.DEFAULT); }
    public static boolean boldAvailable(Profile profile) {
        var active = LOADED.get(profile);
        return active != null && active.family.canSwitch();
    }
    public static boolean boldActive(Profile profile) {
        var active = LOADED.get(profile);
        return active != null && active.bold;
    }

    public static long localFaceIndex(ResourceManager resources, long defaultIndex) {
        return resources instanceof FontFile file ? file.index() : defaultIndex;
    }

    public static boolean localOpenTypeFormat(ResourceManager resources, Object format) {
        return resources instanceof FontFile && "CFF".equals(format);
    }

    // The GPU may discard texture labels. Record the actual view when Minecraft creates the atlas.
    public static boolean registerLocalAtlas(Supplier<String> name, AbstractTexture texture, Object view) {
        if (LOADED.isEmpty() || name == null) return false;
        var owner = atlasOwner(name.get());
        if (owner == null) return false;
        ATLASES.put(view, new LocalAtlas(owner, texture));
        return owner.style.linearSampling();
    }

    // On 26.4 the texture view is not available yet when Minecraft chooses the sampler.
    public static boolean linearLocalAtlasId(Identifier id) {
        if (LOADED.isEmpty() || !id.getNamespace().equals("customcosmetics")) return false;
        var owner = atlasOwner(id.toString());
        return owner != null && owner.style.linearSampling();
    }

    private static Loaded atlasOwner(String label) {
        if (label == null || !label.startsWith("customcosmetics:" + ATLAS_PATH)) return null;
        for (var active : LOADED.values()) {
            if (label.startsWith(active.atlasPrefix)) return active;
        }
        return null;
    }

    public static AbstractTexture localAtlas(Object view) {
        var atlas = ATLASES.get(view);
        return atlas == null ? null : atlas.texture();
    }

    public static boolean linearLocalAtlas(Object view) {
        var atlas = ATLASES.get(view);
        return atlas != null && atlas.owner().style.linearSampling();
    }

    public static void init() {
        net.fabricmc.loader.api.FabricLoader.getInstance().getObjectShare().put("customcosmetics:interface_font",
            (Supplier<Font>) () -> get(Minecraft.getInstance().font));
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STARTED.register(UiFonts::restore);
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            clear();
            com.customcosmetics.features.nickname.NicknameEmojiGlyphs.INSTANCE.close();
        });
    }

    public static void restore(Minecraft client) {
        for (var profile : PROFILES) {
            var preference = ConfigManager.fontPreference(profile);
            if (!preference.path().isBlank() && !preference.path().equals(GAME_FONT)) {
                load(client, profile, Path.of(preference.path()), preference.style(), preference.bold(), ignored -> {});
            }
        }
    }

    public static Font get(Font original) {
        if (original == view || original == settingsView) return original;
        var settings = LOADED.get(Profile.SETTINGS);
        if (settings == null) return gameUi(original);
        useBase(original);
        if (settingsView == null) settingsView = createView(original, vanilla -> {
            var current = LOADED.get(Profile.SETTINGS);
            return current == null ? source(vanilla) : current.source(vanilla);
        });
        return settingsView;
    }

    public static Font gameUi(Font original) {
        if (!hasGameProfiles() || ConfigManager.useFontInGame || original == view) return original;
        useBase(original);
        if (view == null) view = createView(original, UiFonts::source);
        return view;
    }

    private static void useBase(Font original) {
        if (base != original) {
            base = original;
            view = settingsView = null;
        }
    }

    private static Font createView(Font original, java.util.function.UnaryOperator<GlyphSource> source) {
        var vanilla = ((UiFontAccess) (Object) original).customcosmetics$provider();
        return new Font(new InterfaceProvider(vanilla, source));
    }

    public static boolean isInterfaceProvider(Font.Provider provider) {
        return provider instanceof InterfaceProvider;
    }

    private record InterfaceProvider(Font.Provider vanilla, java.util.function.UnaryOperator<GlyphSource> source) implements Font.Provider {
        @Override public GlyphSource glyphs(FontDescription description) {
            if (description.equals(FontDescription.DEFAULT) || description.equals(LOCAL))
                return source.apply(vanilla.glyphs(FontDescription.DEFAULT));
            return vanilla.glyphs(description);
        }

        @Override public EffectGlyph effect() { return vanilla.effect(); }
    }

    private static boolean hasGameProfiles() {
        return LOADED.size() > (LOADED.containsKey(Profile.SETTINGS) ? 1 : 0);
    }

    public static boolean inGameActive() {
        return ConfigManager.useFontInGame && hasGameProfiles();
    }

    private static long fontRevision;
    public static long gameLayoutRevision() { return fontRevision << 1 | (ConfigManager.useFontInGame ? 1 : 0); }

    /** Row height that also accommodates a selected font larger than Minecraft's default. */
    public static int lineHeight(Font font) {
        int height = font.lineHeight;
        if (font == settingsView) {
            return Math.max(height, (int) Math.ceil(LOADED.get(Profile.SETTINGS).style.size()));
        }
        if (hasGameProfiles() && (font == view || ConfigManager.useFontInGame && font == Minecraft.getInstance().font)) {
            for (var profile : GAME_PROFILES) {
                var active = LOADED.get(profile);
                if (active != null) height = Math.max(height, (int) Math.ceil(active.style.size()));
            }
        }
        return height;
    }

    public static GlyphSource gameSource(FontDescription description, GlyphSource vanilla) {
        if (!ConfigManager.useFontInGame || !description.equals(FontDescription.DEFAULT) && !description.equals(UNIFORM))
            return vanilla;
        return source(vanilla);
    }

    private static GlyphSource source(GlyphSource fallback) {
        for (var profile : GAME_PROFILES) {
            var active = LOADED.get(profile);
            if (active != null) fallback = active.source(fallback);
        }
        return fallback;
    }

    public static GlyphSource forTextStyle(GlyphSource source, net.minecraft.network.chat.Style style) {
        return style.isBold() ? boldSource(source) : source;
    }

    private static GlyphSource boldSource(GlyphSource source) {
        return source instanceof Loaded.LocalSource local ? local.boldSource : source;
    }

    public static void clear() {
        for (var profile : PROFILES) clear(profile);
    }

    public static void clear(Profile profile) {
        REQUESTS[profile.ordinal()] = ++request;
        swap(profile, null);
    }

    private static void swap(Profile profile, Loaded next) {
        var old = next == null ? LOADED.remove(profile) : LOADED.put(profile, next);
        if (old!=next && profile!=Profile.SETTINGS) fontRevision++;
        base = view = settingsView = null;
        for (var active : LOADED.values()) active.sources.clear();
        if (old != null) {
            ATLASES.values().removeIf(atlas -> atlas.owner() == old);
            old.close();
        }
    }

    public static void load(Minecraft client, Path path, float size, float spacing, Consumer<Boolean> done) {
        var settings = ConfigManager.fontPreference(Profile.DEFAULT).style();
        load(client, path, new Style(size, spacing, settings.oversample(), settings.baseline(), settings.shadow(),
            settings.linearSampling(), settings.fractionalMetrics()), done);
    }

    public static void load(Minecraft client, Path path, Style style, Consumer<Boolean> done) {
        load(client, path, style, ConfigManager.uiFontBold, done);
    }

    public static void load(Minecraft client, Path path, Style style, Boolean preferBold, Consumer<Boolean> done) {
        load(client, Profile.DEFAULT, path, style, preferBold, done);
    }

    public static void load(Minecraft client, Profile profile, Path path, Style style, Boolean preferBold, Consumer<Boolean> done) {
        var normalized = path.equals(BUILTIN_PRESET) ? path : path.toAbsolutePath().normalize();
        var active = LOADED.get(profile);
        var known = active != null && active.family.path().equals(normalized) ? active.family : null;
        long id = ++request;
        REQUESTS[profile.ordinal()] = id;
        CompletableFuture.supplyAsync(() -> read(normalized, known, style, preferBold)).thenAccept(prepared -> client.execute(() -> {
            if (REQUESTS[profile.ordinal()] != id) {
                if (prepared != null) prepared.close();
                return;
            }
            if (prepared == null) { done.accept(false); return; }
            var atlasId = Identifier.fromNamespaceAndPath("customcosmetics", ATLAS_PATH + id);
            var atlas = new GlyphStitcher(client.getTextureManager(), atlasId);
            swap(profile, new Loaded(profile, prepared, atlas, atlasId + "/", style));
            done.accept(true);
        }));
    }

    private static Prepared read(Path path, LocalFontFaces.Family known, Style style, Boolean preferBold) {
        try {
            var definition = new TrueTypeGlyphProviderDefinition(FILE, style.size(), style.oversample(),
                new TrueTypeGlyphProviderDefinition.Shift(0, style.baseline()), "");
            if (path.equals(BUILTIN_PRESET)) {
                var face = new LocalFontFaces.Face(path, 0, "Work Sans ShuSong", false, false);
                var family = new LocalFontFaces.Family(path, face, face, null);
                var provider = definition.unpack().left().orElseThrow().load(new FontFile(path, 0));
                return new Prepared(provider, null, family, false);
            }
            var family = known == null ? LocalFontFaces.resolve(path) : known;
            if (family == null) return null;
            var face = family.choose(preferBold);
            if (!LocalFontFaces.readable(face.path())) return null;
            var provider = definition.unpack().left().orElseThrow().load(new FontFile(face.path(), face.index()));
            var inlineBold = face.bold() ? null : loadInlineBold(definition, family.bold());
            return new Prepared(provider, inlineBold, family, face.bold());
        } catch (IOException | RuntimeException | LinkageError error) {
            CustomCosmeticsClient.LOGGER.debug("Could not load the selected interface font", error);
            return null;
        }
    }

    private static GlyphProvider loadInlineBold(TrueTypeGlyphProviderDefinition definition, LocalFontFaces.Face face) {
        if (face == null) return null;
        try {
            if (!LocalFontFaces.readable(face.path())) return null;
            return definition.unpack().left().orElseThrow().load(new FontFile(face.path(), face.index()));
        } catch (IOException | RuntimeException | LinkageError error) {
            CustomCosmeticsClient.LOGGER.debug("Could not load the font's inline bold face", error);
            return null;
        }
    }

    static boolean isFont(Path path) {
        if (path.getFileName() == null) return false;
        var name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".ttf") || name.endsWith(".otf") || name.endsWith(".ttc") || name.endsWith(".otc");
    }

    public static List<Path> systemFonts() {
        var roots = new ArrayList<Path>();
        var home = Path.of(System.getProperty("user.home"));
        String windows = System.getenv("WINDIR"), local = System.getenv("LOCALAPPDATA");
        if (windows != null) roots.add(Path.of(windows, "Fonts"));
        if (local != null) roots.add(Path.of(local, "Microsoft", "Windows", "Fonts"));
        roots.addAll(List.of(home.resolve(".local/share/fonts"), home.resolve(".fonts"),
            Path.of("/usr/share/fonts"), Path.of("/usr/local/share/fonts"), home.resolve("Library/Fonts"),
            Path.of("/Library/Fonts"), Path.of("/System/Library/Fonts")));
        var fonts = new TreeSet<Path>(Comparator.comparing((Path p) -> p.getFileName().toString(),
            String.CASE_INSENSITIVE_ORDER).thenComparing(Path::toString));
        for (var dir : roots) {
            if (!Files.isDirectory(dir)) continue;
            try (var paths = Files.walk(dir, 6)) {
                paths.filter(UiFonts::isFont).filter(Files::isRegularFile).limit(3000).forEach(fonts::add);
            } catch (IOException | java.io.UncheckedIOException | SecurityException ignored) {
                // One unreadable system directory should not hide fonts from other directories.
            }
        }
        return List.copyOf(fonts);
    }

    public static void drawTitle(GuiGraphicsExtractor g, String text, int x, int y, int color, int maxWidth) {
        drawTitle(g, text, x, y, color, maxWidth, 1.4f);
    }

    static void drawTitle(GuiGraphicsExtractor g, String text, int x, int y, int color, int maxWidth, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(x, y - 2);
        g.pose().scale(scale, scale);
        PinkUi.text(g, get(Minecraft.getInstance().font), text, 0, 0, color, (int) (maxWidth / scale));
        g.pose().popMatrix();
    }

    private static final class Loaded implements AutoCloseable, UnbakedGlyph.Stitcher {
        private static final BakedGlyph MISSING = new EmptyGlyph(0).bake(null);
        private final Profile profile;
        private final String atlasPrefix;
        private final Prepared fonts;
        private final GlyphStitcher atlas;
        private final Style style;
        private final LocalFontFaces.Family family;
        private final boolean bold;
        private final Int2ObjectOpenHashMap<BakedGlyph> glyphs = new Int2ObjectOpenHashMap<>();
        private final Int2ObjectOpenHashMap<BakedGlyph> boldGlyphs = new Int2ObjectOpenHashMap<>();
        private final IntFunction<BakedGlyph> bake = codepoint -> bake(codepoint, false);
        private final IntFunction<BakedGlyph> bakeBold = codepoint -> bake(codepoint, true);
        private final IdentityHashMap<net.minecraft.network.chat.Style, net.minecraft.network.chat.Style> drawStyles = new IdentityHashMap<>();
        private final IdentityHashMap<GlyphSource, GlyphSource> sources = new IdentityHashMap<>();
        private boolean reportedBadGlyph;

        private Loaded(Profile profile, Prepared prepared, GlyphStitcher atlas, String atlasPrefix, Style style) {
            this.profile = profile;
            this.atlasPrefix = atlasPrefix;
            this.fonts = prepared;
            this.family = prepared.family();
            this.bold = prepared.bold();
            this.atlas = atlas;
            this.style = style;
        }

        private BakedGlyph bake(int codepoint, boolean formattedBold) {
            // SkyBlock icons and Devonian's symbol replacements use private-use glyphs.
            if (style.fractionalMetrics()) LocalBoldGlyphs.useFractionalMetrics();
            try {
                var provider = formattedBold ? fonts.inlineBold() : fonts.provider();
                var unbaked = provider == null ? null : provider.getGlyph(codepoint);
                BakedGlyph glyph = unbaked == null ? null : unbaked.bake(this);
                if (formattedBold && (glyph == null || glyph == MISSING)) {
                    glyph = LocalBoldGlyphs.bake(fonts.provider(), codepoint, this);
                }
                if (glyph == null || glyph == MISSING) return MISSING;
                boolean bakedBold = bold || formattedBold;
                return !bakedBold && style.spacing() == 0 && style.shadow() == 1 ? glyph
                    : new StyledGlyph(glyph, style.spacing(), style.shadow(), bakedBold ? drawStyles : null);
            } catch (RuntimeException error) {
                if (!reportedBadGlyph) {
                    reportedBadGlyph = true;
                    CustomCosmeticsClient.LOGGER.warn("Could not bake a local font glyph", error);
                }
                return MISSING;
            } finally {
                if (style.fractionalMetrics()) LocalBoldGlyphs.clearFractionalMetrics();
            }
        }

        @Override public BakedGlyph stitch(GlyphInfo info, GlyphBitmap bitmap) { return atlas.stitch(info, bitmap); }
        @Override public BakedGlyph getMissing() { return MISSING; }

        GlyphSource source(GlyphSource fallback) {
            var cached = sources.get(fallback);
            if (cached != null) return cached;
            if (sources.size() >= 4) sources.clear();
            GlyphSource source = new LocalSource(fallback, false);
            sources.put(fallback, source);
            return source;
        }

        private final class LocalSource implements GlyphSource {
            private final GlyphSource fallback;
            private final boolean formattedBold;
            private final GlyphSource boldSource;

            private LocalSource(GlyphSource fallback, boolean formattedBold) {
                this.fallback = fallback;
                this.formattedBold = formattedBold;
                boldSource = formattedBold ? this : new LocalSource(UiFonts.boldSource(fallback), true);
            }

            @Override public BakedGlyph getGlyph(int codepoint) {
                boolean applies = switch (profile) {
                    case DEFAULT -> useLocalGlyph(codepoint);
                    case SETTINGS -> Character.getType(codepoint) != Character.PRIVATE_USE;
                    case CHINESE -> FontCoverage.chinese(codepoint);
                    case ENGLISH -> (codepoint >= 0x20 && codepoint <= 0x7E)
                        || Character.UnicodeScript.of(codepoint) == Character.UnicodeScript.LATIN;
                };
                if (!applies) return fallback.getGlyph(codepoint);
                if (formattedBold && !bold) {
                    var thick = boldGlyphs.computeIfAbsent(codepoint, bakeBold);
                    if (thick != MISSING) return thick;
                }
                var glyph = glyphs.computeIfAbsent(codepoint, bake);
                return glyph == MISSING ? fallback.getGlyph(codepoint) : glyph;
            }

            @Override public BakedGlyph getRandomGlyph(RandomSource random, int codepoint) {
                return fallback.getRandomGlyph(random, codepoint);
            }
        }

        @Override public void close() {
            try {
                atlas.close();
            } finally {
                fonts.close();
            }
        }
    }

    private record StyledGlyph(BakedGlyph base, float spacing, float shadow,
        IdentityHashMap<net.minecraft.network.chat.Style, net.minecraft.network.chat.Style> drawStyles) implements BakedGlyph, GlyphInfo {
        @Override public GlyphInfo info() { return this; }
        @Override public float getAdvance() { return Math.max(0, base.info().getAdvance() + spacing); }
        @Override public float getBoldOffset() { return drawStyles != null ? 0 : base.info().getBoldOffset(); }
        @Override public float getShadowOffset() { return base.info().getShadowOffset() * shadow; }
        @Override public net.minecraft.client.gui.font.TextRenderable.Styled createGlyph(
            float x, float y, int color, int shadow, net.minecraft.network.chat.Style style, float bold, float italic) {
            if (drawStyles != null && style.isBold()) {
                var normal = drawStyles.get(style);
                if (normal == null) {
                    // Only the draw instance drops Minecraft's duplicate pass. Layout keeps the text's actual style.
                    if (drawStyles.size() >= 128) drawStyles.clear();
                    normal = style.withBold(false);
                    drawStyles.put(style, normal);
                }
                style = normal;
            }
            return base.createGlyph(x, y, color, this.shadow == 0 ? 0 : shadow, style, bold, italic);
        }
    }

    private record FontFile(Path path, int index) implements ResourceManager {
        private java.io.InputStream open() throws IOException {
            return path.equals(BUILTIN_PRESET) ? WorkSansPreset.open() : Files.newInputStream(path);
        }

        @Override public Optional<Resource> getResource(Identifier id) {
            return id.equals(FILE.withPrefix("font/"))
                ? Optional.of(new Resource(null, this::open)) : Optional.empty();
        }
        @Override public Set<String> getNamespaces() { return Set.of(FILE.getNamespace()); }
        @Override public List<Resource> getResourceStack(Identifier id) { return getResource(id).stream().toList(); }
        @Override public Map<Identifier, Resource> listResources(String path, Predicate<Identifier> filter) { return Map.of(); }
        @Override public Map<Identifier, List<Resource>> listResourceStacks(String path, Predicate<Identifier> filter) { return Map.of(); }
        @Override public Stream<PackResources> listPacks() { return Stream.empty(); }
    }
}
