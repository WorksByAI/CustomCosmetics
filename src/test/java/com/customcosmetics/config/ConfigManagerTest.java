package com.customcosmetics.config;

import com.customcosmetics.features.hud.PerformanceBorder;
import com.customcosmetics.features.hud.PerformanceChroma;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.lang.reflect.*;
import java.util.*;
import static com.customcosmetics.features.hud.HudLayout.Element.*;
import static org.junit.jupiter.api.Assertions.*;

class ConfigManagerTest {
    @Test void chromaPersistsPerWidgetAndPerColorWithoutReplacingTheChosenRgb() throws Exception {
        var file = directory.resolve("chroma.json");
        ConfigManager.resetSettings("performance*");
        ConfigManager.performanceFpsValueColor = 0x536180;
        ConfigManager.performancePingBackgroundOpacity = .55f;
        assertFalse(PerformanceChroma.VALUE.enabled(PERFORMANCE_FPS));
        PerformanceChroma.VALUE.toggle(PERFORMANCE_FPS);
        PerformanceChroma.LABEL.toggle(PERFORMANCE_TPS);
        PerformanceChroma.BACKGROUND.toggle(PERFORMANCE_PING);
        PerformanceChroma.BORDER.toggle(PERFORMANCE_CPS);
        PerformanceChroma.PRESSED_TEXT.toggle(PERFORMANCE_KEYSTROKES);
        PerformanceChroma.PRESSED_BACKGROUND.toggle(PERFORMANCE_KEYSTROKES);
        ConfigManager.save(file);
        ConfigManager.resetSettings("performance*");
        ConfigManager.load(file);
        assertEquals(Set.of(PerformanceChroma.VALUE), ConfigManager.performanceFpsChroma);
        assertEquals(Set.of(PerformanceChroma.LABEL), ConfigManager.performanceTpsChroma);
        assertEquals(Set.of(PerformanceChroma.BACKGROUND), ConfigManager.performancePingChroma);
        assertEquals(Set.of(PerformanceChroma.BORDER), ConfigManager.performanceCpsChroma);
        assertEquals(Set.of(PerformanceChroma.PRESSED_TEXT, PerformanceChroma.PRESSED_BACKGROUND),
            ConfigManager.performanceKeystrokesChroma);
        assertEquals(.55f, ConfigManager.performancePingBackgroundOpacity);
        PerformanceChroma.VALUE.toggle(PERFORMANCE_FPS);
        assertEquals(0x536180, PerformanceChroma.VALUE.rgb(PERFORMANCE_FPS, ConfigManager.performanceFpsValueColor));
        ConfigManager.resetSettings("performanceKeystrokes*");
        assertTrue(ConfigManager.performanceKeystrokesChroma.isEmpty());
        assertTrue(PerformanceChroma.BORDER.enabled(PERFORMANCE_CPS));
    }

    @Test void profitActivitiesAndOldPetChoicesSurviveReload() throws Exception {
        var path = directory.resolve("activities.json");
        ConfigManager.resetSettings("miningProfit*", "profitTracker*");
        Files.writeString(path, """
            {"settings":{"profitTrackerCategories":["FISHING","MINING"],"miningProfitItems":["LVL_1_BABY_YETI_EPIC","RAW_FISH"]}}
            """);
        ConfigManager.load(path);
        assertFalse(ConfigManager.profitTrackerExclusiveDrops);
        ConfigManager.profitTrackerExclusiveDrops = true;
        ConfigManager.save(path);
        ConfigManager.resetSettings("miningProfit*", "profitTracker*");
        ConfigManager.load(path);
        assertEquals(Set.of("FISHING", "MINING"), ConfigManager.profitTrackerCategories.stream()
            .map(Enum::name).collect(java.util.stream.Collectors.toSet()));
        assertTrue(ConfigManager.profitTrackerExclusiveDrops);
        assertEquals(Set.of("LVL_1_EPIC_BABY_YETI","RAW_FISH"), ConfigManager.miningProfitItems);
    }

    @Test void eachPerformanceBorderPersistsAndResetsIndependently() throws Exception {
        var path = directory.resolve("performance-borders.json");
        var borders = Map.of(
            PERFORMANCE_FPS, new PerformanceBorder(true, 1, 0xDA2626),
            PERFORMANCE_TPS, new PerformanceBorder(true, 2, 0x00FF00),
            PERFORMANCE_PING, new PerformanceBorder(false, 3, 0x345678),
            PERFORMANCE_CPS, new PerformanceBorder(true, 3, 0xEEAABB),
            PERFORMANCE_KEYSTROKES, new PerformanceBorder(true, 2, 0x123456));
        ConfigManager.resetSettings("performance*");
        Files.writeString(path, "{\"settings\":{\"performanceCpsEnabled\":true}}");
        ConfigManager.load(path);
        for (var key : borders.keySet()) assertEquals(PerformanceBorder.DEFAULT, PerformanceBorder.get(key));
        borders.forEach(PerformanceBorder::set);
        ConfigManager.save(path);
        ConfigManager.resetSettings("performance*");
        for (var key : borders.keySet()) assertEquals(PerformanceBorder.DEFAULT, PerformanceBorder.get(key));
        ConfigManager.load(path);
        borders.forEach((key, border) -> assertEquals(border, PerformanceBorder.get(key)));
        ConfigManager.resetSettings("performanceCps*");
        assertEquals(PerformanceBorder.DEFAULT, PerformanceBorder.get(PERFORMANCE_CPS));
        assertEquals(borders.get(PERFORMANCE_KEYSTROKES), ConfigManager.performanceKeystrokesBorder);
    }

    @Test void performanceIntervalsPersistAndResetIndependently() throws Exception {
        var path = directory.resolve("hud-intervals.json");
        ConfigManager.resetSettings("performanceFps*", "performanceTps*", "performancePing*");
        assertEquals(250, ConfigManager.performanceFpsUpdateMs);
        assertEquals(250, ConfigManager.performanceTpsUpdateMs);
        assertEquals(250, ConfigManager.performancePingUpdateMs);
        Files.writeString(path, """
            {"settings":{"performanceFpsUpdateMs":0,"performanceTpsUpdateMs":99999,"performancePingUpdateMs":381}}
            """);
        ConfigManager.load(path);
        assertEquals(50, ConfigManager.performanceFpsUpdateMs);
        assertEquals(5000, ConfigManager.performanceTpsUpdateMs);
        assertEquals(400, ConfigManager.performancePingUpdateMs);
        ConfigManager.save(path);
        ConfigManager.resetSettings("performanceFps*", "performanceTps*", "performancePing*");
        ConfigManager.load(path);
        assertEquals(50, ConfigManager.performanceFpsUpdateMs);
        assertEquals(5000, ConfigManager.performanceTpsUpdateMs);
        assertEquals(400, ConfigManager.performancePingUpdateMs);
        ConfigManager.resetSettings("performancePing*");
        assertEquals(250, ConfigManager.performancePingUpdateMs);
        assertEquals(50, ConfigManager.performanceFpsUpdateMs);
        assertEquals(5000, ConfigManager.performanceTpsUpdateMs);
    }

    @Test void loadingPerformanceBordersClampsWidthAndStripsAlpha() throws Exception {
        var path = directory.resolve("border-limits.json");
        Files.writeString(path, """
            {"settings":{"performanceFpsBorder":{"enabled":true,"width":99,"color":-2},
                         "performanceCpsBorder":{"enabled":false,"width":-1,"color":16777216}}}
            """);
        ConfigManager.load(path);
        assertEquals(new PerformanceBorder(true, 3, 0xFFFFFE), ConfigManager.performanceFpsBorder);
        assertEquals(new PerformanceBorder(false, 1, 0), ConfigManager.performanceCpsBorder);
    }

    @Test void cpsAndKeystrokesPersistAndResetIndependently() throws Exception {
        var path = directory.resolve("input-huds.json");
        ConfigManager.resetSettings("performanceCps*", "performanceKeystrokes*");
        assertFalse(ConfigManager.performanceCpsEnabled || ConfigManager.performanceKeystrokesEnabled);
        assertEquals("", ConfigManager.performanceCpsPrefix);
        assertEquals(" CPS", ConfigManager.performanceCpsSuffix);
        assertEquals("#left | #right", ConfigManager.performanceCpsFormat);
        assertEquals(.45f, ConfigManager.performanceCpsBackgroundOpacity);
        assertTrue(ConfigManager.performanceKeystrokesMovement && ConfigManager.performanceKeystrokesMouse
            && ConfigManager.performanceKeystrokesJump && ConfigManager.performanceKeystrokesShowCps);
        assertTrue(ConfigManager.performanceKeystrokesFollowClickGuiFont && ConfigManager.performanceKeystrokesShadow);
        assertEquals(.5f, ConfigManager.performanceKeystrokesBackgroundOpacity);
        assertEquals(.9f, ConfigManager.performanceKeystrokesPressedOpacity);

        ConfigManager.performanceCpsEnabled = true;
        ConfigManager.performanceCpsFormat = "#total";
        ConfigManager.performanceCpsShadow = false;
        ConfigManager.performanceKeystrokesShowCps = false;
        ConfigManager.performanceKeystrokesPressedColor = 0x342156;
        ConfigManager.save(path);
        ConfigManager.resetSettings("performanceCps*", "performanceKeystrokes*");
        ConfigManager.load(path);
        assertTrue(ConfigManager.performanceCpsEnabled);
        assertEquals("#total", ConfigManager.performanceCpsFormat);
        assertFalse(ConfigManager.performanceCpsShadow);
        assertTrue(ConfigManager.performanceKeystrokesShadow);
        assertFalse(ConfigManager.performanceKeystrokesEnabled);
        assertFalse(ConfigManager.performanceKeystrokesShowCps);
        ConfigManager.resetSettings("performanceCps*");
        assertEquals(0x342156, ConfigManager.performanceKeystrokesPressedColor);
        ConfigManager.performanceKeystrokesEnabled = true;
        assertFalse(ConfigManager.performanceCpsEnabled);
        ConfigManager.resetSettings("performanceKeystrokes*");
        assertEquals(0xFFFFFF, ConfigManager.performanceKeystrokesPressedColor);
        assertEquals(0x141414, ConfigManager.performanceKeystrokesPressedTextColor);
    }

