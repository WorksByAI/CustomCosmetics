package com.customcosmetics.gui;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SettingsCatalogTest {
    @Test void activitySearchFindsTheProfitTracker() {
        for (String query : new String[]{"Activities", "Fishing", "钓鱼", "仅专属掉落"})
            assertTrue(SettingsCatalog.find(query).stream().anyMatch(entry -> entry.page().equals("MINING_PROFIT")
                && entry.title().equals("Activities")),query);
    }

    @Test void catalogueCoversEveryStudioSectionIncludingModuleControls() {
        for (String page : new String[]{"SIZE", "NICK", "COLOR", "CHROMA", "PRESETS", "ANIMATIONS", "DAMAGE",
            "ITEMS", "ACCESSORIES", "CAPE", "AVATAR", "PARTY", "SKINS", "MAP", "SYNC", "MODULES"}) {
            assertTrue(SettingsCatalog.entries().stream().anyMatch(entry -> entry.page().equals(page)), page);
        }
        assertTrue(SettingsCatalog.find("模块").stream().anyMatch(entry -> entry.page().equals("MODULES")));
        assertTrue(SettingsCatalog.find("地图替换材质").stream().anyMatch(entry -> entry.title().equals("Replace Materials")));
    }
    @Test void avatarPositionIsSearchableInBothLanguages() {
        for (String query : new String[]{"Avatar Position", "头像位置", "Above Head", "头顶", "Left of Nametag", "名牌左侧",
                "Right of Nametag", "名牌右侧"})
            assertTrue(SettingsCatalog.find(query).stream().anyMatch(e -> e.page().equals("AVATAR")), query);
    }
    @Test void inputHudSearchRoutesToTheRequestedMetric() {
        for (String[] sample : new String[][]{
            {"FPS 刷新间隔", "Performance HUD", "FPS Update Interval"},
            {"TPS 刷新间隔", "Performance HUD", "TPS Update Interval"},
            {"延迟刷新间隔", "Performance HUD", "Ping Update Interval"},
            {"边框", "Performance HUD", "Border"}, {"CPS 边框粗细", "CPS", "Border Thickness"},
            {"Keystrokes Border Color", "Keystrokes", "Border Color"}, {"按键 边框颜色", "Keystrokes", "Border Color"},
            {"显示 CPS", "CPS", "Show CPS"}, {"每秒点击数", "CPS", "Show CPS"}, {"#total", "CPS", "Value Format"},
            {"Show Keystrokes", "Keystrokes", "Show Keystrokes"}, {"按键显示", "Keystrokes", "Show Keystrokes"},
            {"WASD", "Keystrokes", "Movement Keys"}, {"鼠标按键", "Keystrokes", "CPS on Mouse Buttons"},
            {"按下时的背景不透明度", "Keystrokes", "Pressed Background Opacity"}})
            assertTrue(SettingsCatalog.find(sample[0]).stream().anyMatch(e -> e.page().equals("PERFORMANCE_HUD")
                && e.section().equals(sample[1]) && e.title().equals(sample[2])), sample[0]);
    }
    @Test void reorganizedSettingsOpenTheirNewDestinations() {
        for (String[] item : new String[][]{
            {"Vanilla Fixes","VANILLA_FIX"}, {"Source Text","TEXT_REPLACEMENTS"}, {"Customize Text Colors","TEXT_REPLACEMENTS"},
            {"Source Color","TEXT_REPLACEMENTS"}, {"Hide My Name","NICK_HIDER"}, {"Custom Rank","RANK"}})
            assertTrue(SettingsCatalog.find(item[0]).stream().anyMatch(entry -> entry.page().equals(item[1])
                && entry.title().equals(item[0])), item[0]);
        assertFalse(SettingsCatalog.entries().stream().anyMatch(entry -> entry.page().equals("TEXT_COLORS")));
    }
    @Test void hiddenConditionalSettingsRemainDiscoverableWithGuidance() {
        for (String title : new String[]{"Shimmer Size", "Edit Gradient Segments", "Terminator Only", "Swing Speed",
            "Rainbow Speed", "Gradient Start", "Start Hue"}) {
            assertTrue(SettingsCatalog.find(title).stream().anyMatch(entry -> entry.title().equals(title)
                && entry.description().startsWith("Requires ")), title);
        }
    }
    @Test void changingDisplayValuesResolveToTheSameActualControl() {
        assertTrue(SettingsSearch.sameSetting("Chat Sound: Note Block", "Chat Sound"));
        assertTrue(SettingsSearch.sameSetting("Gradient Style: Shimmer", "Gradient Style"));
        assertFalse(SettingsSearch.sameSetting("Show Names", "Show Shared Positions"));
    }
    @Test void selectedCreatureChoicesKeepTheirExactSearchDestination() {
        assertTrue(SettingsSearch.sameSetting("✓ Player", "Player"));
        assertTrue(SettingsSearch.sameSetting("✓ Chicken", "Chicken"));
        assertTrue(SettingsSearch.sameSetting("Chicken", "Chicken"));
        assertFalse(SettingsSearch.sameSetting("✓ Chicken", "Player"));
        assertFalse(SettingsSearch.sameSetting("✓Chicken", "Chicken"));
        assertFalse(SettingsSearch.sameSetting("Chicken ✓", "Chicken"));
        for (String title : new String[]{"Player", "Chicken", "Ender Dragon", "Warden", "Sulfur Cube"})
            assertTrue(SettingsCatalog.find(title).stream().anyMatch(entry -> entry.page().equals("SIZE")
                && SettingsSearch.sameSetting("✓ " + title, entry.title())), title);
    }
    @Test void blockingStyleOptionNamesResolveToTheirDropdown() {
        var results = SettingsCatalog.find("Jigsaw");
        assertEquals(1, results.size());
        assertEquals("Blocking Style", results.getFirst().title());
        assertEquals("ANIMATIONS", results.getFirst().page());
        assertTrue(SettingsCatalog.find("Default").stream().anyMatch(entry -> entry.title().equals("Blocking Style")));
        assertEquals(1, SettingsCatalog.entries().stream().filter(entry -> entry.page().equals("ANIMATIONS")
            && entry.title().equals("Blocking Style")).count());
    }
    @Test void nativeSearchQueriesKeepTheirSpecificPageDestinations() {
        String[][] cases = {
            {"防止服务器关闭界面", "Prevent Closing Screens", "PREVENT_CLOSING_SCREENS"},
            {"静态彩虹", "Static Chroma", "CHROMA"},
            {"起始色相", "Start Hue", "CHROMA"},
            {"location tracer", "Location Tracers", "LOCATION_SHARING"},
            {"伤害 大小", "Size", "DAMAGE"},
            {"鎏金大小", "Shimmer Size", "COLOR"},
            {"预设", "Save Current Colors", "PRESETS"},
            {"预设", "Save / Update", "PRESETS"},
            {"jigsaw", "Blocking Style", "ANIMATIONS"}
        };
        for (var sample : cases)
            assertEquals(1, SettingsCatalog.find(sample[0]).stream().filter(entry -> entry.title().equals(sample[1])
                && entry.page().equals(sample[2])).count(), sample[0] + " -> " + sample[2] + " / " + sample[1]);
        assertTrue(SettingsCatalog.find("no_matching_setting_123").isEmpty());
        assertTrue(SettingsCatalog.find("鎏金大小").getFirst().description().startsWith("Requires Shimmer:"));
    }
    @Test void commandToolsStayOutOfTheSettingsNavigation() {
        assertTrue(SettingsCatalog.find("waypoint").isEmpty());
        assertTrue(SettingsCatalog.find("shortcuts").isEmpty());
    }

    @Test void missingEnchantsSearchOpensTooltipTweaks() {
        var matches = SettingsCatalog.find("Missing Enchants").stream()
            .filter(entry -> entry.title().equals("Missing Enchants")).toList();
        assertEquals(1, matches.size());
        assertEquals("TOOLTIP_TWEAKS", matches.getFirst().page());
    }
}
