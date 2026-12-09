// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import com.customcosmetics.config.CosmeticsConfigDir;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

final class ProfitCatalogSync {
    private static final URI ITEMS=URI.create("https://api.hypixel.net/v2/resources/skyblock/items");
    private static final URI SACKS=URI.create("https://raw.githubusercontent.com/NotEnoughUpdates/NotEnoughUpdates-REPO/master/constants/sacks.json");
    private static final int MAX_CACHE_BYTES=20*1024*1024;
    private static final org.slf4j.Logger LOGGER=LoggerFactory.getLogger("CustomSkyBlock/ProfitCatalog");

    private record Data(JsonObject items,JsonObject sacks) {
        boolean empty() { return items==null && sacks==null; }
    }

    private ProfitCatalogSync() {}

    static CompletableFuture<Void> load(boolean offline,Consumer<ProfitCatalog.Catalog> publish) {
        Path path=CosmeticsConfigDir.getCosmeticsConfigDir().resolve("profit-catalog-cache.json");
        return CompletableFuture.supplyAsync(()->readCache(path)).thenCompose(cached->{
            if (!cached.empty()) publish.accept(ProfitCatalog.merge(cached.items(),cached.sacks()));
            if (offline) return CompletableFuture.completedFuture(null);
            var items=download(ITEMS,true,cached.items());
            var sacks=download(SACKS,false,cached.sacks());
            return items.thenCombineAsync(sacks,Data::new).thenAcceptAsync(fresh->{
                if (fresh.empty() || fresh.equals(cached)) return;
                publish.accept(ProfitCatalog.merge(fresh.items(),fresh.sacks()));
                try { writeCache(path,fresh); }
                catch (IOException ignored) { LOGGER.debug("Could not persist refreshed Profit Tracker metadata"); }
            });
        });
    }

    private static CompletableFuture<JsonObject> download(URI uri,boolean items,JsonObject fallback) {
        return ProfitMarket.download(uri).thenApply(text->parse(JsonParser.parseString(text).getAsJsonObject(),items))
            .exceptionally(error->{
                LOGGER.debug("Could not refresh Profit Tracker {} metadata",items ? "item" : "Sack");
                return fallback;
            });
    }

    static JsonObject parse(JsonObject feed,boolean items) {
        var data=feed.get(items ? "items" : "sacks");
        if (data!=null) {
            if (items && data.isJsonArray() && !data.getAsJsonArray().isEmpty()
                    && feed.has("success") && feed.get("success").getAsBoolean()) return feed;
            if (!items && data.isJsonObject() && !data.getAsJsonObject().isEmpty()) return feed;
        }
        throw new IllegalArgumentException("Invalid Profit Tracker metadata feed");
    }

    private static Data readCache(Path path) {
        try (var file=Files.newInputStream(path)) {
            byte[] bytes=file.readNBytes(MAX_CACHE_BYTES+1);
            if (bytes.length<=MAX_CACHE_BYTES) {
                var root=JsonParser.parseString(new String(bytes,StandardCharsets.UTF_8)).getAsJsonObject();
                return new Data(root.has("official") ? parse(root.getAsJsonObject("official"),true) : null,
                    root.has("repository") ? parse(root.getAsJsonObject("repository"),false) : null);
            }
        } catch (IOException | RuntimeException ignored) { /* The bundled metadata remains available. */ }
        return new Data(null,null);
    }

    private static void writeCache(Path path,Data data) throws IOException {
        var root=new JsonObject();
        if (data.items()!=null) root.add("official",data.items());
        if (data.sacks()!=null) root.add("repository",data.sacks());
        Files.createDirectories(path.getParent());
        Path temporary=Files.createTempFile(path.getParent(),"profit-catalog-",".tmp");
        try {
            Files.writeString(temporary,root.toString(),StandardCharsets.UTF_8);
            try { Files.move(temporary,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException unsupported) { Files.move(temporary,path,StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temporary); }
    }
}
