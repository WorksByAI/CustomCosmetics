// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.sync;

import com.customcosmetics.config.FeatureModules;
import com.customcosmetics.features.avatar.AvatarImages;
import com.customcosmetics.features.avatar.AvatarTextures;
import com.customcosmetics.features.cape.CapeCosmetics;
import com.customcosmetics.features.skins.SkinTransfer;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

/** The home server owns the UUID-to-hash mapping. Only image bytes may come from a peer. */
public final class AvatarSync {
    private static final int MAX_TEXTURES = 48, MAX_QUEUE = 64, MAX_DOWNLOADS = 3;
    private static final Pattern HASH = Pattern.compile("[0-9a-f]{64}");
    private static final long VISIBLE = TimeUnit.SECONDS.toNanos(3);
    private static final LinkedHashMap<String, Texture> textures = new LinkedHashMap<>(16, .75f, true);
    private static final ConcurrentMap<String, Request> waiting = new ConcurrentHashMap<>();
    private static volatile Map<UUID, String> approved = Map.of();
    private static volatile SkinTransfer.Document local;
    private static UUID self;
    private static long lastNotice;
    private static volatile long revision;
    private static int active;
    private static long frameTime;
    private static boolean wasEnabled = true;

    private AvatarSync() {}

    private static final class Texture {
        final Identifier id;
        long used;
        Texture(Identifier id, long now) { this.id = id; used = now; }
    }
    record Snapshot(Map<UUID, String> hashes, int pending, long revision) {}

    private static final class Request {
        final UUID owner;
        final long since;
        volatile SkinTransfer.Document peer;
        volatile boolean started;
        long retryAfter, used;
        Request(UUID owner, long now) { this.owner = owner; this.since = used = now; }
    }

    static Snapshot prepare(JsonObject payload) {
        var hashes = new HashMap<UUID,String>();
        if (payload.get("avatars") instanceof JsonObject entries) {
            for (var entry : entries.entrySet()) {
                try {
                    var owner = UUID.fromString(entry.getKey());
                    var hash = entry.getValue().getAsString();
                    if (owner.toString().equals(entry.getKey()) && HASH.matcher(hash).matches()) hashes.put(owner, hash);
                } catch (RuntimeException ignored) {}
            }
        }
        if (payload.get("avatarReview") instanceof JsonObject review) {
            try { return new Snapshot(Map.copyOf(hashes), review.get("pending").getAsInt(), review.get("revision").getAsLong()); }
            catch (RuntimeException ignored) {}
        }
        return new Snapshot(Map.copyOf(hashes), 0, 0);
    }

    static long revision() { return revision; }

    static void accept(Snapshot snapshot, UUID profile, long requestedRevision, String base) {
        if (!enabled() || requestedRevision != revision) return;
        if (!profile.equals(self)) {
            clear();
            self = profile;
        }
        if (snapshot.pending > 0 && snapshot.revision > lastNotice && PresenceSync.actionSession() != null) {
            lastNotice = snapshot.revision;
            CapeCosmetics.reviewNotice(snapshot.pending, base, "avatar");
        }
        update(snapshot.hashes);
    }

    private static void update(Map<UUID,String> hashes) {
        if (approved.equals(hashes)) return;
        revision++;
        if (local != null && !local.hash().equals(hashes.get(self))) local = null;
        approved = hashes;
        var keep = new HashSet<>(hashes.values());
        waiting.entrySet().removeIf(e -> !e.getKey().equals(hashes.get(e.getValue().owner)));
        textures.entrySet().removeIf(e -> {
            if (keep.contains(e.getKey())) return false;
            AvatarTextures.release(e.getValue().id);
            return true;
        });
    }

    // An explicit refresh can discover an approval before the next presence poll.
    static void status(UUID owner, String hash, long requestedRevision) {
        if (!enabled() || requestedRevision != revision || hash != null && !HASH.matcher(hash).matches()) return;
        if (self != null && !self.equals(owner)) return;
        self = owner;
        if (Objects.equals(approved.get(owner), hash)) return;
        var next = new HashMap<>(approved);
        if (hash == null) next.remove(owner);
        else next.put(owner, hash);
        update(Map.copyOf(next));
    }

    static void removed(UUID owner) {
        revision++;
        var next = new HashMap<>(approved);
        next.remove(owner);
        update(Map.copyOf(next));
        PresenceSync.homeChanged();
    }

    public static void clear() {
        revision++;
        approved = Map.of();
        local = null;
        self = null;
        lastNotice = 0;
        waiting.clear();
        textures.values().forEach(texture -> AvatarTextures.release(texture.id));
        textures.clear();
    }

    private static boolean enabled() {
        return RemoteAccess.online() && FeatureModules.enabled(FeatureModules.Feature.AVATAR);
    }

    public static boolean approved(UUID owner) {
        return owner != null && approved.containsKey(owner);
    }

    /** Called during extraction. A cache miss only queues work, never performs I/O or decodes an image. */
    public static Identifier texture(UUID owner) {
        if (owner == null || approved.isEmpty() || !enabled()) return null;
        String hash = approved.get(owner);
        if (hash == null) return null;
        Texture texture = textures.get(hash);
        if (texture != null) {
            texture.used = frameTime;
            return texture.id;
        }
        queue(owner, hash);
        return null;
    }