    @Test void inputHudColorsOpacityAndFormatStayInBounds() throws Exception {
        var path = directory.resolve("input-hud-limits.json");
        Files.writeString(path, """
            {"settings":{"performanceCpsBracket":"invalid","performanceCpsPrefix":"a\\nb",
             "performanceCpsFormat":"%s","performanceCpsLabelColor":-1,"performanceCpsBackgroundOpacity":2,
             "performanceKeystrokesTextOpacity":-1,"performanceKeystrokesPressedOpacity":2,
             "performanceKeystrokesBackgroundOpacity":-3,"performanceKeystrokesPressedColor":-2,
             "performanceKeystrokesPressedTextColor":16777216}}
            """.formatted("x".repeat(64)));
        ConfigManager.load(path);
        assertEquals("none", ConfigManager.performanceCpsBracket);
        assertEquals("a b", ConfigManager.performanceCpsPrefix);
        assertEquals(48, ConfigManager.performanceCpsFormat.length());
        assertEquals(0xFFFFFF, ConfigManager.performanceCpsLabelColor);
        assertEquals(1f, ConfigManager.performanceCpsBackgroundOpacity);
        assertEquals(0f, ConfigManager.performanceKeystrokesTextOpacity);
        assertEquals(1f, ConfigManager.performanceKeystrokesPressedOpacity);
        assertEquals(0f, ConfigManager.performanceKeystrokesBackgroundOpacity);
        assertEquals(0xFFFFFE, ConfigManager.performanceKeystrokesPressedColor);
        assertEquals(0, ConfigManager.performanceKeystrokesPressedTextColor);
    }

    @Test void moduleListBackgroundStartsOffButRetainsAnExplicitColorAndToggle() throws Exception {
        var path = directory.resolve("module-list-background.json");
        ConfigManager.resetSettings("enabledModulesBackground*");
        Files.writeString(path, "{\"settings\":{\"enabledModulesHud\":true}}");
        ConfigManager.load(path);
        assertFalse(ConfigManager.enabledModulesBackground);
        assertNotEquals(0, ConfigManager.enabledModulesBackgroundColor >>> 24);
        ConfigManager.enabledModulesBackground = true;
        ConfigManager.enabledModulesBackgroundColor = 0x66335588;
        ConfigManager.save(path);
        ConfigManager.resetSettings("enabledModulesBackground*");
        assertFalse(ConfigManager.enabledModulesBackground);
        ConfigManager.load(path);
        assertTrue(ConfigManager.enabledModulesBackground);
        assertEquals(0x66335588, ConfigManager.enabledModulesBackgroundColor);
    }

    @Test void moduleListDefaultsOffAndKeepsSavedPreferences() throws Exception {
        var path = directory.resolve("module-list.json");
        ConfigManager.resetSettings("enabledModulesHud");
        Files.writeString(path, "{\"settings\":{\"gameplayPanelConfirmed\":true}}");
        ConfigManager.load(path);
        assertFalse(ConfigManager.enabledModulesHud);

        ConfigManager.enabledModulesHud = true;
        ConfigManager.save(path);
        ConfigManager.resetSettings("enabledModulesHud");
        assertFalse(ConfigManager.enabledModulesHud);
        ConfigManager.load(path);
        assertTrue(ConfigManager.enabledModulesHud);

        ConfigManager.enabledModulesHud = false;
        ConfigManager.save(path);
        ConfigManager.enabledModulesHud = true;
        ConfigManager.load(path);
        assertFalse(ConfigManager.enabledModulesHud);
    }

    @Test void avatarPositionDefaultsAboveAndPersistsIndependentlyOfSize() throws Exception {
        var path = directory.resolve("avatar-position.json");
        var original = ConfigManager.avatarPosition;
        int size = ConfigManager.avatarSizePercent;
        try {
            Files.writeString(path, "{\"settings\":{\"avatarSizePercent\":125}}");
            ConfigManager.load(path);
            assertEquals(ConfigManager.AvatarPosition.ABOVE, ConfigManager.avatarPosition);
            for (var position : ConfigManager.AvatarPosition.values()) {
                ConfigManager.avatarPosition = position;
                ConfigManager.save(path);
                ConfigManager.resetSettings("avatarPosition");
                assertEquals(ConfigManager.AvatarPosition.ABOVE, ConfigManager.avatarPosition);
                assertEquals(125, ConfigManager.avatarSizePercent);
                ConfigManager.load(path);
                assertEquals(position, ConfigManager.avatarPosition);
            }
            ConfigManager.resetSettings("avatarSizePercent");
            assertEquals(ConfigManager.AvatarPosition.RIGHT, ConfigManager.avatarPosition);
        } finally {
            ConfigManager.avatarPosition = original;
            ConfigManager.avatarSizePercent = size;
        }
    }

    @Test void avatarPositionMigratesOldBooleanAndPrefersAnExplicitPosition() throws Exception {
        var path = directory.resolve("legacy-avatar-position.json");
        var original = ConfigManager.avatarPosition;
        try {
            Files.writeString(path, "{\"settings\":{\"avatarLeftOfNametag\":true}}");
            ConfigManager.load(path);
            assertEquals(ConfigManager.AvatarPosition.LEFT, ConfigManager.avatarPosition);
            ConfigManager.save(path);
            assertFalse(Files.readString(path).contains("avatarLeftOfNametag"));
            Files.writeString(path, "{\"settings\":{\"avatarLeftOfNametag\":false}}");
            ConfigManager.load(path);
            assertEquals(ConfigManager.AvatarPosition.ABOVE, ConfigManager.avatarPosition);
            Files.writeString(path, "{\"settings\":{\"avatarLeftOfNametag\":true,\"avatarPosition\":\"RIGHT\"}}");
            ConfigManager.load(path);
            assertEquals(ConfigManager.AvatarPosition.RIGHT, ConfigManager.avatarPosition);
            for (String invalid : new String[]{"null", "{}", "\"unknown\""}) {
                ConfigManager.avatarPosition = ConfigManager.AvatarPosition.RIGHT;
                Files.writeString(path, "{\"settings\":{\"avatarPosition\":" + invalid + "}}");
                ConfigManager.load(path);
                assertEquals(ConfigManager.AvatarPosition.ABOVE, ConfigManager.avatarPosition);
            }
        } finally {
            ConfigManager.avatarPosition = original;
        }
    }

    @Test void avatarDisplaySizeIsLocalAndBounded() throws Exception {
        var path = directory.resolve("avatar-display.json");
        int original = ConfigManager.avatarSizePercent;
        try {
            ConfigManager.avatarSizePercent = 155;
            ConfigManager.save(path);
            ConfigManager.resetSettings("avatarSizePercent");
            assertEquals(100, ConfigManager.avatarSizePercent);
            ConfigManager.load(path);
            assertEquals(155, ConfigManager.avatarSizePercent);
            for (int invalid : new int[]{-10, 999}) {
                Files.writeString(path, "{\"settings\":{\"avatarSizePercent\":" + invalid + "}}");
                ConfigManager.load(path);
                assertEquals(invalid < 0 ? 50 : 200, ConfigManager.avatarSizePercent);
            }
        } finally {
            ConfigManager.avatarSizePercent = original;
        }
    }

    @Test void fontScopeRoundTripsAndDefaultsToAllForOldSettings() throws Exception {
        var file = directory.resolve("font-scope.json");
        String previousCoverage = ConfigManager.uiFontCoverage;
        String previousCharacters = ConfigManager.uiFontCharacters;
        try {
            ConfigManager.uiFontCoverage = "custom";
            ConfigManager.uiFontCharacters = "中𠮷A";
            ConfigManager.save(file);
            ConfigManager.resetSettings("uiFontCoverage", "uiFontCharacters");
            assertEquals("all", ConfigManager.uiFontCoverage);
            assertEquals("", ConfigManager.uiFontCharacters);
            ConfigManager.load(file);
            assertEquals("custom", ConfigManager.uiFontCoverage);
            assertEquals("中𠮷A", ConfigManager.uiFontCharacters);
            Files.writeString(file, """
                {"settings":{"uiFontSize":9,"uiFontCoverage":"unknown","lobbyMarker":true}}
                """);
            ConfigManager.load(file);
            assertEquals("all", ConfigManager.uiFontCoverage);
        } finally {
            ConfigManager.uiFontCoverage = previousCoverage;
            ConfigManager.uiFontCharacters = previousCharacters;
        }
    }

