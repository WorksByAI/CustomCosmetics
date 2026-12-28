// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.sync;

import com.customcosmetics.features.avatar.AvatarImages;
import com.customcosmetics.features.skins.SkinTransfer;
import com.google.gson.JsonObject;
import java.util.Objects;
import java.util.UUID;

/** Pull a server-approved hash over an already authenticated path. Idle peers send no avatar traffic. */
final class AvatarPeer {
    interface Source {
        SkinTransfer.Document local();
        String wanted(UUID owner);
        void received(UUID owner, SkinTransfer.Document document);
    }

    private final UUID owner;
    private final Source source;
    private final SkinTransfer transfer;
    private String expected, serving;
    private long nextFetch, serveUntil;
    private boolean active;

    AvatarPeer(UUID owner, Source source) {
        this.owner = owner;
        this.source = source;
        transfer = new SkinTransfer(document -> {
            if (document != null && document.hash().equals(source.wanted(owner))) source.received(owner, document);
        });
    }

    void tick(long now, SkinTransfer.Document local, SkinTransfer.Send send) {
        String wanted = source.wanted(owner);
        if (wanted == null && !active) return;
        prepare(wanted);
        if (local == null || !local.hash().equals(serving) || now >= serveUntil) serving = null;
        if (wanted != null && now >= nextFetch) {
            var request = new JsonObject();
            request.addProperty("op", "fetch");
            request.addProperty("hash", wanted);
            if (send.send(request)) nextFetch = now + 750;
        }
        // A peer cannot remove anyone's avatar. Only the home server updates the mapping.
        transfer.tick(now, serving == null ? null : local, wanted != null,
                packet -> "clear".equals(packet.get("op").getAsString()) || send.send(packet));
        if (serving == null && wanted == null) suspend();
    }

    void receive(JsonObject packet, long now) {
        if (!packet.has("op") || !packet.has("hash")) return;
        String op = packet.get("op").getAsString();
        String hash = packet.get("hash").getAsString();
        var local = source.local();
        if (op.equals("fetch")) {
            if (local != null && local.hash().equals(hash)) {
                active = true;
                serving = hash;
                serveUntil = now + 6000;
            }
            return;
        }
        String wanted = source.wanted(owner);
        if (op.equals("offer") || op.equals("chunk")) {
            if (!hash.equals(wanted)) return;
            if (op.equals("offer")) {
                double size = packet.get("size").getAsDouble();
                if (size < 1 || size > AvatarImages.MAX_BYTES || size != (int)size || packet.get("slim").getAsBoolean()) return;
            }
        } else {
            if (!hash.equals(serving) || local == null || !local.hash().equals(hash) || now >= serveUntil) return;
            if (op.equals("ready") || op.equals("decline")) serving = null;
            else if (!op.equals("want")) return;
        }
        prepare(wanted);
        if (op.equals("offer")) nextFetch = now + 2500;
        transfer.receive(packet, now, local, wanted != null);
    }

    private void prepare(String wanted) {
        if (!Objects.equals(expected, wanted) && wanted != null) {
            transfer.forget();
            nextFetch = 0;
        }
        expected = wanted;
        active = true;
    }

    void suspend() {
        if (active) transfer.forget();
        active = false;
        serving = expected = null;
    }
}
