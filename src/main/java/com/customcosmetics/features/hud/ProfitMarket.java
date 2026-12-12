// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import com.customcosmetics.sync.SyncFailure;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

final class ProfitMarket {
    private static final URI BAZAAR = URI.create("https://api.hypixel.net/v2/skyblock/bazaar");
    private static final URI AUCTION = URI.create("https://hysky.de/api/auctions/lowestbins");
    private static final int MAX_BYTES = 16 * 1024 * 1024;
    private static final Duration DOWNLOAD_TIMEOUT = Duration.ofSeconds(18);
    private static final class Client {
        static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    }
    record Snapshot(Map<String,Double> prices, Map<String,Double> instantBuyPrices, long updatedAt) {
        static final Snapshot EMPTY = new Snapshot(Map.of(), Map.of(), 0);
        boolean isEmpty() { return prices.isEmpty() && instantBuyPrices.isEmpty(); }
    }
    private static final class HttpStatusException extends IOException {
        final int status;
        HttpStatusException(int status) {
            super("Profit data HTTP " + status);
            this.status=status;
        }
    }
    private ProfitMarket() {}

    static String failureDescription(Throwable error) {
        while (error instanceof CompletionException && error.getCause()!=null) error=error.getCause();
        if (error instanceof HttpStatusException http) return "HTTP " + http.status;
        if (error instanceof TimeoutException || error instanceof HttpTimeoutException) return "connection timed out";
        if (error instanceof JsonParseException || error instanceof IllegalArgumentException
                || error instanceof IllegalStateException || error instanceof NullPointerException) return "invalid server response";
        return SyncFailure.fromException(error,SyncFailure.Stage.DOWNLOAD).description();
    }

    static CompletableFuture<Snapshot> bazaar() { return download(BAZAAR).thenApply(ProfitMarket::parse); }
    static CompletableFuture<Snapshot> auction() {
        return download(AUCTION).thenApply(body->parseAuction(body,System.currentTimeMillis()));
    }

    static CompletableFuture<String> download(URI uri) {
        return download(uri,DOWNLOAD_TIMEOUT);
    }

    static CompletableFuture<String> download(URI uri,Duration timeout) {
        var request = HttpRequest.newBuilder(uri).timeout(timeout)
            .header("User-Agent", "CustomSkyBlock").GET().build();
        // Keep the HTTP future pending until the bounded response body has arrived.
        var response = Client.HTTP.sendAsync(request,info -> HttpResponse.BodySubscribers.limiting(
            HttpResponse.BodySubscribers.ofByteArray(),MAX_BYTES));
        return response.copy().orTimeout(timeout.toMillis(),TimeUnit.MILLISECONDS)
            .whenComplete((result,error) -> {
                if (error instanceof TimeoutException) response.cancel(true);
            }).thenApply(result -> {
                if (result.statusCode()!=200)
                    throw new CompletionException(new HttpStatusException(result.statusCode()));
                return new String(result.body(),StandardCharsets.UTF_8);
            });
    }

    static Snapshot parse(String json) {
        var root = JsonParser.parseString(json).getAsJsonObject();
        if (!root.get("success").getAsBoolean()) throw new IllegalArgumentException("Invalid Bazaar response");
        var products = root.getAsJsonObject("products");
        var instantSell = new HashMap<String,Double>();
        var instantBuy = new HashMap<String,Double>();
        for (var entry : products.entrySet()) {
            String id = entry.getKey();
            var product = entry.getValue().getAsJsonObject();
            readTopOrder(instantSell,id,product.getAsJsonArray("sell_summary"));
            readTopOrder(instantBuy,id,product.getAsJsonArray("buy_summary"));
        }
        return new Snapshot(Map.copyOf(instantSell),Map.copyOf(instantBuy),root.get("lastUpdated").getAsLong());
    }

    private static void readTopOrder(Map<String,Double> prices,String id,com.google.gson.JsonArray orders) {
        if (orders!=null && !orders.isEmpty())
            putPrice(prices,id,orders.get(0).getAsJsonObject().get("pricePerUnit").getAsDouble());
    }

    static Snapshot parseAuction(String json,long now) {
        var prices=new HashMap<String,Double>();
        for (var entry : JsonParser.parseString(json).getAsJsonObject().entrySet()) {
            if (entry.getValue() instanceof com.google.gson.JsonPrimitive value && value.isNumber())
                putPrice(prices,entry.getKey(),value.getAsDouble());
        }
        if (prices.isEmpty()) throw new IllegalArgumentException("Empty Auction House prices");
        return new Snapshot(Map.copyOf(prices),Map.of(),now);
    }

    private static void putPrice(Map<String,Double> prices,String id,double value) {
        if (Double.isFinite(value) && value>0) prices.put(ProfitCatalog.normalizeId(id),value);
    }
}