    @Test void cooldownDisplayModeAndBackgroundColorMigrateIndependently() throws Exception {
        var file = directory.resolve("cooldown-display.json");
        String display = ConfigManager.itemCooldownDisplay;
        int text = ConfigManager.itemCooldownColor, background = ConfigManager.itemCooldownBackgroundColor;
        try {
            // The previous Background Only switch took precedence over slot tinting.
            Files.writeString(file, """
                {"settings":{"itemCooldownHighlight":true,"itemCooldownBackgroundOnly":true,"itemCooldownColor":16711680}}
                """);
            ConfigManager.load(file);
            assertEquals("background", ConfigManager.itemCooldownDisplay);
            assertEquals(0xFF0000, ConfigManager.itemCooldownBackgroundColor);

            Files.writeString(file, """
                {"settings":{"itemCooldownHighlight":true,"itemCooldownColor":16711680,"itemCooldownBackgroundColor":255}}
                """);
            ConfigManager.load(file);
            assertEquals("both", ConfigManager.itemCooldownDisplay);
            assertEquals(0x0000FF, ConfigManager.itemCooldownBackgroundColor);
            ConfigManager.itemCooldownDisplay = "text";
            ConfigManager.itemCooldownColor = 0x00FF00;
            ConfigManager.save(file);
            ConfigManager.load(file);
            assertEquals("text", ConfigManager.itemCooldownDisplay);
            assertEquals(0x00FF00, ConfigManager.itemCooldownColor);
            assertEquals(0x0000FF, ConfigManager.itemCooldownBackgroundColor);
        } finally {
            ConfigManager.itemCooldownDisplay = display;
            ConfigManager.itemCooldownColor = text;
            ConfigManager.itemCooldownBackgroundColor = background;
        }
    }

    @Test void sharedItemCooldownOffsetsMigrateAndThenSaveIndependently() throws Exception {
        var file = directory.resolve("item-cooldown.json");
        int leftX = ConfigManager.itemCooldownLeftX, leftY = ConfigManager.itemCooldownLeftY;
        int rightX = ConfigManager.itemCooldownX, rightY = ConfigManager.itemCooldownY;
        try {
            Files.writeString(file, """
                {"settings":{"itemCooldownX":7,"itemCooldownY":-35}}
                """);
            ConfigManager.load(file);
            assertEquals(7, ConfigManager.itemCooldownLeftX);
            assertEquals(-24, ConfigManager.itemCooldownLeftY);
            assertEquals(7, ConfigManager.itemCooldownX);
            assertEquals(-24, ConfigManager.itemCooldownY);

            ConfigManager.itemCooldownLeftX = -3;
            ConfigManager.itemCooldownLeftY = 4;
            ConfigManager.save(file);
            ConfigManager.resetSettings("itemCooldownLeftX", "itemCooldownLeftY", "itemCooldownX", "itemCooldownY");
            assertEquals(0, ConfigManager.itemCooldownLeftX);
            assertEquals(0, ConfigManager.itemCooldownY);
            ConfigManager.load(file);
            assertEquals(-3, ConfigManager.itemCooldownLeftX);
            assertEquals(4, ConfigManager.itemCooldownLeftY);
            assertEquals(7, ConfigManager.itemCooldownX);
            assertEquals(-24, ConfigManager.itemCooldownY);
        } finally {
            ConfigManager.itemCooldownLeftX = leftX;
            ConfigManager.itemCooldownLeftY = leftY;
            ConfigManager.itemCooldownX = rightX;
            ConfigManager.itemCooldownY = rightY;
        }
    }

    @Test void skyBlockColorPresetsRoundTripWithIndependentModes() throws Exception {
        var original = com.customcosmetics.features.nickname.SkyBlockLevelColors.capture();
        var previousPresets = ConfigManager.skyBlockLevelColorPresets;
        var file = directory.resolve("level-colors.json");
        try {
            var custom = new com.customcosmetics.features.nickname.SkyBlockLevelColors("custom", 0x8040EE, List.of());
            var digits = new com.customcosmetics.features.nickname.SkyBlockLevelColors("digits", 0, List.of(0xABCDEF, -1));
            ConfigManager.skyBlockLevelColorPresets = Map.of();
            custom.apply();
            com.customcosmetics.features.nickname.SkyBlockLevelColors.savePreset("Single color");
            digits.apply();
            com.customcosmetics.features.nickname.SkyBlockLevelColors.savePreset("Digits");
            var expected = ConfigManager.skyBlockLevelColorPresets;
            ConfigManager.save(file);
            ConfigManager.skyBlockLevelColorPresets = Map.of();
            ConfigManager.load(file);
            assertEquals(expected, ConfigManager.skyBlockLevelColorPresets);
            assertEquals(custom, ConfigManager.skyBlockLevelColorPresets.get("single color"));
            assertEquals(List.of(0xABCDEF, 0xAAAAAA), ConfigManager.skyBlockLevelColorPresets.get("Digits").preview(13).colors());
        } finally {
            original.apply();
            ConfigManager.skyBlockLevelColorPresets = previousPresets;
        }
    }

    @Test void oldThemesMigrateOnceAndFutureChoicesPersist() throws Exception {
        var file = directory.resolve("theme.json");
        String previousMode = ConfigManager.uiThemeMode;
        boolean previousGlass = ConfigManager.uiGlassTheme;
        boolean previousBlur = ConfigManager.uiBackgroundBlur;
        int previousOpacity = ConfigManager.uiGlassOpacity;
        try {
            ConfigManager.resetSettings("uiThemeMode", "uiGlassTheme", "uiGlassOpacity");
            assertEquals("light", ConfigManager.uiThemeMode);
            assertTrue(ConfigManager.uiGlassTheme);
            assertEquals(80, ConfigManager.uiGlassOpacity);

            Files.writeString(file, """
                {"version":1,"settings":{"uiThemeMode":"dark","uiGlassTheme":false,"uiGlassOpacity":63}}
                """);
            ConfigManager.load(file);
            assertEquals("light", ConfigManager.uiThemeMode);
            assertTrue(ConfigManager.uiGlassTheme);
            assertEquals(63, ConfigManager.uiGlassOpacity);
            ConfigManager.save(file);
            assertTrue(JsonParser.parseString(Files.readString(file)).getAsJsonObject().get("version").getAsInt() >= 2);

            ConfigManager.uiThemeMode = "dark";
            ConfigManager.uiGlassTheme = false;
            ConfigManager.uiBackgroundBlur = false;
            ConfigManager.uiGlassOpacity = 0;
            ConfigManager.save(file);
            ConfigManager.resetSettings("uiThemeMode", "uiGlassTheme", "uiGlassOpacity");
            ConfigManager.uiBackgroundBlur = true;
            ConfigManager.load(file);
            assertFalse(ConfigManager.uiBackgroundBlur);
            assertEquals("dark", ConfigManager.uiThemeMode);
            assertFalse(ConfigManager.uiGlassTheme);
            assertEquals(0, ConfigManager.uiGlassOpacity);
        } finally {
            ConfigManager.uiThemeMode = previousMode;
            ConfigManager.uiGlassTheme = previousGlass;
            ConfigManager.uiBackgroundBlur = previousBlur;
            ConfigManager.uiGlassOpacity = previousOpacity;
        }
    }

    @Test void autoClickAcceptsTwentyFiveAndClampsHigherRates() throws Exception {
        var file = directory.resolve("auto-click-rates.json");
        Files.writeString(file, """
            {"settings":{"autoClickerLeftCps":25,"autoClickerRightCps":30}}
            """);
        ConfigManager.load(file);
        assertEquals(25, ConfigManager.autoClickerLeftCps);
        assertEquals(25, ConfigManager.autoClickerRightCps);
    }

    @Test void autoClickMigratesLegacyCpsWithoutReplacingNewSettings() throws Exception {
        var file = directory.resolve("auto-click.json");
        Files.writeString(file, "{\"settings\":{\"autoClickerLeftMin\":8,\"autoClickerLeftMax\":13,"
            + "\"autoClickerRightMin\":10,\"autoClickerRightMax\":12,\"autoClickerRightCps\":17,\"autoClickerJitter\":5}}");
        ConfigManager.load(file);
        assertEquals(11, ConfigManager.autoClickerLeftCps);
        assertEquals(17, ConfigManager.autoClickerRightCps);
        assertEquals(3, ConfigManager.autoClickerJitter);
    }

    @Test void moduleResetRestoresOnlySelectedPreferencesAndCopiesMutableDefaults() {
        ConfigManager.zoomEnabled = true;
        ConfigManager.zoomFactor = 9;
        ConfigManager.hitOpacity = .73f;
        ConfigManager.resetSettings("zoom*");
        assertFalse(ConfigManager.zoomEnabled);
        assertEquals(4, ConfigManager.zoomFactor);
        assertEquals(.73f, ConfigManager.hitOpacity);

        var previous = ConfigManager.swordBlockingWhitelist;
        ConfigManager.resetSettings("swordBlockingWhitelist");
        assertNotSame(previous, ConfigManager.swordBlockingWhitelist);
        assertArrayEquals(new String[0], ConfigManager.swordBlockingWhitelist);

        assertThrows(IllegalArgumentException.class, () -> ConfigManager.resetSettings("hitOpacity", "nonexistent"));
        assertEquals(.73f, ConfigManager.hitOpacity);
    }

