// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.sync;

import com.customcosmetics.config.ConfigManager;
import com.google.gson.JsonObject;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AvatarSyncTest {
    @Test void acceptOnlyExactApprovedMappingsFromTheHomeSnapshot() {
        var id = UUID.randomUUID();
        var payload = new JsonObject();
        var avatars = new JsonObject();
        avatars.addProperty(id.toString(),"a".repeat(64));
        avatars.addProperty(UUID.randomUUID().toString(),"../untrusted");
        avatars.addProperty("0-0-0-0-0","b".repeat(64));
        avatars.addProperty(UUID.randomUUID().toString(),"3".repeat(63));
        payload.add("users",avatars);
        assertTrue(AvatarSync.prepare(payload).hashes().isEmpty());
        payload.add("avatars",avatars);
        assertEquals(Map.of(id,"a".repeat(64)),AvatarSync.prepare(payload).hashes());
        var review = new JsonObject();
        review.addProperty("pending",2);
        review.addProperty("revision",456);
        payload.add("avatarReview",review);
        assertEquals(2,AvatarSync.prepare(payload).pending());
        assertEquals(456,AvatarSync.prepare(payload).revision());
    }

    @Test void lateStatusCannotBringBackAnAvatarAfterRemovalOrSwitchProfiles() {
        boolean offline = ConfigManager.offlineMode;
        int mask = ConfigManager.disabledModules;
        try {
            ConfigManager.offlineMode = false;
            ConfigManager.disabledModules = 0;
            AvatarSync.clear();
            var user = UUID.randomUUID();
            var other = UUID.randomUUID();
            String hash = "b".repeat(64);
            AvatarSync.status(user,"../invalid",AvatarSync.revision());
            assertFalse(AvatarSync.approved(user));
            AvatarSync.status(user,hash,AvatarSync.revision());
            assertTrue(AvatarSync.approved(user));
            AvatarSync.status(other,hash,AvatarSync.revision());
            assertFalse(AvatarSync.approved(other));
            long before = AvatarSync.revision();
            AvatarSync.removed(user);
            AvatarSync.status(user,hash,before);
            assertFalse(AvatarSync.approved(user));
            ConfigManager.offlineMode = true;
            AvatarSync.status(user,hash,AvatarSync.revision());
            assertFalse(AvatarSync.approved(user));
        } finally {
            AvatarSync.clear();
            ConfigManager.offlineMode = offline;
            ConfigManager.disabledModules = mask;
        }
    }

    @Test void onlyWaitForDirectPeersWhenUsefulAndAlwaysHaveADeadline() {
        assertTrue(AvatarSync.fallback(true,true,0));
        assertFalse(AvatarSync.fallback(false,false,10));
        assertTrue(AvatarSync.fallback(false,false,1000));
        assertFalse(AvatarSync.fallback(false,true,1000));
        assertTrue(AvatarSync.fallback(false,true,5000));
    }
}
