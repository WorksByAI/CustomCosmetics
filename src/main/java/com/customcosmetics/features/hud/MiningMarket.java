// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;

final class MiningMarket {
    private static final URI BAZAAR = URI.create("https://api.hypixel.net/v2/skyblock/bazaar");
    private static final int MAX_BYTES = 16 * 1024 * 1024;
    private static final class Client {
        static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    }
    record Snapshot(Map<String,Double> prices, long updatedAt) {
        static final Snapshot EMPTY = new Snapshot(Map.of(), 0);
    }
    private MiningMarket() {}

    static CompletableFuture<Snapshot> refresh() {
        var request = HttpRequest.newBuilder(BAZAAR).timeout(Duration.ofSeconds(18))
            .header("User-Agent", "CustomSkyBlock").GET().build();
        return Client.HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofInputStream()).thenApplyAsync(response -> {
            try (var stream = response.body()) {
                if (response.statusCode() != 200) throw new IOException("Bazaar HTTP " + response.statusCode());
                byte[] bytes = stream.readNBytes(MAX_BYTES + 1);
                if (bytes.length > MAX_BYTES) throw new IOException("Bazaar response exceeds limit");
                return parse(new String(bytes, StandardCharsets.UTF_8));
            } catch (IOException error) {
                throw new java.io.UncheckedIOException(error);
            }
        });
    }

    static Snapshot parse(String json) {
        var root = JsonParser.parseString(json).getAsJsonObject();
        if (!root.get("success").getAsBoolean()) throw new IllegalArgumentException("Invalid Bazaar response");
        var products = root.getAsJsonObject("products");
        var prices = new HashMap<String,Double>();
        for (var entry : products.entrySet()) {
            String id = entry.getKey();
            if (MiningProfitData.item(id) == null && !(id.startsWith("FLAWLESS_")
                    && MiningProfitData.item("FINE_" + id.substring("FLAWLESS_".length())) != null)) continue;
            var product = entry.getValue().getAsJsonObject();
            var bids = product.getAsJsonArray("sell_summary");
            if (bids == null || bids.isEmpty()) continue;
            double bid = bids.get(0).getAsJsonObject().get("pricePerUnit").getAsDouble();
            if (Double.isFinite(bid) && bid > 0) prices.put(id, bid);
        }
        return new Snapshot(Map.copyOf(prices), root.get("lastUpdated").getAsLong());
    }
}