    @Test void locationVisualsMigratePartyPreferencesOnceThenPersistIndependently()throws Exception{
        var path=directory.resolve("sharing-visuals.json");
        Files.writeString(path,"{\"settings\":{\"partyEspEnabled\":false,\"sharingChamsEnabled\":true,\"partyEspColor\":1122867,\"partyEspStyle\":\"both\",\"partyNametagStyle\":\"vanilla\",\"partyNametagSize\":2,\"partyMaxDisplayDistance\":123,\"locationTracersEnabled\":true,\"locationTracerColor\":4478310}}");
        ConfigManager.load(path);assertEquals(1,ConfigManager.locationVisualsVersion);
        assertFalse(ConfigManager.locationEspEnabled);assertTrue(ConfigManager.locationChamsEnabled);assertEquals(0x112233,ConfigManager.locationEspColor);
        assertEquals("both",ConfigManager.locationEspStyle);assertEquals("vanilla",ConfigManager.locationNametagStyle);assertEquals(2,ConfigManager.locationNametagSize);assertEquals(123,ConfigManager.locationMaxDisplayDistance);
        assertTrue(ConfigManager.locationTracersEnabled);assertEquals(0x445566,ConfigManager.locationTracerColor);
        ConfigManager.locationEspEnabled=true;ConfigManager.locationChamsEnabled=false;ConfigManager.locationEspColor=0xABCDEF;ConfigManager.locationNametagSize=.7;ConfigManager.locationMaxDisplayDistance=99;
        ConfigManager.partyEspColor=0x556677;ConfigManager.partyMaxDisplayDistance=7;ConfigManager.save(path);
        ConfigManager.locationEspEnabled=false;ConfigManager.locationEspColor=0;ConfigManager.locationNametagSize=3;ConfigManager.partyEspColor=0;
        ConfigManager.load(path);assertTrue(ConfigManager.locationEspEnabled);assertFalse(ConfigManager.locationChamsEnabled);assertEquals(0xABCDEF,ConfigManager.locationEspColor);
        assertEquals(.7,ConfigManager.locationNametagSize);assertEquals(99,ConfigManager.locationMaxDisplayDistance);assertEquals(0x556677,ConfigManager.partyEspColor);assertEquals(7,ConfigManager.partyMaxDisplayDistance);
    }
    @Test void locationVisualValidationDoesNotChangeSharingConsent()throws Exception{
        var path=directory.resolve("location-visuals.json");ConfigManager.positionSharingEnabled=false;ConfigManager.positionSharingReceive=false;
        Files.writeString(path,"{\"settings\":{\"locationVisualsVersion\":1,\"locationEspStyle\":\"invalid\",\"locationNametagStyle\":\"invalid\",\"locationEspOpacity\":9,\"locationEspLineWidth\":-1,\"locationNametagSize\":100,\"locationMaxDisplayDistance\":-1,\"locationChamsEnabled\":true}}");
        ConfigManager.load(path);assertEquals("outline",ConfigManager.locationEspStyle);assertEquals("simple",ConfigManager.locationNametagStyle);
        assertEquals(.75,ConfigManager.locationEspOpacity);assertEquals(.5,ConfigManager.locationEspLineWidth);assertEquals(3,ConfigManager.locationNametagSize);assertEquals(0,ConfigManager.locationMaxDisplayDistance);
        assertFalse(ConfigManager.positionSharingEnabled);assertFalse(ConfigManager.positionSharingReceive);
    }
    @Test void backgroundSavesCaptureSettingsAndPersistTheLastEdit()throws Exception{
        var path=directory.resolve("queued.json");
        for(int i=0;i<30;i++){ConfigManager.nickTweaksNickChanger="Saved"+i;ConfigManager.queueSave(path);}
        ConfigManager.nickTweaksNickChanger="Unsaved";
        ConfigManager.awaitPendingSaves();
        var root=JsonParser.parseString(Files.readString(path)).getAsJsonObject();
        assertEquals("Saved29",root.getAsJsonObject("settings").get("nickTweaksNickChanger").getAsString());
        assertFalse(Files.exists(path.resolveSibling("queued.json.tmp")));
    }

