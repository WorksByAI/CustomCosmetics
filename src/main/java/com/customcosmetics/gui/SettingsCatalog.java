// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import java.util.ArrayList;
import java.util.List;

/**
 * Searchable settings without constructing screens, previews, widgets or touching stores.
 * Destinations are resolved against the actual page's indexed controls when opened.
 */
public final class SettingsCatalog {
    private static final List<SettingsSearch.Entry> ENTRIES = create();
    private static final SettingsSearch.Index INDEX = new SettingsSearch.Index(ENTRIES);
    private SettingsCatalog() {}
    public static List<SettingsSearch.Entry> entries() { return ENTRIES; }
    public static List<SettingsSearch.Entry> find(String query) { return INDEX.find(query); }

    private static List<SettingsSearch.Entry> create() {
        var entries = new ArrayList<SettingsSearch.Entry>();
        add(entries, "Player Size", "SIZE", "Proportions scale body",
            "Enabled|X|Y|Z|Reset Player Size|SmolPeople|Limb Swing Speed|Creature Model|" +
                java.util.Arrays.stream(com.customcosmetics.features.creature.CreatureModels.Choice.values())
                    .map(choice -> choice.label).collect(java.util.stream.Collectors.joining("|")));
        add(entries, "Nick Changer", "NICK", "Nickname name color codes",
            "Enabled|Custom Nickname|Nickname Prefix|Prefix Color|Nickname Suffix|Suffix Color|Bold Self Nick|Italic Self Nick|Blocked Nicknames");
        add(entries, "Nick Changer", "COLOR", "Nickname gradient start end color picker HEX",
            "Custom Nick Color|Gradient Style|Shimmer Preset|Sparkle Speed|Editing|Gradient Colors");
        add(entries, "Nick Changer", "COLOR", "Requires Segmented: select the Segmented gradient style first.",
            "Edit Gradient Segments");
        add(entries, "Nick Changer", "COLOR", "Requires Shimmer: select the Shimmer gradient style first.",
            "Shimmer Size|Shimmer Speed|Shimmer Interval|Shimmer Colors");
        add(entries, "Nick Changer", "CHROMA", "Rainbow nickname chroma color animation",
            "Chroma|Static Chroma|Lightness|Size|Speed");
        add(entries, "Nick Changer", "CHROMA", "Requires Static Chroma: starting color of the stationary rainbow.", "Start Hue");
        add(entries, "Hypixel Rank", "RANK", "Hypixel MVP+ MVP++ rank plus color synchronized appearance", "Custom Rank|Rank Type|MVP++ Style|Plus Color");
        add(entries, "Nick Changer", "PRESETS", "Saved nickname color presets",
            "Save Current Colors|Save / Update");
        add(entries, "Animations", "ANIMATIONS", "Sword blocking item whitelist blacklist pose",
            "Sword Blocking|Adjust Blocking|Blocking List Mode|Edit Blocking Lists|Apply Lists to Other Players|Share Blocking");
        add(entries, "Animations", "ANIMATIONS", "Sword blocking item whitelist blacklist pose Vanilla Smooth Default Jigsaw", "Blocking Style");
        add(entries, "Animations", "ANIMATIONS", "Held item view model position rotation scale",
            "View Model|1.8 Held Skull|Item Scale|Position X|Position Y|Position Z|Rotation X|Rotation Y|Rotation Z|Swing X|Swing Y|Swing Z|Disable Hand Movement|Disable Equip Animation|Disable Swing Animation|Reset View Model");
        add(entries, "Animations", "ANIMATIONS", "Requires Disable Swing Animation to be enabled.", "Terminator Only");
        add(entries, "Animations", "ANIMATIONS", "Requires swing animation: turn off Disable Swing Animation or enable Terminator Only.",
            "Swing Speed|Ignore Haste");
        add(entries, "Damage Splash", "DAMAGE", "Local damage numbers animation critical normal",
            "Damage Splash|Animation|Size|Duration (seconds)|Color Mode|Critical Symbol|Bold|Style Normal Damage|Compact Numbers|Separator|Text Shadow");
        add(entries, "Damage Splash", "DAMAGE", "Requires Rainbow: select the Rainbow color mode first.", "Rainbow Speed");
        add(entries, "Damage Splash", "DAMAGE", "Requires Gradient: select the Gradient color mode first.", "Gradient Start|Gradient End");
        add(entries, "Item Customization", "ITEMS", "Custom item names and models resource packs", "Enabled|Customize Items|Share This Item Appearance");
        add(entries, "Purse Display", "PURSE_DISPLAY", "SkyBlock sidebar scoreboard purse coins balance offset", "Override Purse Display|Coin Offset");
        add(entries, "SkyBlock Level", "SKYBLOCK_LEVEL", "Level prefix appearance chat tab list nameplate", "Displayed Level|Level Colors|Per-Digit Colors|Level Color");
        add(entries, "Equipments", "ACCESSORIES", "Accessories outfit wardrobe style colors size shoulder", "Open Wardrobe|Clear Outfit");
        add(entries, "Equipments", "BLOCKED_ACCESSORIES", "Blocked accessories players outfit", "Block Other Players' Equipments");
        add(entries, "Avatar", "AVATAR", "Connections photo picture upload square crop approval P2P display size scale",
            "Choose Avatar Photo|Submit for Review|Avatar Size · All players on your screen|Avatar Position|Above Head|Left of Nametag|Right of Nametag|Nametags|Location Sharing|Party Sharing");
        add(entries, "Cape", "CAPE", "Cape visibility local import texture upload approval",
            "Show Custom Capes|Choose Image & Crop|Choose Vanilla-Format Cape Image|Submit for Review");
        add(entries, "Party Sharing", "PARTY", "Party teammates markers locations",
            "Party ESP|Chams|Connection Notifications|Max Display Distance (blocks)|ESP Style|ESP Color|Fill Opacity|Outline Width|Tracers|Tracer Color|Show Names|Nametag Style|Hide Names Within (blocks)|Nametag Scaling|Nametag Size|Nametag Background Opacity (%)|Text Shadow|Distant Markers");
        add(entries, "Party Sharing", "PARTY", "Party chat messages", "IRC For Party Members|Chat Prefix");
        add(entries, "Party Sharing", "PARTY", "Party chat notification sound resource pack",
            "Chat Notification Sound|Chat Sound|Chat Sound Volume (%)|Chat Sound Pitch|Preview Chat Sound");
        add(entries, "Location Sharing", "LOCATION_SHARING", "Location position sharing audience selected players",
            "Share My Position|Audience|Selected Players|Show Shared Positions|Location Tracers|Location Tracer Color");
        add(entries, "Location Sharing", "LOCATION_SHARING", "Shared players markers ESP chams names colors distance",
            "Location ESP|Chams|Max Display Distance (blocks)|ESP Style|ESP Color|Fill Opacity|Outline Width|Show Names|Nametag Style|Hide Names Within (blocks)|Nametag Scaling|Nametag Size|Nametag Background Opacity (%)|Text Shadow|Distant Markers");
        add(entries, "Skins", "SKINS", "Local skin import PNG Alex Steve P2P",
            "Import Local Skin|Show My Local Skin|Remove Local Skin|Skin Model|Share Skin via P2P|Receive P2P Skins|Blocked Skins|Other Players|Import Global Skin|Slim Global Skin");
        add(entries, "Map Editor", "MAP", "Local visual map dungeon Kuudra rooms",
            "Freecam|Freecam Speed (blocks/s)|Map Editor|Dungeon Only|Force Dungeon|Force Kuudra|Edit Mode|Import FME Config|Choose Block / Favorites|Replace Materials|Editor HUD|Reset This Room|Block Material|Undo|Clear Current Edits|Automatically Restore Rooms|Preset Manager");
        add(entries, "Settings", "SYNC", "General preferences",
            "Language|Interface|Module Manager|Check for Updates");
        add(entries, "QOL", "VANILLA_FIX", "", "Vanilla Fixes");
        add(entries, "Vanilla Fixes", "VANILLA_FIX", "Keybinds keyboard mouse controls conflicts", "Keyboard & Mouse");
        add(entries, "Inventory Blur", "INVENTORY_BLUR", "Inventory and container background blur", "Inventory Blur");
        add(entries, "Zoom", "ZOOM", "Camera zoom", "Zoom|Toggle Zoom|Scroll to Zoom|Scroll Below Initial Zoom|Zoom Factor|Zoom Animation|Zoom In|Zoom Out");
        add(entries, "Seymour Analyzer", "SEYMOUR", "SkyBlock armor dye colors", "Seymour Analyzer|Match Fade Dyes");
        add(entries, "Vanilla Fixes", "DROP_2D", "Camera-facing dropped item sprites", "2D Drop");
        add(entries, "Optifine Skies", "SKYBOX", "Custom skies", "Optifine Skies");
        add(entries, "HUD Manager", "HUD_LAYOUT", "HUD positioning", "HUD Manager");
        add(entries, "HUD Manager", "HUD_LAYOUT", "Drag HUD, move HUD", "Edit HUD Positions|5 px Grid");
        add(entries, "HUD Manager", "HUD_LAYOUT", "Choose a HUD to edit its position, scale and opacity.", "Fine adjustments");
        add(entries, "Paper Doll", "PAPER_DOLL", "Bedrock player model character avatar HUD size",
            "Show Paper Doll|Live Pose|Hide Armor|Head Restore|Restore Speed|Facing Angle|Head Yaw Range|Head Pitch Range|Edit HUD Positions");
        add(entries, "Performance HUD", "PERFORMANCE_HUD", "Frames per second ticks per second server latency FPS TPS ping",
            "Show FPS|Show TPS|Show Ping|FPS Update Interval|TPS Update Interval|Ping Update Interval|HUD Metric|Edit HUD Positions|Border|Border Thickness|Border Color|Brackets|Metric Label Position|Text Prefix|Text Suffix|Value Format|TPS Decimal Places|Keep TPS Trailing Zeros|Use ClickGUI Font|Text Shadow|Text Opacity|Background Opacity|Label Color|Value Color|Background Color");
        add(entries, "CPS", "PERFORMANCE_HUD", "Performance HUD clicks per second #left #right #cps #total",
            "Show CPS|Border|Border Thickness|Border Color|Value Format");
        add(entries, "Keystrokes", "PERFORMANCE_HUD", "Performance HUD keyboard WASD mouse",
            "Show Keystrokes|Border|Border Thickness|Border Color|Movement Keys|Jump Key|Mouse Buttons|CPS on Mouse Buttons|Pressed Background Opacity|Text Color|Pressed Text Color|Pressed Background Color");
        add(entries, "Mineshaft Announce", "MINESHAFT_ANNOUNCE", "glacite mining corpses party chat", "Mineshaft Announce");
        add(entries, "Profit Tracker", "MINING_PROFIT", "sacks inventory loot mining fishing categories compactor Bazaar Auction House earnings", "Profit Tracker|Manage Tracked Items");
        add(entries, "Profit Tracker", "MINING_PROFIT", "fishing 钓鱼 mining 挖矿 farming combat slayer dungeons foraging events drops 玩法 掉落 exclusive drops only 仅专属掉落", "Activities");
        add(entries, "Windowed Fullscreen", "WINDOW", "Window mode borderless window title icon", "Windowed Fullscreen");
        add(entries, "Fast Ping", "FAST_PING", "Server list DNS numeric IP addresses", "Fast Ping");
        add(entries, "Vanilla Fixes", "PREVENT_CLOSING_SCREENS", "Server closes chat pause menu settings", "Prevent Closing Screens");
        add(entries, "Vanilla Fixes", "RESOURCE_RELOAD", "texture pack reload loading screen overlay progress bar",
            "Resource Pack Reload|Hide Resource Reload Overlay|Show Reload Progress Bar");
        add(entries, "Command Tooltips", "COMMAND_TOOLTIPS", "Show command on hover", "Command Tooltips");
        add(entries, "Snaplook", "SNAPLOOK", "Camera perspective", "Snaplook|Snaplook View|Snaplook Keybind…");
        add(entries, "Motion Blur", "MOTION_BLUR", "Camera frame blending", "Motion Blur|Blur Strength");
        add(entries, "Player Spin", "PLAYER_SPIN", "Local model rotation", "Player Spin|Rotate Head|Rotate Body");
        add(entries, "Hider", "NICK_HIDER", "Appearance Nick Changer Nick Hider privacy player names aliases dungeon classes skins",
            "Hide Server Player Names|Hide My Name|Use Dungeon Classes|Alias Prefix|Hide My Skin|Mask Skin|Import Mask Skin|Slim Mask Skin|Other Players|Import Global Skin|Slim Global Skin");
        add(entries, "Tooltip Tweaks", "TOOLTIP_TWEAKS", "SkyBlock item enchantment tooltip", "Missing Enchants|Require Shift");
        add(entries, "Tooltip Tweaks", "TOOLTIP_TWEAKS", "SkyBlock item age dye hex cake year stars", "Remove Gear Score|Remove Vanilla Enchant Lines|Show Item Age|Show Dye Hex|Cake Year Overlay|Item Stars Overlay");
        add(entries, "Inventory Blur", "INVENTORY_BLUR", "Inventory and container background", "Background Darkness (%)");
        add(entries, "Long Sign Text", "SIGN_TEXT", "Signs and hanging signs", "Long Sign Text");
        add(entries, "Pack Disabler", "PACK_DISABLER", "Official server resource pack", "Hide Hypixel SkyBlock Pack");
        add(entries, "Pack Disabler", "PACK_DISABLER", "Official server resource pack", "Hypixel Text Colors");
        add(entries, "Pack Disabler", "PACK_DISABLER", "Official server resource pack", "Hypixel Tooltip Background");
        add(entries, "Text Replacement", "TEXT_REPLACEMENTS", "Customize Text Colors. Replace exact text colors with color pickers", "Customize Text Colors|Source Color|Replacement Color");
        add(entries, "Text Replacement", "TEXT_REPLACEMENTS", "Replace or hide matching text on this client", "Text Replacement|Source Text|Replacement Text");
        add(entries, "Pack Disabler", "PACK_DISABLER", "Official server resource pack", "Reload Hypixel Pack");
        add(entries, "Hit Color", "HIT_COLOR", "Hurt color palette hex", "Hit Color|Hurt Flash Color|Opacity");
        add(entries, "Fonts", "FONTS", "Game text and system fonts",
            "Font Profile|English Font|Chinese Font|Mod Settings Font|Find System Fonts|Choose System Font|Character Scope|Custom Characters|Use Font Throughout the Game|Clean World Nametags|Font Size|Letter Spacing|Font Sampling|Smooth Font Sampling|Baseline Offset|Text Shadow Offset|Bold Font");
        add(entries,"Interface","THEME","Local theme colors and finite screen animations","Mode|Accent Color|Interface Animations|Background Blur|Frosted Glass|Glass Opacity (%)|Reset Theme");
        add(entries, "Settings", "SYNC", "Connections automatic sync online offline",
            "Mode|Automatic Sync|Refresh Interval (seconds)|Notifications|Sync Now");
        add(entries, "Settings", "SYNC", "Advanced connections proxy",
            "Proxy Host|Proxy Port|Proxy Auth|Fallback Direct|Proxy Source|P2P UDP Port");
        add(entries, "Module Manager", "MODULES", "Module master switch enabled disabled settings",
            "Enable All Modules|Disable All Modules");
        for (var module : com.customcosmetics.config.FeatureModules.Feature.values())
            add(entries, "Module Manager", "MODULES", "Module master switch enabled disabled settings", module.label);
        return List.copyOf(entries);
    }
    private static void add(List<SettingsSearch.Entry> entries, String section, String page, String description, String titles) {
        for (String title : titles.split("\\|")) entries.add(new SettingsSearch.Entry(section, title, description, page, 0));
    }
}
