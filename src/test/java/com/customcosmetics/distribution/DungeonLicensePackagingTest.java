// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.distribution;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.lang.classfile.ClassFile;
import java.lang.classfile.constantpool.Utf8Entry;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DungeonLicensePackagingTest {
    private record Archive(Set<String> paths, JsonObject metadata, JsonObject mixins) {}

    @Test void relocatedEntrypointsMixinsAndAssetsResolveInEachEdition() throws Exception {
        try (var jar = new ZipFile(System.getProperty("customcosmetics.binaryJar"))) {
            var nested = jar.stream().filter(e -> e.getName().startsWith("META-INF/dungeon/") && e.getName().endsWith(".jar")).toList();
            String edition;
            try (var metadata = jar.getInputStream(jar.getEntry("fabric.mod.json"))) {
                edition = json(metadata.readAllBytes()).getAsJsonObject("custom").get("customcosmetics:edition").getAsString();
            }
            if (edition.equals("legit")) {
                assertTrue(nested.isEmpty());
                assertFalse(jar.stream().anyMatch(e -> e.getName().startsWith("com/customcosmetics/dungeon/")));
                return;
            }
            var variants = jar.getName().endsWith("-mc26.4.jar") ? List.of("26.4") : List.of("26.2", "26.3");
            assertEquals(variants.size(), nested.size());
            var common = new HashSet<String>();
            for (var item : jar.stream().toList()) {
                var path = item.getName();
                common.add(path);
                if (path.startsWith("com/customcosmetics/dungeon/") && path.endsWith(".class")) {
                    try (var input = jar.getInputStream(item)) {
                        assertRelocated(path, input.readAllBytes());
                    }
                }
            }
            for (var version : variants) {
                var variant = read(jar, version);
                var available = new HashSet<>(common);
                available.addAll(variant.paths);
                assertFalse(available.stream().anyMatch(path ->
                    path.contains("/api/customtriggers/") || path.contains("/impl/misc/CustomTriggers")));
                for (var handlers : variant.metadata.getAsJsonObject("entrypoints").entrySet()) {
                    for (var handler : handlers.getValue().getAsJsonArray()) {
                        String name = handler.getAsJsonObject().get("value").getAsString();
                        assertTrue(name.startsWith("com.customcosmetics.dungeon."), name);
                        assertTrue(available.contains(name.replace('.', '/') + ".class"), name);
                    }
                }
                assertTrue(variant.paths.contains(variant.metadata.get("accessWidener").getAsString()));
                assertEquals("com.customcosmetics.dungeon.mixins", variant.mixins.get("package").getAsString());
                assertFalse(variant.mixins.getAsJsonArray("mixins").isEmpty());
                for (var hook : variant.mixins.getAsJsonArray("mixins")) {
                    String path = "com/customcosmetics/dungeon/mixins/" + hook.getAsString().replace('.', '/') + ".class";
                    assertTrue(variant.paths.contains(path), path);
                }
                for (String file : List.of("green_marker.png", "ui/images/crystalhollowsmap.png", "puzzles/boulderSolutions.json",
                        "odon_rooms.json", "shaders/core/entity_overlay.vsh")) {
                    assertTrue(available.contains("assets/csb_dungeon/" + file), file);
                }
            }
        }
    }

    private static Archive read(ZipFile parent, String variant) throws Exception {
        var entry = parent.getEntry("META-INF/dungeon/dungeon-" + variant + ".jar");
        assertNotNull(entry);
        var paths = new HashSet<String>();
        JsonObject metadata = null, mixins = null;
        try (var nested = new ZipInputStream(parent.getInputStream(entry))) {
            for (var item = nested.getNextEntry(); item != null; item = nested.getNextEntry()) {
                var path = item.getName();
                paths.add(path);
                assertFalse(path.startsWith("quoi/") || path.startsWith("assets/quoi/"), path);
                if (path.equals("fabric.mod.json")) metadata = json(nested.readAllBytes());
                else if (path.equals("csb-dungeon.mixins.json")) mixins = json(nested.readAllBytes());
                else if (path.endsWith(".class")) assertRelocated(path, nested.readAllBytes());
            }
        }
        assertNotNull(metadata);
        assertTrue(paths.contains(metadata.get("icon").getAsString()));
        assertNotNull(mixins);
        return new Archive(paths, metadata, mixins);
    }

    private static void assertRelocated(String path, byte[] bytes) {
        for (var constant : ClassFile.of().parse(bytes).constantPool()) {
            if (!(constant instanceof Utf8Entry utf8)) continue;
            String value = utf8.stringValue();
            assertFalse(value.startsWith("quoi.") || value.startsWith("quoi/") || value.startsWith("quoi$")
                || value.contains("Lquoi/") || value.contains("assets/quoi/") || value.contains("config/quoi!"),
                () -> path + " references " + value);
        }
    }

    private static JsonObject json(byte[] bytes) {
        return JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
    }
}