    @Test void rankPersistsIndependentlyAndUnknownColorsFallBackToHypixelRed()throws Exception{
        var path=directory.resolve("rank.json");boolean old=ConfigManager.nickTweaksRankEnabled;String color=ConfigManager.nickTweaksRankPlusColor,type=ConfigManager.nickTweaksRankType;
        try{
            ConfigManager.nickTweaksRankEnabled=true;ConfigManager.nickTweaksRankPlusColor="dark_blue";ConfigManager.nickTweaksRankType="mvp_plus_plus";ConfigManager.nickTweaksRankTagColor="aqua";ConfigManager.save(path);
            ConfigManager.nickTweaksRankEnabled=false;ConfigManager.nickTweaksRankPlusColor="red";ConfigManager.nickTweaksRankType="mvp_plus";ConfigManager.load(path);
            assertTrue(ConfigManager.nickTweaksRankEnabled);assertEquals("dark_blue",ConfigManager.nickTweaksRankPlusColor);assertEquals("mvp_plus_plus",ConfigManager.nickTweaksRankType);assertEquals("aqua",ConfigManager.nickTweaksRankTagColor);
            Files.writeString(path,"{\"settings\":{\"nickTweaksRankPlusColor\":\"#123456\"}}");ConfigManager.load(path);assertEquals("red",ConfigManager.nickTweaksRankPlusColor);
        }finally{ConfigManager.nickTweaksRankEnabled=old;ConfigManager.nickTweaksRankPlusColor=color;ConfigManager.nickTweaksRankType=type;}
    }
    @Test void legacyNickMasterMigratesWithoutOverridingIndependentRankOnReload() throws Exception {
        var file = directory.resolve("rank-master.json");
        Files.writeString(file, "{\"version\":2,\"settings\":{\"disabledModules\":" + FeatureModules.Feature.NICK.bit() + "}}");
        ConfigManager.load(file);
        assertFalse(FeatureModules.enabled(FeatureModules.Feature.RANK));
        FeatureModules.set(FeatureModules.Feature.RANK, true);
        ConfigManager.save(file);
        FeatureModules.all(false);
        ConfigManager.load(file);
        assertTrue(FeatureModules.enabled(FeatureModules.Feature.RANK));
        assertFalse(FeatureModules.enabled(FeatureModules.Feature.NICK));
    }
    @Test void moduleMasterSwitchesRoundTripWithoutOverwritingFeaturePreferences()throws Exception{
        assertEquals(0,ConfigManager.disabledModules);var path=directory.resolve("modules.json");
        String oldStyle=ConfigManager.nickTweaksGradientStyle;FeatureModules.all(false);FeatureModules.set(FeatureModules.Feature.MAP,true);int mask=ConfigManager.disabledModules;ConfigManager.save(path);
        FeatureModules.all(true);ConfigManager.load(path);assertEquals(mask,ConfigManager.disabledModules);assertTrue(FeatureModules.enabled(FeatureModules.Feature.MAP));assertFalse(FeatureModules.enabled(FeatureModules.Feature.NICK));assertEquals(oldStyle,ConfigManager.nickTweaksGradientStyle);
    }
    @Test void damageRainbowSettingsPersistAndOlderConfigsKeepTheGradient()throws Exception{
        assertEquals("gradient",ConfigManager.damageSplashColorMode);assertEquals(1,ConfigManager.damageSplashRainbowSpeed);
        var path=directory.resolve("damage-rainbow.json");Files.writeString(path,"{\"settings\":{\"damageSplashStartColor\":1122867}}");ConfigManager.load(path);
        assertEquals("gradient",ConfigManager.damageSplashColorMode);assertEquals(0x112233,ConfigManager.damageSplashStartColor);
        ConfigManager.damageSplashColorMode="rainbow";ConfigManager.damageSplashRainbowSpeed=2.5;ConfigManager.save(path);
        ConfigManager.damageSplashColorMode="gradient";ConfigManager.damageSplashRainbowSpeed=1;ConfigManager.load(path);
        assertEquals("rainbow",ConfigManager.damageSplashColorMode);assertEquals(2.5,ConfigManager.damageSplashRainbowSpeed);
        Files.writeString(path,"{\"settings\":{\"damageSplashColorMode\":\"invalid\",\"damageSplashRainbowSpeed\":99}}");ConfigManager.load(path);
        assertEquals("gradient",ConfigManager.damageSplashColorMode);assertEquals(4,ConfigManager.damageSplashRainbowSpeed);
        Files.writeString(path,"{\"settings\":{\"damageSplashColorMode\":\"RAINBOW\",\"damageSplashRainbowSpeed\":-1}}");ConfigManager.load(path);
        assertEquals("rainbow",ConfigManager.damageSplashColorMode);assertEquals(0,ConfigManager.damageSplashRainbowSpeed);
    }
    @Test void snaplookDefaultsToBackViewAndSettingsPersist()throws Exception{
        assertTrue(ConfigManager.snaplookEnabled);assertEquals("back",ConfigManager.snaplookPerspective);
        var path=directory.resolve("snaplook.json");ConfigManager.snaplookEnabled=false;ConfigManager.snaplookPerspective="front";ConfigManager.save(path);
        ConfigManager.snaplookEnabled=true;ConfigManager.snaplookPerspective="back";ConfigManager.load(path);assertFalse(ConfigManager.snaplookEnabled);assertEquals("front",ConfigManager.snaplookPerspective);
        Files.writeString(path,"{\"settings\":{\"snaplookPerspective\":\"invalid\"}}");ConfigManager.load(path);assertEquals("back",ConfigManager.snaplookPerspective);
    }
    @Test void commandTooltipSwitchDefaultsOnAndPersists()throws Exception{
        assertTrue(ConfigManager.commandTooltipsEnabled);var path=directory.resolve("command-tooltip.json");
        ConfigManager.commandTooltipsEnabled=false;ConfigManager.save(path);ConfigManager.commandTooltipsEnabled=true;ConfigManager.load(path);assertFalse(ConfigManager.commandTooltipsEnabled);
    }
    @Test void partyChatSoundDefaultsOffAndRoundTripsWithItsOwnSettings()throws Exception{
        assertFalse(ConfigManager.partyChatSoundEnabled);assertEquals("minecraft:block.note_block.pling",ConfigManager.partyChatSound);
        assertEquals(.5,ConfigManager.partyChatSoundVolume);assertEquals(1,ConfigManager.partyChatSoundPitch);
        var path=directory.resolve("chat-sound.json");
        ConfigManager.partyChatSoundEnabled=true;ConfigManager.partyChatSound="custom:party/ding";ConfigManager.partyChatSoundVolume=.35;ConfigManager.partyChatSoundPitch=1.5;ConfigManager.save(path);
        ConfigManager.partyChatSoundEnabled=false;ConfigManager.partyChatSound="minecraft:ui.button.click";ConfigManager.partyChatSoundVolume=1;ConfigManager.partyChatSoundPitch=1;ConfigManager.load(path);
        assertTrue(ConfigManager.partyChatSoundEnabled);assertEquals("custom:party/ding",ConfigManager.partyChatSound);assertEquals(.35,ConfigManager.partyChatSoundVolume);assertEquals(1.5,ConfigManager.partyChatSoundPitch);
        Files.writeString(path,"{\"settings\":{\"partyChatSound\":\"bad id\",\"partyChatSoundVolume\":4,\"partyChatSoundPitch\":-2}}");ConfigManager.load(path);
        assertEquals("minecraft:block.note_block.pling",ConfigManager.partyChatSound);assertEquals(1,ConfigManager.partyChatSoundVolume);assertEquals(.5,ConfigManager.partyChatSoundPitch);
    }
    @Test void updateChecksDefaultOnAndThePreferencePersists()throws Exception{
        assertTrue(ConfigManager.updateCheckEnabled);var path=directory.resolve("updates.json");
        Files.writeString(path,"{\"settings\":{}}");ConfigManager.load(path);assertTrue(ConfigManager.updateCheckEnabled);
        ConfigManager.updateCheckEnabled=false;ConfigManager.save(path);ConfigManager.updateCheckEnabled=true;ConfigManager.load(path);assertFalse(ConfigManager.updateCheckEnabled);
    }
    @Test void sharingChamsAreOptionalAndSaveLocally()throws Exception{
        assertFalse(ConfigManager.sharingChamsEnabled);var path=directory.resolve("chams.json");
        ConfigManager.sharingChamsEnabled=true;ConfigManager.save(path);
        ConfigManager.sharingChamsEnabled=false;ConfigManager.load(path);
        assertTrue(ConfigManager.sharingChamsEnabled);
        assertFalse(Files.readString(path).contains("sharingChamsColor"));
    }
    @Test void vanillaSharingNametagsDefaultToSimpleAndPersistIndependently()throws Exception{
        assertEquals("simple",ConfigManager.partyNametagStyle);var path=directory.resolve("nametag-style.json");
        ConfigManager.partyNametagStyle="vanilla";ConfigManager.save(path);ConfigManager.partyNametagStyle="simple";ConfigManager.load(path);
        assertEquals("vanilla",ConfigManager.partyNametagStyle);assertEquals("fixed",ConfigManager.partyNametagMode);
        Files.writeString(path,"{\"settings\":{\"partyNametagStyle\":\"bad\"}}");ConfigManager.load(path);assertEquals("simple",ConfigManager.partyNametagStyle);
    }
    @Test void damageSplashAndLocationTracersStayOptionalAndPersistLocally()throws Exception{
        assertFalse(ConfigManager.damageSplashEnabled);assertFalse(ConfigManager.locationTracersEnabled);
        var path=directory.resolve("damage.json");ConfigManager.damageSplashEnabled=true;ConfigManager.damageSplashStyle="spiral";
        ConfigManager.damageSplashSymbol="🔥";ConfigManager.damageSplashStartColor=0x112233;ConfigManager.damageSplashEndColor=0xFFEEDD;
        ConfigManager.damageSplashCompact=true;ConfigManager.damageSplashBold=false;ConfigManager.damageSplashSize=1.75;ConfigManager.damageSplashDuration=2;
        ConfigManager.damageSplashStyleNormal=true;ConfigManager.damageSplashShadow=false;ConfigManager.damageSplashSeparator="underscore";
        ConfigManager.locationTracersEnabled=true;ConfigManager.locationTracerColor=0x123456;ConfigManager.save(path);
        ConfigManager.damageSplashEnabled=false;ConfigManager.damageSplashStyle="default";ConfigManager.damageSplashSymbol="";ConfigManager.locationTracersEnabled=false;
        ConfigManager.load(path);assertTrue(ConfigManager.damageSplashEnabled);assertEquals("spiral",ConfigManager.damageSplashStyle);assertEquals("🔥",ConfigManager.damageSplashSymbol);
        assertEquals(0x112233,ConfigManager.damageSplashStartColor);assertEquals(0xFFEEDD,ConfigManager.damageSplashEndColor);assertTrue(ConfigManager.damageSplashCompact);assertFalse(ConfigManager.damageSplashBold);
        assertEquals(1.75,ConfigManager.damageSplashSize);assertEquals(2,ConfigManager.damageSplashDuration);assertTrue(ConfigManager.damageSplashStyleNormal);assertFalse(ConfigManager.damageSplashShadow);assertEquals("underscore",ConfigManager.damageSplashSeparator);
        assertTrue(ConfigManager.locationTracersEnabled);assertEquals(0x123456,ConfigManager.locationTracerColor);assertFalse(ConfigManager.partyTracersEnabled);
        Files.writeString(path,"{\"settings\":{\"damageSplashStyle\":\"bad\",\"damageSplashSize\":100,\"damageSplashDuration\":-1,\"damageSplashSymbol\":\"ab\",\"damageSplashSeparator\":\"bad\"}}");
        ConfigManager.load(path);assertEquals("default",ConfigManager.damageSplashStyle);assertEquals(3,ConfigManager.damageSplashSize);assertEquals(.3,ConfigManager.damageSplashDuration);assertEquals("a",ConfigManager.damageSplashSymbol);assertEquals("comma",ConfigManager.damageSplashSeparator);
    }
    @Test void nearbyNametagHidingDefaultsToEightAndPersistsIndependentlyOfOtherPartySettings()throws Exception{
        assertEquals(8,ConfigManager.partyNametagHideDistance);var path=directory.resolve("nearby-nametags.json");
        ConfigManager.partyNametagHideDistance=12;ConfigManager.save(path);ConfigManager.partyNametagHideDistance=0;ConfigManager.load(path);
        assertEquals(12,ConfigManager.partyNametagHideDistance);assertTrue(ConfigManager.partyShowNames);assertTrue(ConfigManager.partyEspEnabled);assertEquals(0,ConfigManager.partyMaxDisplayDistance);
        ConfigManager.partyNametagHideDistance=0;ConfigManager.save(path);ConfigManager.partyNametagHideDistance=8;ConfigManager.load(path);assertEquals(0,ConfigManager.partyNametagHideDistance);
        Files.writeString(path,"{\"settings\":{\"partyNametagHideDistance\":-10}}");ConfigManager.load(path);assertEquals(0,ConfigManager.partyNametagHideDistance);
        Files.writeString(path,"{\"settings\":{\"partyNametagHideDistance\":99999999}}");ConfigManager.load(path);assertEquals(30000000,ConfigManager.partyNametagHideDistance);
    }
    @Test void localP2pPortDefaultsToAutomaticPersistsAndRejectsOutOfRangeValues()throws Exception{
        assertEquals(0,ConfigManager.getSyncP2pPort());var path=directory.resolve("p2p-port.json");
        for(int port:new int[]{1,45566,65535,0}){
            ConfigManager.syncP2pPort=port;ConfigManager.save(path);ConfigManager.syncP2pPort=12345;ConfigManager.load(path);
            assertEquals(port,ConfigManager.getSyncP2pPort());
        }
        for(int port:new int[]{-1,65536,Integer.MAX_VALUE}){
            Files.writeString(path,"{\"settings\":{\"syncP2pPort\":"+port+"}}");ConfigManager.load(path);assertEquals(0,ConfigManager.syncP2pPort);
        }
    }
    @Test void locationSharingDefaultsOffAndSelectedRecipientsSurviveRestart() throws Exception {
        assertFalse(ConfigManager.positionSharingEnabled);assertFalse(ConfigManager.positionSharingReceive);
        var path=directory.resolve("location-sharing.json");var id=UUID.randomUUID();
        ConfigManager.positionSharingEnabled=true;ConfigManager.positionSharingReceive=true;ConfigManager.positionSharingMode="selected";
        ConfigManager.positionSharingTargets=List.of(new PlayerBlocklist.Entry(id,"Alice"),new PlayerBlocklist.Entry(null,"Bob"));ConfigManager.save(path);
        ConfigManager.positionSharingEnabled=false;ConfigManager.positionSharingReceive=false;ConfigManager.positionSharingMode="public";ConfigManager.positionSharingTargets=List.of();
        ConfigManager.load(path);assertTrue(ConfigManager.positionSharingEnabled);assertTrue(ConfigManager.positionSharingReceive);assertEquals("selected",ConfigManager.positionSharingMode);
        assertEquals(id,ConfigManager.positionSharingTargets.getFirst().uuid());assertEquals("Bob",ConfigManager.positionSharingTargets.getLast().account());
        Files.writeString(path,"{\"settings\":{\"positionSharingMode\":\"invalid\",\"positionSharingTargets\":[{\"account\":\"ab\"},{\"account\":\"bad name\"}]}}");
        ConfigManager.load(path);assertEquals("selected",ConfigManager.positionSharingMode);assertTrue(ConfigManager.positionSharingTargets.isEmpty());
    }
    @Test void nicknameBlocksRoundTripAsLocalAccountNamesAndStableIdentities() throws Exception {
        var path=directory.resolve("nickname-blocks.json");
        var uuid=UUID.fromString("12345678-1234-4234-8234-123456789abc");
        var expected=List.of(new com.customcosmetics.config.PlayerBlocklist.Entry(null,"Alice"),new com.customcosmetics.config.PlayerBlocklist.Entry(uuid,"Bob"));
        ConfigManager.nickTweaksBlockedPlayers=expected;ConfigManager.accessoriesBlockedPlayers=List.of(expected.getLast());ConfigManager.capeBlockedPlayers=List.of(expected.getFirst());ConfigManager.save(path);ConfigManager.nickTweaksBlockedPlayers=List.of();ConfigManager.accessoriesBlockedPlayers=List.of();ConfigManager.capeBlockedPlayers=List.of();ConfigManager.load(path);
        assertEquals(expected,ConfigManager.nickTweaksBlockedPlayers);
        assertEquals(List.of(expected.getLast()),ConfigManager.accessoriesBlockedPlayers);
        assertEquals(List.of(expected.getFirst()),ConfigManager.capeBlockedPlayers);
        Files.writeString(path,"{\"settings\":{\"nickTweaksBlockedPlayers\":[null,{\"account\":\"Bad Name\"},{\"account\":\" Alice \"},{\"account\":\"ALICE\"}]}}");
        ConfigManager.load(path);assertEquals(List.of(expected.getFirst()),ConfigManager.nickTweaksBlockedPlayers);
    }
    @Test void namesOnlyEspStylePersistsWithoutDisablingPositionSharing() throws Exception {
        var path=directory.resolve("party-names-only.json");
        ConfigManager.partyEspEnabled=true;ConfigManager.partyEspStyle="none";ConfigManager.save(path);
        ConfigManager.partyEspStyle="outline";ConfigManager.load(path);
        assertEquals("none",ConfigManager.partyEspStyle);assertTrue(ConfigManager.partyEspEnabled);
        assertTrue(com.customcosmetics.features.party.PartyFeatures.sharingPositions());
        assertTrue(ConfigManager.partyShowNames);assertTrue(ConfigManager.partyFarMarkers);
    }
    @Test void retiredP2pFlagDoesNotPreventLoadingAnAutomaticPort() throws Exception {
        var path = directory.resolve("party-p2p.json");
        Files.writeString(path, "{\"partyP2pEnabled\":false,\"syncP2pPort\":0}");
        ConfigManager.load(path);
        assertEquals(0, ConfigManager.getSyncP2pPort());
    }

