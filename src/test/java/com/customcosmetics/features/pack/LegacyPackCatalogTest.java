// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.pack;

import com.google.gson.stream.JsonReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LegacyPackCatalogTest {
    @Test void loadsHeadHashesAndSharesIdenticalModelTexturePairs() throws Exception {
        try (var reader = new JsonReader(new InputStreamReader(getClass().getResourceAsStream(
                "/assets/customcosmetics/pack/legacy-items.json"), StandardCharsets.UTF_8))) {
            var catalog = LegacyPackItems.readCatalog(reader);
            assertTrue(catalog.size() >= 8411);
            assertEquals("185484498537f510f17da60558b0cff50e671a7d239b816bab63e82706736ea8", catalog.get("6_ANNIVERSARY_BARN_SKIN").texture());
            assertEquals("minecraft:paper", catalog.get("AATROX_PHONE_NUMBER").model().toString());
            assertEquals("", catalog.get("AATROX_PHONE_NUMBER").texture());
            assertSame(catalog.get("AATROX_PHONE_NUMBER"), catalog.get("ALCHEMIST_RECIPE"));
        }
    }
}