    private static void queue(UUID owner, String hash) {
        Request request = waiting.get(hash);
        if (request != null) request.used = frameTime;
        else if (waiting.size() < MAX_QUEUE && (owner.equals(self) || spaceAvailable()))
            waiting.put(hash, new Request(owner, frameTime));
    }

    // Do not continuously evict and re-fetch on-screen avatars in a crowded lobby.
    private static boolean spaceAvailable() {
        if (textures.size() + active < MAX_TEXTURES) return true;
        return active == 0 && frameTime - textures.firstEntry().getValue().used > VISIBLE;
    }

    static AvatarPeer.Source exchange() {
        return new AvatarPeer.Source() {
            public SkinTransfer.Document local() { return enabled() ? local : null; }
            public String wanted(UUID owner) {
                if (!enabled()) return null;
                String hash = approved.get(owner);
                var request = hash == null ? null : waiting.get(hash);
                return request != null && request.peer == null && !request.started ? hash : null;
            }
            public void received(UUID owner, SkinTransfer.Document document) {
                var request = waiting.get(document.hash());
                if (request != null && document.hash().equals(wanted(owner))) request.peer = document;
            }
        };
    }

    static boolean fallback(boolean own, boolean direct, long elapsedMs) {
        return own || elapsedMs >= (direct ? 5000 : 1000);
    }

    static void tick() {
        boolean enabled = enabled();
        if (enabled != wasEnabled) {
            if (!enabled) clear();
            else PresenceSync.homeChanged();
            wasEnabled = enabled;
        }
        if (!enabled || approved.isEmpty()) return;
        if (!Minecraft.getInstance().getUser().getProfileId().equals(self)) { clear(); return; }
        long now = frameTime = System.nanoTime();
        // Cache our approved bytes for direct peers even in first-person view.
        if (local == null && approved.containsKey(self)) queue(self, approved.get(self));
        if (waiting.isEmpty() || active >= MAX_DOWNLOADS) return;
        for (var entry : waiting.entrySet()) {
            if (active >= MAX_DOWNLOADS) break;
            var request = entry.getValue();
            if (request.started) continue;
            if (now - request.used > VISIBLE) {
                waiting.remove(entry.getKey(), request);
                continue;
            }
            if (now < request.retryAfter || !request.owner.equals(self) && !spaceAvailable()) continue;
            var peer = request.peer;
            if (peer == null && !fallback(request.owner.equals(self), RealtimeSync.directPeers().contains(request.owner),
                    TimeUnit.NANOSECONDS.toMillis(now - request.since))) continue;
            start(entry.getKey(), request, peer);
        }
    }

    private static void start(String hash, Request request, SkinTransfer.Document peer) {
        request.started = true;
        active++;
        long generation = RemoteAccess.generation();
        String base = PresenceSync.serviceBaseUrl();
        var client = Minecraft.getInstance();
        CompletableFuture.supplyAsync(() -> {
            try {
                if (!RemoteAccess.current(generation) || waiting.get(hash) != request) return null;
                var document = peer == null ? download(base, hash) : peer;
                if (!hash.equals(document.hash())) throw new IOException("Avatar hash mismatch");
                var image = AvatarImages.decode(document.bytes(), true);
                return new Loaded(document, AvatarTextures.pixels(image));
            } catch (Exception failure) { return null; }
        }).whenComplete((loaded, error) -> client.execute(() -> {
            active--;
            if (waiting.get(hash) != request || !RemoteAccess.current(generation) || !enabled()
                    || !base.equals(PresenceSync.serviceBaseUrl()) || !hash.equals(approved.get(request.owner))) {
                if (loaded != null) loaded.pixels.close();
                waiting.remove(hash, request);
                return;
            }
            if (loaded != null) {
                try {
                    var id = AvatarTextures.register(hash, loaded.pixels);
                    textures.put(hash, new Texture(id, frameTime));
                    if (hash.equals(approved.get(self))) local = loaded.document;
                    if (textures.size() > MAX_TEXTURES) AvatarTextures.release(textures.pollFirstEntry().getValue().id);
                    waiting.remove(hash, request);
                    return;
                } catch (RuntimeException ignored) {}
            }
            request.peer = null;
            request.started = false;
            request.retryAfter = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        }));
    }

    private record Loaded(SkinTransfer.Document document, NativeImage pixels) {}

    private static SkinTransfer.Document download(String base, String hash) throws Exception {
        var connection = PresenceSync.openActionConnection(base + "/avatar/" + hash + ".png");
        try {
            CapeRequestPolicy.configure(connection, false);
            connection.setRequestProperty("Accept", "image/png");
            if (connection.getResponseCode() != 200 || connection.getContentLengthLong() > AvatarImages.MAX_BYTES)
                throw new IOException("Avatar unavailable");
            try (var input = connection.getInputStream()) {
                byte[] bytes = input.readNBytes(AvatarImages.MAX_BYTES + 1);
                if (bytes.length > AvatarImages.MAX_BYTES) throw new IOException("Avatar too large");
                return new SkinTransfer.Document(bytes, false);
            }
        } finally { connection.disconnect(); }
    }
}