    @Test void tracersAreOptionalAndSaveTheirOwnColor() throws Exception {
        assertFalse(ConfigManager.partyTracersEnabled);var path=directory.resolve("party-tracers.json");
        ConfigManager.partyTracersEnabled=true;ConfigManager.partyTracerColor=0x12ABEF;ConfigManager.save(path);
        ConfigManager.partyTracersEnabled=false;ConfigManager.partyTracerColor=0;ConfigManager.load(path);
        assertTrue(ConfigManager.partyTracersEnabled);assertEquals(0x12ABEF,ConfigManager.partyTracerColor);
        assertEquals(0xFFA6CF,ConfigManager.partyEspColor);
    }
    @Test void partySettingsDefaultOnAndRoundTripWithValidatedRenderingBounds() throws Exception {
        assertTrue(ConfigManager.partyEspEnabled);assertTrue(ConfigManager.partyChatEnabled);
        assertEquals("`",ConfigManager.partyChatPrefix);assertEquals("fixed",ConfigManager.partyNametagMode);assertEquals(1,ConfigManager.partyNametagSize);
        var path=directory.resolve("party.json");
        ConfigManager.partyEspEnabled=true;ConfigManager.partyChatEnabled=true;ConfigManager.partyEspStyle="both";
        ConfigManager.partyEspColor=0x12ABEF;ConfigManager.partyEspOpacity=.35;ConfigManager.partyEspLineWidth=2.5;
        ConfigManager.partyFarMarkers=false;ConfigManager.partyShowNames=false;ConfigManager.partyChatPrefix="!!";
        ConfigManager.partyNametagMode="distance";ConfigManager.partyNametagSize=1.7;ConfigManager.save(path);
        ConfigManager.partyEspEnabled=false;ConfigManager.partyChatEnabled=false;ConfigManager.partyEspStyle="fill";
        ConfigManager.partyEspColor=0;ConfigManager.partyEspOpacity=.1;ConfigManager.partyEspLineWidth=1;
        ConfigManager.partyFarMarkers=true;ConfigManager.partyShowNames=true;ConfigManager.partyChatPrefix="`";
        ConfigManager.partyNametagMode="fixed";ConfigManager.partyNametagSize=1;ConfigManager.load(path);
        assertTrue(ConfigManager.partyEspEnabled);assertTrue(ConfigManager.partyChatEnabled);assertEquals("both",ConfigManager.partyEspStyle);
        assertEquals(0x12ABEF,ConfigManager.partyEspColor);assertEquals(.35,ConfigManager.partyEspOpacity);assertEquals(2.5,ConfigManager.partyEspLineWidth);
        assertFalse(ConfigManager.partyFarMarkers);assertFalse(ConfigManager.partyShowNames);
        assertEquals("!!",ConfigManager.partyChatPrefix);assertEquals("distance",ConfigManager.partyNametagMode);assertEquals(1.7,ConfigManager.partyNametagSize);
        Files.writeString(path,"{\"settings\":{\"partyEspStyle\":\"invalid\",\"partyEspOpacity\":-2,\"partyEspLineWidth\":100,\"partyNametagMode\":\"invalid\",\"partyNametagSize\":100}}");ConfigManager.load(path);
        assertEquals("outline",ConfigManager.partyEspStyle);assertEquals(.05,ConfigManager.partyEspOpacity);assertEquals(4,ConfigManager.partyEspLineWidth);
        assertEquals("fixed",ConfigManager.partyNametagMode);assertEquals(3,ConfigManager.partyNametagSize);
    }
    @Test void explicitPartyOptOutAndEmptyChatPrefixRemainSaved() throws Exception {
        var path=directory.resolve("party-opt-out.json");ConfigManager.partyEspEnabled=false;ConfigManager.partyChatEnabled=false;ConfigManager.partyChatPrefix="";ConfigManager.save(path);
        ConfigManager.partyEspEnabled=true;ConfigManager.partyChatEnabled=true;ConfigManager.partyChatPrefix="`";ConfigManager.load(path);
        assertFalse(ConfigManager.partyEspEnabled);assertFalse(ConfigManager.partyChatEnabled);assertEquals("",ConfigManager.partyChatPrefix);
    }
    @Test void partyConnectionNoticesHaveTheirOwnSavedSwitch() throws Exception {
        assertTrue(ConfigManager.partyConnectionNotifications);var path=directory.resolve("party-notices.json");
        ConfigManager.partyConnectionNotifications=false;ConfigManager.save(path);ConfigManager.partyConnectionNotifications=true;ConfigManager.load(path);
        assertFalse(ConfigManager.partyConnectionNotifications);assertTrue(ConfigManager.partyEspEnabled);assertTrue(ConfigManager.partyChatEnabled);
    }
    @Test void partyDisplayDistanceDefaultsToUnlimitedAndRoundTripsIndependently() throws Exception {
        assertEquals(0,ConfigManager.partyMaxDisplayDistance);var path=directory.resolve("party-distance.json");
        ConfigManager.partyMaxDisplayDistance=128;ConfigManager.save(path);ConfigManager.partyMaxDisplayDistance=0;ConfigManager.load(path);assertEquals(128,ConfigManager.partyMaxDisplayDistance);
        Files.writeString(path,"{\"settings\":{\"partyMaxDisplayDistance\":-1}}");ConfigManager.load(path);assertEquals(0,ConfigManager.partyMaxDisplayDistance);
        Files.writeString(path,"{\"settings\":{\"partyMaxDisplayDistance\":99999999}}");ConfigManager.load(path);assertEquals(30000000,ConfigManager.partyMaxDisplayDistance);
    }
    @Test void accessoriesRoundTripPreservesDisabledDraftsAndIndependentColors() throws Exception {
        var path=directory.resolve("accessories.json");
        var expected=com.customcosmetics.features.accessories.AccessoriesSettings.NONE.with("wings",com.customcosmetics.features.accessories.AccessoriesSettings.WINGS.enabled(true).color(0x123456)).with("ears",com.customcosmetics.features.accessories.AccessoriesSettings.EARS.scale(1.5));
        ConfigManager.accessories=expected;ConfigManager.save(path);ConfigManager.accessories=com.customcosmetics.features.accessories.AccessoriesSettings.NONE;ConfigManager.load(path);assertEquals(expected,ConfigManager.accessories);
        var extra=expected.with("hat",expected.part("hat").enabled(true).style("witch").color(0xDDBBCC)).with("tail",expected.part("tail").enabled(true).style("kitsune"));
        ConfigManager.accessories=extra;ConfigManager.save(path);ConfigManager.accessories=com.customcosmetics.features.accessories.AccessoriesSettings.NONE;ConfigManager.load(path);assertEquals(extra,ConfigManager.accessories);
    }
    @Test void playerSizeSettingsRoundTripAndInvalidAxesCannotEnterRendering() throws Exception {
        var path=directory.resolve("player-size.json");ConfigManager.playerSizeEnabled=true;ConfigManager.playerSizeX=.5;ConfigManager.playerSizeY=.75;ConfigManager.playerSizeZ=1.25;
        ConfigManager.save(path);ConfigManager.playerSizeEnabled=false;ConfigManager.playerSizeX=ConfigManager.playerSizeY=ConfigManager.playerSizeZ=1;ConfigManager.load(path);
        assertTrue(ConfigManager.playerSizeEnabled);assertEquals(.5,ConfigManager.playerSizeX);assertEquals(.75,ConfigManager.playerSizeY);assertEquals(1.25,ConfigManager.playerSizeZ);
        Files.writeString(path,"{\"settings\":{\"playerSizeX\":-2,\"playerSizeY\":100}}");ConfigManager.load(path);assertEquals(.1,ConfigManager.playerSizeX);assertEquals(3,ConfigManager.playerSizeY);
    }
    @Test void segmentedGradientConfigurationLoadsTypedRangesAndPreservesTheirColors() throws Exception {
        var path=directory.resolve("segments.json");
        var segments=List.of(new com.customcosmetics.features.nickname.NicknameSegments.Segment(1,4,0xED69E8,0x916BE8),new com.customcosmetics.features.nickname.NicknameSegments.Segment(5,6,0x43D6EC,0x549FF5));
        ConfigManager.nickTweaksGradientStyle="segmented";ConfigManager.nickTweaksGradientSegments=segments;ConfigManager.save(path);
        ConfigManager.nickTweaksGradientStyle="smooth";ConfigManager.nickTweaksGradientSegments=List.of();ConfigManager.load(path);
        assertEquals("segmented",ConfigManager.nickTweaksGradientStyle);assertEquals(segments,ConfigManager.nickTweaksGradientSegments);
        assertThrows(UnsupportedOperationException.class,()->ConfigManager.nickTweaksGradientSegments.clear());
    }
    @Test void offlineAndBlockingAdjustmentsRoundTrip() throws Exception {
        var path=directory.resolve("studio.json");
        ConfigManager.offlineMode=true;
        ConfigManager.blockingX=.2;ConfigManager.blockingY=-.3;ConfigManager.blockingZ=.4;
        ConfigManager.blockingRotationX=15;ConfigManager.blockingRotationY=-25;ConfigManager.blockingRotationZ=35;
        ConfigManager.save(path);
        ConfigManager.offlineMode=false;
        com.customcosmetics.features.blocking.BlockingAdjustment.reset();
        ConfigManager.load(path);
        assertTrue(ConfigManager.offlineMode);
        assertEquals(.2,ConfigManager.blockingX);assertEquals(-.3,ConfigManager.blockingY);assertEquals(.4,ConfigManager.blockingZ);
        assertEquals(15,ConfigManager.blockingRotationX);assertEquals(-25,ConfigManager.blockingRotationY);assertEquals(35,ConfigManager.blockingRotationZ);
    }
    @Test void nicknameGradientOptionsRoundTripAndInvalidStylesFallBackSafely() throws Exception {
        var path=directory.resolve("shimmer.json");
        ConfigManager.nickTweaksGradientStyle="shimmer";ConfigManager.nickTweaksShimmerSpeed=1.6;
        ConfigManager.nickTweaksShimmerSize=.35;ConfigManager.nickTweaksShimmerInterval=4.7;
        ConfigManager.nickTweaksShimmerColor=0x0055FF;ConfigManager.nickTweaksShimmerHighlightColor=0x66DDFF;
        ConfigManager.save(path);ConfigManager.nickTweaksShimmerColor=0;ConfigManager.nickTweaksShimmerHighlightColor=0;ConfigManager.nickTweaksGradientStyle="character";ConfigManager.nickTweaksShimmerSpeed=0;
        ConfigManager.load(path);assertEquals("shimmer",ConfigManager.nickTweaksGradientStyle);assertEquals(1.6,ConfigManager.nickTweaksShimmerSpeed);
        assertEquals(.35,ConfigManager.nickTweaksShimmerSize);assertEquals(4.7,ConfigManager.nickTweaksShimmerInterval);
        assertEquals(0x0055FF,ConfigManager.nickTweaksShimmerColor);assertEquals(0x66DDFF,ConfigManager.nickTweaksShimmerHighlightColor);
        Files.writeString(path,"{\"settings\":{\"nickTweaksGradientStyle\":\"unexpected\",\"nickTweaksShimmerSpeed\":90}}");
        ConfigManager.load(path);assertEquals("character",ConfigManager.nickTweaksGradientStyle);assertEquals(4,ConfigManager.nickTweaksShimmerSpeed);
    }
    @Test void swingSpeedDefaultAndResetMatchNoammsNeutralZeroRatherThanTheAxesUnitMultiplier() {
        ConfigManager.resetAnimations(); assertEquals(0,ConfigManager.animationSwingSpeed);
        assertEquals(1,ConfigManager.animationSwingX); assertEquals(1,ConfigManager.animationSwingY); assertEquals(1,ConfigManager.animationSwingZ);
        ConfigManager.animationSwingSpeed = 1; ConfigManager.resetAnimations(); assertEquals(0,ConfigManager.animationSwingSpeed);
    }
    @TempDir Path directory;
    @Test void languageAndFontSettingsPersist()throws Exception{
        var path=directory.resolve("interface.json");
        ConfigManager.uiLanguage="zh_cn";ConfigManager.uiFontPath="sample.ttf";ConfigManager.uiFontSize=10.5f;ConfigManager.uiFontSpacing=.4f;ConfigManager.save(path);
        ConfigManager.uiLanguage="en_us";ConfigManager.uiFontPath="";ConfigManager.load(path);
        assertEquals("zh_cn",ConfigManager.uiLanguage);assertEquals("sample.ttf",ConfigManager.uiFontPath);assertEquals(10.5f,ConfigManager.uiFontSize);assertEquals(.4f,ConfigManager.uiFontSpacing);
        Files.writeString(path,"{\"settings\":{\"uiFont\":\"unknown\"}}");ConfigManager.load(path);assertEquals("",ConfigManager.uiFontPath);
    }

    @Test void gameFontsAreOptInAndKeepExplicitSelections() throws Exception {
        var path = directory.resolve("game-font.json");
        ConfigManager.resetSettings("useFontInGame");
        assertFalse(ConfigManager.useFontInGame);
        Files.writeString(path, """
            {"version":3,"settings":{"useFontInGame":true,"uiFontSettings":{"path":"settings.ttf"}}}
            """);
        ConfigManager.load(path);
        assertFalse(ConfigManager.useFontInGame);
        assertEquals("", ConfigManager.fontPreference(com.customcosmetics.gui.UiFonts.Profile.DEFAULT).path());
        assertEquals("settings.ttf", ConfigManager.fontPreference(com.customcosmetics.gui.UiFonts.Profile.SETTINGS).path());

        ConfigManager.useFontInGame = true;
        ConfigManager.save(path);
        ConfigManager.useFontInGame = false;
        ConfigManager.load(path);
        assertTrue(ConfigManager.useFontInGame);

        Files.writeString(path, """
            {"version":3,"settings":{"useFontInGame":true,"uiFontEnglish":{"path":"selected.ttf"}}}
            """);
        ConfigManager.load(path);
        assertTrue(ConfigManager.useFontInGame);
    }
    @Test
    void builtInFontDefaultsToModSettingsAndPreservesExplicitSelections() throws Exception {
        var game = com.customcosmetics.gui.UiFonts.Profile.DEFAULT;
        var modSettings = com.customcosmetics.gui.UiFonts.Profile.SETTINGS;
        var path = directory.resolve("font-default.json");
        for (String value : java.util.List.of("", "csb-work-sans-latin.ttf", "csb-game-font", "sample.ttf")) {
            var settings = new com.google.gson.JsonObject();
            settings.addProperty("uiFontPath", value);
            var settingsFont = new com.google.gson.JsonObject();
            settingsFont.addProperty("path", value);
            settings.add("uiFontSettings", settingsFont);
            var root = new com.google.gson.JsonObject();
            root.add("settings", settings);
            Files.writeString(path, root.toString());
            ConfigManager.load(path);
            String expected = value.equals("csb-work-sans-latin.ttf") ? "csb-regular.ttf" : value;
            assertEquals(expected, ConfigManager.fontPreference(game).path());
            assertEquals(expected.isBlank() ? "csb-regular.ttf" : expected, ConfigManager.fontPreference(modSettings).path());
            assertEquals("", ConfigManager.fontPreference(com.customcosmetics.gui.UiFonts.Profile.ENGLISH).path());
            assertEquals("", ConfigManager.fontPreference(com.customcosmetics.gui.UiFonts.Profile.CHINESE).path());
        }
    }

    @Test void nicknameIsLimitedWhenReadingAndSavingConfiguration() throws Exception {
        var path = directory.resolve("config.json");
        String value = "&d" + "昵称".repeat(30);
        ConfigManager.nickTweaksNickChanger = value; ConfigManager.save(path);
        assertEquals(value.substring(0,30), ConfigManager.nickTweaksNickChanger);
        assertEquals(value.substring(0,30), JsonParser.parseString(Files.readString(path)).getAsJsonObject()
            .getAsJsonObject("settings").get("nickTweaksNickChanger").getAsString());
        Files.writeString(path,"{\"settings\":{\"nickTweaksNickChanger\":\"" + value + "\"}}");
        ConfigManager.load(path); assertEquals(value.substring(0,30), ConfigManager.nickTweaksNickChanger);
    }
    private final Map<Field,Object> original = new HashMap<>();
    @BeforeEach void isolate() throws Exception {
        for (var field : ConfigManager.class.getFields()) if (Modifier.isStatic(field.getModifiers())) original.put(field,field.get(null));
    }
    @AfterEach void restore() throws Exception { for (var entry : original.entrySet()) entry.getKey().set(null,entry.getValue()); }
    @Test void freshDefaultsDisableRemoteListFilteringAndNotificationsAndUseThePublicDomain() {
        assertFalse(ConfigManager.swordBlockingListsApplyToOthers); assertFalse(ConfigManager.syncNotifications);
        assertEquals("cc.toryhi.com",ConfigManager.syncServerIp); assertEquals("cc.toryhi.com",ConfigManager.syncUdpHost);
        assertEquals(443,ConfigManager.syncServerPort); assertEquals(25578,ConfigManager.syncUdpPort);
        assertTrue(ConfigManager.syncServerHttps); assertTrue(ConfigManager.syncServerSni); assertEquals("auto",ConfigManager.syncBlockingTransport);
    }
    @Test void mainConfigurationDoesNotSaveConnectionsOrDuplicateFriends() throws Exception {
        var path = directory.resolve("config.json"); ConfigManager.save(path);
        var settings = JsonParser.parseString(Files.readString(path)).getAsJsonObject().getAsJsonObject("settings");
        for (String key : new String[]{"syncServerIp","syncServerPort","syncServerHttps","syncServerSni","syncUdpHost","syncUdpPort","smolFriendList","smolFriendsEnabled"})
            assertFalse(settings.has(key),key);
        for (String key : new String[]{"syncEnabled","syncNotifications","syncProxyHost","syncProxyPort","syncProxyAuth","syncProxyFallbackDirect","syncProxySource"})
            assertTrue(settings.has(key),key);
        assertFalse(Files.readString(path).toLowerCase().contains("baity"));
    }
    @Test void mainConfigurationCannotOverrideTheRuntimeService() throws Exception {
        var path = directory.resolve("config.json");
        Files.writeString(path,"{\"settings\":{\"syncServerIp\":\"unexpected.example\",\"syncServerPort\":1,\"syncServerHttps\":false,\"syncServerSni\":true,\"syncUdpHost\":\"unexpected.example\",\"syncUdpPort\":2}}");
        var before = RemoteServerConfig.current(); ConfigManager.load(path); assertEquals(before,RemoteServerConfig.current());
    }
    @Test void cosmeticAnimationListsAndDeveloperSettingsRoundTrip() throws Exception {
        var path = directory.resolve("config.json");
        ConfigManager.swordBlockingListsApplyToOthers = true; ConfigManager.syncNotifications = true;
        ConfigManager.animationItemScale = 1.7; ConfigManager.animationX = .3;
        ConfigManager.animationDisableHandMove = true; ConfigManager.animationTerminatorOnly = true;
        ConfigManager.swordBlockingListMode = "whitelist";
        ConfigManager.swordBlockingBlacklist = new String[]{"skyblock:ASPECT_OF_THE_VOID"};
        ConfigManager.swordBlockingWhitelist = new String[]{"minecraft:bow","skyblock:TERMINATOR"};
        ConfigManager.syncProxyHost = "127.0.0.1"; ConfigManager.syncProxyPort = 7890;
        ConfigManager.syncProxyAuth = "test:fixture"; ConfigManager.syncProxyFallbackDirect = false; ConfigManager.syncProxySource = "manual";
        ConfigManager.save(path); ConfigManager.resetAnimations();
        ConfigManager.swordBlockingListsApplyToOthers = false; ConfigManager.syncNotifications = false;
        ConfigManager.swordBlockingListMode = "off"; ConfigManager.swordBlockingWhitelist = new String[0];
        ConfigManager.syncProxyHost = ""; ConfigManager.syncProxyPort = 0; ConfigManager.syncProxyAuth = "";
        ConfigManager.syncProxyFallbackDirect = true; ConfigManager.syncProxySource = "none";
        ConfigManager.load(path);
        assertTrue(ConfigManager.swordBlockingListsApplyToOthers); assertTrue(ConfigManager.syncNotifications);
        assertEquals(1.7,ConfigManager.animationItemScale); assertEquals(.3,ConfigManager.animationX);
        assertTrue(ConfigManager.animationDisableHandMove); assertTrue(ConfigManager.animationTerminatorOnly);
        assertEquals("whitelist",ConfigManager.swordBlockingListMode);
        assertArrayEquals(new String[]{"minecraft:bow","skyblock:TERMINATOR"},ConfigManager.swordBlockingWhitelist);
        assertEquals("127.0.0.1",ConfigManager.syncProxyHost); assertEquals(7890,ConfigManager.syncProxyPort);
        assertEquals("test:fixture",ConfigManager.syncProxyAuth); assertFalse(ConfigManager.syncProxyFallbackDirect); assertEquals("manual",ConfigManager.syncProxySource);
    }
    @Test void invalidFeatureValuesAreClampedWithoutChangingConnections() throws Exception {
        var path = directory.resolve("config.json"); var endpoint = RemoteServerConfig.current();
        Files.writeString(path,"{\"settings\":{\"animationItemScale\":-3,\"animationX\":12,\"animationSwingSpeed\":10,\"smolLimbSwingSpeed\":99,\"syncRefreshIntervalSeconds\":2}}");
        ConfigManager.load(path); assertEquals(.1,ConfigManager.animationItemScale); assertEquals(2,ConfigManager.animationX);
        assertEquals(1,ConfigManager.animationSwingSpeed); assertEquals(5,ConfigManager.smolLimbSwingSpeed);
        assertEquals(30,ConfigManager.syncRefreshIntervalSeconds); assertEquals(endpoint,RemoteServerConfig.current());
    }
    @Test void blockingPreferencesAreIndependent() throws Exception {
        var path = directory.resolve("config.json"); ConfigManager.swordBlockingEnabled = true; ConfigManager.swordBlockingSyncEnabled = false;
        ConfigManager.save(path); ConfigManager.swordBlockingEnabled = false; ConfigManager.swordBlockingSyncEnabled = true;
        ConfigManager.load(path); assertTrue(ConfigManager.swordBlockingEnabled); assertFalse(ConfigManager.swordBlockingSyncEnabled);
    }
    @Test void firstPersonStylePersistsLocallyAndUnknownValuesFallBackToDefault() throws Exception {
        var path = directory.resolve("config.json");
        ConfigManager.swordBlockingStyle = "jigsaw"; ConfigManager.save(path);
        ConfigManager.swordBlockingStyle = "default"; ConfigManager.load(path); assertEquals("jigsaw",ConfigManager.swordBlockingStyle);
        Files.writeString(path,"{\"settings\":{\"swordBlockingStyle\":\"nonexistent\"}}");
        ConfigManager.load(path); assertEquals("default",ConfigManager.swordBlockingStyle);
    }
}
