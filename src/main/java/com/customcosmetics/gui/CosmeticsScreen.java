package com.customcosmetics.gui;

import com.customcosmetics.client.ClientEdition;

import com.customcosmetics.compatibility.ClientInput;
import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.compatibility.NativeFileDialogs;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.hud.HudLayout;
import com.customcosmetics.features.hud.ItemCooldown;
import com.customcosmetics.features.hud.PerformanceBorder;
import com.customcosmetics.features.hud.PerformanceChroma;
import com.customcosmetics.features.hud.PerformanceHud;
import com.customcosmetics.features.hud.PerformanceRefresh;
import com.customcosmetics.features.hud.ProfitTracker;
import com.customcosmetics.features.hud.PurseDisplay;
import com.customcosmetics.features.motionblur.BlurSettings;
import com.customcosmetics.features.motionblur.MotionBlurPort;
import com.customcosmetics.features.nickname.NickHider;
import com.customcosmetics.features.nickname.SkyBlockLevel;
import com.customcosmetics.features.nickname.SkyBlockLevelAppearance;
import com.customcosmetics.features.nickname.SkyBlockLevelColors;
import com.customcosmetics.features.nickname.NicknamePresetStore;
import com.customcosmetics.features.pack.HypixelPackDisabler;
import com.customcosmetics.features.pack.TextColorOverrides;
import com.customcosmetics.features.text.TextReplacements;
import com.customcosmetics.features.window.WindowAppearance;
import com.customcosmetics.config.PlayerBlocklist;
import com.customcosmetics.sync.PresenceSync;
import com.customcosmetics.utils.NickRenderUtils;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import static com.customcosmetics.gui.PinkUi.*;

/** Compact settings workspace with local themes and finite, screen-owned motion. */
public final class CosmeticsScreen extends ThemedScreen {
    public enum Page {
        MAIN, CHEATING, SIZE, NICK, COLOR, CHROMA, PRESETS, RANK, BLOCKED_NICKS, BLOCKED_ACCESSORIES, BLOCKED_CAPES, BLOCKED_SKINS, POSITION_RECIPIENTS, ANIMATIONS, DAMAGE, ITEMS, ACCESSORIES, MAP, PARTY, LOCATION_SHARING, SKINS, SYNC, THEME, MODULES, SEARCH, EXPERIMENTAL,
        HUD_LAYOUT, SKYBOX, FONTS, FREECAM, WINDOW, HIT_COLOR, FAST_PING, PACK_DISABLER, INVENTORY_BLUR, DROP_2D, TEXT_REPLACEMENTS, SIGN_TEXT, COMMAND_TOOLTIPS, SNAPLOOK, MOTION_BLUR, PLAYER_SPIN, ZOOM, SEYMOUR, TOOLTIP_TWEAKS, NICK_HIDER, SKYBLOCK_LEVEL, PURSE_DISPLAY, ITEM_COOLDOWN, VANILLA_FIX, PREVENT_CLOSING_SCREENS, RESOURCE_RELOAD, MINING_PROFIT, MINESHAFT_ANNOUNCE, PERFORMANCE_HUD, PAPER_DOLL;

        boolean qolOption() { return switch (this) {
            case FREECAM, TEXT_REPLACEMENTS, PERFORMANCE_HUD, PAPER_DOLL -> true;
            default -> false;
        }; }
    }
    private static final List<Page> VANILLA_FIX_OPTIONS = List.of(Page.COMMAND_TOOLTIPS, Page.FAST_PING, Page.HIT_COLOR,
        Page.HUD_LAYOUT, Page.INVENTORY_BLUR, Page.SIGN_TEXT, Page.DROP_2D, Page.SKYBOX, Page.PREVENT_CLOSING_SCREENS, Page.RESOURCE_RELOAD, Page.SNAPLOOK, Page.WINDOW, Page.ZOOM)
        .stream().sorted(java.util.Comparator.comparing(CosmeticsScreen::pageTitle, String.CASE_INSENSITIVE_ORDER)).toList();
    private static final List<com.customcosmetics.config.FeatureModules.Feature> MODULE_OPTIONS =
        Arrays.stream(com.customcosmetics.config.FeatureModules.Feature.values())
            .sorted(java.util.Comparator.comparing(feature -> feature.label, String.CASE_INSENSITIVE_ORDER)).toList();
    private static final net.minecraft.resources.Identifier MOD_LOGO=net.minecraft.resources.Identifier.fromNamespaceAndPath("customcosmetics","textures/gui/mod-logo.png");
    private static final String DISPLAY_VERSION = "v" + com.customcosmetics.client.CustomCosmeticsClient.version().split("[+-]", 2)[0];
    private static final ScreenSession SESSION = new ScreenSession();
    private static UiFonts.Profile lastFontProfile = UiFonts.Profile.DEFAULT;
    private final Screen parent;
    private Page page;
    private Screen cheatingPane;
    private boolean paneFocused;
    private String requestedCheatingModule;
    private Supplier<Screen> pendingHudAddon;
    private PinkUi.Action acceptCheating;
    private long consentDeadline;
    private boolean editingPins;
    private List<String> pinCatalog = List.of();
    private String displayedQuote;
    private PinkUi.Action quoteButton;
    private HomeQuote.ButtonState quoteButtonState;
    private HudLayout.Element hudElement=HudLayout.Element.ITEM_NAME;
    private boolean hudDetails;
    private HudLayout.Element performanceMetric = HudLayout.Element.PERFORMANCE_FPS;
    private final List<AbstractWidget> navigation = new ArrayList<>();
    private final List<AbstractWidget> pinnedControls = new ArrayList<>();
    private enum Section {
        APPEARANCE("Appearance", Page.ANIMATIONS), CONNECTIONS("Connections", Page.LOCATION_SHARING),
        QOL("QOL", Page.FREECAM), SKYBLOCK("SkyBlock", Page.DAMAGE);
        final String label;
        final Page firstPage;
        Section(String label, Page firstPage) {
            this.label = label;
            this.firstPage = firstPage;
        }
    }
    private static final int CHEATING_BUTTON_HEIGHT = 25;
    private record NavEntry(AbstractWidget widget, Section parent, Section header) {}
    private final List<NavEntry> sidebarControls = new ArrayList<>();
    private final UiMotion[] navTransitions = java.util.Arrays.stream(Section.values()).map(section -> new UiMotion(0)).toArray(UiMotion[]::new);
    private final int[] navChildCounts = new int[Section.values().length];
    private int[] navClipBottom = new int[0];
    private float[] navTravel = new float[0];
    private Section expanded, navBuilding, closingSection;
    private final UiMotion moduleReveal = new UiMotion(0);
    private int visibleModuleWidth;
    private boolean navInitialized;
    private boolean navAnimating;
    private boolean gameFontCoverageEdited;
    private boolean fontLayoutDirty;
    private long fontStyleDue;
    private int positionedNavScroll = Integer.MIN_VALUE;
    private final List<Placement> controls = new ArrayList<>();
    private final List<Consumer<GuiGraphicsExtractor>> art = new ArrayList<>();
    private final List<Consumer<GuiGraphicsExtractor>> pinnedArt = new ArrayList<>();
    private int panelX, panelY, panelWidth, panelHeight, sideWidth, moduleWidth;
    private int contentX, contentWidth, viewTop, viewBottom, rowY, contentBottom;
    private int playerPreviewHeight;
    private PreviewLayout.PlayerPanel playerPanel;
    private WardrobeCamera playerCamera=WardrobeCamera.DEFAULT;
    private boolean turningPlayer;
    private int navTop, navBottom, navContentBottom, navScroll, scrollGrabOffset;
    private boolean draggingNavigation;
    private String connectionSummary = "";
    private List<String> connectionLines = List.of();
    private String connectionRosterTitle = "", connectionRosterSource = "";
    private double scroll;
    private int selectedEndpoint;
    private int mouseX, mouseY;
    private String notice = "";
    private long noticeUntil;
    private PinkUi.Field hexField;
    private PinkUi.Field refreshIntervalField;
    private PinkUi.Action syncNowButton;
    private final List<OptionDropdown> choiceMenus=new ArrayList<>();
    private BlockingModeDropdown blockingMode;
    private BlockingStyleDropdown blockingStyle;
    private PinkUi.ColorPicker picker;
    private boolean changingColorText;
    private boolean editingShimmerColors;
    private String presetName = "", levelColorPresetName = "";
    private boolean showLevelColorPresets;
    private String blockedPlayerName = "";
    private String blockedPlayerSearch = "";
    private String textColorFrom = "", textColorTo = "";
    private java.util.TreeMap<String, String> textColorDraft;
    private boolean textColorsDraftEnabled;
    private String textRuleSource = "", textRuleReplacement = "", editingTextRule;
    private static final int FORM_GAP = 18;
    private static final int FORM_ROW_HEIGHT = 36;
    private static final int BUTTON_HEIGHT = 30;
    private int compactRowBottom, compactColumns, compactColumn;
    private record FormCell(int x, int y, int width) {
        int right() { return x + width; }
    }
    private boolean pinnedNickname, draggingScroll,wardrobeRequested;
    private final List<SettingsSearch.Entry> searchOptions=new ArrayList<>();
    private String searchQuery="";
    private PinkUi.Field searchField;
    private final UiMotion pageFade=new UiMotion(0);
    private final UiMotion entrance=new UiMotion(0,UiMotion.Curve.SPRING);
    private float entranceScale=1;
    private boolean drawingPinned;
    private boolean resetAvailable;
    private int positionedScroll=Integer.MIN_VALUE;
    private int editingLevelDigit;
    private record Placement(AbstractWidget widget, int y) {}

    public CosmeticsScreen(Screen parent, Page page) {
        super(Component.literal(com.customcosmetics.client.ClientEdition.installed().displayName()));
        this.parent = parent;
        setPendingFontStyle(ConfigManager.fontPreference(fontProfile).style());
        if (page == Page.MAIN) {
            var remembered = SESSION.open(System.currentTimeMillis());
            this.page = Page.valueOf(remembered.page()); scroll = remembered.scroll();
        } else { this.page = page; SESSION.touch(System.currentTimeMillis()); }
        // Keep the old enum token readable for remembered pages and external callers.
        if (page != Page.MAIN) rememberPage(page);
        if(this.page==Page.ACCESSORIES){this.page=Page.MAIN;wardrobeRequested=true;}
    }

    @Override protected void init() {
        font = UiFonts.get(minecraft.font);
        if(wardrobeRequested){wardrobeRequested=false;ClientUiAccess.setScreen(minecraft,new WardrobeScreen(this));return;}
        UiLocale.refresh();UiTheme.refresh();
        positionedScroll=Integer.MIN_VALUE; compactColumns=0;
        navigation.clear(); pinnedControls.clear(); sidebarControls.clear(); controls.clear(); art.clear(); pinnedArt.clear();
        searchOptions.clear();
        hexField = null; picker = null;
        refreshIntervalField = null; syncNowButton = null; quoteButton = null; quoteButtonState = null;
        choiceMenus.clear();blockingMode = null;
        blockingStyle = null;
        var layout = StudioLayout.clickGui(width, height, ConfigManager.uiGlassTheme);
        panelWidth = layout.width(); panelHeight = layout.height();
        panelX = layout.x(); panelY = layout.y(); sideWidth = layout.sidebarWidth();
        boolean wasSplit = splitNavigation();
        moduleWidth = layout.moduleWidth();
        if (!navInitialized || wasSplit != splitNavigation()) {
            navInitialized = true;
            selectSection(sectionFor(page), false);
            moduleReveal.snap(hasModuleColumn() ? 1 : 0);
            closingSection = null;
        }
        updateModuleWidth();
        contentX = layout.contentX(hasModuleColumn()); contentWidth = layout.contentWidth(hasModuleColumn());
        viewTop = layout.contentTop(); viewBottom = layout.contentBottom();
        boolean cheating = ClientEdition.hasCheating();
        int hudY = layout.navigationBottom() - CHEATING_BUTTON_HEIGHT;
        int cheatingY = hudY - CHEATING_BUTTON_HEIGHT - 4;
        navTop = layout.navigationTop(); navBottom = (cheating ? cheatingY : hudY) - 7;
        rowY = viewTop;
        buildNavigation();
        if (cheating) navigation.add(addWidget(new PinkUi.Action(panelX + 8, cheatingY, sideWidth - 18, CHEATING_BUTTON_HEIGHT,
            "Cheating", false, () -> openCheating(null)).leftAligned().selected(() -> page == Page.CHEATING).rawLabel()));
        navigation.add(addWidget(new PinkUi.Action(panelX + 8, hudY, sideWidth - 18, CHEATING_BUTTON_HEIGHT,
            "HUD Manager", false, this::openHudEditor).leftAligned()));
        navigation.add(addWidget(new RepositoryButton(panelX + 12, panelY + panelHeight - 42)));
        navigation.add(addWidget(new PinkUi.Action(panelX+47,panelY+panelHeight-42,sideWidth-55,30,"Settings",false,()->open(Page.SYNC)).selected(()->page==Page.SYNC)));
        navigation.add(addWidget(new PinkUi.Action(panelX + panelWidth - 36, panelY + 11, 24, 24, "×", false, this::onClose)));
        resetAvailable = canResetPage();
        if (resetAvailable) {
            var reset = addWidget(new SettingsResetButton(panelX + panelWidth - (splitNavigation() ? 20 : 39),
                panelY + (splitNavigation() ? 55 : 14), 20, this::resetPage));
            reset.active = page != Page.WINDOW || !WindowAppearance.busy();
            navigation.add(reset);
        }
        int searchWidth=splitNavigation() ? Math.min(180,layout.contentWidth()/2) : contentWidth;
        int searchX=splitNavigation() ? panelX+panelWidth-48-searchWidth : contentX;
        searchField=new PinkUi.Field(font,searchX,panelY+(splitNavigation() ? 10 : 51),searchWidth,"Search Settings",28);
        searchField.setMaxLength(128);searchField.setHint(UiText.component(editingPins ? "Search modules…" : "Search settings..."));searchField.setValue(searchQuery);
        searchField.setResponder(value->{
            searchQuery=value;scroll=0;activity();
            if (!editingPins) {
                flushFontStyle();
                page = Page.SEARCH;
            }
            rebuildWidgets();setFocused(searchField);searchField.moveCursorToEnd(false);
        });
        navigation.add(addWidget(searchField));
        acceptCheating = null;
        pinnedNickname = panelHeight >= 390 && (page == Page.NICK || page == Page.COLOR || page == Page.CHROMA || page == Page.NICK_HIDER || page == Page.PRESETS);
        if (pinnedNickname) {
            previewCard(); tabs();
            pinnedArt.addAll(art);
            art.clear();
            for (Placement placement : controls) pinnedControls.add(placement.widget());
            controls.clear();
            viewTop = rowY;
        }
        if (VANILLA_FIX_OPTIONS.contains(page)) {
            textAction("Back to Vanilla Fixes", "", () -> open(Page.VANILLA_FIX));
            compactColumns = 0;
        }
        switch (page) {
            case CHEATING -> buildCheatingPage();
            case MAIN -> { if (editingPins) pinEditor(); else home(); }
            case SIZE -> playerSize();
            case NICK -> nickname();
            case NICK_HIDER -> nickHider();
            case SKYBLOCK_LEVEL -> skyBlockLevel();
            case PURSE_DISPLAY -> purseDisplay();
            case MINING_PROFIT -> miningProfit();
            case RANK -> rank();
            case COLOR -> colors();
            case CHROMA -> chroma();
            case PRESETS -> presets();
            case BLOCKED_NICKS, BLOCKED_ACCESSORIES, BLOCKED_CAPES, BLOCKED_SKINS -> blockedPlayers();
            case ANIMATIONS -> animations();
            case DAMAGE -> damageSplash();
            case EXPERIMENTAL -> experimental();
            case VANILLA_FIX -> vanillaFix();
            case PACK_DISABLER -> packDisabler();
            case TEXT_REPLACEMENTS -> {
                textReplacement();
                section("Color Rules", "");
                textColors();
            }
            case SIGN_TEXT -> longSignText();
            case INVENTORY_BLUR -> inventoryBlur();
            case HUD_LAYOUT -> hudLayout();
            case PERFORMANCE_HUD -> performanceHud();
            case PAPER_DOLL -> paperDoll();
            case SKYBOX -> customSky();
            case FONTS -> fonts();
            case FREECAM -> freecam();
            case WINDOW -> windowMode();
            case HIT_COLOR -> hitColor();
            case ZOOM -> zoom();
            case SEYMOUR -> seymour();
            case FAST_PING -> fastPing();
            case PREVENT_CLOSING_SCREENS -> toggleRow(pageTitle(page),
                "Keep chat and local screens open when the server closes a container. Inventories and chests close normally.",
                () -> ConfigManager.preventClosingScreens, value -> ConfigManager.preventClosingScreens = value);
            case RESOURCE_RELOAD -> {
                toggleRow("Hide Resource Reload Overlay", "Keep the current screen visible while resource packs reload.",
                    () -> ConfigManager.resourceReloadHideOverlay, value -> ConfigManager.resourceReloadHideOverlay = value);
                toggleRow("Show Reload Progress Bar", "Show a small progress bar when the reload overlay is hidden.",
                    () -> ConfigManager.resourceReloadShowProgress, value -> ConfigManager.resourceReloadShowProgress = value);
            }
            case COMMAND_TOOLTIPS -> commandTooltips();
            case SNAPLOOK -> snaplook();
            case MOTION_BLUR -> motionBlur();
            case PLAYER_SPIN -> playerSpin();
            case TOOLTIP_TWEAKS -> tooltipTweaks();
            case ITEM_COOLDOWN -> itemCooldown();
            case MINESHAFT_ANNOUNCE -> {
                section("Party chat", "");
                toggleRow("Mineshaft Announce", "Send the shaft ID and corpse counts to party chat after entering from the Dwarven Mines.",
                    () -> ConfigManager.mineshaftAnnounceEnabled, value -> ConfigManager.mineshaftAnnounceEnabled = value);
            }
            case DROP_2D -> {toggleRow("2D Drop","Render dropped items as flat sprites facing the camera.",()->ConfigManager.droppedItems2dEnabled,v->ConfigManager.droppedItems2dEnabled=v);}
            case ITEMS -> itemCosmetics();
            case MAP -> mapEditor();
            case SKINS -> skins();
            case ACCESSORIES -> home();
            case PARTY -> party();
            case LOCATION_SHARING -> locationSharing();
            case POSITION_RECIPIENTS -> positionRecipients();
            case SYNC -> sync();
            case THEME -> theme();
            case MODULES -> modules();
            case SEARCH -> searchResults();
        }
        contentBottom = rowY + 5;
        scroll = Math.clamp(scroll, 0, maxScroll());
        positionControls();
    }

    private boolean canResetPage() {
        return switch (page) {
            case CHEATING, MAIN, SEARCH, EXPERIMENTAL, ACCESSORIES, VANILLA_FIX -> false;
            case FREECAM -> com.customcosmetics.features.map.Freecam.available();
            case MOTION_BLUR -> MotionBlurPort.integrated();
            case PACK_DISABLER -> HypixelPackDisabler.available();
            default -> true;
        };
    }

    private void resetPage() {
        switch (page) {
            case SIZE -> ConfigManager.resetSettings("playerSize*", "smol*", "creatureModel");
            case NICK, COLOR, CHROMA, PRESETS, BLOCKED_NICKS -> ConfigManager.resetSettings("nickTweaksEnabled",
                "nickTweaksNickChanger", "nickTweaksPrefix*", "nickTweaksSuffix*", "nickTweaksBlockedPlayers", "nickTweaksChroma*", "nickTweaksCustomNickColorEnabled",
                "nickTweaksBoldSelf", "nickTweaksItalicSelf", "nickTweaksLegacyNametagOrder", "nickTweaksNametagAntialiasing",
                "nickTweaksGradient*", "nickTweaksShimmer*");
            case RANK -> ConfigManager.resetSettings("nickTweaksRank*");
            case NICK_HIDER -> {
                ConfigManager.resetSettings("nickHider*", "otherPlayerSkinSlim");
                com.customcosmetics.features.skins.LocalSkins.otherMode("original");
                com.customcosmetics.features.nickname.NickHider.changed(minecraft);
            }
            case SKYBLOCK_LEVEL -> ConfigManager.resetSettings("skyBlockLevelEnabled", "skyBlockLevelValue",
                "skyBlockLevelColor", "skyBlockLevelColorMode", "skyBlockLevelDigitColors");
            case PURSE_DISPLAY -> ConfigManager.resetSettings("purseDisplay*");
            case MINING_PROFIT -> {
                ConfigManager.resetSettings("miningProfit*","profitTracker*");
                resetKeys("key.customcosmetics.profit_tracker_hud");
            }
            case BLOCKED_CAPES -> ConfigManager.resetSettings("capeBlockedPlayers");
            case BLOCKED_ACCESSORIES -> ConfigManager.resetSettings("accessoriesBlockedPlayers");
            case BLOCKED_SKINS -> ConfigManager.resetSettings("skinBlockedPlayers");
            case ANIMATIONS -> ConfigManager.resetSettings("animation*", "legacyHeldSkull", "swordBlocking*", "blocking*");
            case DAMAGE -> ConfigManager.resetSettings("damageSplash*");
            case ITEMS -> {
                com.customcosmetics.features.items.ItemCosmetics.store().enabled(true);
                com.customcosmetics.features.items.ItemCosmetics.save();
            }
            case MAP -> {
                if (com.customcosmetics.features.map.MapEditor.busy()) {
                    toast("Wait for the current map operation");
                    return;
                }
                com.customcosmetics.features.map.MapEditor.resetPreferences();
                resetKeys("key.customcosmetics.map_blocks", "key.customcosmetics.map_edit", "key.customcosmetics.freecam");
            }
            case SKINS -> {
                ConfigManager.resetSettings("localSkin*", "skin*", "otherPlayerSkinSlim");
                com.customcosmetics.features.skins.LocalSkins.slim(ConfigManager.localSkinSlim);
                com.customcosmetics.features.skins.LocalSkins.otherMode("original");
            }
            case PARTY -> ConfigManager.resetSettings("party*", "sharingChamsEnabled");
            case LOCATION_SHARING, POSITION_RECIPIENTS -> ConfigManager.resetSettings("location*", "positionSharing*");
            case THEME -> ConfigManager.resetSettings("uiThemeMode", "uiAccentColor", "uiAnimationsEnabled", "uiBackgroundBlur", "uiGlassTheme", "uiGlassOpacity");
            case SYNC -> {
                ConfigManager.resetSettings("uiLanguage", "updateCheckEnabled", "skippedUpdateVersion", "syncEnabled", "syncNotifications",
                    "syncRefreshIntervalSeconds", "syncProxy*", "syncP2pPort");
                com.customcosmetics.sync.PresenceProxyResolver.resetSession();
                com.customcosmetics.config.CosmeticsMode.setOffline(false);
            }
            case MODULES -> {
                int previous = ConfigManager.disabledModules;
                ConfigManager.resetSettings("disabledModules");
                moduleChanged(previous);
            }
            case HUD_LAYOUT -> ConfigManager.resetSettings("hudLayout*");
            case PAPER_DOLL -> {
                ConfigManager.resetSettings("paperDoll*");
                HudLayout.set(HudLayout.Element.PAPER_DOLL, HudLayout.Options.DEFAULT);
                ConfigManager.requestSave();
            }
            case PERFORMANCE_HUD -> {
                ConfigManager.resetSettings("performanceFps*", "performanceTps*", "performancePing*",
                    "performanceCps*", "performanceKeystrokes*");
                for (var metric : PERFORMANCE_METRICS) HudLayout.set(metric, HudLayout.Options.DEFAULT);
                ConfigManager.requestSave();
            }
            case SKYBOX -> ConfigManager.resetSettings("customSky*");
            case FONTS -> resetFonts();
            case FREECAM -> {
                ConfigManager.resetSettings("freecam*");
                com.customcosmetics.features.map.Freecam.setEnabled(false);
                resetKeys("key.customcosmetics.freecam_general");
            }
            case WINDOW -> {
                if (WindowAppearance.busy()) return;
                ConfigManager.resetSettings("fullscreenStyle", "windowTitle");
                windowTitleDraft = ConfigManager.windowTitle;
                minecraft.updateTitle();
                if (WindowAppearance.hasCustomIcon()) WindowAppearance.resetIcon(minecraft, this::windowIconChanged);
            }
            case HIT_COLOR -> ConfigManager.resetSettings("hitColor*", "hitOpacity");
            case FAST_PING -> ConfigManager.resetSettings("fastIpPingEnabled");
            case PREVENT_CLOSING_SCREENS -> ConfigManager.resetSettings("preventClosingScreens");
            case RESOURCE_RELOAD -> ConfigManager.resetSettings("resourceReload*");
            case PACK_DISABLER -> {
                ConfigManager.resetSettings("hideHypixelSkyBlockPack", "hypixelPack*");
                resetKeys("key.customcosmetics.pack_whitelist", "key.customcosmetics.pack_debug");
                HypixelPackDisabler.refresh(minecraft);
            }
            case INVENTORY_BLUR -> ConfigManager.resetSettings("inventoryBlurEnabled", "inventoryDimPercent");
            case TEXT_REPLACEMENTS -> {
                ConfigManager.resetSettings("customTextColors*", "textReplacements*");
                textColorDraft = null;
                textColorFrom = textColorTo = "";
                HypixelPackDisabler.refresh(minecraft);

                resetTextRuleDraft();
                TextReplacements.refreshChat(minecraft);
            }
            case DROP_2D -> ConfigManager.resetSettings("droppedItems2dEnabled");
            case SIGN_TEXT -> ConfigManager.resetSettings("longSignTextEnabled");
            case COMMAND_TOOLTIPS -> ConfigManager.resetSettings("commandTooltipsEnabled");
            case SNAPLOOK -> {
                ConfigManager.resetSettings("snaplook*");
                resetKeys("key.customcosmetics.snaplook");
            }
            case MOTION_BLUR -> {
                MotionBlurPort.resetSettings();
                resetKeys("Toggle Motion Blur");
            }
            case PLAYER_SPIN -> ConfigManager.resetSettings("spinHead*", "spinBody*");
            case ZOOM -> {
                ConfigManager.resetSettings("zoom*");
                resetKeys("key.customcosmetics.zoom");
            }
            case SEYMOUR -> ConfigManager.resetSettings("seymour*");
            case ITEM_COOLDOWN -> ConfigManager.resetSettings("itemCooldown*");
            case MINESHAFT_ANNOUNCE -> ConfigManager.resetSettings("mineshaftAnnounceEnabled");
            case TOOLTIP_TWEAKS -> {
                ConfigManager.resetSettings("tooltip*", "missingEnchants*");
                resetKeys("key.customcosmetics.tooltip_hex");
            }
            case MAIN, SEARCH, EXPERIMENTAL, ACCESSORIES, VANILLA_FIX -> { return; }
        }
        changed();
        toast("Default settings restored.");
        rebuildWidgets();
    }

    private void resetFonts() {
        fontStyleDue = 0;
        UiFonts.clear();
        ConfigManager.resetSettings("uiFont*", "useFontInGame");
        UiFonts.restore(minecraft);
        fontDrafts.clear();
        fontLoads.clear();
        fontProfile = lastFontProfile = UiFonts.Profile.DEFAULT;
        setPendingFontStyle(UiFonts.Style.DEFAULT);
    }

    private static String pageTitle(Page page) {
        return switch (page) {
            case MAIN -> "Home";
            case CHEATING -> "Cheating";
            case THEME -> "Interface";
            case SIZE -> "Player Size";
            case NICK, COLOR, CHROMA, PRESETS, BLOCKED_NICKS -> "Nick Changer";
            case RANK -> "Hypixel Rank";
            case NICK_HIDER -> "Hider";
            case SKYBLOCK_LEVEL -> "SkyBlock Level";
            case PURSE_DISPLAY -> "Purse Display";
            case MINING_PROFIT -> "Profit Tracker";
            case ANIMATIONS -> "Animations";
            case DAMAGE -> "Damage Splash";
            case EXPERIMENTAL -> "QOL";
            case VANILLA_FIX -> "Vanilla Fixes";
            case PACK_DISABLER -> "Pack Disabler";
            case TEXT_REPLACEMENTS -> "Text Replacement";
            case SIGN_TEXT -> "Long Sign Text";
            case INVENTORY_BLUR -> "Inventory Blur";
            case HUD_LAYOUT -> "HUD Manager";
            case PERFORMANCE_HUD -> "Performance HUD";
            case PAPER_DOLL -> "Paper Doll";
            case SKYBOX -> "Optifine Skies";
            case FONTS -> "Fonts";
            case FREECAM -> "Freecam";
            case WINDOW -> "Windowed Fullscreen";
            case HIT_COLOR -> "Hit Color";
            case ZOOM -> "Zoom";
            case SEYMOUR -> "Seymour Analyzer";
            case FAST_PING -> "Fast Ping";
            case PREVENT_CLOSING_SCREENS -> "Prevent Closing Screens";
            case RESOURCE_RELOAD -> "Resource Pack Reload";
            case COMMAND_TOOLTIPS -> "Command Tooltips";
            case SNAPLOOK -> "Snaplook";
            case MOTION_BLUR -> "Motion Blur";
            case PLAYER_SPIN -> "Player Spin";
            case TOOLTIP_TWEAKS -> "Tooltip Tweaks";
            case ITEM_COOLDOWN -> "Item Cooldown";
            case MINESHAFT_ANNOUNCE -> "Mineshaft Announce";
            case DROP_2D -> "2D Drop";
            case ITEMS -> "Item Customization";
            case MAP -> "Map Editor";
            case SKINS, BLOCKED_SKINS -> "Skins";
            case ACCESSORIES, BLOCKED_ACCESSORIES -> "Equipments";
            case PARTY -> "Party Sharing";
            case LOCATION_SHARING, POSITION_RECIPIENTS -> "Location Sharing";
            case SYNC -> "Settings";
            case MODULES -> "Module Manager";
            case BLOCKED_CAPES -> "Cape";
            case SEARCH -> "Search";
        };
    }

    private void buildNavigation() {
        positionedNavScroll = Integer.MIN_VALUE;
        java.util.Arrays.fill(navChildCounts, 0);
        navBuilding = null;
        navItem("Home", Page.MAIN);
        navSection(Section.APPEARANCE);
        navItem("Animations", Page.ANIMATIONS);
        navAction("Cape", this::openCape, () -> page == Page.BLOCKED_CAPES);
        navItem("Equipments", Page.ACCESSORIES);
        navItem("Fonts", Page.FONTS);
        navItem("Hypixel Rank", Page.RANK);
        navItem("Nick Changer", Page.NICK);
        navItem("Player Size", Page.SIZE);
        navItem("Skins", Page.SKINS);
        navSection(Section.CONNECTIONS);
        navAction("Avatar", this::openAvatar, () -> false);
        navItem("Location Sharing", Page.LOCATION_SHARING);
        navItem("Party Sharing", Page.PARTY);
        navSection(Section.QOL);
        navItem("Freecam", Page.FREECAM);
        navItem("Motion Blur", Page.MOTION_BLUR);
        navItem("Paper Doll", Page.PAPER_DOLL);
        navItem("Performance HUD", Page.PERFORMANCE_HUD);
        navItem("Player Spin", Page.PLAYER_SPIN);
        navItem("Text Replacement", Page.TEXT_REPLACEMENTS);
        navItem("Vanilla Fixes", Page.VANILLA_FIX);
        navSection(Section.SKYBLOCK);
        navItem("Damage Splash", Page.DAMAGE);
        navItem("Item Cooldown", Page.ITEM_COOLDOWN);
        navItem("Item Customization", Page.ITEMS);
        navItem("Map Editor", Page.MAP);
        navItem("Mineshaft Announce", Page.MINESHAFT_ANNOUNCE);
        navItem("Pack Disabler", Page.PACK_DISABLER);
        navItem("Profit Tracker", Page.MINING_PROFIT);
        navItem("Purse Display", Page.PURSE_DISPLAY);
        navItem("Seymour Analyzer", Page.SEYMOUR);
        navItem("SkyBlock Level", Page.SKYBLOCK_LEVEL);
        navItem("Tooltip Tweaks", Page.TOOLTIP_TWEAKS);
        navClipBottom = new int[sidebarControls.size()];
        navTravel = new float[sidebarControls.size()];
        positionNavigation();
    }

    private static Section sectionFor(Page page) {
        if (page.qolOption() || VANILLA_FIX_OPTIONS.contains(page)) return Section.QOL;
        return switch (page) {
            case NICK, SIZE, COLOR, CHROMA, PRESETS, RANK, SKINS, ACCESSORIES, ANIMATIONS, FONTS, NICK_HIDER,
                 BLOCKED_NICKS, BLOCKED_ACCESSORIES, BLOCKED_CAPES, BLOCKED_SKINS -> Section.APPEARANCE;
            case PARTY, LOCATION_SHARING, POSITION_RECIPIENTS -> Section.CONNECTIONS;
            case EXPERIMENTAL, VANILLA_FIX, MOTION_BLUR, PLAYER_SPIN -> Section.QOL;
            case DAMAGE, ITEMS, MAP, SKYBLOCK_LEVEL, PURSE_DISPLAY, PACK_DISABLER, SEYMOUR, TOOLTIP_TWEAKS, ITEM_COOLDOWN, MINING_PROFIT, MINESHAFT_ANNOUNCE -> Section.SKYBLOCK;
            default -> null;
        };
    }

    private void selectSection(Section section, boolean animate) {
        if (splitNavigation()) {
            if (expanded != section) {
                closingSection = section == null ? expanded : null;
                if (section != null) navScroll = 0;
                draggingNavigation = false;
            }
            expanded = section;
            positionedNavScroll = Integer.MIN_VALUE;
            moduleReveal.value(hasModuleColumn() ? 1 : 0, animate);
            return;
        }
        expanded = section;
        positionedNavScroll = Integer.MIN_VALUE;
        for (Section candidate : Section.values()) {
            navTransitions[candidate.ordinal()].value(candidate == section ? 1 : 0, animate);
        }
    }

    private void navSection(Section section) {
        var button = new PinkUi.Action(panelX + 8, navTop, sideWidth - 18, 25, section.label, false,
            () -> {
                if (splitNavigation()) {
                    if (expanded != section) open(section.firstPage);
                } else {
                    selectSection(expanded == section ? null : section, ConfigManager.uiAnimationsEnabled);
                }
            })
            .leftAligned().selected(() -> expanded == section);
        sidebarControls.add(new NavEntry(addWidget(button), null, section));
        navBuilding = section;
    }

    private void navItem(String name, Page target) {
        navAction(name, () -> open(target), () -> target == page
            || target == Page.VANILLA_FIX && VANILLA_FIX_OPTIONS.contains(page)
            || target == Page.ACCESSORIES && page == Page.BLOCKED_ACCESSORIES
            || target == Page.SKINS && page == Page.BLOCKED_SKINS
            || target == Page.LOCATION_SHARING && page == Page.POSITION_RECIPIENTS
            || target == Page.NICK && sectionFor(page) == Section.APPEARANCE
                && (page == Page.COLOR || page == Page.CHROMA || page == Page.NICK_HIDER || page == Page.PRESETS || page == Page.BLOCKED_NICKS));
    }

    private void navAction(String name, Runnable callback, BooleanSupplier selected) {
        boolean module=splitNavigation() && navBuilding!=null;
        int indent = navBuilding == null || module ? 8 : 15;
        int x=module ? panelX+sideWidth : panelX;
        int width=module ? moduleWidth : sideWidth;
        var widget = new PinkUi.Action(x + indent, navTop, width - indent - 10, 21, name, false, callback)
            .leftAligned().selected(selected);
        if (module) widget.keepEnabledAppearance();
        if (navBuilding != null) {
            navChildCounts[navBuilding.ordinal()]++;
            if (font.width(UiText.tr(name)) > widget.getWidth() - 22) {
                widget.setTooltip(net.minecraft.client.gui.components.Tooltip.create(UiText.guiComponent(name)));
            }
        }
        sidebarControls.add(new NavEntry(addWidget(widget), navBuilding, null));
    }

    private int maxNavScroll() { return Math.max(0, navContentBottom - navBottom); }

    private boolean splitNavigation() { return moduleWidth > 0; }
    private boolean hasModuleColumn() { return splitNavigation() && expanded != null; }
    private int navigationRight() { return panelX + sideWidth + visibleModuleWidth; }
    private int navigationScrollLeft() { return splitNavigation() ? panelX + sideWidth : panelX + 1; }

    private void updateModuleWidth() {
        int width = Math.round(moduleWidth * moduleReveal.value(hasModuleColumn() ? 1 : 0, ConfigManager.uiAnimationsEnabled));
        if (width != visibleModuleWidth) positionedNavScroll = Integer.MIN_VALUE;
        visibleModuleWidth = width;
        if (width == 0 && !moduleReveal.running()) closingSection = null;
    }

    private int contentOffset() {
        return visibleModuleWidth - (hasModuleColumn() ? moduleWidth : 0);
    }

    private boolean contentInTransition(double x, double y) {
        return contentOffset() != 0 && StudioLayout.contains(x, y,
            panelX + sideWidth, panelY + 48, panelX + panelWidth, panelY + panelHeight);
    }

    private void positionNavigation() {
        if (!navAnimating && positionedNavScroll == navScroll) return;
        navAnimating = false;
        if (splitNavigation()) {
            positionSplitNavigation();
            return;
        }
        int y = navTop, clip = navBottom, endOfSection = y;
        float groupTravel = 0, nextSectionTravel = 0;
        boolean animate = ConfigManager.uiAnimationsEnabled;
        for (int i = 0; i < sidebarControls.size(); i++) {
            var entry = sidebarControls.get(i);
            var widget = entry.widget();
            if (entry.header() != null) {
                groupTravel = nextSectionTravel;
                y = Math.max(navTop, endOfSection);
                widget.setY(y - navScroll);
                y += 28;
                int index = entry.header().ordinal();
                float progress = navTransitions[index].value(expanded == entry.header() ? 1 : 0, animate);
                navAnimating |= navTransitions[index].running();
                nextSectionTravel = groupTravel + navTransitions[index].travel() * navChildCounts[index] * 23;
                endOfSection = y + Math.round(progress * navChildCounts[index] * 23);
                clip = endOfSection - navScroll;
            } else {
                widget.setY(y - navScroll);
                y += entry.parent() == null ? 26 : 23;
                if (entry.parent() == null) endOfSection = y;
            }
            navTravel[i] = entry.header() != null || entry.parent() != null ? groupTravel : 0;
            navClipBottom[i] = entry.parent() == null ? navBottom : clip;
        }
        navContentBottom = endOfSection;
        int clamped = Math.clamp(navScroll, 0, maxNavScroll());
        for (int i = 0; i < sidebarControls.size(); i++) {
            var entry = sidebarControls.get(i);
            var widget = entry.widget();
            widget.setY(widget.getY() + navScroll - clamped);
            if (entry.parent() != null) navClipBottom[i] = Math.min(navBottom, navClipBottom[i] + navScroll - clamped);
            widget.visible = navClipBottom[i] > navTop && widget.getBottom() > navTop && widget.getY() < navClipBottom[i];
            widget.active = entry.parent() == null || entry.parent() == expanded && widget.getBottom() <= navClipBottom[i];
        }
        navScroll = positionedNavScroll = clamped;
    }

    private void positionSplitNavigation() {
        int categoryY=navTop, moduleY=navTop;
        Section displayed = expanded;
        if (displayed == null && visibleModuleWidth > 0) displayed = closingSection;
        navContentBottom=navTop+(displayed==null ? 0 : navChildCounts[displayed.ordinal()]*25);
        navScroll=positionedNavScroll=Math.clamp(navScroll,0,maxNavScroll());
        for (int i=0;i<sidebarControls.size();i++) {
            var entry=sidebarControls.get(i);
            var widget=entry.widget();
            navClipBottom[i]=navBottom;
            navTravel[i]=0;
            if (entry.parent()==null) {
                widget.setY(categoryY);
                categoryY+=26;
            } else if (entry.parent()==displayed) {
                widget.setY(moduleY-navScroll);
                moduleY+=25;
            }
            widget.visible=(entry.parent()==null || entry.parent()==displayed && visibleModuleWidth > 8)
                && widget.getBottom()>navTop && widget.getY()<navBottom;
            widget.active=widget.visible && widget.getY()>=navTop && widget.getBottom()<=navBottom
                && (entry.parent()==null || entry.parent()==expanded && visibleModuleWidth==moduleWidth);
        }
    }

    private void experimental() {
        fullButton("Vanilla Fixes", () -> open(Page.VANILLA_FIX), false);
        fullButton("Motion Blur", () -> open(Page.MOTION_BLUR), false);
        fullButton("Player Spin", () -> open(Page.PLAYER_SPIN), false);
        fullButton("Freecam", () -> open(Page.FREECAM), false);
        fullButton("Text Replacement", () -> open(Page.TEXT_REPLACEMENTS), false);
    }

    private void vanillaFix() {
        textAction("Keyboard & Mouse", "", () -> ClientUiAccess.setScreen(minecraft, new KeyboardOverviewScreen(this)));
        for (Page option : VANILLA_FIX_OPTIONS) textAction(pageTitle(option), "", () -> open(option));
    }

    private void longSignText() {
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("unlimitedsigntext")) {
            paragraph("The installed Unlimited Sign Text mod handles this feature.", MUTED);
            return;
        }
        toggleRow("Long Sign Text", "Allow up to 384 characters per line on signs and hanging signs.",
            () -> ConfigManager.longSignTextEnabled, value -> ConfigManager.longSignTextEnabled = value);
    }

    private void inventoryBlur() {
        if (!UiBlurPolicy.inventoryAvailable()) {
            paragraph("The installed Inventory Blur mod handles this feature.", MUTED);
            return;
        }
        toggleRow("Inventory Blur", "Uses Minecraft’s menu blur strength.",
            () -> ConfigManager.inventoryBlurEnabled, value -> ConfigManager.inventoryBlurEnabled = value);
        sliderRow("Background Darkness (%)", "Adjust the dark overlay behind inventories, containers and sign editors.",
            () -> ConfigManager.inventoryDimPercent, 0, 100, 1, 80,
            value -> ConfigManager.inventoryDimPercent = (int) value);
    }

    private void packDisabler() {
        if (!HypixelPackDisabler.available()) {
            paragraph("The installed PackDisabler mod handles this feature.", MUTED);
            return;
        }
        section("Resource Pack", "");
        toggleRow("Hide Hypixel SkyBlock Pack", "Reloads textures when changed in SkyBlock.",
            () -> ConfigManager.hideHypixelSkyBlockPack, value -> {
                ConfigManager.hideHypixelSkyBlockPack = value;
                if (value) HypixelPackDisabler.warmManifest();
                HypixelPackDisabler.refresh(minecraft);
            });
        toggleRow("Hypixel Text Colors", "Uses Hypixel’s palette for standard colors such as gold and blue.", () -> ConfigManager.hypixelPackTextColors, value -> {
            ConfigManager.hypixelPackTextColors = value;
            HypixelPackDisabler.refresh(minecraft);
        });
        toggleRow("Hypixel Tooltip Background", "", () -> ConfigManager.hypixelPackTooltipBackground,
            value -> ConfigManager.hypixelPackTooltipBackground = value).setTooltip(null);
        packColorPreview();
        textAction("Keybind", "", () -> openKeybinds("Pack Disabler", "key.customcosmetics.pack_whitelist", "key.customcosmetics.pack_debug"));
        textAction("Reload Hypixel Pack", "", com.customcosmetics.features.pack.PackDisablerCommands::reload);
        paragraph("Hover an inventory item and press the Pack Disabler whitelist key to toggle its model.", MUTED);
        paragraph("/csb pack help", MUTED);
    }

    private void packColorPreview() {
        int y = row(22);
        String[] labels = {"Gold", "Blue", "Dark Red", "Dark Purple", "Yellow"};
        int[] colors = {0xFFFFAA00, 0xFF5555FF, 0xFFAA0000, 0xFFAA00AA, 0xFFFFFF55};
        int x = contentX + 6;
        for (int i = 0; i < labels.length; i++) {
            String sample = UiText.tr(labels[i]);
            int sampleX = x, color = colors[i];
            int sampleWidth = font.width(sample);
            if (sampleX + sampleWidth > contentX + contentWidth - 6) break;
            art.add(bounded(y, y + 22, g -> g.text(font, sample, sampleX, y + 6, color, true)));
            x += sampleWidth + 12;
        }
    }

    private void textColors() {
        if (textColorDraft == null) {
            textColorDraft = new java.util.TreeMap<>(ConfigManager.customTextColors);
            textColorsDraftEnabled = ConfigManager.customTextColorsEnabled;
        }
        toggleRow("Customize Text Colors", "", () -> textColorsDraftEnabled, value -> {
            textColorsDraftEnabled = value;
            rebuildWidgets();
        }, false).setTooltip(null);
        boolean paired = contentWidth >= 300;
        int width = paired ? (contentWidth - 12) / 2 : contentWidth;
        int inputY = row(paired ? 106 : 212);
        var sourceInput = textColorInput("Source Color", "&6 / gold / #FFAA00", textColorFrom,
            0xFFAA00, contentX, inputY, width);
        var targetInput = textColorInput("Replacement Color", "e.g. #FF66AA", textColorTo,
            0xFF66AA, paired ? contentX + width + 12 : contentX, paired ? inputY : inputY + 106, width);
        var from = sourceInput.field();
        var to = targetInput.field();
        var updateRule = fullButton("Add or Update Color Rule", () -> {
            Integer source = TextColorOverrides.parse(from.getValue()), target = TextColorOverrides.parse(to.getValue());
            if (source == null || target == null || source.equals(target)) return;
            editTextColorDraft(TextColorOverrides.hex(source), TextColorOverrides.hex(target));
        }, true, "Saving an existing source color updates its replacement.");
        fullButton("Save", this::applyTextColorDraft, false).active =
            textColorsDraftEnabled != ConfigManager.customTextColorsEnabled || !textColorDraft.equals(ConfigManager.customTextColors);
        Runnable validate = () -> {
            Integer source = sourceInput.syncPalette(), target = targetInput.syncPalette();
            updateRule.active = source != null && target != null && !source.equals(target);
        };
        from.setResponder(value -> { activity(); textColorFrom = value; validate.run(); });
        to.setResponder(value -> { activity(); textColorTo = value; validate.run(); });
        validate.run();

        textColorDraft.forEach((fromColor, toColor) -> {
            Integer source = TextColorOverrides.parse(fromColor), target = TextColorOverrides.parse(toColor);
            if (source == null || target == null) return;
            int y = row(25), x = contentX + 6;
            String sourceHex = TextColorOverrides.hex(source), targetHex = TextColorOverrides.hex(target);
            int second = x + 26 + font.width(sourceHex);
            art.add(bounded(y, y + 25, g -> {
                g.fill(x, y + 7, x + 10, y + 17, 0xFF000000 | source);
                g.fill(second, y + 7, second + 10, y + 17, 0xFF000000 | target);
            }));
            rawLabel(sourceHex + " →", x + 14, y + 8, TEXT, second - x - 15);
            rawLabel(targetHex, second + 14, y + 8, TEXT, Math.max(0, contentX + contentWidth - second - 122));
            int right = contentX + contentWidth;
            add(new PinkUi.Action(right - 102, y + 2, 42, 20, "Edit", false, () -> {
                from.setValue(sourceHex);
                to.setValue(targetHex);
                setFocused(to);
            }));
            add(new PinkUi.Action(right - 56, y + 2, 56, 20, "Remove", false,
                () -> editTextColorDraft(fromColor, null)));
        });
    }

    private TextColorInput textColorInput(String title, String example, String value, int defaultColor,
                                         int x, int y, int width) {
        String hint = "Minecraft color name, color code like &6, or #RRGGBB";
        indexOption(title, example + " " + hint, y);
        label(title, x + 6, y + 4, TEXT, width - 12);
        var field = input(x + 6, y + 17, width - 12, title, value, 24, ignored -> {});
        field.setHint(UiText.guiComponent(example));
        field.setTooltip(net.minecraft.client.gui.components.Tooltip.create(UiText.guiComponent(hint)));
        var picker = add(new PinkUi.ColorPicker(x + 7, y + 45, Math.min(290, width - 14), 54, defaultColor,
            rgb -> field.setValue(TextColorOverrides.hex(rgb))));
        return new TextColorInput(field, picker);
    }

    private record TextColorInput(PinkUi.Field field, PinkUi.ColorPicker picker) {
        Integer syncPalette() {
            String value = field.getValue();
            Integer rgb = TextColorOverrides.parse(value);
            field.invalid(!value.isBlank() && rgb == null);
            if (rgb != null && rgb != picker.rgb()) picker.setColor(rgb);
            return rgb;
        }
    }

    private void editTextColorDraft(String source, String replacement) {
        Integer sourceColor = TextColorOverrides.parse(source);
        textColorDraft.keySet().removeIf(key -> sourceColor.equals(TextColorOverrides.parse(key)));
        if (replacement != null) textColorDraft.put(source, replacement);
        activity();
        setFocused(null);
        rebuildWidgets();
    }

    private void applyTextColorDraft() {
        ConfigManager.customTextColorsEnabled = textColorsDraftEnabled;
        ConfigManager.customTextColors = java.util.Collections.unmodifiableMap(new java.util.TreeMap<>(textColorDraft));
        changed();
        HypixelPackDisabler.refresh(minecraft);
        setFocused(null);
        rebuildWidgets();
    }

    private void textReplacement() {
        toggleRow("Text Replacement", "", () -> ConfigManager.textReplacementsEnabled, enabled -> {
            ConfigManager.textReplacementsEnabled = enabled;
            TextReplacements.refreshChat(minecraft);
        }).setTooltip(null);
        var source = fieldRow("Source Text", "Source Text", textRuleSource, TextReplacements.MAX_SOURCE,
            "Matches exact text, including capitalization.", 250, ignored -> {});
        var replacement = fieldRow("Replacement Text", "Replacement Text", textRuleReplacement, TextReplacements.MAX_REPLACEMENT,
            "Leave empty to hide matching text.", 250, ignored -> {});
        source.setHint(UiText.guiComponent("Source Text"));
        replacement.setHint(UiText.guiComponent("Leave empty to hide matching text."));
        var save = fullButton("Save Text Rule", () -> {
            if (!canSaveTextRule()) return;
            var updated = new java.util.LinkedHashMap<>(ConfigManager.textReplacements);
            if (editingTextRule != null) updated.remove(editingTextRule);
            updated.put(textRuleSource, textRuleReplacement);
            saveTextRules(updated);
        }, true);
        save.active = canSaveTextRule();
        source.setResponder(value -> {
            activity(); textRuleSource = value; save.active = canSaveTextRule();
        });
        replacement.setResponder(value -> {
            activity(); textRuleReplacement = value; save.active = canSaveTextRule();
        });
        if (editingTextRule != null) fullButton("Cancel Edit", () -> {
            resetTextRuleDraft();
            rebuildWidgets();
        }, false);

        ConfigManager.textReplacements.forEach((from, to) -> {
            int y = row(25), right = contentX + contentWidth, maxWidth = contentWidth - 114;
            String text = from + " → " + (to.isEmpty() ? UiText.tr("(Hidden)") : to);
            String fitted = TextReplacements.rawWidth(() -> font.width(text)) <= maxWidth ? text
                : font.plainSubstrByWidth(text, Math.max(0, maxWidth - 8)) + "…";
            var sequence = TextReplacements.resolved(net.minecraft.util.FormattedCharSequence.forward(fitted, net.minecraft.network.chat.Style.EMPTY));
            art.add(bounded(y, y + 25, g -> g.text(font, sequence, contentX + 6, y + 8, TEXT, false)));
            add(new PinkUi.Action(right - 102, y + 2, 42, 20, "Edit", false, () -> {
                editingTextRule = from;
                textRuleSource = from;
                textRuleReplacement = to;
                rebuildWidgets();
            }));
            add(new PinkUi.Action(right - 56, y + 2, 56, 20, "Remove", false, () -> {
                var updated = new java.util.LinkedHashMap<>(ConfigManager.textReplacements);
                updated.remove(from);
                saveTextRules(updated);
            }));
        });
    }

    private boolean canSaveTextRule() {
        return TextReplacements.valid(textRuleSource, textRuleReplacement)
            && (editingTextRule != null || ConfigManager.textReplacements.containsKey(textRuleSource)
                || ConfigManager.textReplacements.size() < TextReplacements.MAX_RULES);
    }

    private void resetTextRuleDraft() {
        textRuleSource = textRuleReplacement = "";
        editingTextRule = null;
    }

    private void saveTextRules(java.util.Map<String, String> updated) {
        ConfigManager.textReplacements = TextReplacements.normalize(updated);
        TextReplacements.setRules(ConfigManager.textReplacements);
        TextReplacements.refreshChat(minecraft);
        resetTextRuleDraft();
        changed();
        setFocused(null);
        rebuildWidgets();
    }

    private static final List<HudLayout.Element> PERFORMANCE_METRICS = List.of(
        HudLayout.Element.PERFORMANCE_FPS, HudLayout.Element.PERFORMANCE_TPS, HudLayout.Element.PERFORMANCE_PING,
        HudLayout.Element.PERFORMANCE_CPS, HudLayout.Element.PERFORMANCE_KEYSTROKES);

    private record PerformanceSetting<T>(Supplier<T> get, Consumer<T> set) {}
    private record PerformanceSettings(
        PerformanceSetting<Boolean> enabled, PerformanceSetting<Boolean> shadow, PerformanceSetting<Boolean> followClickGuiFont,
        PerformanceSetting<String> bracket,
        PerformanceSetting<String> prefix, PerformanceSetting<String> suffix, PerformanceSetting<String> format,
        PerformanceSetting<Integer> labelColor,
        PerformanceSetting<Integer> valueColor, PerformanceSetting<Integer> backgroundColor, PerformanceSetting<Float> textOpacity,
        PerformanceSetting<Float> backgroundOpacity) {}
    private static final PerformanceSettings
        FPS_SETTINGS = new PerformanceSettings(
            new PerformanceSetting<>(() -> ConfigManager.performanceFpsEnabled, v -> ConfigManager.performanceFpsEnabled = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceFpsShadow, v -> ConfigManager.performanceFpsShadow = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceFpsFollowClickGuiFont, v -> ConfigManager.performanceFpsFollowClickGuiFont = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceFpsBracket, v -> ConfigManager.performanceFpsBracket = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceFpsPrefix, v -> ConfigManager.performanceFpsPrefix = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceFpsSuffix, v -> ConfigManager.performanceFpsSuffix = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceFpsFormat, v -> ConfigManager.performanceFpsFormat = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceFpsLabelColor, v -> ConfigManager.performanceFpsLabelColor = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceFpsValueColor, v -> ConfigManager.performanceFpsValueColor = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceFpsBackgroundColor, v -> ConfigManager.performanceFpsBackgroundColor = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceFpsTextOpacity, v -> ConfigManager.performanceFpsTextOpacity = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceFpsBackgroundOpacity, v -> ConfigManager.performanceFpsBackgroundOpacity = v)),
        TPS_SETTINGS = new PerformanceSettings(
            new PerformanceSetting<>(() -> ConfigManager.performanceTpsEnabled, v -> ConfigManager.performanceTpsEnabled = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceTpsShadow, v -> ConfigManager.performanceTpsShadow = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceTpsFollowClickGuiFont, v -> ConfigManager.performanceTpsFollowClickGuiFont = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceTpsBracket, v -> ConfigManager.performanceTpsBracket = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceTpsPrefix, v -> ConfigManager.performanceTpsPrefix = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceTpsSuffix, v -> ConfigManager.performanceTpsSuffix = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceTpsFormat, v -> ConfigManager.performanceTpsFormat = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceTpsLabelColor, v -> ConfigManager.performanceTpsLabelColor = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceTpsValueColor, v -> ConfigManager.performanceTpsValueColor = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceTpsBackgroundColor, v -> ConfigManager.performanceTpsBackgroundColor = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceTpsTextOpacity, v -> ConfigManager.performanceTpsTextOpacity = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceTpsBackgroundOpacity, v -> ConfigManager.performanceTpsBackgroundOpacity = v)),
        PING_SETTINGS = new PerformanceSettings(
            new PerformanceSetting<>(() -> ConfigManager.performancePingEnabled, v -> ConfigManager.performancePingEnabled = v),
            new PerformanceSetting<>(() -> ConfigManager.performancePingShadow, v -> ConfigManager.performancePingShadow = v),
            new PerformanceSetting<>(() -> ConfigManager.performancePingFollowClickGuiFont, v -> ConfigManager.performancePingFollowClickGuiFont = v),
            new PerformanceSetting<>(() -> ConfigManager.performancePingBracket, v -> ConfigManager.performancePingBracket = v),
            new PerformanceSetting<>(() -> ConfigManager.performancePingPrefix, v -> ConfigManager.performancePingPrefix = v),
            new PerformanceSetting<>(() -> ConfigManager.performancePingSuffix, v -> ConfigManager.performancePingSuffix = v),
            new PerformanceSetting<>(() -> ConfigManager.performancePingFormat, v -> ConfigManager.performancePingFormat = v),
            new PerformanceSetting<>(() -> ConfigManager.performancePingLabelColor, v -> ConfigManager.performancePingLabelColor = v),
            new PerformanceSetting<>(() -> ConfigManager.performancePingValueColor, v -> ConfigManager.performancePingValueColor = v),
            new PerformanceSetting<>(() -> ConfigManager.performancePingBackgroundColor, v -> ConfigManager.performancePingBackgroundColor = v),
            new PerformanceSetting<>(() -> ConfigManager.performancePingTextOpacity, v -> ConfigManager.performancePingTextOpacity = v),
            new PerformanceSetting<>(() -> ConfigManager.performancePingBackgroundOpacity, v -> ConfigManager.performancePingBackgroundOpacity = v)),
        CPS_SETTINGS = new PerformanceSettings(
            new PerformanceSetting<>(() -> ConfigManager.performanceCpsEnabled, v -> ConfigManager.performanceCpsEnabled = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceCpsShadow, v -> ConfigManager.performanceCpsShadow = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceCpsFollowClickGuiFont, v -> ConfigManager.performanceCpsFollowClickGuiFont = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceCpsBracket, v -> ConfigManager.performanceCpsBracket = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceCpsPrefix, v -> ConfigManager.performanceCpsPrefix = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceCpsSuffix, v -> ConfigManager.performanceCpsSuffix = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceCpsFormat, v -> ConfigManager.performanceCpsFormat = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceCpsLabelColor, v -> ConfigManager.performanceCpsLabelColor = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceCpsValueColor, v -> ConfigManager.performanceCpsValueColor = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceCpsBackgroundColor, v -> ConfigManager.performanceCpsBackgroundColor = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceCpsTextOpacity, v -> ConfigManager.performanceCpsTextOpacity = v),
            new PerformanceSetting<>(() -> ConfigManager.performanceCpsBackgroundOpacity, v -> ConfigManager.performanceCpsBackgroundOpacity = v));

    private enum HudOptions { NONE, CONTENT, APPEARANCE }
    private HudOptions hudOptions = HudOptions.NONE;
    private String expandedHudColor = "";

    private void performanceTabs() {
        indexOption("HUD Metric", "", rowY);
        boolean narrow = contentWidth < 206;
        int y = row(narrow ? 42 : 26);
        for (int i = 0; i < PERFORMANCE_METRICS.size(); i++) {
            var item = PERFORMANCE_METRICS.get(i);
            int columns = narrow ? (i < 3 ? 3 : 2) : PERFORMANCE_METRICS.size();
            int column = narrow && i >= 3 ? i - 3 : i;
            int step = narrow ? contentWidth / columns : (contentWidth - 36) / columns;
            int width = column == columns - 1 ? contentWidth - column * step : step - 2;
            int tabY = narrow && i >= 3 ? y + 21 : y;
            var tab = add(new PinkUi.Action(contentX + column * step, tabY, width, narrow ? 21 : 24,
                item.label, item == performanceMetric, () -> {
                if (performanceMetric == item) return;
                performanceMetric = item;
                expandedHudColor = "";
                scroll = 0;
                rebuildWidgets();
            }).filled());
            if (item == HudLayout.Element.PERFORMANCE_CPS) tab.rawLabel();
        }
    }

    private void performanceHud() {
        performanceTabs();
        var metric = performanceMetric;
        boolean keys = metric == HudLayout.Element.PERFORMANCE_KEYSTROKES;
        var style = switch (metric) {
            case PERFORMANCE_TPS -> TPS_SETTINGS;
            case PERFORMANCE_PING -> PING_SETTINGS;
            case PERFORMANCE_CPS -> CPS_SETTINGS;
            case PERFORMANCE_FPS -> FPS_SETTINGS;
            default -> null;
        };
        int top = rowY;
        boolean stacked = contentWidth < 235;
        int controlsWidth = stacked ? contentWidth : (contentWidth + 10) / 2;
        String hint = switch (metric) {
            case PERFORMANCE_CPS -> "Show left and right clicks per second.";
            case PERFORMANCE_TPS -> "Estimated from the server's clock updates.";
            default -> "";
        };
        toggleCell("Show " + metric.label, hint,
            keys ? () -> ConfigManager.performanceKeystrokesEnabled : style.enabled().get()::get,
            keys ? v -> ConfigManager.performanceKeystrokesEnabled = v : style.enabled().set(),
            true, contentX, row(24), controlsWidth);
        toggleCell("Border", "", () -> PerformanceBorder.get(metric).enabled(), enabled -> {
            var border = PerformanceBorder.get(metric);
            PerformanceBorder.set(metric, new PerformanceBorder(enabled, border.width(), border.color()));
            expandedHudColor = "";
            rebuildWidgets();
        }, true, contentX, row(24), controlsWidth);
        int editY = row(26);
        indexOption("Edit HUD Positions", "", editY);
        add(new PinkUi.Action(contentX, editY, controlsWidth, 24, "Edit HUD Positions", false, this::openHudEditor).filled());

        int previewX = stacked ? contentX : contentX + controlsWidth + 10;
        int previewY = stacked ? row(keys ? 82 : 39) : top;
        int previewW = contentX + contentWidth - previewX;
        int previewH = stacked ? rowY - previewY - 4 : editY + 24 - top;
        art.add(bounded(previewY, previewY + previewH, g -> {
            rounded(g, previewX, previewY, previewW, previewH, 6, 0xE6374255);
            PerformanceHud.drawSample(g, metric, previewX + 5, previewY + 4, previewW - 10, previewH - 8);
        }));

        switch (metric) {
            case PERFORMANCE_FPS -> updateInterval("FPS Update Interval", ConfigManager.performanceFpsUpdateMs,
                ms -> ConfigManager.performanceFpsUpdateMs = ms);
            case PERFORMANCE_TPS -> updateInterval("TPS Update Interval", ConfigManager.performanceTpsUpdateMs,
                ms -> ConfigManager.performanceTpsUpdateMs = ms);
            case PERFORMANCE_PING -> updateInterval("Ping Update Interval", ConfigManager.performancePingUpdateMs,
                ms -> ConfigManager.performancePingUpdateMs = ms);
        }
        if (PerformanceBorder.get(metric).enabled()) {
            rowY += 4;
            int width = contentWidth >= 460 ? (contentWidth - 16) / 2 : contentWidth;
            int y = row(32);
            indexOption("Border Thickness", "", y);
            add(new PinkUi.Slider(contentX + 4, y + 1, width - 8, "Border Thickness",
                PerformanceBorder.get(metric).width(), PerformanceBorder.MIN_WIDTH, PerformanceBorder.MAX_WIDTH, 1, v -> {
                    var border = PerformanceBorder.get(metric);
                    PerformanceBorder.set(metric, new PerformanceBorder(true, (int)v, border.color()));
                    changed();
                }).showValue(v -> (int)v + " px"));
            int colorX = contentX + contentWidth - width;
            hudColor(PerformanceChroma.BORDER, PerformanceBorder.get(metric).color(), color -> {
                var border = PerformanceBorder.get(metric);
                PerformanceBorder.set(metric, new PerformanceBorder(true, border.width(), color));
            }, colorX, width == contentWidth ? row(28) : y, width);
        }

        rowY += 4;
        int y = row(26), half = (contentWidth - 6) / 2;
        hudGroup(keys ? "Visible Keys" : "Text Format", HudOptions.CONTENT, contentX, y, half);
        hudGroup("Colors & Font", HudOptions.APPEARANCE, contentX + half + 6, y, half);
        if (hudOptions == HudOptions.CONTENT) {
            if (keys) keystrokesContent();
            else metricContent(style);
        } else if (hudOptions == HudOptions.APPEARANCE) {
            if (keys) keystrokesStyle();
            else metricStyle(style);
        }
    }

    private void hudGroup(String title, HudOptions group, int x, int y, int width) {
        boolean open = hudOptions == group;
        String label = UiText.tr(title);
        if (font.width(label) + 23 > width) {
            label = UiText.tr(group == HudOptions.APPEARANCE ? "Style" : title.equals("Visible Keys") ? "Keys" : "Format");
        }
        indexOption(title, "", y);
        add(new PinkUi.Action(x, y, width, 24, title, false, () -> {
            hudOptions = open ? HudOptions.NONE : group;
            expandedHudColor = "";
            rebuildWidgets();
            if (!open) {
                scroll = Math.clamp(y - viewTop, 0, maxScroll());
                positionControls();
            }
        }).filled().selected(() -> open).displayAs((open ? "- " : "+ ") + label));
    }

    private void updateInterval(String label, int current, java.util.function.IntConsumer save) {
        rowY += 4;
        int y = row(32);
        indexOption(label, "", y);
        add(new PinkUi.Slider(contentX + 4, y + 1, contentWidth - 8, label, current,
            PerformanceRefresh.STEP_MS, PerformanceRefresh.MAX_MS, PerformanceRefresh.STEP_MS, value -> {
                save.accept((int) value);
                changed();
            }).showValue(value -> (int) value + " ms"));
    }

    private void metricContent(PerformanceSettings style) {
        dropdown("Brackets", List.of("none", "square", "round", "curly", "angle"),
            List.of("None", "[ ]", "( )", "{ }", "< >"), style.bracket().get(), style.bracket().set());
        String metricLabel = performanceMetric.label;
        dropdown("Metric Label Position", List.of("prefix", "suffix", "hidden", "custom"),
            List.of("As Prefix", "As Suffix", "No Label", "Custom"), () -> {
                String prefix = style.prefix().get().get(), suffix = style.suffix().get().get();
                if ((metricLabel + ": ").equals(prefix) && "".equals(suffix)) return "prefix";
                if ("".equals(prefix) && (" " + metricLabel).equals(suffix)) return "suffix";
                return "".equals(prefix) && "".equals(suffix) ? "hidden" : "custom";
            }, position -> {
                if ("custom".equals(position)) return;
                style.prefix().set().accept("prefix".equals(position) ? metricLabel + ": " : "");
                style.suffix().set().accept("suffix".equals(position) ? " " + metricLabel : "");
            });
        fieldRow("Text Prefix", "Text Prefix", style.prefix().get().get(), 32, "", 132,
            value -> { style.prefix().set().accept(value); changed(); });
        fieldRow("Text Suffix", "Text Suffix", style.suffix().get().get(), 32, "", 132,
            value -> { style.suffix().set().accept(value); changed(); });
        fieldRow("Value Format", "Value Format", style.format().get().get(), 48,
            style == CPS_SETTINGS ? "Use #left or #cps for left clicks, #right for right clicks and #total for both."
                : "Customize how the metric value and its units are displayed.", 132,
            value -> { style.format().set().accept(value); changed(); });
        if (performanceMetric == HudLayout.Element.PERFORMANCE_TPS) {
            sliderGrid(List.of(new NumericSetting("TPS Decimal Places", () -> ConfigManager.performanceTpsDecimals,
                0, 3, 1, 1, v -> ConfigManager.performanceTpsDecimals = (int)v)));
            toggleRow("Keep TPS Trailing Zeros", "", () -> ConfigManager.performanceTpsTrailingZeros,
                v -> ConfigManager.performanceTpsTrailingZeros = v);
        }
    }

    private void metricStyle(PerformanceSettings style) {
        toggleRow("Use ClickGUI Font", "", style.followClickGuiFont().get()::get, style.followClickGuiFont().set());
        toggleRow("Text Shadow", "", style.shadow().get()::get, style.shadow().set());
        sliderGrid(List.of(
            new NumericSetting("Text Opacity", () -> style.textOpacity().get().get(), 0, 1, .05, 1,
                v -> style.textOpacity().set().accept((float) v)),
            new NumericSetting("Background Opacity", () -> style.backgroundOpacity().get().get(), 0, 1, .05, style == CPS_SETTINGS ? .45 : 0,
                v -> style.backgroundOpacity().set().accept((float) v))));
        performanceHudColor(PerformanceChroma.LABEL, style.labelColor().get().get(), style.labelColor().set()::accept);
        performanceHudColor(PerformanceChroma.VALUE, style.valueColor().get().get(), style.valueColor().set()::accept);
        performanceHudColor(PerformanceChroma.BACKGROUND, style.backgroundColor().get().get(), style.backgroundColor().set()::accept);
    }

    private void keystrokesContent() {
        toggleRow("Movement Keys", "", () -> ConfigManager.performanceKeystrokesMovement, v -> ConfigManager.performanceKeystrokesMovement = v);
        toggleRow("Jump Key", "", () -> ConfigManager.performanceKeystrokesJump, v -> ConfigManager.performanceKeystrokesJump = v);
        toggleRow("Mouse Buttons", "", () -> ConfigManager.performanceKeystrokesMouse, v -> ConfigManager.performanceKeystrokesMouse = v);
        toggleRow("CPS on Mouse Buttons", "Show click counts on the mouse buttons independently of the CPS HUD.",
            () -> ConfigManager.performanceKeystrokesShowCps, v -> ConfigManager.performanceKeystrokesShowCps = v);
    }

    private void keystrokesStyle() {
        toggleRow("Use ClickGUI Font", "", () -> ConfigManager.performanceKeystrokesFollowClickGuiFont,
            v -> ConfigManager.performanceKeystrokesFollowClickGuiFont = v);
        toggleRow("Text Shadow", "", () -> ConfigManager.performanceKeystrokesShadow, v -> ConfigManager.performanceKeystrokesShadow = v);
        sliderGrid(List.of(
            new NumericSetting("Text Opacity", () -> ConfigManager.performanceKeystrokesTextOpacity, 0, 1, .05, 1,
                v -> ConfigManager.performanceKeystrokesTextOpacity = (float)v),
            new NumericSetting("Background Opacity", () -> ConfigManager.performanceKeystrokesBackgroundOpacity, 0, 1, .05, .5,
                v -> ConfigManager.performanceKeystrokesBackgroundOpacity = (float)v),
            new NumericSetting("Pressed Background Opacity", () -> ConfigManager.performanceKeystrokesPressedOpacity, 0, 1, .05, .9,
                v -> ConfigManager.performanceKeystrokesPressedOpacity = (float)v)),
            contentWidth >= 500 ? 3 : contentWidth >= 330 ? 2 : 1, true, true);
        performanceHudColor(PerformanceChroma.TEXT, ConfigManager.performanceKeystrokesTextColor, v -> ConfigManager.performanceKeystrokesTextColor = v);
        performanceHudColor(PerformanceChroma.BACKGROUND, ConfigManager.performanceKeystrokesBackgroundColor, v -> ConfigManager.performanceKeystrokesBackgroundColor = v);
        performanceHudColor(PerformanceChroma.PRESSED_TEXT, ConfigManager.performanceKeystrokesPressedTextColor, v -> ConfigManager.performanceKeystrokesPressedTextColor = v);
        performanceHudColor(PerformanceChroma.PRESSED_BACKGROUND, ConfigManager.performanceKeystrokesPressedColor, v -> ConfigManager.performanceKeystrokesPressedColor = v);
    }

    private void performanceHudColor(PerformanceChroma role, int color, IntConsumer save) {
        hudColor(role, color, save, contentX, row(26), contentWidth);
    }

    private void hudColor(PerformanceChroma role, int color, IntConsumer save, int x, int y, int width) {
        var element = performanceMetric;
        String title = role.label;
        indexOption(title, "", y);
        int right = x + width - 4;
        int toggleWidth = font.width(UiText.tr("Chroma")) + 40;
        boolean narrow = width < toggleWidth + 114;
        boolean stacked = font.width(UiText.tr(title)) + toggleWidth + 120 > width;
        label(title, x + 4, y + (stacked ? 1 : 9), TEXT, width - (stacked ? 8 : toggleWidth + 116));
        if (stacked) {
            y += 14;
            rowY += 14;
        }
        int toggleX = narrow || stacked ? x + 4 : right - 106 - toggleWidth;
        label("Chroma", toggleX, y + 9, TEXT, toggleWidth - 36);
        var chroma = add(new PinkUi.Toggle(toggleX, y + 4, title + " Chroma", () -> role.enabled(element), () -> {
            role.toggle(element);
            changed();
        }).rowWidth(toggleWidth));
        chroma.setTooltip(net.minecraft.client.gui.components.Tooltip.create(UiText.guiComponent("Animate this color without changing the saved RGB value.")));
        if (narrow) {
            y += 23;
            rowY += 23;
        }
        boolean expanded = title.equals(expandedHudColor);
        var field = add(new PinkUi.Field(font, right - 96, y + 2, 60, title, 22));
        field.setMaxLength(7);
        field.setValue(hex(color));
        var swatch = new PinkUi.Action(right - 32, y + 2, 32, 22, title, false, () -> {
            expandedHudColor = expanded ? "" : title;
            rebuildWidgets();
        }) {
            int rgb = color;
            @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float dt) {
                int sx = getX(), sy = getY();
                outline(g, sx, sy, 32, 22, 5, isHoveredOrFocused() || expanded ? PINK : BORDER, CARD);
                rounded(g, sx + 4, sy + 4, 14, 14, 3, 0xFF000000 | role.rgb(element, rgb));
                for (int i = 0; i < 3; i++) {
                    int line = sy + (expanded ? 12 - i : 10 + i);
                    g.fill(sx + 22 + i, line, sx + 27 - i, line + 1, TEXT);
                }
            }
        };
        swatch.setTooltip(net.minecraft.client.gui.components.Tooltip.create(UiText.guiComponent(title)));
        add(swatch);
        var palette = expanded ? add(new PinkUi.ColorPicker(x + 4, row(56), width - 8, 52, color,
            rgb -> field.setValue(hex(rgb)))) : null;
        field.setResponder(value -> {
            boolean valid = value.matches("#?[0-9a-fA-F]{6}");
            field.invalid(!valid);
            if (!valid) return;
            int rgb = Integer.parseInt(value.replace("#", ""), 16);
            swatch.rgb = rgb;
            if (palette != null && field.isFocused()) palette.setColor(rgb);
            save.accept(rgb);
            changed();
        });
    }

    private void selectHudOption(SettingsSearch.Entry option) {
        String title = option.title();
        if (option.section().equals("Keystrokes")) performanceMetric = HudLayout.Element.PERFORMANCE_KEYSTROKES;
        else if (option.section().equals("CPS")) performanceMetric = HudLayout.Element.PERFORMANCE_CPS;
        else if (title.contains("TPS")) performanceMetric = HudLayout.Element.PERFORMANCE_TPS;
        else if (title.contains("Ping")) performanceMetric = HudLayout.Element.PERFORMANCE_PING;
        else if (title.contains("FPS") || performanceMetric == HudLayout.Element.PERFORMANCE_KEYSTROKES
            && java.util.Set.of("Brackets", "Metric Label Position", "Text Prefix", "Text Suffix", "Value Format",
                "Label Color", "Value Color").contains(title)) performanceMetric = HudLayout.Element.PERFORMANCE_FPS;
        hudOptions = switch (title) {
            case "Movement Keys", "Jump Key", "Mouse Buttons", "CPS on Mouse Buttons", "Brackets", "Metric Label Position",
                "Text Prefix", "Text Suffix", "Value Format", "TPS Decimal Places", "Keep TPS Trailing Zeros" -> HudOptions.CONTENT;
            case "Use ClickGUI Font", "Text Shadow", "Text Opacity", "Background Opacity", "Pressed Background Opacity",
                "Label Color", "Value Color", "Text Color", "Background Color", "Pressed Text Color",
                "Pressed Background Color" -> HudOptions.APPEARANCE;
            default -> HudOptions.NONE;
        };
        expandedHudColor = title.endsWith(" Color") ? title : "";
    }

    private void paperDoll() {
        toggleRow("Show Paper Doll", "Display a small model of your player on the HUD.",
            () -> ConfigManager.paperDollEnabled, value -> ConfigManager.paperDollEnabled = value);
        toggleRow("Live Pose", "Show your current movement and pose instead of a standing model.",
            () -> ConfigManager.paperDollLivePose, value -> ConfigManager.paperDollLivePose = value);
        toggleRow("Hide Armor", "", () -> ConfigManager.paperDollHideArmor, value -> ConfigManager.paperDollHideArmor = value);
        toggleRow("Head Restore", "Return the model's head to center when you stop looking around.",
            () -> ConfigManager.paperDollHeadRestore, value -> ConfigManager.paperDollHeadRestore = value);
        fullButton("Edit HUD Positions", this::openHudEditor, true, "Drag the Paper Doll to move it and scroll to resize it.");
        sliderGrid(List.of(
            new NumericSetting("Restore Speed", () -> ConfigManager.paperDollHeadRestoreSpeed, .25, 2, .05, 1,
                v -> ConfigManager.paperDollHeadRestoreSpeed = (float) v, "Applies when Head Restore is enabled."),
            new NumericSetting("Facing Angle", () -> ConfigManager.paperDollFacingAngle, -180, 180, 1, 20,
                v -> ConfigManager.paperDollFacingAngle = (float) v),
            new NumericSetting("Head Yaw Range", () -> ConfigManager.paperDollHeadYawRange, 0, 90, 1, 30,
                v -> ConfigManager.paperDollHeadYawRange = (float) v),
            new NumericSetting("Head Pitch Range", () -> ConfigManager.paperDollHeadPitchRange, 0, 90, 1, 50,
                v -> ConfigManager.paperDollHeadPitchRange = (float) v)));
    }

    static CosmeticsScreen forHud(HudLayoutEditor editor, HudLayout.Element element) {
        Page destination = switch (element) {
            case PAPER_DOLL -> Page.PAPER_DOLL;
            case MINING_PROFIT -> Page.MINING_PROFIT;
            default -> PerformanceHud.isMetric(element) ? Page.PERFORMANCE_HUD : Page.HUD_LAYOUT;
        };
        var screen = new CosmeticsScreen(editor, destination);
        if (destination == Page.PERFORMANCE_HUD) screen.performanceMetric = element;
        if (destination == Page.HUD_LAYOUT) {
            screen.hudElement = element;
            screen.hudDetails = true;
        }
        return screen;
    }

    static CosmeticsScreen forHudModule(Screen parent, String moduleName) {
        var screen = new CosmeticsScreen(parent, Page.CHEATING);
        screen.requestedCheatingModule = moduleName;
        return screen;
    }

    static Screen forHudAddon(Screen parent, Supplier<Screen> destination) {
        if (ConfigManager.gameplayPanelConfirmed) return destination.get();
        var screen = new CosmeticsScreen(parent, Page.CHEATING);
        screen.pendingHudAddon = destination;
        return screen;
    }

    boolean fromHudEditor() { return parent instanceof HudLayoutEditor; }

    private void hudLayout(){
        if (!HudLayout.available()) {
            label("Standalone HUD Manager controls the HUD.", contentX + 6, row(22) + 5, DIM, contentWidth - 12);
            return;
        }
        toggleRow("HUD Manager","",()->ConfigManager.hudLayoutEnabled,v->ConfigManager.hudLayoutEnabled=v);
        fullButton("Edit HUD Positions", this::openHudEditor, true);
        toggleRow("5 px Grid","Snap to 5 px while dragging.",()->ConfigManager.hudLayoutGrid,v->ConfigManager.hudLayoutGrid=v);
        fullButton("Fine adjustments", () -> {
            hudDetails = !hudDetails;
            rebuildWidgets();
        }, false, "Choose a HUD to edit its position, scale and opacity.")
            .displayAs(UiText.tr("Fine adjustments") + (hudDetails ? "  ▴" : "  ▾")).selected(() -> hudDetails);
        if (!hudDetails) return;
        var elements=List.of(HudLayout.Element.values());
        for(var element:elements)indexOption(element.label,"",rowY);
        dropdown("HUD Element",elements.stream().map(Enum::name).toList(),elements.stream().map(e->e.label).toList(),
            ()->hudElement.name(),selected->hudElement=HudLayout.Element.valueOf(selected));
        var element=hudElement;
        toggleRow("Visible","",()->HudLayout.options(element).visible(),v->{var o=HudLayout.options(element);HudLayout.set(element,new HudLayout.Options(v,o.scale(),o.opacity(),o.x(),o.y()));});
        sliderGrid(List.of(
            new NumericSetting("X Offset",()->HudLayout.options(element).x(),-width,width,1,0,v->{var o=HudLayout.options(element);HudLayout.set(element,new HudLayout.Options(o.visible(),o.scale(),o.opacity(),hudOffset(v,width),o.y()));}),
            new NumericSetting("Y Offset",()->HudLayout.options(element).y(),-height,height,1,0,v->{var o=HudLayout.options(element);HudLayout.set(element,new HudLayout.Options(o.visible(),o.scale(),o.opacity(),o.x(),hudOffset(v,height)));}),
            new NumericSetting("Scale",()->HudLayout.options(element).scale(),.25,3,.05,1,v->{var o=HudLayout.options(element);HudLayout.set(element,new HudLayout.Options(o.visible(),(float)v,o.opacity(),o.x(),o.y()));}),
            new NumericSetting("Opacity",()->HudLayout.options(element).opacity(),0,1,.05,1,v->{var o=HudLayout.options(element);HudLayout.set(element,new HudLayout.Options(o.visible(),o.scale(),(float)v,o.x(),o.y()));})
        ));
        fullButton("Reset HUD Element",()->{HudLayout.set(element,HudLayout.defaults(element));changed();rebuildWidgets();},false);
    }

    private void openHudEditor() {
        openHudEditor(false);
    }

    private void openHudEditor(boolean modules) {
        if (parent instanceof HudLayoutEditor editor) {
            if (page == Page.PERFORMANCE_HUD) editor.focusMetric(performanceMetric);
            onClose();
            return;
        }
        if (HudLayout.available()) {
            ConfigManager.hudLayoutEnabled = true;
            com.customcosmetics.config.FeatureModules.set(com.customcosmetics.config.FeatureModules.Feature.HUD_LAYOUT, true);
            ConfigManager.requestSave();
        }
        var editor = new HudLayoutEditor(this, modules);
        if (page == Page.PERFORMANCE_HUD) editor.focusMetric(performanceMetric);
        ClientUiAccess.setScreen(minecraft, editor);
    }

    private void miningProfit() {
        section("Tracking", "");
        toggleRow("Profit Tracker","Estimate the value of loot added to sacks and your inventory.",()->ConfigManager.miningProfitEnabled,
            value->ConfigManager.miningProfitEnabled=value);
        compactColumns = 0;
        fullButton("Activities", () -> ClientUiAccess.setScreen(minecraft, new ProfitTrackerScreen(this, true)),
            true, "Select which activities to track. Filtered totals exclude purse changes.");
        toggleRow("Track Sack Drops","",()->ConfigManager.profitTrackerSackDrops,value->ConfigManager.profitTrackerSackDrops=value);
        toggleRow("Track Inventory Drops","Count new inventory items that have a Bazaar or Auction House price.",
            ()->ConfigManager.profitTrackerInventoryDrops,value->ConfigManager.profitTrackerInventoryDrops=value);
        toggleRow("Track Natural Drops","Count gathered materials, mob drops and verified rewards.",
            ()->ConfigManager.profitTrackerNaturalDrops,value->{
                ConfigManager.profitTrackerNaturalDrops=value;
                ProfitTracker.displayChanged();
            });
        toggleRow("Track Crafted Items","Count newly observed items primarily obtained through crafting, smelting or forging.",
            ()->ConfigManager.profitTrackerCraftedItems,value->{
                ConfigManager.profitTrackerCraftedItems=value;
                ProfitTracker.displayChanged();
            });
        toggleRow("Track Purse Changes", ProfitTracker.filteringActivities()
            ? "Purse changes are excluded while filtering activities."
            : "Count coins gained or spent outside bank and market transactions.",
            ()->ConfigManager.profitTrackerTrackPurse,ProfitTracker::trackPurse);
        compactColumns = 0;
        textAction("Manage Tracked Items", "", () -> ClientUiAccess.setScreen(minecraft, new ProfitTrackerScreen(this)));
        section("Pricing and timing", "");
        dropdown("Bazaar Pricing",List.of("instant_sell","instant_buy"),List.of("Bazaar Instant Sell","Bazaar Instant Buy"),
            () -> ConfigManager.profitTrackerBazaarPrice,value -> {
                ConfigManager.profitTrackerBazaarPrice=value;
                ProfitTracker.displayChanged();
            });
        dropdown("Gemstone Type",ProfitTracker.GEMSTONE_TIERS,List.of("Drop Tier","Rough","Flawed","Fine","Flawless"),
            () -> ConfigManager.miningProfitGemstoneTier,value -> {
                ConfigManager.miningProfitGemstoneTier=value;
                ProfitTracker.displayChanged();
            });
        dropdown("Idle Tracker",List.of("pause","reset"),List.of("Pause Timer","Reset Session"),
            () -> ConfigManager.miningProfitResetWhenIdle ? "reset" : "pause",
            value -> ConfigManager.miningProfitResetWhenIdle="reset".equals(value));
        sliderGrid(List.of(new NumericSetting("Idle Timeout (s)",()->ConfigManager.profitTrackerIdleSeconds,
            15,120,1,60,value->ProfitTracker.idleSeconds((int)value),
            "Pause or reset after this long without new loot.")),1,false,true);
        section("HUD Display", "");
        toggleRow("Show Profit HUD","Keep tracking drops while the display is hidden.",
            ()->ConfigManager.profitTrackerHudVisible,value->ConfigManager.profitTrackerHudVisible=value);
        toggleRow("Abbreviate Item Quantities","",()->ConfigManager.profitTrackerCompactQuantities,value->{
            ConfigManager.profitTrackerCompactQuantities=value;
            ProfitTracker.displayChanged();
        });
        toggleRow("Abbreviate Item Profit","",()->!ConfigManager.miningProfitFullValues,value->{
            ConfigManager.miningProfitFullValues=!value;
            ProfitTracker.displayChanged();
        });
        toggleRow("Abbreviate Session and Hourly Profit","",()->!ConfigManager.profitTrackerFullTotals,value->{
            ConfigManager.profitTrackerFullTotals=!value;
            ProfitTracker.displayChanged();
        });
        compactColumns = 0;
        dropdown("HUD Background",List.of("off","panel","rows"),List.of("Off","Full Panel","Per Row"),
            ()->ConfigManager.miningProfitBackground,value->ConfigManager.miningProfitBackground=value);
        dropdown("Text Shadow",List.of("off","vanilla","strong"),List.of("Off","Vanilla","Strong"),
            ()->ConfigManager.miningProfitTextShadow,value->ConfigManager.miningProfitTextShadow=value);
        sliderGrid(List.of(new NumericSetting("Background Opacity",()->ConfigManager.miningProfitBackgroundOpacity,
            0,1,.05,.4,value->ConfigManager.miningProfitBackgroundOpacity=(float)value)),1,false,true);
        compactColumns = 0;
        textAction("Configure Profit HUD Key", "", () -> openKeybinds("Configure Profit HUD Key", "key.customcosmetics.profit_tracker_hud"));
        textAction("Edit HUD Positions", "", () -> openHudEditor(true));
        int y = row(30);
        label("Enable Sack Notifications in SkyBlock.",contentX+5,y+4,DIM,contentWidth-10);
        label("Hover over the HUD in your inventory for options.",contentX+5,y+17,DIM,contentWidth-10);
    }

    private static float hudOffset(double value, int dimension) {
        if (!ConfigManager.hudLayoutGrid) return (float) value;
        int limit = dimension / HudGrid.SPACING * HudGrid.SPACING;
        return Math.clamp(HudGrid.snap(value), -limit, limit);
    }

    private void customSky(){
        toggleRow("Optifine Skies","OptiFine and MCPatcher skies.",()->ConfigManager.customSkyEnabled,v->ConfigManager.customSkyEnabled=v);
        toggleRow("Vanilla Sky Disc","",()->ConfigManager.customSkyDisc,v->ConfigManager.customSkyDisc=v);
        toggleRow("Vanilla Sun and Moon","",()->ConfigManager.customSkySunMoon,v->ConfigManager.customSkySunMoon=v);
        toggleRow("Vanilla Stars","",()->ConfigManager.customSkyStars,v->ConfigManager.customSkyStars=v);
        toggleRow("Overworld Sky in Other Dimensions","",()->ConfigManager.customSkyFallback,v->ConfigManager.customSkyFallback=v);
        dropdown("Sky Texture Filter", List.of("nearest", "linear"),
            () -> ConfigManager.customSkyLinearFiltering ? "linear" : "nearest",
            value -> ConfigManager.customSkyLinearFiltering = value.equals("linear"));
        toggleRow("Preload Sky Textures", "Load textures when resource packs reload.",
            () -> ConfigManager.customSkyPreloadTextures, value -> ConfigManager.customSkyPreloadTextures = value);
        toggleRow("Sky Debug Logging","",()->ConfigManager.customSkyDebug,v->ConfigManager.customSkyDebug=v);
    }

    private void openAvatar() {
        RecentModules.visit("AVATAR");
        ClientUiAccess.setScreen(minecraft, new AvatarScreen(this));
    }

    private void openCape() {
        RecentModules.visit("CAPE");
        ClientUiAccess.setScreen(minecraft, new CapeScreen(this));
    }

    private static void rememberPage(Page page) {
        switch (page) {
            case MAIN, SEARCH, EXPERIMENTAL, VANILLA_FIX -> { }
            case COLOR, CHROMA, PRESETS, BLOCKED_NICKS -> RecentModules.visit(Page.NICK.name());
            case BLOCKED_CAPES -> RecentModules.visit("CAPE");
            case BLOCKED_ACCESSORIES -> RecentModules.visit(Page.ACCESSORIES.name());
            case BLOCKED_SKINS -> RecentModules.visit(Page.SKINS.name());
            case POSITION_RECIPIENTS -> RecentModules.visit(Page.LOCATION_SHARING.name());
            default -> RecentModules.visit(page.name());
        }
    }

    private void home() {
        int x = contentX, y = rowY, w = contentWidth;
        boolean island = w >= 270;
        int textWidth = Math.max(1, w - 28 - (island ? 86 : 0));
        var welcome = UiText.tr("Welcome Back");
        HomeQuote.refresh(false);
        int buttonWidth = 0;
        for (var state : HomeQuote.ButtonState.values()) buttonWidth = Math.max(buttonWidth, font.width(UiText.tr(state.label)) + 24);
        buttonWidth = Math.min(textWidth, buttonWidth);
        boolean stacked = textWidth - buttonWidth - 8 < Math.ceil(font.width(welcome) * 1.4);
        int titleWidth = stacked ? textWidth : textWidth - buttonWidth - 8;
        displayedQuote = HomeQuote.current();
        String intro = displayedQuote == null ? UiText.tr("Every island starts with a single block.") : displayedQuote;
        var lines = UiParagraphWrap.lines(intro, textWidth, font::width);
        int bodyHeight = 48 + lines.size() * 12;
        int height = bodyHeight + (stacked ? 32 : 4);
        quoteButton = add(new PinkUi.Action(x + 13 + (stacked ? 0 : textWidth - buttonWidth),
            y + (stacked ? bodyHeight - 4 : 15), buttonWidth, 27, "Refresh Quote", false, () -> {
                HomeQuote.refresh(true);
                updateQuoteButton();
            }));
        updateQuoteButton();
        art.add(bounded(y, y + height, g -> {
            rounded(g, x, y, w, height, 9, ClickGuiChrome.tileTint(mix(CARD, PINK, .12), 202));
            UiFonts.drawTitle(g, welcome, x + 13, y + 20, TEXT, titleWidth, 1.55f);
            for (int i = 0; i < lines.size(); i++)
                g.text(font, lines.get(i), x + 13, y + 40 + i * 12, MUTED, false);
            if (island) HomeIsland.draw(g, x + w - 83, y + (height - 54) / 2);
        }));
        rowY += height + 14;

        var recent = new ArrayList<String>(RecentModules.LIMIT);
        for (var key : RecentModules.entries()) {
            if (historyLabel(key) != null && !recent.contains(key)) recent.add(key);
            if (recent.size() == RecentModules.LIMIT) break;
        }
        int clearWidth = Math.min(w / 2, font.width(UiText.tr("Clear History")) + 24);
        heading("Recently Used", x, rowY + 8, w - (recent.isEmpty() ? 0 : clearWidth + 8));
        if (!recent.isEmpty()) add(new PinkUi.Action(x + w - clearWidth, rowY, clearWidth, 27, "Clear History", false, () -> {
            RecentModules.clear(); scroll = 0; rebuildWidgets();
        }));
        rowY += 34;
        if (recent.isEmpty()) paragraph("Modules you open will appear here.", MUTED);
        else {
            int i = 0;
            for (String key : recent) {
                shortcut(i, recent.size(), key, false, () -> reopen(key));
                i++;
            }
        }

        rowY += 8;
        int editWidth = Math.min(w / 2, font.width(UiText.tr("Edit Pins")) + 24);
        heading("Quick Access", x, rowY + 8, w - editWidth - 8);
        add(new PinkUi.Action(x + w - editWidth, rowY, editWidth, 27, "Edit Pins", false, () -> {
            pinCatalog = availablePins(); editingPins = true; scroll = 0; searchQuery = ""; rebuildWidgets();
        }));
        rowY += 34;
        var pins = HomePins.entries().stream().filter(key -> historyLabel(key) != null).distinct().toList();
        if (pins.isEmpty()) paragraph("Pin modules here with Edit Pins.", MUTED);
        for (int i = 0; i < pins.size(); i++) {
            var key = pins.get(i);
            shortcut(i, pins.size(), key, false, () -> reopen(key));
        }
        section("Command tools", "");
        paragraph("/csb waypoint    /csb shortcuts", MUTED);
    }

    private void updateQuoteButton() {
        var state = HomeQuote.buttonState();
        if (state == quoteButtonState) return;
        quoteButtonState = state;
        quoteButton.active = state.enabled;
        quoteButton.setMessage(Component.literal(state.label));
    }

    private List<String> availablePins() {
        var keys = new java.util.LinkedHashSet<String>();
        keys.add("CAPE");
        keys.add("AVATAR");
        for (Page candidate : Page.values()) {
            switch (candidate) {
                case CHEATING, MAIN, SEARCH, EXPERIMENTAL, COLOR, CHROMA, PRESETS, BLOCKED_NICKS, BLOCKED_ACCESSORIES,
                    BLOCKED_CAPES, BLOCKED_SKINS, POSITION_RECIPIENTS -> { }
                default -> keys.add(candidate.name());
            }
        }
        if (com.customcosmetics.client.ClientEdition.hasCheating())
            for (String name : CheatingScreen.shortcutLabels()) keys.add(RecentModules.GAME + name);
        for (String key : HomePins.entries()) if (historyLabel(key) != null) keys.add(key);
        return keys.stream().sorted(java.util.Comparator.comparing(CosmeticsScreen::historyLabel, String.CASE_INSENSITIVE_ORDER)).toList();
    }
    private void pinEditor() {
        fullButton("Done", () -> open(Page.MAIN), true);
        fullButton("Restore Default Pins", () -> { HomePins.store(HomePins.DEFAULTS); rebuildWidgets(); }, false);
        paragraph("Select modules to pin or unpin them.", MUTED);
        String filter = searchQuery.strip().toLowerCase(Locale.ROOT);
        var pins = HomePins.entries();
        var matches = pinCatalog.stream().filter(key -> {
            String title = historyLabel(key);
            return title.toLowerCase(Locale.ROOT).contains(filter) || (!key.startsWith(RecentModules.GAME) && UiText.zh(title).contains(filter));
        }).toList();
        if (matches.isEmpty()) paragraph("No matching modules.", MUTED);
        for (int i = 0; i < matches.size(); i++) {
            String key = matches.get(i);
            shortcut(i, matches.size(), key, pins.contains(key), () -> {
                HomePins.store(HomePins.toggle(HomePins.entries(), key)); rebuildWidgets();
            });
        }
    }

    private static String historyLabel(String key) {
        if (key == null || key.isBlank() || key.length() > 128) return null;
        if ("CAPE".equals(key)) return "Cape";
        if ("AVATAR".equals(key)) return "Avatar";
        if (key.startsWith(RecentModules.GAME))
            return com.customcosmetics.client.ClientEdition.hasCheating() && key.length() > RecentModules.GAME.length()
                ? key.substring(RecentModules.GAME.length()) : null;
        try { return pageTitle(Page.valueOf(key)); }
        catch (IllegalArgumentException removedPage) { return null; }
    }
    private void reopen(String key) {
        if ("CAPE".equals(key)) openCape();
        else if ("AVATAR".equals(key)) openAvatar();
        else if (key.startsWith(RecentModules.GAME)) {
            if (com.customcosmetics.client.ClientEdition.hasCheating())
                openCheating(key.substring(RecentModules.GAME.length()));
        } else open(Page.valueOf(key));
    }
    private void shortcut(int index, int count, String key, boolean primary, Runnable action) {
        int columns = contentWidth >= 600 ? 4 : contentWidth >= 420 ? 3 : contentWidth >= 238 ? 2 : 1;
        int gap = 9, col = index % columns;
        int usable = contentWidth - gap * (columns - 1);
        int x = contentX + col * gap + col * usable / columns;
        int width = Math.min(172, (col + 1) * usable / columns - col * usable / columns);
        var button = new PinkUi.Action(x, rowY, width, BUTTON_HEIGHT, historyLabel(key), primary, action).leftAligned().filled();
        if (key.startsWith(RecentModules.GAME)) button.rawLabel();
        add(button);
        if (col == columns - 1 || index + 1 == count) rowY += 37;
    }

    private void theme() {
        section("Theme", "");
        fullButton("Mode: "+("light".equals(ConfigManager.uiThemeMode)?"Light":"Dark"),()->{
            UiTheme.mode("light".equals(ConfigManager.uiThemeMode)?"dark":"light");rebuildWidgets();
        },false);
        toggleRow("Frosted Glass", "Use translucent panels with a frosted background.", () -> ConfigManager.uiGlassTheme, enabled -> {
            ConfigManager.uiGlassTheme = enabled;
            rebuildWidgets();
        });
        sliderRow("Glass Opacity (%)", "Adjust how much of the world shows through the panels.",
            () -> ConfigManager.uiGlassOpacity, 0, UiTheme.MAX_GLASS_OPACITY, 1,
            UiTheme.DEFAULT_GLASS_OPACITY, opacity -> ConfigManager.uiGlassOpacity = (int) opacity);
        String[] names={"Sage","Ocean","Amber","Rose","Violet","Slate"};
        int[] colors={0x6DB29A,0x729FD4,0xD4A765,0xFFA8CA,0xAA98D1,0xA6B0BA};
        int columns=contentWidth>=350?3:2,gap=7,w=(contentWidth-(columns-1)*gap)/columns;
        for(int i=0;i<names.length;i++){
            int rgb=colors[i];int x=contentX+i%columns*(w+gap);
            add(new PinkUi.Action(x,rowY,w,23,names[i],false,()->{UiTheme.accent(rgb);rebuildWidgets();}).selected(()->ConfigManager.uiAccentColor==rgb));
            if(i%columns==columns-1||i==names.length-1)rowY+=30;
        }
        section("Accent Color", "");
        indexOption("Accent Color","Local interface accent color",rowY);
        var hex=new PinkUi.Field[1];var colorPicker=new PinkUi.ColorPicker[1];
        int pickerY=rowY;
        colorPicker[0]=add(new PinkUi.ColorPicker(contentX,pickerY,contentWidth,76,ConfigManager.uiAccentColor,rgb->{
            UiTheme.accent(rgb);if(hex[0]!=null&&!hex[0].isFocused())hex[0].setValue(String.format(Locale.ROOT,"#%06X",rgb));
        }));
        rowY+=85;
        hex[0]=input(contentX,rowY,contentWidth,"Accent Color",String.format(Locale.ROOT,"#%06X",ConfigManager.uiAccentColor),7,value->{
            boolean valid=value.matches("#[0-9a-fA-F]{6}");hex[0].invalid(!valid);if(valid){int rgb=Integer.parseInt(value.substring(1),16);UiTheme.accent(rgb);colorPicker[0].setColor(rgb);}
        });rowY+=32;
        section("Motion & background", "");
        toggleRow("Interface Animations","",()->ConfigManager.uiAnimationsEnabled,v->ConfigManager.uiAnimationsEnabled=v).setTooltip(null);
        toggleRow("Background Blur","Optional GPU blur while a menu is open.",()->ConfigManager.uiBackgroundBlur,v->ConfigManager.uiBackgroundBlur=v);
        fullButton("Reset Theme", () -> {
            ConfigManager.resetSettings("uiThemeMode", "uiAccentColor", "uiAnimationsEnabled", "uiBackgroundBlur", "uiGlassTheme", "uiGlassOpacity");
            UiTheme.refresh();
            rebuildWidgets();
        }, false);
    }

    private void section(String title, String description) {
        heading(title, contentX, rowY + 12, contentWidth);
        rowY += 34;
    }

    private void heading(String title, int x, int y, int width) {
        String text = UiText.tr(title);
        art.add(bounded(y, y + 16, g -> {
            rounded(g, x, y + 1, 3, 11, 1, PINK);
            UiFonts.drawTitle(g, text, x + 9, y, TEXT, width - 9, 1.29f);
        }));
    }

    private void paragraph(String text, int color) {
        var component=UiText.guiComponent(text);
        for (String wrapped : UiParagraphWrap.lines(component.getString(), Math.max(1,contentWidth),line->font.width(Component.literal(line).withStyle(component.getStyle())))) {
            var line=Component.literal(wrapped).withStyle(component.getStyle());
            int y = rowY; art.add(bounded(y,y+12,g -> g.text(font, line, contentX, y, color, false))); rowY += 12;
        }
        rowY += 5;
    }
    private void indexOption(String title,String description,int y){searchOptions.add(new SettingsSearch.Entry(pageTitle(page),title,description,page.name(),Math.max(0,y-viewTop)));}
    private void searchResults(){
        var results=SettingsCatalog.find(searchQuery);
        label(searchQuery.isBlank()?"Type a setting name to search.":results.size()+" results",contentX,rowY+4,MUTED,contentWidth);rowY+=24;
        for(var result:results){
            int y=rowY;
            var action=fullButton(result.title(),()->{
                if(result.page().equals("AVATAR")){openAvatar();return;}
                if(result.page().equals("CAPE")){openCape();return;}
                if(result.page().equals("SIZE")&&com.customcosmetics.features.creature.CreatureModels.availableChoices().stream().anyMatch(c->c.label.equals(result.title()))){
                    rememberPage(Page.SIZE); ClientUiAccess.setScreen(minecraft,new CreatureModelScreen(this,result.title()));return;
                }
                if (result.page().equals("HUD_LAYOUT")) hudDetails = result.title().equals("Fine adjustments");
                if (result.page().equals("PERFORMANCE_HUD")) selectHudOption(result);
                if (result.title().equals("Shimmer Colors")) editingShimmerColors = true;
                else if (result.title().equals("Gradient Colors")) editingShimmerColors = false;
                open(Page.valueOf(result.page()));
                var anchor = searchOptions.stream().filter(option -> SettingsSearch.sameSetting(option.title(), result.title())).findFirst();
                if (anchor.isPresent()) scroll = Math.clamp(anchor.get().offset(), 0, maxScroll());
                else if (result.description().startsWith("Requires ")) toast(result.description());
                positionControls();
            },false);
            action.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal(result.section()+" · "+result.title())));
            label(result.section(),contentX+8,y+37,DIM,contentWidth-16);rowY+=14;
        }
    }

    private void damageSplash() {
        int top = previewPanel(80);
        label("Preview",contentX+10,top+9,PINK,contentWidth-20);
        label("Critical",contentX+12,top+29,MUTED,contentWidth/2-24);
        label("Normal",contentX+contentWidth/2+12,top+29,MUTED,contentWidth/2-24);
        art.add(g->{
            var gameFont=previewFont();
            double duration=com.customcosmetics.features.damage.DamageAnimation.bounded(ConfigManager.damageSplashDuration,1.2,.3,3);
            double progress="default".equals(ConfigManager.damageSplashStyle)?0:(System.nanoTime()/1_000_000_000.0%duration)/duration;
            for(int i=0;i<2;i++){
                boolean critical=i==0;
                var hit=com.customcosmetics.features.damage.DamageText.parse(critical?"✧1,234,567✧":"32,451");
                var sample=com.customcosmetics.features.damage.DamageSplash.styled(hit,0xFFFFFF);
                var frame=com.customcosmetics.features.damage.DamageAnimation.frame(ConfigManager.damageSplashStyle,progress,critical,.4,.2,0);
                if(frame.alpha()<=.01f)continue;
                float size=(float)Math.min(ConfigManager.damageSplashSize*frame.scale(),(contentWidth/2.0-24)/Math.max(1,gameFont.width(sample)));
                g.pose().pushMatrix();
                try{
                    g.pose().translate((float)(contentX+contentWidth*(i==0?.25:.75)+frame.x()*35),(float)(top+54-frame.y()*22));
                    g.pose().scale(size,size);
                    g.text(gameFont,sample,-gameFont.width(sample)/2,0,((int)(frame.alpha()*255)<<24)|0xFFFFFF,ConfigManager.damageSplashShadow);
                }finally{g.pose().popMatrix();}
            }
        });
        section("Damage numbers", "");
        toggleRow("Damage Splash","Customize SkyBlock damage numbers.",()->ConfigManager.damageSplashEnabled,v->ConfigManager.damageSplashEnabled=v);
        toggleRow("Bold","",()->ConfigManager.damageSplashBold,v->ConfigManager.damageSplashBold=v);
        toggleRow("Style Normal Damage","Apply the selected colors and bold style to non-critical damage too.",()->ConfigManager.damageSplashStyleNormal,v->ConfigManager.damageSplashStyleNormal=v);
        toggleRow("Compact Numbers","Example: 1,234,567 becomes 1.2M.",()->ConfigManager.damageSplashCompact,v->ConfigManager.damageSplashCompact=v);
        toggleRow("Text Shadow","",()->ConfigManager.damageSplashShadow,v->ConfigManager.damageSplashShadow=v);
        compactColumns = 0;
        dropdown("Separator",List.of("none","comma","space","underscore"),()->ConfigManager.damageSplashSeparator,v->ConfigManager.damageSplashSeparator=v);
        compactColumns = 0;
        var symbol=fieldRow("Critical Symbol","Critical Symbol",ConfigManager.damageSplashSymbol,2,"One character; leave empty to hide.",90,value->{});
        symbol.setResponder(value->{
            String limited=com.customcosmetics.features.damage.DamageText.symbol(value);
            if(!value.equals(limited)){symbol.setValue(limited);return;}
            ConfigManager.damageSplashSymbol=limited;changed();
        });
        section("Animation and color", "");
        dropdown("Animation",com.customcosmetics.features.damage.DamageAnimation.STYLES,()->ConfigManager.damageSplashStyle,v->ConfigManager.damageSplashStyle=v);
        dropdown("Color Mode", List.of("gradient", "rainbow"), List.of("Gradient", "Rainbow"),
            () -> com.customcosmetics.features.damage.DamageColors.normalize(ConfigManager.damageSplashColorMode),
            value -> ConfigManager.damageSplashColorMode = value);
        sliderGrid(List.of(
            new NumericSetting("Size",()->ConfigManager.damageSplashSize,.25,3,.05,1,v->ConfigManager.damageSplashSize=v),
            new NumericSetting("Duration (seconds)",()->ConfigManager.damageSplashDuration,.3,3,.1,1.2,v->ConfigManager.damageSplashDuration=v)));
        if("rainbow".equals(com.customcosmetics.features.damage.DamageColors.normalize(ConfigManager.damageSplashColorMode)))
            sliderGrid(List.of(new NumericSetting("Rainbow Speed",()->ConfigManager.damageSplashRainbowSpeed,0,4,.1,1,v->ConfigManager.damageSplashRainbowSpeed=v)));
        else {damageColor("Gradient Start",true);damageColor("Gradient End",false);}
    }

    private static String capitalize(String value){return value.substring(0,1).toUpperCase(Locale.ROOT)+value.substring(1);}
    private void damageColor(String title,boolean start){
        var field=fieldRow(title,title+" Color",hex(start?ConfigManager.damageSplashStartColor:ConfigManager.damageSplashEndColor),7,"#RRGGBB",110,value->{});
        field.setResponder(value->{
            activity();String color=value.replaceFirst("^#","");boolean valid=color.matches("[0-9a-fA-F]{6}");field.invalid(!valid);
            if(valid){int rgb=Integer.parseInt(color,16);if(start)ConfigManager.damageSplashStartColor=rgb;else ConfigManager.damageSplashEndColor=rgb;changed();}
        });
    }

    private void party() {
        section("Party visuals", "Control how teammates appear in your world.");
        toggleRow("Party ESP", "Highlight your teammates and share your position.",
            () -> ConfigManager.partyEspEnabled, v -> ConfigManager.partyEspEnabled = v);
        toggleRow("Chams", "See loaded shared players through walls with their original skin, armor, cape and equipment.",
            () -> ConfigManager.sharingChamsEnabled, v -> ConfigManager.sharingChamsEnabled = v);
        toggleRow("Tracers", "Draw lines from the crosshair to your teammates.",
            () -> ConfigManager.partyTracersEnabled, v -> ConfigManager.partyTracersEnabled = v);
        toggleRow("Show Names", "Show teammate names and distances.",
            () -> ConfigManager.partyShowNames, v -> ConfigManager.partyShowNames = v);
        toggleRow("Distant Markers", "Show teammates who share positions in your Hypixel instance, even when their character is out of range.",
            () -> ConfigManager.partyFarMarkers, v -> ConfigManager.partyFarMarkers = v);

        section("Party chat", "Messages and notification sounds for connected teammates.");
        toggleRow("IRC For Party Members", "Send messages to your connected party members.",
            () -> ConfigManager.partyChatEnabled, v -> ConfigManager.partyChatEnabled = v);
        toggleRow("Chat Notification Sound", "Play a sound for other party members' IRC messages.",
            () -> ConfigManager.partyChatSoundEnabled, v -> ConfigManager.partyChatSoundEnabled = v);
        toggleRow("Connection Notifications", "Show connection results after joining a party.",
            () -> ConfigManager.partyConnectionNotifications, v -> ConfigManager.partyConnectionNotifications = v);
        compactColumns = 0;
        fullButton("Chat Sound: " + com.customcosmetics.features.party.PartyChatSound.label(ConfigManager.partyChatSound),
            () -> ClientUiAccess.setScreen(minecraft, new PartyChatSoundScreen(this)), false,
            "Choose a notification sound, including sounds from your resource pack.");
        fullButton("Preview Chat Sound", () -> {
            if (!com.customcosmetics.features.party.PartyChatSound.preview(minecraft)) {
                com.customcosmetics.features.party.PartyFeatures.notice("The selected sound is not available in your current resource pack.");
            }
        }, false, "Try the selected sound, volume and pitch.");
        compactColumns = 0;
        var prefixField=fieldRow("Chat Prefix","Chat Prefix",ConfigManager.partyChatPrefix,32,"Leave empty to send regular chat to the mod party chat channel; commands are unaffected.",140,value->{});
        prefixField.setResponder(value->{
            activity();boolean valid=value.equals(com.customcosmetics.features.party.PartyChatRules.prefix(value));prefixField.invalid(!valid);
            if(valid){ConfigManager.partyChatPrefix=value;changed();}
        });
        sliderGrid(List.of(
            new NumericSetting("Chat Sound Volume (%)", () -> ConfigManager.partyChatSoundVolume * 100, 0, 100, 5, 50,
                v -> ConfigManager.partyChatSoundVolume = v / 100),
            new NumericSetting("Chat Sound Pitch", () -> ConfigManager.partyChatSoundPitch, .5, 2, .05, 1,
                v -> ConfigManager.partyChatSoundPitch = v)
        ));

        section("Markers & names", "Colors, distance limits and labels.");
        dropdown("ESP Style", List.of("outline", "fill", "both", "none"), List.of("Outline", "Fill", "Fill + Outline", "None"),
            () -> ConfigManager.partyEspStyle, v -> ConfigManager.partyEspStyle = v);
        dropdown("Nametag Style", List.of("simple", "vanilla"), List.of("Simple", "Vanilla"),
            () -> ConfigManager.partyNametagStyle, v -> ConfigManager.partyNametagStyle = v)
            .setTooltip(net.minecraft.client.gui.components.Tooltip.create(UiText.guiComponent(
                "Simple or Vanilla: Vanilla preserves the original name, level, colors and icons. Local data only; unavailable names fall back to the account ID.")));
        dropdown("Nametag Scaling", List.of("distance", "fixed"), List.of("Distance", "Fixed Screen Size"),
            () -> ConfigManager.partyNametagMode, v -> ConfigManager.partyNametagMode = v);
        compactColumns = 0;
        var distanceField=fieldRow("Max Display Distance (blocks)","Max Display Distance",String.format(Locale.ROOT,"%.0f",ConfigManager.partyMaxDisplayDistance),8,"0 = unlimited",100,value->{});
        distanceField.setResponder(value->{
            activity();boolean valid=value.matches("[0-9]{1,8}")&&Double.parseDouble(value)<=com.customcosmetics.features.party.PartyDisplayRange.MAX;distanceField.invalid(!valid);
            if(valid){ConfigManager.partyMaxDisplayDistance=Double.parseDouble(value);changed();}
        });
        var namesDistance=fieldRow("Hide Names Within (blocks)","Hide Names Within",String.format(Locale.ROOT,"%.0f",ConfigManager.partyNametagHideDistance),8,"0 = disabled",100,value->{});
        namesDistance.setResponder(value->{
            activity();boolean valid=value.matches("[0-9]{1,8}")&&Double.parseDouble(value)<=com.customcosmetics.features.party.PartyDisplayRange.MAX;namesDistance.invalid(!valid);
            if(valid){ConfigManager.partyNametagHideDistance=Double.parseDouble(value);changed();}
        });
        compactColumns = 0;
        var field=fieldRow("ESP Color","ESP Color",hex(ConfigManager.partyEspColor),7,"",110,value->{});
        field.setResponder(value->{activity();boolean valid=value.matches("#?[0-9a-fA-F]{6}");field.invalid(!valid);if(valid){ConfigManager.partyEspColor=Integer.parseInt(value.replace("#",""),16);changed();}});
        var tracerField=fieldRow("Tracer Color","Tracer Color",hex(ConfigManager.partyTracerColor),7,"",110,value->{});
        tracerField.setResponder(value->{activity();boolean valid=value.matches("#?[0-9a-fA-F]{6}");tracerField.invalid(!valid);if(valid){ConfigManager.partyTracerColor=Integer.parseInt(value.replace("#",""),16);changed();}});
        sliderGrid(List.of(
            new NumericSetting("Fill Opacity", () -> ConfigManager.partyEspOpacity, .05, .75, .05, .2,
                v -> ConfigManager.partyEspOpacity = v),
            new NumericSetting("Outline Width", () -> ConfigManager.partyEspLineWidth, .5, 4, .25, 1.5,
                v -> ConfigManager.partyEspLineWidth = v)
        ));
        sliderGrid(List.of(
            new NumericSetting("Nametag Size", () -> ConfigManager.partyNametagSize, .5, 3, .1, 1,
                v -> ConfigManager.partyNametagSize = v),
            new NumericSetting("Nametag Background Opacity (%)", () -> ConfigManager.partyNametagBackgroundOpacity, 0, 100, 1, 25,
                v -> ConfigManager.partyNametagBackgroundOpacity = (int) v)
        ), contentWidth >= 300 ? 2 : 1, true, true);
        toggleRow("Text Shadow", "", () -> ConfigManager.partyNametagShadow, v -> ConfigManager.partyNametagShadow = v);
        paragraph("Without Mod API: /p list for nearby ESP and chat.", DIM);
    }

    private void locationSharing() {
        section("Location sharing", "Choose who can see your position.");
        toggleRow("Share My Position", "Hypixel only. Replaces the Party audience while enabled.",
            () -> ConfigManager.positionSharingEnabled, v -> ConfigManager.positionSharingEnabled = v);
        toggleRow("Show Shared Positions", "Show names and distances shared by non-party players.",
            () -> ConfigManager.positionSharingReceive, v -> ConfigManager.positionSharingReceive = v);
        compactColumns = 0;
        dropdown("Audience", List.of("selected", "public"), List.of("Selected Players", "Public · Same World"),
            () -> ConfigManager.positionSharingMode, v -> ConfigManager.positionSharingMode = v);
        fullButton("Selected Players: " + ConfigManager.positionSharingTargets.size(), () -> open(Page.POSITION_RECIPIENTS), false);

        section("Location visuals", "");
        toggleRow("Location ESP", "Highlight players whose shared positions you receive.",
            () -> ConfigManager.locationEspEnabled, v -> ConfigManager.locationEspEnabled = v);
        toggleRow("Chams", "See loaded shared players through walls with their original skin, armor, cape and equipment.",
            () -> ConfigManager.locationChamsEnabled, v -> ConfigManager.locationChamsEnabled = v);
        toggleRow("Location Tracers", "Draw lines to players whose shared positions you receive.",
            () -> ConfigManager.locationTracersEnabled, v -> ConfigManager.locationTracersEnabled = v);
        toggleRow("Show Names", "Show names and distances for received positions.",
            () -> ConfigManager.locationShowNames, v -> ConfigManager.locationShowNames = v);
        toggleRow("Distant Markers", "Show distant players whose positions you receive.",
            () -> ConfigManager.locationFarMarkers, v -> ConfigManager.locationFarMarkers = v);

        section("Markers & names", "Colors, distance limits and labels.");
        dropdown("ESP Style", List.of("outline", "fill", "both", "none"), List.of("Outline", "Fill", "Fill + Outline", "None"),
            () -> ConfigManager.locationEspStyle, v -> ConfigManager.locationEspStyle = v);
        dropdown("Nametag Style", List.of("simple", "vanilla"), List.of("Simple", "Vanilla"),
            () -> ConfigManager.locationNametagStyle, v -> ConfigManager.locationNametagStyle = v)
            .setTooltip(net.minecraft.client.gui.components.Tooltip.create(UiText.guiComponent(
                "Simple or Vanilla: Vanilla preserves the original name, level, colors and icons. Local data only; unavailable names fall back to the account ID.")));
        dropdown("Nametag Scaling", List.of("distance", "fixed"), List.of("Distance", "Fixed Screen Size"),
            () -> ConfigManager.locationNametagMode, v -> ConfigManager.locationNametagMode = v);
        compactColumns = 0;
        var distanceField=fieldRow("Max Display Distance (blocks)","Max Display Distance",String.format(Locale.ROOT,"%.0f",ConfigManager.locationMaxDisplayDistance),8,"0 = unlimited",100,value->{});
        distanceField.setResponder(value->{
            activity();boolean valid=value.matches("[0-9]{1,8}")&&Double.parseDouble(value)<=com.customcosmetics.features.party.PartyDisplayRange.MAX;distanceField.invalid(!valid);
            if(valid){ConfigManager.locationMaxDisplayDistance=Double.parseDouble(value);changed();}
        });
        var namesDistance=fieldRow("Hide Names Within (blocks)","Hide Names Within",String.format(Locale.ROOT,"%.0f",ConfigManager.locationNametagHideDistance),8,"0 = disabled",100,value->{});
        namesDistance.setResponder(value->{
            activity();boolean valid=value.matches("[0-9]{1,8}")&&Double.parseDouble(value)<=com.customcosmetics.features.party.PartyDisplayRange.MAX;namesDistance.invalid(!valid);
            if(valid){ConfigManager.locationNametagHideDistance=Double.parseDouble(value);changed();}
        });
        compactColumns = 0;
        var field=fieldRow("ESP Color","ESP Color",hex(ConfigManager.locationEspColor),7,"",110,value->{});
        field.setResponder(value->{activity();boolean valid=value.matches("#?[0-9a-fA-F]{6}");field.invalid(!valid);if(valid){ConfigManager.locationEspColor=Integer.parseInt(value.replace("#",""),16);changed();}});
        var tracerField=fieldRow("Location Tracer Color","Location Tracer Color",hex(ConfigManager.locationTracerColor),7,"",110,value->{});
        tracerField.setResponder(value->{activity();boolean valid=value.matches("#?[0-9a-fA-F]{6}");tracerField.invalid(!valid);if(valid){ConfigManager.locationTracerColor=Integer.parseInt(value.replace("#",""),16);changed();}});
        sliderGrid(List.of(
            new NumericSetting("Fill Opacity", () -> ConfigManager.locationEspOpacity, .05, .75, .05, .2, v -> ConfigManager.locationEspOpacity = v),
            new NumericSetting("Outline Width", () -> ConfigManager.locationEspLineWidth, .5, 4, .25, 1.5, v -> ConfigManager.locationEspLineWidth = v)));
        sliderGrid(List.of(
            new NumericSetting("Nametag Size", () -> ConfigManager.locationNametagSize, .5, 3, .1, 1, v -> ConfigManager.locationNametagSize = v),
            new NumericSetting("Nametag Background Opacity (%)", () -> ConfigManager.locationNametagBackgroundOpacity, 0, 100, 1, 25,
                v -> ConfigManager.locationNametagBackgroundOpacity = (int) v)
        ), contentWidth >= 300 ? 2 : 1, true, true);
        toggleRow("Text Shadow", "", () -> ConfigManager.locationNametagShadow, v -> ConfigManager.locationNametagShadow = v);
    }

    private void positionRecipients(){
        fullButton("Back to Location Sharing",()->open(Page.LOCATION_SHARING),false);
        for(var line:font.split(UiText.component("Only selected players receive your position in Selected Players mode."),contentWidth)){
            int y=rowY;art.add(g->g.text(font,line,contentX,y,MUTED,false));rowY+=12;
        }rowY+=16;
        var search=fieldRow("Search Nickname or Account","Search Nickname or Account",blockedPlayerSearch,64,"",220,value->{});
        search.setResponder(value->{activity();blockedPlayerSearch=value;rebuildWidgets();
            var replacement=controls.stream().map(Placement::widget).filter(widget->widget instanceof PinkUi.Field&&widget.getMessage().getString().equals("Search Nickname or Account")).findFirst().orElseThrow();
            setFocused(replacement);((PinkUi.Field)replacement).moveCursorToEnd(false);
        });
        String query=blockedPlayerSearch.strip().toLowerCase(Locale.ROOT);
        var matches=PresenceSync.syncedPlayers().stream().filter(p->!p.uuid().equals(minecraft.getUser().getProfileId()))
            .filter(p->p.name().toLowerCase(Locale.ROOT).contains(query)||p.nickname().toLowerCase(Locale.ROOT).contains(query))
            .sorted(java.util.Comparator.comparing(PresenceSync.SyncedPlayer::name,String.CASE_INSENSITIVE_ORDER)).toList();
        for(var player:matches){
            int row=card(50);rawLabel(player.nickname(),contentX+12,row+10,TEXT,contentWidth-116);rawLabel(player.name(),contentX+12,row+29,DIM,contentWidth-116);
            boolean selected=PlayerBlocklist.contains(ConfigManager.positionSharingTargets,player.uuid(),player.name());
            var action=add(new PinkUi.Action(contentX+contentWidth-92,row+12,80,26,selected?"Selected":"Select",false,()->selectPositionRecipient(new PlayerBlocklist.Entry(player.uuid(),player.name()))));
            action.active=!selected&&ConfigManager.positionSharingTargets.size()<com.customcosmetics.features.party.PositionAudience.MAX_TARGETS;
        }
        label("Selected Players",contentX,rowY+4,PINK,contentWidth);rowY+=24;
        if(ConfigManager.positionSharingTargets.isEmpty()){
            for(var line:font.split(UiText.component("No selected players. Your position will not be shared in this mode."),contentWidth-24)){
                int y=rowY+10;art.add(g->g.text(font,line,contentX+12,y,DIM,false));rowY+=12;
            }rowY+=20;
        }
        for(var entry:ConfigManager.positionSharingTargets){int row=card(38);rawLabel(entry.account(),contentX+12,row+14,TEXT,contentWidth-116);
            add(new PinkUi.Action(contentX+contentWidth-92,row+6,80,26,"Remove",false,()->{
                ConfigManager.positionSharingTargets=ConfigManager.positionSharingTargets.stream().filter(e->!e.equals(entry)).toList();changed();rebuildWidgets();
            }));
        }
        int y=card(68);label("Account Name",contentX+12,y+10,TEXT,contentWidth-24);
        var field=input(contentX+12,y+28,contentWidth-126,"Recipient Account Name",blockedPlayerName,16,value->{});
        var select=add(new PinkUi.Action(contentX+contentWidth-102,y+28,90,26,"Select",true,()->{
            String name=blockedPlayerName.strip();if(!name.matches("[A-Za-z0-9_]{3,16}"))return;
            var known=PresenceSync.syncedPlayers().stream().filter(p->p.name().equalsIgnoreCase(name)).findFirst();
            blockedPlayerName="";selectPositionRecipient(new PlayerBlocklist.Entry(known.map(PresenceSync.SyncedPlayer::uuid).orElse(null),name));
        }));select.active=blockedPlayerName.strip().matches("[A-Za-z0-9_]{3,16}")&&ConfigManager.positionSharingTargets.size()<com.customcosmetics.features.party.PositionAudience.MAX_TARGETS;
        field.setResponder(value->{activity();blockedPlayerName=value;boolean valid=value.strip().matches("[A-Za-z0-9_]{3,16}");field.invalid(!value.isEmpty()&&!valid);select.active=valid&&ConfigManager.positionSharingTargets.size()<com.customcosmetics.features.party.PositionAudience.MAX_TARGETS;});
    }

    private void selectPositionRecipient(PlayerBlocklist.Entry entry){
        var entries=new ArrayList<>(ConfigManager.positionSharingTargets);entries.removeIf(e->e.account().equalsIgnoreCase(entry.account()));entries.add(entry);
        ConfigManager.positionSharingTargets=com.customcosmetics.features.party.PositionAudience.targets(entries);changed();rebuildWidgets();
    }
    private void smol() {
        toggleRow("SmolPeople", "Use the small player model alongside your size settings.", () -> ConfigManager.smolpeopleMode, v -> ConfigManager.smolpeopleMode = v);
        sliderRow("Limb Swing Speed", "", () -> ConfigManager.smolLimbSwingSpeed,
            0.5, 5, 0.1, 2.5, v -> ConfigManager.smolLimbSwingSpeed = v);
    }

    private void playerSize(){
        playerPanel=PreviewLayout.playerPanel(contentX,rowY,contentWidth,viewBottom-viewTop);
        playerPreview(playerPanel);
        int controlsX=playerPanel.controlsX(),controlsWidth=playerPanel.controlsWidth(),controlsY=playerPanel.controlsY();
        int half=(controlsWidth-12)/2;
        compactToggle("Enabled",controlsX,controlsY,half,()->ConfigManager.playerSizeEnabled,v->ConfigManager.playerSizeEnabled=v);
        compactToggle("SmolPeople",controlsX+half+12,controlsY,half,()->ConfigManager.smolpeopleMode,v->ConfigManager.smolpeopleMode=v);controlsY+=32;
        var axes=List.of(new NumericSetting("X",()->ConfigManager.playerSizeX,.1,3,.05,1,v->ConfigManager.playerSizeX=v),
            new NumericSetting("Y",()->ConfigManager.playerSizeY,.1,3,.05,1,v->ConfigManager.playerSizeY=v),
            new NumericSetting("Z",()->ConfigManager.playerSizeZ,.1,3,.05,1,v->ConfigManager.playerSizeZ=v));
        int cell=(controlsWidth-16)/3;
        for(int i=0;i<3;i++)compactNumber(axes.get(i),controlsX+i*(cell+8),controlsY,cell);controlsY+=40;
        compactNumber(new NumericSetting("Limb Swing Speed",()->ConfigManager.smolLimbSwingSpeed,.5,5,.1,2.5,v->ConfigManager.smolLimbSwingSpeed=v),controlsX,controlsY,controlsWidth-114);
        indexOption("Reset Player Size","",controlsY);
        add(new PinkUi.Action(controlsX+controlsWidth-106,controlsY,106,24,"Reset Player Size",false,()->{ConfigManager.playerSizeX=ConfigManager.playerSizeY=ConfigManager.playerSizeZ=1;changed();rebuildWidgets();}));controlsY+=40;
        String title="Creature Model: "+com.customcosmetics.features.creature.CreatureModels.parse(ConfigManager.creatureModel).label;
        indexOption(title,"",controlsY);
        var model=add(new PinkUi.Action(controlsX,controlsY,controlsWidth,24,title,false,()->ClientUiAccess.setScreen(minecraft,new CreatureModelScreen(this))).leftAligned());
        model.setTooltip(net.minecraft.client.gui.components.Tooltip.create(UiText.guiComponent(title)));
        rowY=Math.max(playerPanel.previewY()+playerPanel.previewHeight(),controlsY+24)+8;
    }
    private void compactToggle(String title,int x,int y,int width,BooleanSupplier getter,Consumer<Boolean> setter){
        indexOption(title,"",y);label(title,x,y+8,TEXT,width-42);
        add(new PinkUi.Toggle(x,y+4,title,getter,()->{setter.accept(!getter.getAsBoolean());changed();}).rowWidth(width));
    }
    private void compactNumber(NumericSetting setting,int x,int y,int width){
        indexOption(setting.title(),"",y);
        var number=add(new PinkUi.Field(font,x+width-44,y,44,setting.title()+" value",22));number.setMaxLength(7);number.setValue(String.format(Locale.ROOT,"%.2f",setting.getter().getAsDouble()));
        var slider=add(new PinkUi.Slider(x,y+1,width,setting.title(),setting.getter().getAsDouble(),setting.min(),setting.max(),setting.step(),value->{setting.setter().accept(value);changed();if(!number.isFocused())number.setValue(String.format(Locale.ROOT,"%.2f",value));}).labelSpace(48));
        number.setResponder(value->{if(!number.isFocused())return;try{double parsed=Double.parseDouble(value);boolean valid=Double.isFinite(parsed)&&parsed>=setting.min()&&parsed<=setting.max();number.invalid(!valid);if(valid)slider.setActual(parsed);}catch(NumberFormatException bad){number.invalid(true);}});
    }

    private void playerPreview(PreviewLayout.PlayerPanel panel) {
        int x=panel.previewX(),y=panel.previewY(),width=panel.previewWidth(),height=panel.previewHeight();
        playerPreviewHeight = height;
        art.add(bounded(y,y+height,g->outline(g,x,y,width,height,4,BORDER,CARD)));
        label("Preview",x+12,y+12,PINK,width-24);
        art.add(bounded(y,y+height,g -> {
            if (minecraft.player == null) {
                uiText(g, font, "Player preview unavailable",x+12,y+59,MUTED,width-24);
                uiText(g, font, "Requires an active world",x+12,y+77,DIM,width-24);
                return;
            }
            // The inventory preview uses the same selected creature as world rendering.
            // Entity bounds are screen coordinates; draw outside the scrolling pose.
            int previewScroll = (int) Math.round(scroll);
            int top = y - previewScroll;
            g.pose().pushMatrix();
            g.pose().translate(0, (float) previewScroll);
            CapePreview.drawModel(g,x+4,top+30,width-8,height-36,playerCamera);
            g.pose().popMatrix();
        }));
    }


    private void itemCosmetics() {
        section("Item appearance", "Customize names and models on your client.");
        toggleRow("Enabled", "Custom item names and models. Only visible on your client.",
            () -> com.customcosmetics.features.items.ItemCosmetics.store().enabled(),
            value -> com.customcosmetics.features.items.ItemCosmetics.store().enabled(value));
        compactColumns = 0;
        textAction("Customize Items", "", () -> ClientUiAccess.setScreen(minecraft, new ItemAppearanceScreen(this)));
    }

    private void animations() {
        section("Sword blocking", "Choose a pose and decide when to use it.");
        int left = contentX;
        int columnWidth = formWidth(2);
        int right = left + columnWidth + FORM_GAP;
        int end = left + contentWidth;
        int editWidth = actionWidth("Edit Blocking Lists");
        int adjustWidth = actionWidth("Adjust Blocking");
        int buttonGap = 8;
        int buttonWidth = editWidth + buttonGap + adjustWidth;
        boolean buttonsBesideToggle = columnWidth >= buttonWidth;
        int y = rowY;
        toggleCell("Sword Blocking", "Hold the Use key (right mouse button by default) with a sword to show the classic blocking animation.",
            () -> ConfigManager.swordBlockingEnabled, v -> ConfigManager.swordBlockingEnabled = v, true,
            left, y + 4, buttonsBesideToggle ? columnWidth : contentWidth);
        if (!buttonsBesideToggle) y += FORM_ROW_HEIGHT;
        boolean stackButtons = contentWidth < buttonWidth;
        actionButton("Edit Blocking Lists", () -> com.customcosmetics.compatibility.ClientUiAccess.setScreen(minecraft,
            new BlockingItemsScreen(this)), false, "", stackButtons ? left : end - buttonWidth, y, Math.min(contentWidth, editWidth));
        if (stackButtons) y += FORM_ROW_HEIGHT;
        int fittedAdjustWidth = Math.min(contentWidth, adjustWidth);
        actionButton("Adjust Blocking", () -> com.customcosmetics.compatibility.ClientUiAccess.setScreen(minecraft,
            new BlockingAdjustmentScreen(this)), false, "", end - fittedAdjustWidth, y, fittedAdjustWidth);

        y += FORM_ROW_HEIGHT;
        boolean twoDropdowns = columnWidth >= 145;
        indexOption("Blocking Style", "Vanilla Smooth", y);
        blockingStyle = add(new BlockingStyleDropdown(left, y, twoDropdowns ? columnWidth : contentWidth));
        if (!twoDropdowns) y += 32;
        indexOption("Blocking List Mode", "Off Blacklist Whitelist", y);
        blockingMode = add(new BlockingModeDropdown(twoDropdowns ? right : left, y, twoDropdowns ? columnWidth : contentWidth));

        y += 32;
        String apply = "Apply Lists to Other Players";
        boolean twoToggles = columnWidth >= font.width(UiText.tr(apply)) + 55;
        toggleCell("Share Blocking", "Show other players and share your pose. Requires Automatic Sync ENABLED.",
            () -> ConfigManager.swordBlockingSyncEnabled, v -> ConfigManager.swordBlockingSyncEnabled = v, true,
            left, y + 4, twoToggles ? columnWidth : contentWidth);
        if (!twoToggles) y += FORM_ROW_HEIGHT;
        toggleCell(apply, "Filter their blocking with your blacklist or whitelist.",
            () -> ConfigManager.swordBlockingListsApplyToOthers, v -> ConfigManager.swordBlockingListsApplyToOthers = v, true,
            twoToggles ? right : left, y + 4, twoToggles ? columnWidth : contentWidth);
        rowY = y + FORM_ROW_HEIGHT;
        section("View model", "Position, scale and rotation of your held item.");
        toggleRow("View Model", "", () -> ConfigManager.animationsEnabled, v -> ConfigManager.animationsEnabled = v);
        toggleRow("1.8 Held Skull", "Use the 1.8 size, position and rotation for first-person player heads.",
            () -> ConfigManager.legacyHeldSkull, v -> ConfigManager.legacyHeldSkull = v);
        var numbers = new ArrayList<NumericSetting>(List.of(
            new NumericSetting("Position X", () -> ConfigManager.animationX, -2, 2, 0.01, 0, v -> ConfigManager.animationX = v),
            new NumericSetting("Position Y", () -> ConfigManager.animationY, -2, 2, 0.01, 0, v -> ConfigManager.animationY = v),
            new NumericSetting("Position Z", () -> ConfigManager.animationZ, -2, 2, 0.01, 0, v -> ConfigManager.animationZ = v),
            new NumericSetting("Rotation X", () -> ConfigManager.animationRotationX, -50, 50, 1, 0, v -> ConfigManager.animationRotationX = v),
            new NumericSetting("Rotation Y", () -> ConfigManager.animationRotationY, -50, 50, 1, 0, v -> ConfigManager.animationRotationY = v),
            new NumericSetting("Rotation Z", () -> ConfigManager.animationRotationZ, -50, 50, 1, 0, v -> ConfigManager.animationRotationZ = v),
            new NumericSetting("Swing X", () -> ConfigManager.animationSwingX, 0, 2, 0.01, 1, v -> ConfigManager.animationSwingX = v),
            new NumericSetting("Swing Y", () -> ConfigManager.animationSwingY, 0, 2, 0.01, 1, v -> ConfigManager.animationSwingY = v),
            new NumericSetting("Swing Z", () -> ConfigManager.animationSwingZ, 0, 2, 0.01, 1, v -> ConfigManager.animationSwingZ = v),
            new NumericSetting("Item Scale", () -> ConfigManager.animationItemScale, 0.1, 2.5, 0.05, 1, v -> ConfigManager.animationItemScale = v)));
        if (!ConfigManager.animationDisableSwing || ConfigManager.animationTerminatorOnly)
            numbers.add(new NumericSetting("Swing Speed", () -> ConfigManager.animationSwingSpeed, -2, 1, 0.05, 0, v -> ConfigManager.animationSwingSpeed = v));
        sliderGrid(numbers);
        section("Movement & swing", "");
        toggleRow("Disable Hand Movement", "", () -> ConfigManager.animationDisableHandMove, v -> ConfigManager.animationDisableHandMove = v);
        toggleRow("Disable Equip Animation", "", () -> ConfigManager.animationDisableEquip, v -> ConfigManager.animationDisableEquip = v);
        toggleRow("Disable Swing Animation", "", () -> ConfigManager.animationDisableSwing, v -> { ConfigManager.animationDisableSwing = v; rebuildWidgets(); });
        if (ConfigManager.animationDisableSwing)
            toggleRow("Terminator Only", "", () -> ConfigManager.animationTerminatorOnly, v -> { ConfigManager.animationTerminatorOnly = v; rebuildWidgets(); });
        if (!ConfigManager.animationDisableSwing || ConfigManager.animationTerminatorOnly) {
            toggleRow("Ignore Haste", "Use normal swing timing instead of potion timing.", () -> ConfigManager.animationIgnoreHaste, v -> ConfigManager.animationIgnoreHaste = v);
        }
        indexOption("Reset View Model", "Reset held item placement", rowY);
        add(new PinkUi.Action(contentX,rowY,Math.min(132, contentWidth),26,"Reset View Model",false,() -> { ConfigManager.resetAnimations(); changed(); rebuildWidgets(); }));
        rowY += 32;
    }

    private void tabs() {
        String[] labels = {"General", "Gradient", "Chroma", "Presets", "Hider"};
        Page[] pages = {Page.NICK, Page.COLOR, Page.CHROMA, Page.PRESETS, Page.NICK_HIDER};
        int columns = contentWidth < 240 ? 2 : contentWidth < 400 ? 3 : 5;
        int w = (contentWidth - (columns - 1) * 4) / columns;
        for (int i = 0; i < pages.length; i++) {
            Page target = pages[i];
            add(new PinkUi.Action(contentX + (i % columns) * (w + 4), rowY + (i / columns) * 29, w, 25, labels[i], false, () -> open(target)).selected(() -> page == target));
        }
        rowY += ((pages.length + columns - 1) / columns) * 29 + 6;
    }

    private void rank() {
        rankPreview();
        int toggleY = row(32);
        toggleCell("Custom Rank", "Only works on Hypixel.", () -> ConfigManager.nickTweaksRankEnabled,
            value -> ConfigManager.nickTweaksRankEnabled = value, true, contentX, toggleY + 4, contentWidth);

        dropdown("Rank Type", List.of("mvp_plus", "mvp_plus_plus"), List.of("[MVP+]", "[MVP++]"),
            () -> ConfigManager.nickTweaksRankType, value -> ConfigManager.nickTweaksRankType = value);
        if ("mvp_plus_plus".equals(ConfigManager.nickTweaksRankType)) {
            dropdown("MVP++ Style", List.of("aqua", "gold"), List.of("Aqua", "Gold"),
                () -> ConfigManager.nickTweaksRankTagColor, value -> ConfigManager.nickTweaksRankTagColor = value);
        }
        var choices = java.util.Arrays.stream(com.customcosmetics.features.nickname.RankSettings.PlusColor.values())
            .map(color -> new OptionDropdown.Option(color.id(), color.label,
                0xFF000000 | net.minecraft.network.chat.TextColor.fromLegacyFormat(net.minecraft.ChatFormatting.getByCode(color.code)).getValue()))
            .toList();
        dropdown("Plus Color", choices, () -> ConfigManager.nickTweaksRankPlusColor,
            value -> ConfigManager.nickTweaksRankPlusColor = value, null);
    }

    private void rankPreview() {
        int x = contentX, w = contentWidth, y = row(49);
        var rank = new com.customcosmetics.features.nickname.RankSettings(true, ConfigManager.nickTweaksRankPlusColor,
            ConfigManager.nickTweaksRankType, ConfigManager.nickTweaksRankTagColor);
        var prefix = com.customcosmetics.features.nickname.RankText.component(
            com.customcosmetics.features.nickname.RankText.sequence(Component.literal(rank.prefix() + " ")));
        art.add(bounded(y, y + 49, g -> {
            rounded(g, x, y, w, 49, 7, ClickGuiChrome.previewTint());
            var gameFont = previewFont();
            String playerName = minecraft.player == null ? "Player" : minecraft.getUser().getName();
            Component sample = Component.empty().append(prefix).append(NickRenderUtils.previewNickname(playerName));
            float scale = Math.min(1.35f, (w - 24) / (float) Math.max(1, gameFont.width(sample)));
            if (scale <= 0) return;
            g.pose().pushMatrix();
            g.pose().translate(x + 12, y + 24);
            g.pose().scale(scale, scale);
            g.text(gameFont, sample, 0, 0, TEXT, false);
            g.pose().popMatrix();
        }));
        label("Preview", x + 12, y + 9, MUTED, w - 24);
    }

    private void nickname() {
        if (!pinnedNickname) { previewCard(); tabs(); }
        toggleRow("Enabled", "", () -> ConfigManager.nickTweaksEnabled, v -> ConfigManager.nickTweaksEnabled = v);
        ConfigManager.nickTweaksNickChanger = com.customcosmetics.config.NicknameLimit.limit(ConfigManager.nickTweaksNickChanger);
        var nickname = fieldRow("Custom Nickname","Custom Nickname",ConfigManager.nickTweaksNickChanger,
            com.customcosmetics.config.NicknameLimit.MAX_LENGTH,"Colors &0–&f, styles &k–&o, reset &r",220,value -> {});
        nickname.setHint(UiText.component("Nickname (30 characters max)"));
        nickname.setResponder(value -> {
            String limited = com.customcosmetics.config.NicknameLimit.limit(value);
            if (!value.equals(limited)) { nickname.setValue(limited); return; }
            activity(); ConfigManager.nickTweaksNickChanger = limited; changed();
        });
        nicknameAffix("Nickname Prefix", "Prefix Color", ConfigManager.nickTweaksPrefix,
            ConfigManager.nickTweaksPrefixColor, value -> ConfigManager.nickTweaksPrefix = value,
            value -> ConfigManager.nickTweaksPrefixColor = value);
        nicknameAffix("Nickname Suffix", "Suffix Color", ConfigManager.nickTweaksSuffix,
            ConfigManager.nickTweaksSuffixColor, value -> ConfigManager.nickTweaksSuffix = value,
            value -> ConfigManager.nickTweaksSuffixColor = value);
        toggleRow("Bold Self Nick", "", () -> ConfigManager.nickTweaksBoldSelf, v -> ConfigManager.nickTweaksBoldSelf = v);
        toggleRow("Italic Self Nick", "", () -> ConfigManager.nickTweaksItalicSelf, v -> ConfigManager.nickTweaksItalicSelf = v);
        if (net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("minecraft").orElseThrow()
                .getMetadata().getVersion().getFriendlyString().startsWith("26.3")) {
            toggleRow("Old Render", "Draw the foreground after the see-through nametag layer.",
                () -> ConfigManager.nickTweaksLegacyNametagOrder, value -> ConfigManager.nickTweaksLegacyNametagOrder = value);
            toggleRow("Nametag Antialiasing", "Smooth the edges of world nametag text.",
                () -> ConfigManager.nickTweaksNametagAntialiasing, value -> ConfigManager.nickTweaksNametagAntialiasing = value);
        }
        fullButton("Blocked Nicknames",()->open(Page.BLOCKED_NICKS),false);
    }

    private void nicknameAffix(String title, String colorTitle, String value, String color,
                               Consumer<String> setValue, Consumer<String> setColor) {
        int columnWidth = formWidth(2);
        boolean paired = font.width(UiText.tr(title)) + 108 <= columnWidth
            && font.width(UiText.tr(colorTitle)) + 102 <= columnWidth;
        int y = rowY;
        if (paired) row(FORM_ROW_HEIGHT);
        FormCell textCell = paired ? new FormCell(contentX, y, columnWidth) : null;
        FormCell colorCell = paired ? new FormCell(contentX + columnWidth + FORM_GAP, y, columnWidth) : null;
        var text = fieldRow(title, title, value, com.customcosmetics.config.NicknameLimit.MAX_AFFIX_INPUT_LENGTH, "",
            paired ? 82 : 150, draft -> {
            setValue.accept(com.customcosmetics.config.NicknameLimit.limitPrefix(draft));
            changed();
        }, textCell);
        text.setHint(UiText.component("Optional"));
        text.addFormatter((valueText, offset) ->
            com.customcosmetics.features.nickname.NicknameEmoji.formatField(valueText));
        var colorInput = fieldRow(colorTitle, colorTitle, color, 7, "Leave empty to use the nickname colors.",
            paired ? 76 : 108, draft -> {}, colorCell);
        colorInput.setHint(Component.literal("#RRGGBB"));
        colorInput.setResponder(draft -> {
            String normalized = com.customcosmetics.features.nickname.NicknameAffixes.normalizeColor(draft);
            boolean valid = draft.isEmpty() || !normalized.isEmpty();
            colorInput.invalid(!valid);
            if (valid) {
                setColor.accept(normalized);
                changed();
            }
        });
    }

    private com.customcosmetics.sync.PlayerBlocks.Kind blockKind(){return switch(page){case BLOCKED_ACCESSORIES->com.customcosmetics.sync.PlayerBlocks.Kind.ACCESSORIES;case BLOCKED_CAPES->com.customcosmetics.sync.PlayerBlocks.Kind.CAPE;case BLOCKED_SKINS->com.customcosmetics.sync.PlayerBlocks.Kind.SKIN;default->com.customcosmetics.sync.PlayerBlocks.Kind.NICK;};}
    private List<PlayerBlocklist.Entry> blockList(){return com.customcosmetics.sync.PlayerBlocks.entries(blockKind());}
    private void blockList(List<PlayerBlocklist.Entry> entries){com.customcosmetics.sync.PlayerBlocks.set(blockKind(),entries);}
    private void blockedPlayers(){
        boolean accessories=page==Page.BLOCKED_ACCESSORIES,capes=page==Page.BLOCKED_CAPES,skins=page==Page.BLOCKED_SKINS;
        fullButton(skins?"Back to Skins":capes?"Back to Cape":accessories?"Back to Equipments":"Back to Nick Changer",()->{if(capes||accessories&&parent instanceof WardrobeScreen)onClose();else open(skins?Page.SKINS:accessories?Page.ACCESSORIES:Page.NICK);},false);
        label(skins?"Blocked Skins":capes?"Blocked Capes":accessories?"Block Other Players' Equipments":"Blocked Nicknames",contentX,rowY+4,PINK,contentWidth);rowY+=22;
        for(var line:font.split(UiText.component(skins?"Use each player's original Mojang skin.":capes?"Hide these players' custom capes. Local only.":accessories?"Hide these players' accessories. Local only.":"Show these players' original account names. Local only."),contentWidth)){
            int y=rowY;art.add(g->g.text(font,line,contentX,y,MUTED,false));rowY+=12;
        }rowY+=10;
        var search=fieldRow("Search Nickname or Account","Search Nickname or Account",blockedPlayerSearch,64,"",220,value->{});
        search.setHint(UiText.guiComponent("Search Nickname or Account"));
        var synced = PresenceSync.syncedPlayers();
        var saved = blockList();
        var savedKeys = saved.stream().map(CosmeticsScreen::blockedKey).collect(java.util.stream.Collectors.toUnmodifiableSet());
        var self = minecraft.getUser().getProfileId();
        var available = synced.stream()
            .filter(player -> !player.uuid().equals(self) && !savedKeys.contains(player.uuid().toString())
                && !savedKeys.contains(player.name().toLowerCase(Locale.ROOT)))
            .sorted(java.util.Comparator.comparing(PresenceSync.SyncedPlayer::name,String.CASE_INSENSITIVE_ORDER)).toList();
        var blockOptions = available.stream().map(player -> new OptionDropdown.Option(player.uuid().toString(),
            playerChoice(player.name(), player.nickname()))).toList();
        var aliases = new java.util.HashMap<String, String>();
        for (var player : synced) {
            aliases.put(player.uuid().toString(), player.nickname());
            aliases.put(player.name().toLowerCase(Locale.ROOT), player.nickname());
        }
        var unblockOptions = saved.stream().sorted(java.util.Comparator.comparing(PlayerBlocklist.Entry::account, String.CASE_INSENSITIVE_ORDER))
            .map(entry -> new OptionDropdown.Option(blockedKey(entry),
                playerChoice(entry.account(), aliases.getOrDefault(blockedKey(entry), "")))).toList();

        boolean paired = contentWidth >= 300;
        int width = paired ? (contentWidth - 12) / 2 : contentWidth;
        int menuY = rowY;
        var blockMenu = add(new OptionDropdown(contentX, menuY, width, "Block Synced Player", id -> {
            var result = com.customcosmetics.sync.PlayerBlocks.edit(true, blockKind(), id, synced);
            toast(result.message());
            rebuildWidgets();
        }));
        var unblockMenu = add(new OptionDropdown(paired ? contentX + width + 12 : contentX,
            paired ? menuY : menuY + 30, width, "Unblock Player", id -> {
                blockList(blockList().stream().filter(entry -> !blockedKey(entry).equals(id)).toList());
                activity();
                rebuildWidgets();
            }));
        choiceMenus.add(blockMenu);
        choiceMenus.add(unblockMenu);
        rowY += paired ? 32 : 62;
        Consumer<String> filter = value -> {
            String query = value.strip().toLowerCase(Locale.ROOT);
            blockMenu.setOptions(blockOptions.stream().filter(option -> option.label().toLowerCase(Locale.ROOT).contains(query)).toList());
            unblockMenu.setOptions(unblockOptions.stream().filter(option -> option.label().toLowerCase(Locale.ROOT).contains(query)).toList());
        };
        search.setResponder(value -> {
            activity();
            blockedPlayerSearch = value;
            filter.accept(value);
        });
        filter.accept(blockedPlayerSearch);

        int y=card(68);label("Account Name",contentX+12,y+10,TEXT,contentWidth-24);
        var field=input(contentX+12,y+28,contentWidth-126,"Blocked Account Name",blockedPlayerName,16,value->{});
        field.setHint(UiText.component("Minecraft username"));
        var block=add(new PinkUi.Action(contentX+contentWidth-102,y+28,90,26,"Block",true,()->{
            String name=blockedPlayerName.strip();
            if(!com.customcosmetics.config.PlayerBlocklist.valid(name))return;
            var result=com.customcosmetics.sync.PlayerBlocks.edit(true,blockKind(),name,PresenceSync.syncedPlayers());toast(result.message());
            blockedPlayerName="";changed();rebuildWidgets();
        }));
        block.active=com.customcosmetics.config.PlayerBlocklist.valid(blockedPlayerName.strip());
        field.setResponder(value->{activity();blockedPlayerName=value;
            boolean valid=com.customcosmetics.config.PlayerBlocklist.valid(value.strip());field.invalid(!value.isEmpty()&&!valid);block.active=valid;
        });
    }

    private static String blockedKey(PlayerBlocklist.Entry entry) {
        return entry.uuid() == null ? entry.account().toLowerCase(Locale.ROOT) : entry.uuid().toString();
    }

    private static String playerChoice(String account, String nickname) {
        return nickname.isBlank() || nickname.equalsIgnoreCase(account) ? account : account + " · " + nickname;
    }

    private void colors() {
        if (!pinnedNickname) { previewCard(); tabs(); }
        toggleRow("Custom Nick Color", "Chroma takes priority.", () -> ConfigManager.nickTweaksCustomNickColorEnabled, v -> ConfigManager.nickTweaksCustomNickColorEnabled = v);
        dropdown("Gradient Style", NICKNAME_GRADIENT_STYLES,
            NICKNAME_GRADIENT_STYLES.stream().map(CosmeticsScreen::nicknameGradientLabel).toList(),
            () -> ConfigManager.nickTweaksGradientStyle, style -> ConfigManager.nickTweaksGradientStyle = style);
        if(ConfigManager.nickTweaksGradientStyle.equals("segmented"))
            fullButton("Edit Gradient Segments",()->com.customcosmetics.compatibility.ClientUiAccess.setScreen(minecraft,new NicknameSegmentsScreen(this)),false);
        fullButton("Shimmer Preset", () -> {
            ConfigManager.nickTweaksEnabled = true;
            ConfigManager.nickTweaksCustomNickColorEnabled = true;
            ConfigManager.nickTweaksChromaEnabled = false;
            ConfigManager.nickTweaksGradientStyle = "shimmer";
            ConfigManager.nickTweaksShimmerSpeed = 1; ConfigManager.nickTweaksShimmerSize = 0.16; ConfigManager.nickTweaksShimmerInterval = 2;
            ConfigManager.nickTweaksGradientStartColor = com.customcosmetics.features.nickname.NicknameGradient.PRESET_START;
            ConfigManager.nickTweaksGradientEndColor = com.customcosmetics.features.nickname.NicknameGradient.PRESET_END;
            ConfigManager.nickTweaksShimmerColor = 0xFFCF64; ConfigManager.nickTweaksShimmerHighlightColor = 0xFFF0BB;
            editingShimmerColors = false;
            changed(); rebuildWidgets();
        }, false);
        if (ConfigManager.nickTweaksGradientStyle.equals("shimmer")) {
            sliderGrid(List.of(
                new NumericSetting("Shimmer Size", () -> ConfigManager.nickTweaksShimmerSize, 0.02, 1, 0.01, 0.16, v -> ConfigManager.nickTweaksShimmerSize = v),
                new NumericSetting("Shimmer Interval", () -> ConfigManager.nickTweaksShimmerInterval, 0, 30, 0.1, 2, v -> ConfigManager.nickTweaksShimmerInterval = v,"Seconds between sweeps."),
                new NumericSetting("Shimmer Speed", () -> ConfigManager.nickTweaksShimmerSpeed, 0, 4, 0.1, 1, v -> ConfigManager.nickTweaksShimmerSpeed = v)));
        }
        if (ConfigManager.nickTweaksGradientStyle.equals("sparkle")) {
            sliderRow("Sparkle Speed", "Speed of the highlights. 0 keeps the gradient still.",
                () -> ConfigManager.nickTweaksShimmerSpeed, 0, 4, 0.1, 1, v -> ConfigManager.nickTweaksShimmerSpeed = v);
        }
        if (!ConfigManager.nickTweaksGradientStyle.equals("shimmer")) editingShimmerColors = false;
        if (ConfigManager.nickTweaksGradientStyle.equals("shimmer"))
            fullButton("Editing: " + (editingShimmerColors ? "Shimmer Colors" : "Gradient Colors"), () -> {
                editingShimmerColors = !editingShimmerColors; selectedEndpoint = 0; rebuildWidgets();
            }, false);
        indexOption(editingShimmerColors?"Shimmer Colors":"Gradient Colors","Start end color picker HEX",rowY);
        int y = card(267);
        label(editingShimmerColors ? "Shimmer Editor" : "Gradient Editor", contentX + 12, y + 12, TEXT, contentWidth - 24);
        int half = (contentWidth - 30) / 2;
        add(new PinkUi.Action(contentX + 12, y + 29, half, 25, editingShimmerColors ? "Sweep" : "Start", false, () -> selectEndpoint(0)).selected(() -> selectedEndpoint == 0));
        add(new PinkUi.Action(contentX + 18 + half, y + 29, half, 25, editingShimmerColors ? "Highlight" : "End", false, () -> selectEndpoint(1)).selected(() -> selectedEndpoint == 1));
        art.add(g -> {
            gradient(g, contentX + 12, y + 59, contentWidth - 24, 10, color(0), color(1));
            text(g, font, hex(color(0)), contentX + 12, y + 75, MUTED, half);
            text(g, font, hex(color(1)), contentX + contentWidth - 64, y + 75, MUTED, 62);
        });
        picker = add(new PinkUi.ColorPicker(contentX + 12, y + 96, contentWidth - 26, 88, selectedColor(), color -> {
            setSelectedColor(color);
            if (hexField != null) {
                changingColorText = true;
                hexField.setValue(hex(color));
                hexField.invalid(false);
                changingColorText = false;
            }
        }));
        label("Hue / Saturation", contentX + 12, y + 190, DIM, contentWidth - 70);
        label("Value", contentX + contentWidth - 38, y + 190, DIM, 30);
        int fieldWidth = Math.min(112, contentWidth / 2 - 10);
        hexField = input(contentX + 12, y + 208, fieldWidth, "HEX color", hex(selectedColor()), 7, value -> {
            if (changingColorText) return;
            boolean valid = value.matches("#?[0-9a-fA-F]{6}");
            hexField.invalid(!valid);
            if (valid) {
                int color = Integer.parseInt(value.replace("#", ""), 16);
                setSelectedColor(color); picker.setColor(color);
            }
        });
        int bx = contentX + fieldWidth + 18;
        add(new PinkUi.Action(bx, y + 208, contentX + contentWidth - bx - 12, 30, "Copy", false, () -> {
            setSelectedColor(color(1 - selectedEndpoint));
            rebuildWidgets();
        }));
        label("#RRGGBB", contentX + 12, y + 246, MUTED, contentWidth - 24);
        int w = (contentWidth - 6) / 2;
        add(new PinkUi.Action(contentX, rowY, w, 28, "Swap", false, () -> {
            int first = color(0); color(0, color(1)); color(1, first);
            changed(); rebuildWidgets();
        }));
        add(new PinkUi.Action(contentX + w + 6, rowY, w, 28, "Reset", false, () -> {
            color(0, editingShimmerColors ? 0xFFCF64 : 0xFFFFFF);
            color(1, editingShimmerColors ? 0xFFF0BB : 0xFFFFFF);
            changed(); rebuildWidgets();
        }));
        rowY += 38;
    }

    private static final List<String> NICKNAME_GRADIENT_STYLES = List.of("character", "smooth", "shimmer", "sparkle", "segmented");

    private static String nicknameGradientLabel(String style) {
        return style.equals("character") ? "Per Character" : capitalize(style);
    }

    private void presets() {
        if (!pinnedNickname) { previewCard(); tabs(); }
        fieldRow("Save Current Colors","Preset Name",presetName,40,"",220,value -> presetName = value);
        fullButton("Save / Update", () -> {
            try {
                com.customcosmetics.features.nickname.NicknamePresets.store().put(presetName,
                    com.customcosmetics.features.nickname.NicknameColors.capture());
                toast("Preset saved."); rebuildWidgets();
            } catch (java.io.IOException | IllegalArgumentException error) { toast(error.getMessage()); }
        }, true);
        var entries = com.customcosmetics.features.nickname.NicknamePresets.store().entries();
        if (entries.isEmpty()) { label("No saved presets", contentX + 12, rowY, MUTED, contentWidth - 24); rowY += 25; }
        for (var entry : entries.entrySet()) {
            int top = card(92), w = (contentWidth - 30) / 2;
            rawLabel(entry.getKey(), contentX + 12, top + 11, TEXT, contentWidth - 24);
            var colors = entry.getValue();
            label(colors.chromaEnabled() ? "Chroma" : nicknameGradientLabel(colors.style()),
                contentX + 12, top + 27, MUTED, contentWidth - 24);
            art.add(g -> gradient(g, contentX + 12, top + 43, contentWidth - 24, 5, colors.start(), colors.end()));
            add(new PinkUi.Action(contentX + 12, top + 57, w, 25, "Apply: " + entry.getKey(), false, () -> {
                colors.apply(); presetName = entry.getKey(); changed(); toast("Preset applied."); rebuildWidgets();
            }));
            add(new PinkUi.Action(contentX + 18 + w, top + 57, w, 25, "Delete: " + entry.getKey(), false, () -> {
                try { com.customcosmetics.features.nickname.NicknamePresets.store().remove(entry.getKey()); toast("Preset deleted."); rebuildWidgets(); }
                catch (java.io.IOException error) { toast(error.getMessage()); }
            }));
        }
    }

    private void chroma() {
        if (!pinnedNickname) { previewCard(); tabs(); }
        toggleRow("Chroma", "Overrides custom nick color.", () -> ConfigManager.nickTweaksChromaEnabled, v -> ConfigManager.nickTweaksChromaEnabled = v);
        toggleRow("Static Chroma", "Keep the rainbow stationary.", () -> ConfigManager.nickTweaksChromaStatic,
            value -> { ConfigManager.nickTweaksChromaStatic = value; changed(); rebuildWidgets(); });
        if (ConfigManager.nickTweaksChromaStatic) {
            indexOption("Start Hue", "Starting color of the static rainbow.", rowY);
            var controls = PinkUi.sliderInput(font, contentX + 6, row(35), contentWidth - 12, "Start Hue (°)",
                ConfigManager.nickTweaksChromaStartHue * 360, 0, 360, 1,
                value -> Long.toString(Math.round(value)),
                value -> { ConfigManager.nickTweaksChromaStartHue = value / 360; changed(); });
            add(controls.slider().hueBand());
            add(controls.field());
        }
        sliderGrid(List.of(
            new NumericSetting("Lightness", () -> ConfigManager.nickTweaksChromaLightness, 0.2, 1, 0.05, 0.8, v -> ConfigManager.nickTweaksChromaLightness = v),
            new NumericSetting("Chroma", () -> ConfigManager.nickTweaksChromaChroma, 0, 0.4, 0.01, 0.2, v -> ConfigManager.nickTweaksChromaChroma = v),
            new NumericSetting("Size", () -> ConfigManager.nickTweaksChromaSize, 0.5, 10, 0.1, 3.1, v -> ConfigManager.nickTweaksChromaSize = v),
            new NumericSetting("Speed", () -> ConfigManager.nickTweaksChromaSpeed, 0.1, 8, 0.1, 1, v -> ConfigManager.nickTweaksChromaSpeed = v)));
    }

    private void modules(){
        fullButton("Enable All Modules",()->toggleAllModules(true),false);
        fullButton("Disable All Modules",()->toggleAllModules(false),false);
        for (var feature : MODULE_OPTIONS) {
            if (feature == com.customcosmetics.config.FeatureModules.Feature.HUD_LAYOUT || feature == com.customcosmetics.config.FeatureModules.Feature.SKYBOX) continue;
            toggleRow(feature.label,"Master switch; keeps your detailed settings.",()->com.customcosmetics.config.FeatureModules.enabled(feature),value->{
                int before=ConfigManager.disabledModules;
                com.customcosmetics.config.FeatureModules.set(feature,value);
                moduleChanged(before);
                ModuleNotifications.show(feature.label,value);
            });
        }
    }

    private void toggleAllModules(boolean enabled) {
        int before=ConfigManager.disabledModules;
        com.customcosmetics.config.FeatureModules.all(enabled);
        if (before==ConfigManager.disabledModules) return;
        moduleChanged(before);
        ModuleNotifications.showAll(enabled);
    }
    private void moduleChanged(int before){
        changed();int difference=before^ConfigManager.disabledModules;
        if((difference&com.customcosmetics.config.FeatureModules.Feature.MAP.bit())!=0)com.customcosmetics.features.map.MapEditor.refresh();
        if(!com.customcosmetics.config.FeatureModules.remoteConsumers()){
            PresenceSync.onModeChanged();com.customcosmetics.sync.RealtimeSync.disconnect();com.customcosmetics.sync.PartySync.disconnect();com.customcosmetics.sync.BlockingSync.disconnect();
        }
        if(!com.customcosmetics.config.FeatureModules.enabled(com.customcosmetics.config.FeatureModules.Feature.SKINS))com.customcosmetics.features.skins.LocalSkins.close();
        rebuildWidgets();
    }
    private void freecam() {
        if (!com.customcosmetics.features.map.Freecam.available()) {
            section("Freecam", "The installed Freecam mod handles this feature.");
            return;
        }
        toggleRow("Freecam", "", () -> ConfigManager.freecamEnabled, v -> ConfigManager.freecamEnabled = v);
        toggleRow("Camera Collision", "", () -> ConfigManager.freecamCollision, v -> ConfigManager.freecamCollision = v);
        toggleRow("Exit on Damage", "", () -> ConfigManager.freecamExitOnDamage, v -> ConfigManager.freecamExitOnDamage = v);
        sliderGrid(List.of(
            new NumericSetting("Horizontal Speed", () -> ConfigManager.freecamSpeed, 1, 40, .5, 12, v -> ConfigManager.freecamSpeed = v, ""),
            new NumericSetting("Vertical Speed", () -> ConfigManager.freecamVerticalSpeed, 1, 40, .5, 12, v -> ConfigManager.freecamVerticalSpeed = v, "")));
        textAction("Freecam Keybind…", "", () -> openKeybinds("Freecam Keybind…",
            "key.customcosmetics.freecam_general", "key.customcosmetics.freecam"));
        label("/csb freecam", contentX + 6, row(20) + 4, DIM, contentWidth - 12);
    }

    private String windowTitleDraft = ConfigManager.windowTitle;

    private void windowMode() {
        var options = List.of(new OptionDropdown.Option("vanilla", "Game Default"),
            new OptionDropdown.Option("borderless", "Borderless Fullscreen"));
        var choice = add(new OptionDropdown(contentX, rowY, contentWidth, "Windowed Fullscreen", options,
            () -> ConfigManager.fullscreenStyle, v -> { ConfigManager.fullscreenStyle = v; changed(); }));
        choice.active = !net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("cwb");
        choiceMenus.add(choice);
        rowY += 32;
        label(choice.active ? "Applies the next time you enter fullscreen." : "Cubes Without Borders handles window modes.",
            contentX + 6, row(20) + 4, DIM, contentWidth - 12);

        section("Window Appearance", "");
        var title = fieldRow("Window Title", "Window Title", windowTitleDraft, 2 * WindowAppearance.MAX_TITLE_LENGTH,
            "Leave blank to use the game title.", 270, value -> windowTitleDraft = value);
        fullButton("Apply Window Title", () -> {
            windowTitleDraft = WindowAppearance.normalizeTitle(windowTitleDraft);
            title.setValue(windowTitleDraft);
            ConfigManager.windowTitle = windowTitleDraft;
            minecraft.updateTitle();
            changed();
        }, false);
        if (!WindowAppearance.iconSupported()) {
            label("Custom window icons are unavailable on this window system.", contentX + 6, row(20) + 4, DIM, contentWidth - 12);
            return;
        }
        boolean busy = WindowAppearance.busy();
        fullButton("Choose Window Icon", this::chooseWindowIcon, false, "Image up to 2 MiB.").active = !busy;
        fullButton("Reset Window Icon", () -> {
            WindowAppearance.resetIcon(minecraft, this::windowIconChanged);
            rebuildWidgets();
        }, false).active = !busy;
    }

    private void chooseWindowIcon() {
        var client = minecraft;
        NativeFileDialogs.open(new NativeFileDialogs.Request(false, CapeFileScreen.defaultDirectory(),
                WindowAppearance.usesSdl(), client.getWindow().handle(), "window-icon"),
            client::execute, result -> {
                if (ClientUiAccess.screen(client) != this || page != Page.WINDOW) return;
                if (result.path() != null) {
                    com.customcosmetics.features.window.WindowAppearance.importIcon(client, result.path(), this::windowIconChanged);
                    rebuildWidgets();
                } else if (result.unavailable()) {
                    toast("System file picker is unavailable");
                }
            });
    }

    private void windowIconChanged(boolean success) {
        if (ClientUiAccess.screen(minecraft) != this || page != Page.WINDOW) return;
        if (!success) toast("Could not change the window icon.");
        rebuildWidgets();
    }

    private void hitColor() {
        toggleRow("Hit Color", "", () -> ConfigManager.hitColorEnabled, v -> ConfigManager.hitColorEnabled = v);
        var hexField = fieldRow("Hurt Flash Color", "Color", hex(ConfigManager.hitColor), 7, "#RRGGBB", 100, value -> {});
        int y = row(86);
        var palette = add(new PinkUi.ColorPicker(contentX + 6, y + 4, Math.min(290, contentWidth - 12), 76,
            ConfigManager.hitColor, color -> {
                if (ConfigManager.hitColor != color || ConfigManager.hitColorChroma) {
                    ConfigManager.hitColor = color;
                    ConfigManager.hitColorChroma = false;
                    ConfigManager.requestSave();
                }
                String value = hex(color);
                if (!value.equals(hexField.getValue())) hexField.setValue(value);
            }));
        hexField.setResponder(value -> {
            activity();
            boolean valid = value.matches("#?[0-9a-fA-F]{6}");
            hexField.invalid(!valid);
            if (!valid) return;
            int color = Integer.parseInt(value.startsWith("#") ? value.substring(1) : value, 16);
            if (color != ConfigManager.hitColor || ConfigManager.hitColorChroma) {
                ConfigManager.hitColor = color;
                ConfigManager.hitColorChroma = false;
                palette.setColor(color);
                ConfigManager.requestSave();
            }
        });
        sliderRow("Opacity", "", () -> ConfigManager.hitOpacity, 0, 1, .05, .5, v -> ConfigManager.hitOpacity = (float) v);
        var presets = com.customcosmetics.features.hitcolor.HitColors.PRESETS;
        for (var entries = presets.entrySet().iterator(); entries.hasNext();) {
            int groupY = row(20);
            int col = (contentWidth - 16) / 9;
            for (int i = 0; i < 9 && entries.hasNext(); i++) {
                var entry = entries.next();
                var swatch = new PinkUi.Action(contentX + 8 + i * col, groupY, Math.max(4, col - 4), 16, "", false, () -> {
                    ConfigManager.hitColorChroma = false;
                    ConfigManager.hitColor = entry.getValue();
                    palette.setColor(entry.getValue());
                    hexField.setValue(hex(entry.getValue()));
                    ConfigManager.requestSave();
                }) {
                    @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
                        PinkUi.outline(g, getX(), getY(), getWidth(), getHeight(), 3,
                            isHoveredOrFocused() ? PinkUi.PINK : PinkUi.BORDER, 0xFF000000 | entry.getValue());
                    }
                };
                swatch.setTooltip(net.minecraft.client.gui.components.Tooltip.create(UiText.component(entry.getKey())));
                add(swatch);
            }
        }
        toggleRow("Chroma", "", () -> ConfigManager.hitColorChroma, value -> ConfigManager.hitColorChroma = value);
        sliderRow("Chroma Speed", "", () -> ConfigManager.hitColorChromaSpeed, 1, 100, 1, 50,
            value -> ConfigManager.hitColorChromaSpeed = (int) value);
        toggleRow("Tint Body", "", () -> ConfigManager.hitColorBody, value -> ConfigManager.hitColorBody = value);
        toggleRow("Tint Armor", "", () -> ConfigManager.hitColorArmor, value -> ConfigManager.hitColorArmor = value);
        toggleRow("Tint Armor Trims", "", () -> ConfigManager.hitColorTrims, value -> ConfigManager.hitColorTrims = value);
        toggleRow("Tint Held Items", "", () -> ConfigManager.hitColorItems, value -> ConfigManager.hitColorItems = value);
        toggleRow("Tint Cape", "", () -> ConfigManager.hitColorCape, value -> ConfigManager.hitColorCape = value);
        fullButton("Hurt Flash Preview", () -> ClientUiAccess.setScreen(minecraft, new HitColorPreviewScreen(this)), false);
        fullButton("Reset Hit Color", () -> { com.customcosmetics.features.hitcolor.HitColors.reset(); rebuildWidgets(); }, false);
    }

    private void seymour() {
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("seymouranalyzer")) {
            paragraph("The installed Seymour Analyzer mod handles armor dyes.", MUTED);
            return;
        }
        section("Armor Dyes", "");
        toggleRow("Seymour Analyzer", "Show the closest dye and color difference on dyed armor tooltips.",
            () -> ConfigManager.seymourEnabled, value -> ConfigManager.seymourEnabled = value);
        toggleRow("Match Fade Dyes", "", () -> ConfigManager.seymourFadeDyes, value -> ConfigManager.seymourFadeDyes = value);
    }

    private void itemCooldown() {
        int preview = previewPanel(58), column = contentWidth / 2, top = preview + 24;
        label("Left Click Preview", contentX + 6, preview + 8, TEXT, column - 12);
        label("Right Click Preview", contentX + column + 6, preview + 8, TEXT, column - 12);
        var previewItem = new ItemStack(Items.BLAZE_ROD);
        art.add(bounded(preview, preview + 58, graphics -> {
            for (int i = 0; i < 2; i++) {
                int x = contentX + i * column + column / 2 - 8;
                outline(graphics, x - 1, top - 1, 18, 18, 2, BORDER, CARD);
                graphics.item(previewItem, x, top);
                long sample = i == 0 ? 1_270 : 930;
                if (ItemCooldown.showBackground())
                    ItemCooldown.drawBackground(graphics, x, top, ItemCooldown.backgroundHeight(sample, 2_000), false);
                if (ItemCooldown.showText())
                    ItemCooldown.drawLabel(graphics, font, ItemCooldown.format(sample, ConfigManager.itemCooldownDecimals),
                        ConfigManager.itemCooldownColor, x, top, i == 0);
            }
        }));
        section("Display", "");
        toggleRow("Item Cooldown", "Show ability countdowns on SkyBlock items in your hotbar and inventory.",
            () -> ConfigManager.itemCooldownEnabled, value -> ConfigManager.itemCooldownEnabled = value);
        toggleRow("Ready Indicator", "Show R on ready abilities in the hotbar.",
            () -> ConfigManager.itemCooldownReady, value -> ConfigManager.itemCooldownReady = value);
        compactColumns = 0;
        dropdown("Display Mode", List.of("text", "both", "background"), List.of("Text Only", "Text + Background", "Background Only"),
            () -> ConfigManager.itemCooldownDisplay, value -> ConfigManager.itemCooldownDisplay = value);
        dropdown("Decimals", List.of("off", "final", "always"), List.of("Off", "Below 1.6 seconds", "Always"),
            () -> ConfigManager.itemCooldownDecimals, value -> ConfigManager.itemCooldownDecimals = value);
        section("Click offsets", "");
        sliderGrid(List.of(
            new NumericSetting("Left Click X", () -> ConfigManager.itemCooldownLeftX, -24, 24, 1, 0, value -> ConfigManager.itemCooldownLeftX = (int) value),
            new NumericSetting("Left Click Y", () -> ConfigManager.itemCooldownLeftY, -24, 24, 1, 0, value -> ConfigManager.itemCooldownLeftY = (int) value)));
        sliderGrid(List.of(
            new NumericSetting("Right Click X", () -> ConfigManager.itemCooldownX, -24, 24, 1, 0, value -> ConfigManager.itemCooldownX = (int) value),
            new NumericSetting("Right Click Y", () -> ConfigManager.itemCooldownY, -24, 24, 1, 0, value -> ConfigManager.itemCooldownY = (int) value)));
        section("Colors", "");
        int y = row(76);
        label("Text Color", contentX + 6, y + 1, TEXT, contentWidth - 12);
        add(new PinkUi.ColorPicker(contentX + 6, y + 15, Math.min(290, contentWidth - 12), 55, ConfigManager.itemCooldownColor,
            color -> { ConfigManager.itemCooldownColor = color; changed(); }));
        int backgroundColor = row(76);
        label("Background Color", contentX + 6, backgroundColor + 1, TEXT, contentWidth - 12);
        add(new PinkUi.ColorPicker(contentX + 6, backgroundColor + 15, Math.min(290, contentWidth - 12), 55,
            ConfigManager.itemCooldownBackgroundColor, color -> { ConfigManager.itemCooldownBackgroundColor = color; changed(); }));
    }

    private void tooltipTweaks() {
        section("Item Lore", "");
        toggleRow("Remove Gear Score", "", () -> ConfigManager.tooltipHideGearScore, v -> ConfigManager.tooltipHideGearScore = v);
        toggleRow("Remove Vanilla Enchant Lines", "Also hide Aqua Affinity and Depth Strider when absent from SkyBlock lore.",
            () -> ConfigManager.tooltipHideVanillaEnchants, v -> ConfigManager.tooltipHideVanillaEnchants = v);
        toggleRow("Missing Enchants", "",
            () -> ConfigManager.missingEnchantsEnabled, v -> ConfigManager.missingEnchantsEnabled = v);
        toggleRow("Require Shift", "Hold Shift on a SkyBlock item to show missing enchantments.",
            () -> ConfigManager.missingEnchantsRequireShift, v -> ConfigManager.missingEnchantsRequireShift = v);
        toggleRow("Show Item Age", "", () -> ConfigManager.tooltipShowAge, v -> ConfigManager.tooltipShowAge = v);
        compactColumns = 0;
        fieldRow("Item Age Format", "Item Age Format", ConfigManager.tooltipAgeStyle, 160, "#age · #time", 220,
            value -> { ConfigManager.tooltipAgeStyle = value; changed(); });
        section("Dye Color", "");
        toggleRow("Show Dye Hex", "Use the dye hex keybind. Leave it unassigned to always show the color.",
            () -> ConfigManager.tooltipShowHex, v -> ConfigManager.tooltipShowHex = v);
        toggleRow("Color the Hex", "", () -> ConfigManager.tooltipColorHex, v -> ConfigManager.tooltipColorHex = v);
        toggleRow("Display Color Box", "", () -> ConfigManager.tooltipColorBox, v -> ConfigManager.tooltipColorBox = v);
        compactColumns = 0;
        fieldRow("Dye Hex Format", "Dye Hex Format", ConfigManager.tooltipHexStyle, 160, "#hex", 220,
            value -> { ConfigManager.tooltipHexStyle = value; changed(); });
        compactColumns = 0;
        textAction("Dye Hex Keybind", "", () -> openKeybinds("Dye Hex Keybind", "key.customcosmetics.tooltip_hex"));
        section("Item Overlays", "");
        toggleRow("Cake Year Overlay", "", () -> ConfigManager.tooltipCakeYears, v -> ConfigManager.tooltipCakeYears = v);
        toggleRow("Item Stars Overlay", "", () -> ConfigManager.tooltipItemStars, v -> ConfigManager.tooltipItemStars = v);
        int y = row(76);
        label("Star Color", contentX + 6, y + 1, TEXT, contentWidth - 12);
        add(new PinkUi.ColorPicker(contentX + 6, y + 15, Math.min(290, contentWidth - 12), 55, ConfigManager.tooltipStarColor,
            color -> { ConfigManager.tooltipStarColor = color; changed(); }));
    }

    private void zoom() {
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("zoomify")) {
            paragraph("The installed Zoomify mod handles zoom.", MUTED);
            return;
        }
        textAction("Keybind", "", () -> openKeybinds("Zoom", "key.customcosmetics.zoom"));
        compactColumns = 0;
        toggleRow("Zoom", "Set the zoom key in Minecraft Controls.", () -> ConfigManager.zoomEnabled, v -> ConfigManager.zoomEnabled = v);
        toggleRow("Toggle Zoom", "", () -> ConfigManager.zoomToggle, v -> ConfigManager.zoomToggle = v);
        toggleRow("Scroll to Zoom", "", () -> ConfigManager.zoomScroll, v -> ConfigManager.zoomScroll = v);
        toggleRow("Scroll Below Initial Zoom", "Allow the scroll wheel to return to the normal field of view while zooming.",
            () -> ConfigManager.zoomScrollBelowInitial, v -> ConfigManager.zoomScrollBelowInitial = v);
        toggleRow("Scale Mouse Sensitivity", "", () -> ConfigManager.zoomSensitivity, v -> ConfigManager.zoomSensitivity = v);
        toggleRow("Zoom Held Items", "", () -> ConfigManager.zoomHands, v -> ConfigManager.zoomHands = v);
        toggleRow("Zoom Animation", "Smoothly change the field of view when starting or ending zoom.",
            () -> ConfigManager.zoomAnimate, v -> ConfigManager.zoomAnimate = v);
        sliderGrid(List.of(
            new NumericSetting("Zoom Factor", () -> ConfigManager.zoomFactor, 1.25, 16, .25, 4, v -> ConfigManager.zoomFactor = v),
            new NumericSetting("Zoom In (s)", () -> ConfigManager.zoomInSeconds, 0, 2, .05, .25, v -> ConfigManager.zoomInSeconds = v),
            new NumericSetting("Zoom Out (s)", () -> ConfigManager.zoomOutSeconds, 0, 2, .05, .25, v -> ConfigManager.zoomOutSeconds = v)),
            contentWidth >= 394 ? 2 : 1, true, true);
    }

    private void fastPing() {
        toggleRow("Fast Ping", "Shorten server list DNS waits and skip reverse lookups for numeric addresses.",
            () -> ConfigManager.fastIpPingEnabled, v -> ConfigManager.fastIpPingEnabled = v);
    }

    private List<java.nio.file.Path> systemFonts;
    private boolean scanningFonts;
    private UiFonts.Profile fontProfile = lastFontProfile;
    private final java.util.EnumMap<UiFonts.Profile, UiFonts.Style> fontDrafts = new java.util.EnumMap<>(UiFonts.Profile.class);
    private final java.util.EnumMap<UiFonts.Profile, FontLoad> fontLoads = new java.util.EnumMap<>(UiFonts.Profile.class);
    private record FontLoad(java.nio.file.Path path, Boolean bold) {}
    private float pendingFontSize, pendingFontSpacing, pendingFontBaseline, pendingFontShadow;
    private int pendingFontOversample;
    private boolean pendingFontLinear, pendingFontFractional;

    private UiFonts.Style pendingFontStyle() {
        return new UiFonts.Style(pendingFontSize, pendingFontSpacing, pendingFontOversample,
            pendingFontBaseline, pendingFontShadow, pendingFontLinear, pendingFontFractional);
    }

    private void setPendingFontStyle(UiFonts.Style style) {
        pendingFontSize = style.size();
        pendingFontSpacing = style.spacing();
        pendingFontOversample = style.oversample();
        pendingFontBaseline = style.baseline();
        pendingFontShadow = style.shadow();
        pendingFontLinear = style.linearSampling();
        pendingFontFractional = style.fractionalMetrics();
    }

    private void fonts() {
        var profile = fontProfile;
        boolean fallback = profile == UiFonts.Profile.DEFAULT;
        int columnWidth = formWidth(2);
        boolean paired = fallback && contentWidth >= 360;
        FormCell profileCell = paired ? new FormCell(contentX, rowY, columnWidth) : null;
        FormCell coverageCell = paired ? new FormCell(contentX + columnWidth + FORM_GAP, rowY, columnWidth) : null;
        if (paired) rowY += FORM_ROW_HEIGHT;
        dropdown("Font Profile", List.of("DEFAULT", "ENGLISH", "CHINESE", "SETTINGS"),
            List.of("Default", "English Font", "Chinese Font", "Mod Settings Font"), () -> fontProfile.name(), value -> {
                flushFontStyle();
                fontProfile = UiFonts.Profile.valueOf(value);
                lastFontProfile = fontProfile;
                setPendingFontStyle(fontDrafts.getOrDefault(fontProfile, ConfigManager.fontPreference(fontProfile).style()));
            }, profileCell);
        var preference = ConfigManager.fontPreference(profile);
        var selected = preference.path();
        if (fallback) {
            dropdown("Character Scope", List.of("all", "chinese", "latin", "custom"),
                List.of("All Characters", "Chinese Only", "Latin Only", "Custom Characters"),
                () -> ConfigManager.uiFontCoverage, value -> {
                    ConfigManager.uiFontCoverage = value;
                    gameFontCoverageEdited = true;
                }, coverageCell);
            if ("custom".equals(ConfigManager.uiFontCoverage)) {
                fieldRow("Custom Characters", "Custom Characters", ConfigManager.uiFontCharacters,
                    FontCoverage.MAX_CUSTOM_LENGTH, "Paste the characters to render with the selected font.", 260,
                    value -> {
                        ConfigManager.uiFontCharacters = value;
                        gameFontCoverageEdited = true;
                        changed();
                    });
            }
        }
        boolean useGameFont = fallback || profile == UiFonts.Profile.SETTINGS;
        String inheritedLabel = useGameFont ? "Game Font" : "Default Font";
        boolean usingPreset = UiFonts.BUILTIN_FONT.equals(selected);
        boolean usingFallback = selected.isBlank() || UiFonts.GAME_FONT.equals(selected);
        String name = usingPreset ? "Work Sans ShuSong" : usingFallback ? UiText.tr(inheritedLabel)
            : java.nio.file.Path.of(selected).getFileName().toString();
        label(name, contentX + 6, row(20) + 4, TEXT, contentWidth - 12);
        fullButton(useGameFont ? "Use Game Font" : "Use Default Font", () -> {
            fontStyleDue = 0;
            fontLoads.remove(profile);
            UiFonts.clear(profile);
            ConfigManager.setFontPreference(profile, new UiFonts.Preference(useGameFont ? UiFonts.GAME_FONT : "", null, pendingFontStyle()));
            if (profile != UiFonts.Profile.SETTINGS) gameFontCoverageEdited = true;
            changed();
            rebuildWidgets();
        }, usingFallback);
        fullButton("Use Built-in Font", () -> applyFont(UiFonts.BUILTIN_PRESET), usingPreset);
        fullButton("Choose Font File", () -> {
            var client = minecraft;
            boolean sdl = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("minecraft")
                .orElseThrow().getMetadata().getVersion().getFriendlyString().startsWith("26.3");
            com.customcosmetics.compatibility.NativeFileDialogs.open(
                new com.customcosmetics.compatibility.NativeFileDialogs.Request(false,
                    CapeFileScreen.defaultDirectory(), sdl, client.getWindow().handle(), "font"),
                client::execute, result -> {
                    if (ClientUiAccess.screen(client) != this) return;
                    if (result.path() != null) applyFont(result.path());
                    else if (result.unavailable()) toast("System file picker is unavailable");
                });
        }, false);
        if (systemFonts == null) {
            fullButton(scanningFonts ? "Finding System Fonts…" : "Find System Fonts", this::findSystemFonts, false).active = !scanningFonts;
        } else if (!systemFonts.isEmpty()) {
            fullButton("Choose System Font", () -> ClientUiAccess.setScreen(minecraft,
                ItemChoiceScreen.fonts(this, systemFonts, this::applyFont)), false);
        } else {
            label("No system fonts found", contentX + 6, row(20) + 4, DIM, contentWidth - 12);
        }
        if (profile != UiFonts.Profile.SETTINGS) {
            toggleRow("Use Font Throughout the Game", "Also applies to chat, HUD, tooltips and world text.",
                () -> ConfigManager.useFontInGame, value -> {
                    ConfigManager.useFontInGame = value;
                    ClientUiAccess.chat(minecraft).rescaleChat();
                    rebuildWidgets();
                });
            if (net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("minecraft").orElseThrow()
                    .getMetadata().getVersion().getFriendlyString().startsWith("26.3")) {
                toggleRow("Clean World Nametags", "Remove vanilla nametag shadows when using a custom game font.",
                    () -> ConfigManager.uiFontCleanNametags, value -> ConfigManager.uiFontCleanNametags = value);
            }
        }
        toggleRow("Smooth Font Sampling", "Blend glyph pixels for softer edges.",
            () -> pendingFontLinear, value -> { pendingFontLinear = value; scheduleFontStyle(); });
        toggleRow("Fractional Font Metrics", "Use fractional glyph positions with less grid fitting.",
            () -> pendingFontFractional, value -> { pendingFontFractional = value; scheduleFontStyle(); });
        var defaults = UiFonts.Style.DEFAULT;
        int fontColumns = contentWidth >= 350 ? 2 : 1;
        sliderGrid(List.of(
            new NumericSetting("Font Size", () -> pendingFontSize, 7, 12, .25, defaults.size(), v -> { pendingFontSize = (float) v; scheduleFontStyle(); }, ""),
            new NumericSetting("Letter Spacing", () -> pendingFontSpacing, -1, 2, .1, defaults.spacing(), v -> { pendingFontSpacing = (float) v; scheduleFontStyle(); }, ""),
            new NumericSetting("Font Sampling", () -> pendingFontOversample, 1, UiFonts.MAX_SAMPLING, 1, defaults.oversample(), v -> { pendingFontOversample = (int) v; scheduleFontStyle(); },
                "Higher sampling smooths small text and uses more texture memory."),
            new NumericSetting("Baseline Offset", () -> pendingFontBaseline, -2, 2, .25, defaults.baseline(), v -> { pendingFontBaseline = (float) v; scheduleFontStyle(); }, "")),
            fontColumns, true, false);
        var shadow = new NumericSetting("Text Shadow Offset", () -> pendingFontShadow, 0, 2, .1, defaults.shadow(),
            value -> { pendingFontShadow = (float) value; scheduleFontStyle(); }, "Set to zero to disable the custom font's shadow.");
        boolean boldAvailable = UiFonts.boldAvailable(profile);
        String boldDescription = boldAvailable ? "" : "No matching bold and regular faces.";
        BooleanSupplier bold = () -> UiFonts.boldActive(profile);
        Consumer<Boolean> setBold = value -> applyFont(java.nio.file.Path.of(selected), value, pendingFontStyle());
        if (fontColumns == 2) {
            int width = (contentWidth - 10) / 2;
            label(shadow.title(), contentX, rowY, TEXT, width);
            sliderCell(shadow, contentX, rowY + 13, width, true, false);
            toggleCell("Bold Font", boldDescription, bold, setBold, false, contentX + width + 10, rowY + 7, width).active = boldAvailable;
            rowY += 43;
        } else {
            sliderGrid(List.of(shadow), 1, true, false);
            toggleRow("Bold Font", boldDescription, bold, setBold, false).active = boldAvailable;
        }
        label("Aa Bb Cc · 0123456789 · 中文预览", contentX + 6, row(23) + 6, TEXT, contentWidth - 12);
    }

    private void scheduleFontStyle() {
        fontDrafts.put(fontProfile, pendingFontStyle());
        fontStyleDue = System.nanoTime() + 120_000_000L;
    }

    private void flushFontStyle() {
        if (fontStyleDue == 0) return;
        fontStyleDue = 0;
        var style = pendingFontStyle();
        var loading = fontLoads.get(fontProfile);
        if (loading != null) {
            applyFont(loading.path(), loading.bold(), style);
            return;
        }
        var preference = ConfigManager.fontPreference(fontProfile);
        if (preference.path().isBlank() || UiFonts.GAME_FONT.equals(preference.path())) {
            ConfigManager.setFontPreference(fontProfile, new UiFonts.Preference(preference.path(), preference.bold(), style));
            ConfigManager.requestSave();
        } else {
            applyFont(java.nio.file.Path.of(preference.path()), preference.bold(), style);
        }
    }

    private void refreshFontLayout() {
        fontLayoutDirty = false;
        var input = getFocused() instanceof PinkUi.Field field ? field : null;
        rebuildWidgets();
        if (input == null) return;
        for (var child : children()) {
            if (child instanceof PinkUi.Field field && field.getMessage().equals(input.getMessage())) {
                if (!field.getValue().equals(input.getValue())) field.setValue(input.getValue());
                setFocused(field);
                field.moveCursorTo(input.getCursorPosition(), false);
                break;
            }
        }
    }

    private void findSystemFonts() {
        if (scanningFonts) return;
        scanningFonts = true;
        rebuildWidgets();
        var client = minecraft;
        java.util.concurrent.CompletableFuture.supplyAsync(UiFonts::systemFonts)
            .whenComplete((paths, error) -> client.execute(() -> {
                scanningFonts = false;
                systemFonts = error == null ? paths : List.of();
                if (ClientUiAccess.screen(client) == this && page == Page.FONTS) rebuildWidgets();
            }));
    }

    private void applyFont(java.nio.file.Path path) {
        var preference = ConfigManager.fontPreference(fontProfile);
        Boolean preferBold = path.toString().equals(preference.path()) ? preference.bold() : null;
        applyFont(path, preferBold, pendingFontStyle());
    }

    private void applyFont(java.nio.file.Path path, Boolean preferBold, UiFonts.Style style) {
        fontStyleDue = 0;
        var client = minecraft;
        var profile = fontProfile;
        fontLoads.put(profile, new FontLoad(path, preferBold));
        UiFonts.load(client, profile, path, style, preferBold, applied -> {
            fontLoads.remove(profile);
            if (applied) {
                Boolean bold = UiFonts.boldAvailable(profile) ? UiFonts.boldActive(profile) : null;
                ConfigManager.setFontPreference(profile, new UiFonts.Preference(path.toString(), bold, style));
                ConfigManager.saveConfig();
                if (profile != UiFonts.Profile.SETTINGS && ConfigManager.useFontInGame) ClientUiAccess.chat(client).rescaleChat();
            }
            if (ClientUiAccess.screen(client) == this) {
                if (applied) fontLayoutDirty = true;
                else if (page == Page.FONTS) toast("Could not load this font");
            }
        });
    }

    private void commandTooltips() {
        toggleRow("Command Tooltips","Show the actual command when hovering clickable text. Preserves existing text, item and entity tooltips.",()->ConfigManager.commandTooltipsEnabled,v->ConfigManager.commandTooltipsEnabled=v);
    }

    private void snaplook() {
        toggleRow("Snaplook","Hold your assigned key to switch perspective; release to restore your previous view.",()->ConfigManager.snaplookEnabled,v->{ConfigManager.snaplookEnabled=v;if(!v)com.customcosmetics.features.camera.Snaplook.stop(minecraft);});
        fullButton("Snaplook View: "+switch(com.customcosmetics.features.camera.Snaplook.normalize(ConfigManager.snaplookPerspective)){case "first"->"First Person";case "back"->"Third Person Back";default->"Third Person Front (Rear View)";},()->{
            ConfigManager.snaplookPerspective=switch(com.customcosmetics.features.camera.Snaplook.normalize(ConfigManager.snaplookPerspective)){case "front"->"back";case "back"->"first";default->"front";};changed();rebuildWidgets();
        },false);
        textAction("Snaplook Keybind…", "", () -> openKeybinds("Snaplook Keybind…", "key.customcosmetics.snaplook"));
    }

    private void motionBlur() {
        if (com.customcosmetics.features.motionblur.IntegratedClientPorts.baityProvidesMotionBlur()) {
            paragraph("Baity is handling motion blur. Adjust it in Baity's settings.", MUTED);
            return;
        }
        if (com.customcosmetics.features.gameplay.NaturalMotionBlurIntegration.available()) {
            fullButton("Open Natural Motion Blur Settings", () -> ClientUiAccess.setScreen(minecraft,
                com.customcosmetics.features.gameplay.NaturalMotionBlurIntegration.open(this)), true);
            return;
        }
        if (!MotionBlurPort.integrated()) {
            paragraph("Motion Blur requires the game's built-in renderer.", MUTED);
            return;
        }
        var blur = MotionBlurPort.getConfig();
        textAction("Keybind", "", () -> openKeybinds("Motion Blur", "Toggle Motion Blur"));
        compactColumns = 0;
        toggleRow("Motion Blur", "", () -> blur.enabled, value -> MotionBlurPort.updateSettings(settings -> settings.enabled = value), false);
        toggleRow("Refresh Rate Scaling", "", () -> blur.refreshRateScaling, value -> MotionBlurPort.updateSettings(settings -> settings.refreshRateScaling = value), false);
        var algorithms = BlurSettings.BlurAlgorithm.values();
        fullButton("Blur Algorithm: " + blur.blurAlgorithm.label, () -> {
            MotionBlurPort.updateSettings(settings -> settings.blurAlgorithm = algorithms[(settings.blurAlgorithm.ordinal() + 1) % algorithms.length]);
            rebuildWidgets();
        }, false);
        toggleRow("Weighted Sampling", "", () -> blur.blurProfile == BlurSettings.BlurProfile.WEIGHTED,
            value -> MotionBlurPort.updateSettings(settings -> settings.blurProfile = value ? BlurSettings.BlurProfile.WEIGHTED
                : BlurSettings.BlurProfile.UNIFORM), false);
        sliderGrid(List.of(new NumericSetting("Blur Strength", () -> blur.motionBlurStrength, 0, 2, .01, 1,
            value -> MotionBlurPort.updateSettings(settings -> settings.motionBlurStrength = (float) value), "")), 1, true, false);
        toggleRow("Enable OBS Spout Output", "Windows only. Enable for this game session and add a Spout2 Capture source in OBS.", () -> blur.recordingOverlayEnabled,
            value -> blur.recordingOverlayEnabled = value, false);
        sliderGrid(List.of(new NumericSetting("Recording FPS Target", () -> blur.recordingOverlayTargetFPS, 24, 240, 1, 60,
            value -> MotionBlurPort.updateSettings(settings -> settings.recordingOverlayTargetFPS = (int) value), "")), 1, true, false);
        fullButton("Save Motion Blur Settings", MotionBlurPort::save, true);
    }

    private void playerSpin() {
        toggleRow("Rotate Head", "", () -> ConfigManager.spinHeadEnabled, value -> ConfigManager.spinHeadEnabled = value);
        toggleRow("Rotate Body", "", () -> ConfigManager.spinBodyEnabled, value -> ConfigManager.spinBodyEnabled = value);
        sliderRow("Head Rotations per Second", "Negative values turn counterclockwise.",
            () -> ConfigManager.spinHeadSpeed, -10, 10, .1, 1, value -> ConfigManager.spinHeadSpeed = (float) value);
        sliderRow("Body Rotations per Second", "Negative values turn counterclockwise.",
            () -> ConfigManager.spinBodySpeed, -10, 10, .1, 1, value -> ConfigManager.spinBodySpeed = (float) value);
    }

    private void sync() {
        section("General", "Preferences and feature availability.");
        fullButton("Language: "+UiText.name(ConfigManager.uiLanguage),()->{UiLocale.cycle();rebuildWidgets();},false,"Language preference applies only to this mod.");
        fullButton("Interface",()->open(Page.THEME),false,"Theme colors and animations");
        fullButton("Module Manager",()->open(Page.MODULES),false,"Enable or disable whole features without losing their settings.");
        toggleRow("Check for Updates","Check GitHub for new releases and show a chat notification. Enabled by default.",()->ConfigManager.updateCheckEnabled,v->ConfigManager.updateCheckEnabled=v);
        section("Connections", "Choose how your cosmetics and teammates stay in sync.");
        fullButton("Mode: "+(ConfigManager.offlineMode?"Offline":"Online"),()->{
            com.customcosmetics.config.CosmeticsMode.setOffline(!ConfigManager.offlineMode);activity();rebuildWidgets();
        },false).setTooltip(net.minecraft.client.gui.components.Tooltip.create(UiText.guiComponent("Offline: local cosmetics only. No remote connections.")));
        toggleRow("Automatic Sync", "", () -> ConfigManager.syncEnabled, v -> ConfigManager.syncEnabled = v);
        toggleRow("Notifications", "Show sync results in chat.", () -> ConfigManager.syncNotifications, v -> ConfigManager.syncNotifications = v);
        refreshIntervalField = fieldRow("Refresh Interval (seconds)","Refresh Interval",
            Integer.toString(ConfigManager.getSyncRefreshIntervalSeconds()),8,"30–7200 seconds (2 hours)",100,value -> {
                try {
                    int seconds = Integer.parseInt(value.trim());
                    boolean valid = seconds >= 30 && seconds <= 7200;
                    refreshIntervalField.invalid(!valid);
                    if (valid) { ConfigManager.syncRefreshIntervalSeconds = seconds; ConfigManager.requestSave(); }
                } catch (NumberFormatException e) { refreshIntervalField.invalid(true); }
            });
        syncNowButton = fullButton("Sync Now", () -> {
            if (minecraft.player == null) { toast("No active world"); return; }
            if (PresenceSync.syncOnce()) toast("Sync requested");
            updateSyncNowButton();
        }, true);
        updateSyncNowButton();
        section("Advanced connections", "Leave these settings unchanged unless you use a custom network configuration.");
        connectionStatus();
        proxyText("Proxy Host",ConfigManager.syncProxyHost,value -> ConfigManager.syncProxyHost = value);
        var port = fieldRow("Proxy Port","Proxy Port",ConfigManager.syncProxyPort == 0 ? "" : Integer.toString(ConfigManager.syncProxyPort),5,"",100,value -> {});
        port.setResponder(value -> {
            activity();
            try { int parsed = value.isBlank() ? 0 : Integer.parseInt(value); boolean valid = parsed >= 0 && parsed <= 65535;
                port.invalid(!valid); if (valid) { ConfigManager.syncProxyPort = parsed; proxyChanged(); }
            } catch (NumberFormatException error) { port.invalid(true); }
        });
        var auth = proxyText("Proxy Auth",ConfigManager.syncProxyAuth,value -> ConfigManager.syncProxyAuth = value);
        auth.secret(true);
        toggleRow("Fallback Direct","Retry without the proxy if it fails.",() -> ConfigManager.syncProxyFallbackDirect,
            value -> { ConfigManager.syncProxyFallbackDirect = value; proxyChanged(); });
        indexOption("Proxy Source", "Advanced connection proxy source none manual auto", rowY);
        add(new PinkUi.Action(contentX,rowY,contentWidth,28,"Proxy Source: " + ConfigManager.syncProxySource,false,() -> {
            var sources = List.of("none","manual","auto");
            ConfigManager.syncProxySource = sources.get((sources.indexOf(ConfigManager.syncProxySource) + 1) % sources.size());
            proxyChanged(); rebuildWidgets();
        })); rowY += 36;
        var p2pPort=fieldRow("P2P UDP Port","P2P UDP Port",ConfigManager.getSyncP2pPort() == 0 ? "" : Integer.toString(ConfigManager.getSyncP2pPort()),5,"Leave blank to choose an available port automatically.",100,value->{});
        p2pPort.setResponder(value->{
            activity();
            try{int parsed=value.isBlank()?0:Integer.parseInt(value);boolean valid=parsed>=0&&parsed<=65535;
                p2pPort.invalid(!valid);if(valid){ConfigManager.syncP2pPort=parsed;changed();}
            }catch(NumberFormatException error){p2pPort.invalid(true);}
        });
    }

    private PinkUi.Action fullButton(String title,Runnable action){return fullButton(title,action,false);}
    private void purseDisplay() {
        section("Display", "");
        toggleRow("Override Purse Display", "Adjust the displayed purse as your actual balance changes.",
            () -> ConfigManager.purseDisplayEnabled, value -> ConfigManager.purseDisplayEnabled = value);
        compactColumns = 0;
        var field = fieldRow("Coin Offset", "Coin Offset", ConfigManager.purseDisplayOffset,
            PurseDisplay.MAX_OFFSET_LENGTH, "Enter a signed amount, such as +100,000 or -250.50.", 180, value -> {});
        field.setResponder(value -> {
            var offset = PurseDisplay.parseOffset(value);
            field.invalid(offset == null);
            if (offset != null) {
                ConfigManager.purseDisplayOffset = value.strip();
                changed();
            }
        });
    }

    private void skyBlockLevel() {
        int width = (contentWidth - 4) / 2;
        add(new PinkUi.Action(contentX, rowY, width, 25, "Settings", false,
            () -> openLevelColorTab(false)).leftAligned().selected(() -> !showLevelColorPresets));
        add(new PinkUi.Action(contentX + width + 4, rowY, contentWidth - width - 4, 25, "Presets", false,
            () -> openLevelColorTab(true)).leftAligned().selected(() -> showLevelColorPresets));
        rowY += 34;
        if (showLevelColorPresets) {
            levelColorPresets();
            return;
        }
        toggleRow("Override SkyBlock Level", "Online mode shares the display with other CustomSkyBlock players.",
            () -> ConfigManager.skyBlockLevelEnabled, value -> ConfigManager.skyBlockLevelEnabled = value);
        compactColumns = 0;
        int configuredLevel = ConfigManager.skyBlockLevelValue;
        var field = fieldRow("Displayed Level", "Displayed Level",
            configuredLevel == SkyBlockLevel.KEEP_LEVEL ? "" : Integer.toString(configuredLevel),
            SkyBlockLevel.MAX_DIGITS, "Leave blank to keep the original level.", 110, value -> {});
        field.setHint(UiText.component("Original level"));
        field.setResponder(value -> {
            boolean valid = value.matches("[0-9]{0,5}");
            field.invalid(!valid);
            if (valid) {
                ConfigManager.skyBlockLevelValue = value.isEmpty() ? SkyBlockLevel.KEEP_LEVEL : Integer.parseInt(value);
                changed();
            }
        });
        compactColumns = 0;
        var modes = new ArrayList<>(List.of("auto", "custom", "digits"));
        var labels = new ArrayList<>(List.of("Automatic Level Color", "Custom Color", "Per-Digit Colors"));
        for (int i = 0; i < SkyBlockLevel.TIERS.size(); i++) {
            var tier = SkyBlockLevel.TIERS.get(i);
            String identifier = tier.name().toLowerCase(Locale.ROOT);
            modes.add(identifier);
            int start = i * 40;
            String colorName = Arrays.stream(identifier.split("_")).map(CosmeticsScreen::capitalize)
                .collect(java.util.stream.Collectors.joining(" "));
            labels.add((i + 1 == SkyBlockLevel.TIERS.size() ? start + "+" : start + "–" + (start + 39))
                + " · " + UiText.tr(colorName));
        }
        dropdown("Level Colors", modes, labels, () -> ConfigManager.skyBlockLevelColorMode,
            value -> ConfigManager.skyBlockLevelColorMode = value);
        int y = row(28);
        String title = UiText.tr("Preview");
        int previewX = contentX + 17 + font.width(title);
        art.add(bounded(y, y + 28, g -> {
            g.text(font, title, contentX + 6, y + 9, TEXT, false);
            var preview = SkyBlockLevelAppearance.preview(SkyBlockLevel.configured());
            rounded(g, previewX, y + 3, font.width(preview) + 12, 20, 5, 0xFF181B22);
            g.text(font, preview, previewX + 6, y + 9, TEXT, false);
        }));
        if ("custom".equals(ConfigManager.skyBlockLevelColorMode)) {
            levelColorPicker(ConfigManager.skyBlockLevelColor, color -> ConfigManager.skyBlockLevelColor = color);
        } else if ("digits".equals(ConfigManager.skyBlockLevelColorMode)) {
            var positions = List.of("1", "2", "3", "4", "5");
            dropdown("Digit Position", positions, positions, () -> Integer.toString(editingLevelDigit + 1),
                value -> editingLevelDigit = Integer.parseInt(value) - 1);
            var colors = ConfigManager.skyBlockLevelDigitColors;
            int color = editingLevelDigit < colors.size() ? colors.get(editingLevelDigit) : -1;
            levelColorPicker(color < 0 ? SkyBlockLevel.tierColor(SkyBlockLevel.configured().previewValue()) : color, this::setLevelDigitColor);
            fullButton("Reset Digit to Automatic", () -> { setLevelDigitColor(-1); changed(); rebuildWidgets(); }, false);
        }
    }

    private void openLevelColorTab(boolean presets) {
        if (showLevelColorPresets == presets) return;
        showLevelColorPresets = presets;
        scroll = 0;
        activity();
        setFocused(null);
        rebuildWidgets();
    }

    private void levelColorPresets() {
        int y = row(33);
        int saveWidth = Math.min(contentWidth / 2, font.width(UiText.tr("Save / Update")) + 18);
        var field = add(new PinkUi.Field(font, contentX + 2, y, contentWidth - saveWidth - 8, "Preset Name", 24));
        field.setMaxLength(NicknamePresetStore.MAX_NAME_LENGTH);
        field.setHint(UiText.component("Preset Name"));
        field.setValue(levelColorPresetName);
        field.setResponder(value -> { levelColorPresetName = value; activity(); });
        add(new PinkUi.Action(contentX + contentWidth - saveWidth, y, saveWidth, 24, "Save / Update", true, () -> {
            try {
                SkyBlockLevelColors.savePreset(levelColorPresetName);
                changed();
                toast("Preset saved.");
                rebuildWidgets();
            } catch (IllegalArgumentException error) { toast(error.getMessage()); }
        }));

        var presets = ConfigManager.skyBlockLevelColorPresets;
        if (presets.isEmpty()) {
            label("No saved presets", contentX + 12, rowY, MUTED, contentWidth - 24);
            rowY += 25;
        }
        for (var entry : presets.entrySet()) {
            String name = entry.getKey();
            var colors = entry.getValue();
            var preview = SkyBlockLevelAppearance.preview(colors.preview(SkyBlockLevel.configured().previewValue()));
            int top = card(68), width = (contentWidth - 30) / 2;
            int previewWidth = font.width(preview) + 12;
            int previewX = contentX + contentWidth - previewWidth - 12;
            rawLabel(name, contentX + 12, top + 11, TEXT, previewX - contentX - 20);
            art.add(bounded(top, top + 30, g -> {
                rounded(g, previewX, top + 5, previewWidth, 20, 5, 0xFF181B22);
                g.text(font, preview, previewX + 6, top + 11, TEXT, false);
            }));
            add(new PinkUi.Action(contentX + 12, top + 33, width, 25, "Apply: " + name, false, () -> {
                colors.apply();
                levelColorPresetName = name;
                changed();
                toast("Preset applied.");
                rebuildWidgets();
            }));
            add(new PinkUi.Action(contentX + 18 + width, top + 33, width, 25, "Delete: " + name, false, () -> {
                SkyBlockLevelColors.removePreset(name);
                changed();
                toast("Preset deleted.");
                rebuildWidgets();
            }));
        }
    }

    private void setLevelDigitColor(int color) {
        var values = new ArrayList<>(ConfigManager.skyBlockLevelDigitColors);
        while (values.size() <= editingLevelDigit) values.add(-1);
        values.set(editingLevelDigit, color);
        ConfigManager.skyBlockLevelDigitColors = List.copyOf(values);
    }

    private void levelColorPicker(int color, java.util.function.IntConsumer save) {
        var field = fieldRow("Level Color", "Level Color", hex(color), 7, "#RRGGBB", 115, value -> {});
        int y = row(83);
        var palette = add(new PinkUi.ColorPicker(contentX + 6, y + 4, Math.min(300, contentWidth - 12), 74, color,
            value -> field.setValue(hex(value))));
        field.setResponder(value -> {
            boolean valid = value.matches("#?[0-9a-fA-F]{6}");
            field.invalid(!valid);
            if (!valid) return;
            int rgb = Integer.parseInt(value.replace("#", ""), 16);
            palette.setColor(rgb);
            save.accept(rgb);
            changed();
        });
    }

    private void nickHider() {
        if (!pinnedNickname) tabs();
        toggleRow("Hide Server Player Names", "Give other players numbered aliases on this client.",
            () -> ConfigManager.nickHiderPlayers, value -> {
                ConfigManager.nickHiderPlayers = value;
                NickHider.changed(minecraft);
            });
        toggleRow("Hide My Name", "Use your local alias in place of your Nick Changer name.",
            () -> ConfigManager.nickHiderSelf, value -> {
                ConfigManager.nickHiderSelf = value;
                NickHider.changed(minecraft);
            });
        fieldRow("My Alias", "My Alias", ConfigManager.nickHiderSelfAlias, NickHider.SELF_ALIAS_INPUT_LIMIT,
            "Supports &0–&f and &#RRGGBB. Leave blank to use the automatic alias.", 160, value -> {
            String alias = NickHider.selfAlias(value);
            if (alias.equals(ConfigManager.nickHiderSelfAlias)) return;
            ConfigManager.nickHiderSelfAlias = alias;
            NickHider.changed(minecraft);
            changed();
        });
        toggleRow("Use Dungeon Classes", "Show teammates as Archer, Mage, Berserk, Healer or Tank inside the Catacombs.",
            () -> ConfigManager.nickHiderDungeon, value -> {
                ConfigManager.nickHiderDungeon = value;
                NickHider.changed(minecraft);
            });
        fieldRow("Alias Prefix", "Alias Prefix", ConfigManager.nickHiderPrefix, NickHider.PREFIX_LIMIT * 2,
            "For example, Player becomes Player-1.", 160, value -> {
                String prefix = NickHider.prefix(value);
                if (prefix.equals(ConfigManager.nickHiderPrefix)) return;
                ConfigManager.nickHiderPrefix = prefix;
                NickHider.changed(minecraft);
                changed();
            });
        if (!com.customcosmetics.config.FeatureModules.enabled(com.customcosmetics.config.FeatureModules.Feature.SKINS)) {
            fullButton("Enable skin replacements in Module Manager", () -> open(Page.MODULES));
            return;
        }
        toggleRow("Hide My Skin", "Replace your skin on this client.",
            () -> ConfigManager.nickHiderSelfSkin, value -> ConfigManager.nickHiderSelfSkin = value);
        dropdown("Mask Skin", List.of("auto", "steve", "alex", "custom"),
            () -> ConfigManager.nickHiderSelfSkinMode, com.customcosmetics.features.skins.LocalSkins::selectSelfMask);
        fullButton("Import Mask Skin", () -> ClientUiAccess.setScreen(minecraft, new SkinImportScreen(this, SkinImportScreen.Target.SELF_MASK)), false);
        if ("custom".equals(ConfigManager.nickHiderSelfSkinMode)) {
            toggleRow("Slim Mask Skin", "", () -> ConfigManager.nickHiderSelfSkinSlim, value -> ConfigManager.nickHiderSelfSkinSlim = value);
            var notice = com.customcosmetics.features.skins.LocalSkins.selfMaskNotice();
            if (!notice.isEmpty()) paragraph(notice, MUTED);
        }
        section("Other Players", "");
        otherSkinControls();
    }

    private void skins() {
        paragraph("Inspired by CustomSkinLoader. Shared skins are visible to peers only after a successful P2P connection. You are responsible for any consequences of using this feature; the mod developers accept no liability.", MUTED);
        section("My Skin", "");
        boolean hasLocal = com.customcosmetics.features.skins.LocalSkins.hasLocal();
        if (minecraft.player != null && hasLocal) {
            int height = panelHeight < 300 ? 76 : 142;
            int y = card(height), half = contentWidth / 2;
            art.add(g -> {
                CapePreview.drawAccessories(g, contentX, y + 4, half, height - 8, true, WardrobeCamera.DEFAULT);
                CapePreview.drawAccessories(g, contentX + half, y + 4, half, height - 8, false, WardrobeCamera.DEFAULT);
            });
        }
        toggleRow("Show My Local Skin", "Your local import works without a server connection.",
            () -> ConfigManager.localSkinEnabled, v -> ConfigManager.localSkinEnabled = v);
        toggleRow("Share Skin via P2P", "Skin sharing only supports P2P. Turning this option off stops sharing.",
            () -> ConfigManager.skinP2pSharing, v -> ConfigManager.skinP2pSharing = v);
        toggleRow("Receive P2P Skins", "Restore the original skin when the direct connection ends.",
            () -> ConfigManager.skinP2pReceiving, v -> ConfigManager.skinP2pReceiving = v);
        compactColumns = 0;
        dropdown("Skin Model", List.of("wide", "slim"), List.of("Wide (Steve)", "Slim (Alex)"),
            () -> ConfigManager.localSkinSlim ? "slim" : "wide", value -> com.customcosmetics.features.skins.LocalSkins.slim("slim".equals(value)));
        compactColumns = 0;
        textAction("Import Local Skin", "PNG up to 10 MiB.", () -> ClientUiAccess.setScreen(minecraft, new SkinImportScreen(this)));
        if (hasLocal) {
            textAction("Remove Local Skin", "", () -> {
                try {
                    com.customcosmetics.features.skins.LocalSkins.clear();
                    rebuildWidgets();
                } catch (java.io.IOException error) {
                    com.customcosmetics.features.cape.CapeCosmetics.notice(error.getMessage());
                }
            });
        }
        textAction("Blocked Skins", "", () -> open(Page.BLOCKED_SKINS));
        label("Established P2P peers: " + com.customcosmetics.features.skins.LocalSkins.directCount(),
            contentX + 6, row(15), MUTED, contentWidth - 12);
        section("Other Players", "");
        otherSkinControls();
    }

    private void otherSkinControls() {
        dropdown("Other Players", List.of("original", "steve", "alex", "custom"),
            () -> ConfigManager.otherPlayerSkinMode, com.customcosmetics.features.skins.LocalSkins::otherMode)
            .setTooltip(net.minecraft.client.gui.components.Tooltip.create(UiText.guiComponent("Global replacements are local-only.")));
        if ("custom".equals(ConfigManager.otherPlayerSkinMode)) {
            compactColumns = 0;
            toggleRow("Slim Global Skin", "", () -> ConfigManager.otherPlayerSkinSlim, v -> ConfigManager.otherPlayerSkinSlim = v);
        }
        compactColumns = 0;
        textAction("Import Global Skin", "", () -> ClientUiAccess.setScreen(minecraft, new SkinImportScreen(this, SkinImportScreen.Target.GLOBAL)));
        var otherNotice = com.customcosmetics.features.skins.LocalSkins.otherNotice();
        if (!otherNotice.isEmpty()) {
            label(otherNotice, contentX, rowY, MUTED, contentWidth);
            rowY += 18;
        }
    }

    private void mapEditor(){
        section("Editing", "");
        toggleRow("Freecam","WASD / Jump / Sneak: fly. Sprint: faster. Bind a key in Map Editor.",com.customcosmetics.features.map.Freecam::active,v->com.customcosmetics.features.map.MapCommands.run(()->com.customcosmetics.features.map.Freecam.setEnabled(v)));
        toggleRow("Map Editor","Local edits. Other players keep the original map.",()->com.customcosmetics.features.map.MapEditor.enabled,v->{com.customcosmetics.features.map.MapEditor.enabled=v;com.customcosmetics.features.map.MapEditor.refresh();});
        toggleRow("Dungeon Only","Edit only inside the Catacombs, Kuudra or local single-player worlds.",()->com.customcosmetics.features.map.MapEditor.dungeonOnly,v->{com.customcosmetics.features.map.MapEditor.dungeonOnly=v;com.customcosmetics.features.map.MapEditor.refresh();});
        toggleRow("Force Dungeon","Assume you are in a dungeon. Singleplayer without a floor uses the shared F7/M7 Boss layout; multiplayer still detects rooms from blocks.",()->com.customcosmetics.features.map.MapEditor.forceDungeon,com.customcosmetics.features.map.MapEditor::forceDungeon);
        toggleRow("Force Kuudra","Edit a local Kuudra map or override detection. Uses a separate Kuudra layout at the original world coordinates.",()->com.customcosmetics.features.map.MapEditor.forceKuudra,com.customcosmetics.features.map.MapEditor::forceKuudra);
        toggleRow("Edit Mode","Right: place. Left: hide/delete. Middle: pick. Changes save by room automatically.",()->com.customcosmetics.features.map.MapEditor.editing,v->{com.customcosmetics.features.map.MapEditor.editing=v;if(v)com.customcosmetics.features.map.MapEditor.enabled=true;com.customcosmetics.features.map.MapEditor.refresh();});
        toggleRow("Editor HUD","Room, selected block and controls while editing.",()->com.customcosmetics.features.map.MapEditor.showHud,v->{com.customcosmetics.features.map.MapEditor.showHud=v;com.customcosmetics.features.map.MapEditor.save();});
        toggleRow("Automatically Restore Rooms","Automatically applies saved rooms and aligns them from blocks.",()->com.customcosmetics.features.map.MapEditor.autoRooms,v->{com.customcosmetics.features.map.MapEditor.autoRooms=v;com.customcosmetics.features.map.MapEditor.save();});
        section("Controls", "");
        sliderGrid(List.of(new NumericSetting("Freecam Speed (blocks/s)",()->com.customcosmetics.features.map.Freecam.speed,1,40,1,12,v->{com.customcosmetics.features.map.Freecam.speed=v;com.customcosmetics.features.map.MapEditor.save();})));
        fieldRow("Block Material","Block Material",com.customcosmetics.features.map.MapEditor.material,128,"Example: minecraft:gold_block. Air hides a real block visually in Legit mode.",220,v->{if(com.customcosmetics.features.map.MapEditor.state(v)!=null)com.customcosmetics.features.map.MapEditor.material=v;});
        compactColumns = 0;
        textAction("Keybind", "", () -> openKeybinds("Map Editor",
            "key.customcosmetics.freecam", "key.customcosmetics.map_edit", "key.customcosmetics.map_blocks"));
        textAction("Import FME Config", "", () -> ClientUiAccess.setScreen(minecraft, new FmeImportScreen(this)));
        textAction("Choose Block / Favorites", "", com.customcosmetics.features.map.MapEditorUi::open);
        textAction("Replace Materials", "", () -> ClientUiAccess.setScreen(minecraft, new MapReplaceScreen(this)));
        section("Room layout", "");
        label(UiText.tr("Room: ")+UiText.tr(com.customcosmetics.features.map.MapEditor.roomLabel()),contentX,rowY+5,MUTED,contentWidth);rowY+=24;
        label("Room library: "+com.customcosmetics.features.map.MapEditor.ROOMS.count()+" saved layouts",contentX,rowY+5,MUTED,contentWidth);rowY+=24;
        fullButton("Reset This Room",()->com.customcosmetics.features.map.MapCommands.run(com.customcosmetics.features.map.MapEditor::clearRoomInteractive));
        fullButton("Undo",()->com.customcosmetics.features.map.MapEditor.undoInteractive());
        fullButton("Clear Current Edits",()->com.customcosmetics.features.map.MapEditor.clearInteractive());
        textAction("Preset Manager", "", () -> ClientUiAccess.setScreen(minecraft, new MapPresetScreen(this)));
        label("Region: /csb map pos1, pos2, fill",contentX,rowY+5,MUTED,contentWidth);rowY+=24;
    }

    private void connectionStatus(){
        updateConnectionStatus();
        int y=card(108);
        art.add(g->{
            if (y - scroll >= viewBottom || y + 108 - scroll <= viewTop) return;
            uiText(g,font,connectionRosterTitle,contentX+12,y+12,PINK,contentWidth-24);
            uiText(g,font,connectionRosterSource,contentX+12,y+28,MUTED,contentWidth-24);
            for(int i=0;i<connectionLines.size();i++)text(g,font,connectionLines.get(i),contentX+12,y+48+i*12,MUTED,contentWidth-24);
        });
    }
    private void updateConnectionStatus() {
        var roster = com.customcosmetics.features.party.PartyFeatures.roster();
        connectionRosterTitle = roster.title(); connectionRosterSource = roster.sourceLabel();
        String status = com.customcosmetics.sync.RealtimeSync.connectionStatus();
        if (status.startsWith("Connected") && (com.customcosmetics.features.party.PartyFeatures.sharingPositions()
                || com.customcosmetics.features.party.PositionSharing.enabled())) {
            int received = com.customcosmetics.sync.PartySync.teammates().size();
            status += com.customcosmetics.features.animations.PresenceWorld.hasHypixelLocation(minecraft)
                ? "\nPositions received: " + received : "\nPositions: Waiting for Hypixel instance";
        }
        if (!status.equals(connectionSummary)) { connectionSummary = status; connectionLines = status.lines().toList(); }
    }

    private PinkUi.Field proxyText(String title,String value,Consumer<String> setter) {
        return fieldRow(title,title,value,256,"",220,text -> { setter.accept(text.strip()); proxyChanged(); });
    }
    private void proxyChanged() { changed(); com.customcosmetics.sync.PresenceProxyResolver.resetSession(); }
    private record NumericSetting(String title,DoubleSupplier getter,double min,double max,double step,double defaultValue,DoubleConsumer setter,String description) {
        NumericSetting(String title,DoubleSupplier getter,double min,double max,double step,double defaultValue,DoubleConsumer setter){this(title,getter,min,max,step,defaultValue,setter,"");}
    }
    private void sliderGrid(List<NumericSetting> settings){
        sliderGrid(settings, contentWidth>=520?3:contentWidth>=300?2:1, false, true);
    }
    private void sliderGrid(List<NumericSetting> settings, int columns, boolean stackedLabel, boolean persist) {
        int cellWidth=(contentWidth-(columns-1)*10)/columns;
        for(int i=0;i<settings.size();i++){
            var setting = settings.get(i);
            int x = contentX + (i % columns) * (cellWidth + 10);
            if (stackedLabel) label(setting.title(), x, rowY, TEXT, cellWidth);
            sliderCell(setting, x, rowY + (stackedLabel ? 13 : 0), cellWidth, stackedLabel, persist);
            if(i%columns==columns-1||i==settings.size()-1)rowY+=stackedLabel ? 43 : 35;
        }
    }
    private void sliderCell(NumericSetting setting,int x,int y,int width) {
        sliderCell(setting, x, y, width, false, true);
    }
    private void sliderCell(NumericSetting setting,int x,int y,int width,boolean stackedLabel,boolean persist) {
        indexOption(setting.title(),setting.description(),y);
        PinkUi.Field[] number=new PinkUi.Field[1];
        String numberFormat = setting.step() == 1 ? "%.0f" : "%.2f";
        Runnable onChange = persist ? this::changed : this::activity;
        number[0]=add(new PinkUi.Field(font,x+width-70,y,48,setting.title()+" value",22));number[0].setMaxLength(7);number[0].setValue(String.format(Locale.ROOT,numberFormat,setting.getter().getAsDouble()));
        add(new PinkUi.Reset(x + width - PinkUi.Reset.SIZE, y + 2, () -> {
            setting.setter().accept(setting.defaultValue());
            onChange.run();
            rebuildWidgets();
        }));
        var slider=add(new PinkUi.Slider(x,y+1,width,setting.title(),setting.getter().getAsDouble(),setting.min(),setting.max(),setting.step(),value->{setting.setter().accept(value);onChange.run();if(!number[0].isFocused())number[0].setValue(String.format(Locale.ROOT,numberFormat,value));}).labelSpace(stackedLabel ? width : 76));
        number[0].setResponder(value->{activity();if(!number[0].isFocused())return;try{double parsed=Double.parseDouble(value);boolean valid=Double.isFinite(parsed)&&parsed>=setting.min()&&parsed<=setting.max();number[0].invalid(!valid);if(valid)slider.setActual(parsed);}catch(NumberFormatException error){number[0].invalid(true);}});
        slider.setTooltip(net.minecraft.client.gui.components.Tooltip.create(UiText.guiComponent(setting.description().isEmpty()?setting.title():setting.description())));
        if (stackedLabel && !setting.description().isEmpty()) number[0].setTooltip(net.minecraft.client.gui.components.Tooltip.create(UiText.guiComponent(setting.description())));
    }

    private void updateSyncNowButton() {
        if (syncNowButton == null) return;
        int remaining = PresenceSync.manualSyncCooldownSeconds();
        syncNowButton.active = !ConfigManager.offlineMode && remaining == 0;
        String label = remaining > 0 ? "Sync Now (" + remaining + "s)" : "Sync Now";
        if (!label.equals(syncNowButton.getMessage().getString())) syncNowButton.setMessage(Component.literal(label));
    }

    private void previewCard() {
        int y = card(58);
        label("Preview", contentX + 12, y + 12, PINK, contentWidth - 24);
        art.add(g -> {
            var gameFont=previewFont();
            String playerName = minecraft.player == null ? "YourName" : minecraft.player.getName().getString();
            Component name = NickRenderUtils.previewNickname(playerName);
            float scale = Math.min(1.55f, (contentWidth - 32) / (float) Math.max(1, gameFont.width(name)));
            g.pose().pushMatrix();
            g.pose().translate(contentX + 16, y + 35);
            g.pose().scale(scale, scale);
            g.text(gameFont, name, 0, 0, TEXT, false);
            g.pose().popMatrix();
        });
    }

    private int previewPanel(int height) {
        int y = row(height);
        art.add(bounded(y, y + height, g -> rounded(g, contentX, y, contentWidth, height, 7, ClickGuiChrome.previewTint())));
        return y;
    }

    private int card(int height) {
        int y = rowY;
        art.add(bounded(y,y+height,g -> outline(g, contentX, y, contentWidth, height, 4, BORDER, CARD)));
        rowY += height + 8;
        return y;
    }
    private Consumer<GuiGraphicsExtractor> bounded(int top,int bottom,Consumer<GuiGraphicsExtractor> draw){return g->{if(drawingPinned||bottom>viewTop+scroll&&top<viewBottom+scroll)draw.accept(g);};}
    private int row(int height) {
        int y = rowY;
        rowY += height + 4;
        return y;
    }
    private void label(String label,int x,int y,int color,int width){rawLabel(UiText.tr(label),x,y,color,width);}
    private void rawLabel(String label, int x, int y, int color, int width) {
        if (width <= 0) return;
        String fitted = font.width(label) <= width ? label
            : font.plainSubstrByWidth(label, Math.max(0, width - font.width("…"))) + "…";
        art.add(bounded(y,y+11,g -> g.text(font, fitted, x, y, color, false)));
    }
    private PinkUi.Toggle toggleRow(String title,String description,BooleanSupplier getter,Consumer<Boolean> setter){
        return toggleRow(title, description, getter, setter, true);
    }

    private PinkUi.Toggle toggleRow(String title,String description,BooleanSupplier getter,Consumer<Boolean> setter,boolean persist){
        var cell = formCell(title, 55);
        return toggleCell(title, description, getter, setter, persist, cell.x(), cell.y() + 4, cell.width());
    }

    private PinkUi.Toggle toggleCell(String title,String description,BooleanSupplier getter,Consumer<Boolean> setter,
                                     boolean persist,int x,int y,int w) {
        indexOption(title,description,y);label(title,x+6,y+8,TEXT,w-54);
        var toggle=add(new PinkUi.Toggle(x+6,y+4,title,getter,()->{setter.accept(!getter.getAsBoolean());if(persist)changed();else activity();}).rowWidth(w-12));
        toggle.setTooltip(net.minecraft.client.gui.components.Tooltip.create(UiText.guiComponent(description.isEmpty()?title:description)));
        return toggle;
    }

    private void sliderRow(String title, String description, DoubleSupplier getter, double min, double max, double step, double defaultValue, DoubleConsumer setter) {
        sliderGrid(List.of(new NumericSetting(title,getter,min,max,step,defaultValue,setter,description)));
    }

    private PinkUi.Field fieldRow(String title, String name, String value, int maximum, String hint,
                                  int preferredWidth, Consumer<String> setter) {
        return fieldRow(title, name, value, maximum, hint, preferredWidth, setter, null);
    }

    private PinkUi.Field fieldRow(String title, String name, String value, int maximum, String hint,
                                  int preferredWidth, Consumer<String> setter, FormCell position) {
        int fieldWidth = Math.min(preferredWidth, Math.max(72, contentWidth / 3));
        int required = font.width(UiText.tr(title)) + fieldWidth + 26;
        boolean inline = required <= contentWidth;
        PinkUi.Field field;
        if (inline) {
            var cell = position == null ? formCell(title, fieldWidth + 26) : position;
            indexOption(title, name + " " + hint, cell.y());
            label(title, cell.x() + 6, cell.y() + 12, TEXT, cell.width() - fieldWidth - 24);
            field = input(cell.right() - fieldWidth - 6, cell.y() + 5, fieldWidth, name, value, maximum, setter, 26);
        } else {
            int y = row(48);
            indexOption(title, name + " " + hint, y);
            label(title, contentX + 6, y + 3, TEXT, contentWidth - 12);
            field = input(contentX + 6, y + 19, contentWidth - 12, name, value, maximum, setter, 26);
        }
        if (!hint.isEmpty()) field.setTooltip(net.minecraft.client.gui.components.Tooltip.create(UiText.guiComponent(hint)));
        return field;
    }
    private PinkUi.Field input(int x, int y, int width, String name, String value, int maximum, Consumer<String> setter) {
        return input(x, y, width, name, value, maximum, setter, 22);
    }

    private PinkUi.Field input(int x, int y, int width, String name, String value, int maximum,
                               Consumer<String> setter, int height) {
        PinkUi.Field field = new PinkUi.Field(font, x, y, width, name, height);
        field.setMaxLength(maximum); field.setValue(value); field.setResponder(text -> { activity(); setter.accept(text); });
        return add(field);
    }
    private OptionDropdown dropdown(String title,List<String> values,java.util.function.Supplier<String> value,Consumer<String> setter){return dropdown(title,values,values.stream().map(CosmeticsScreen::capitalize).toList(),value,setter);}
    private OptionDropdown dropdown(String title,List<String> values,List<String> labels,java.util.function.Supplier<String> value,Consumer<String> setter){
        return dropdown(title, values, labels, value, setter, null);
    }
    private OptionDropdown dropdown(String title, List<String> values, List<String> labels, java.util.function.Supplier<String> value,
                                    Consumer<String> setter, FormCell position) {
        var options = new ArrayList<OptionDropdown.Option>(values.size());
        for (int i = 0; i < values.size(); i++) {
            options.add(new OptionDropdown.Option(values.get(i), labels.get(i)));
        }
        return dropdown(title, options, value, setter, position);
    }

    private OptionDropdown dropdown(String title, List<OptionDropdown.Option> options, java.util.function.Supplier<String> value,
                                    Consumer<String> setter, FormCell position) {
        int optionWidth = 0;
        for (var option : options) {
            optionWidth = Math.max(optionWidth, font.width(UiText.tr(option.label())));
        }
        var cell = position == null ? formCell(title, optionWidth + 42) : position;
        indexOption(title, "", cell.y());
        int width = Math.min(cell.width(), Math.max(126, font.width(UiText.tr(title)) + optionWidth + 42));
        var widget = add(new OptionDropdown(cell.x(), cell.y() + 2, width, BUTTON_HEIGHT, title, options, value,
            selected -> { setter.accept(selected); changed(); rebuildWidgets(); }));
        widget.leftAligned().filled();
        choiceMenus.add(widget);
        return widget;
    }
    private PinkUi.Action fullButton(String text, Runnable callback, boolean primary) {
        return fullButton(text,callback,primary,"");
    }
    private PinkUi.Action fullButton(String text,Runnable callback,boolean primary,String description){
        var cell = formCell(text, 34);
        return actionButton(text, callback, primary, description, cell.x(), cell.y(), Math.min(cell.width(), actionWidth(text)));
    }

    private void openKeybinds(String title, String... names) {
        ClientUiAccess.setScreen(minecraft, new CsbKeybindScreen(this, title, names));
    }

    private void textAction(String title, String description, Runnable callback) {
        var cell = formCell(title, 22);
        indexOption(title, description, cell.y());
        int width = Math.min(cell.width(), font.width(UiText.tr(title)) + 22);
        var action = add(new PinkUi.Action(cell.x(), cell.y() + 4, width, 24, title, false, callback).leftAligned().textLink());
        if (!description.isEmpty()) action.setTooltip(net.minecraft.client.gui.components.Tooltip.create(UiText.guiComponent(description)));
    }

    private int actionWidth(String text) {
        return Math.max(102, font.width(UiText.tr(text)) + 34);
    }

    private PinkUi.Action actionButton(String text, Runnable callback, boolean primary, String description, int x, int y, int width) {
        indexOption(text, description, y);
        PinkUi.Action button = add(new PinkUi.Action(x, y + 2, width, BUTTON_HEIGHT, text, primary, callback)
            .leftAligned().filled());
        button.setTooltip(net.minecraft.client.gui.components.Tooltip.create(UiText.guiComponent(description.isEmpty() ? text : description)));
        return button;
    }

    private FormCell formCell(String title, int padding) {
        int required = font.width(UiText.tr(title)) + padding;
        boolean canJoin = rowY == compactRowBottom && compactColumn < compactColumns
            && formWidth(compactColumns) >= required;
        if (!canJoin) {
            compactColumns = contentWidth >= 608 && formWidth(3) >= required ? 3
                : contentWidth >= 340 && formWidth(2) >= required ? 2 : 1;
            compactColumn = 0;
            rowY += FORM_ROW_HEIGHT;
            compactRowBottom = rowY;
        }
        int width = formWidth(compactColumns);
        int x = contentX + compactColumn++ * (width + FORM_GAP);
        return new FormCell(x, compactRowBottom - FORM_ROW_HEIGHT, width);
    }

    private int formWidth(int columns) {
        return (contentWidth - (columns - 1) * FORM_GAP) / columns;
    }

    private <T extends AbstractWidget> T add(T widget) { controls.add(new Placement(widget, widget.getY())); return addWidget(widget); }
    void openCheating(String module) {
        requestedCheatingModule = module;
        consentDeadline = 0;
        open(Page.CHEATING);
    }

    private void releaseCheatingPane() {
        if (cheatingPane != null) cheatingPane.removed();
        cheatingPane = null;
        paneFocused = false;
    }

    private void buildCheatingPage() {
        if (!ClientEdition.hasCheating()) return;
        if (ConfigManager.gameplayPanelConfirmed) {
            searchField.visible = false;
            if (cheatingPane == null) {
                cheatingPane = CheatingScreen.embedded(this, requestedCheatingModule);
                requestedCheatingModule = null;
                cheatingPane.added();
            }
            cheatingPane.init(width, height);
            return;
        }
        releaseCheatingPane();
        section("Before you enable Cheating", "");
        paragraph("Using these features may get your account banned. The mod developers accept no responsibility for the consequences.", TEXT);
        if (consentDeadline == 0) consentDeadline = System.nanoTime() + 3_000_000_000L;
        acceptCheating = fullButton("I understand", () -> {
            if (System.nanoTime() - consentDeadline < 0) return;
            ConfigManager.gameplayPanelConfirmed = true;
            ConfigManager.saveConfig();
            if (pendingHudAddon != null) {
                ClientUiAccess.setScreen(minecraft, pendingHudAddon.get());
                return;
            }
            rebuildWidgets();
        }, true);
        acceptCheating.active = false;
        updateConsentButton();
        textAction("Cancel", "", () -> {
            if (fromHudEditor()) onClose();
            else open(Page.MAIN);
        });
    }

    private void updateConsentButton() {
        if (acceptCheating == null || acceptCheating.active) return;
        long seconds = Math.max(0, (consentDeadline - System.nanoTime() + 999_999_999L) / 1_000_000_000L);
        acceptCheating.active = seconds == 0;
        String label = seconds == 0 ? "I understand" : "I understand (" + seconds + ")";
        if (!acceptCheating.getMessage().getString().equals(label)) acceptCheating.setMessage(Component.literal(label));
    }

    private void open(Page page) {
        pendingHudAddon = null;
        releaseCheatingPane();
        editingPins = false;
        pinCatalog = List.of();
        rememberPage(page);
        if (page == Page.ACCESSORIES) {
            activity();
            ClientUiAccess.setScreen(minecraft, new WardrobeScreen(this));
            return;
        }
        flushFontStyle();
        this.page = page;
        var section = sectionFor(page);
        if (splitNavigation() || section != null || page == Page.MAIN) {
            selectSection(section, ConfigManager.uiAnimationsEnabled);
        }
        pageFade.snap(0);
        searchQuery = "";
        scroll = 0;
        activity();
        setFocused(null);
        rebuildWidgets();
    }
    private void selectEndpoint(int index) { selectedEndpoint = index; rebuildWidgets(); }
    private int color(int endpoint) {
        if (editingShimmerColors) return endpoint == 0 ? ConfigManager.nickTweaksShimmerColor : ConfigManager.nickTweaksShimmerHighlightColor;
        return endpoint == 0 ? ConfigManager.nickTweaksGradientStartColor : ConfigManager.nickTweaksGradientEndColor;
    }
    private void color(int endpoint, int color) {
        if (editingShimmerColors) {
            if (endpoint == 0) ConfigManager.nickTweaksShimmerColor = color; else ConfigManager.nickTweaksShimmerHighlightColor = color;
        } else {
            if (endpoint == 0) ConfigManager.nickTweaksGradientStartColor = color; else ConfigManager.nickTweaksGradientEndColor = color;
        }
    }
    private int selectedColor() { return color(selectedEndpoint); }
    private void setSelectedColor(int color) { color(selectedEndpoint, color); changed(); }
    private static String hex(int color) { return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF); }
    private void activity() { SESSION.interact(page.name(),scroll,System.currentTimeMillis()); }
    static void childInteraction() { SESSION.touch(System.currentTimeMillis()); }
    private void changed() { activity(); ConfigManager.requestSave(); NickRenderUtils.invalidateLocalTargetsCache(); }
    private void toast(String text) { notice = text; noticeUntil = System.currentTimeMillis() + 3500; }
    private double maxScroll() { return Math.max(0, contentBottom - viewBottom); }
    private void positionControls() {
        int offset=(int)Math.round(scroll);
        if(positionedScroll==offset)return;
        positionedScroll=offset;
        for (Placement p : controls) {
            AbstractWidget w = p.widget();
            w.setY(p.y() - offset);
            int inset = w instanceof PinkUi.Field field ? field.insetY() : 0;
            w.visible = w.getBottom() + inset > viewTop && w.getY() - inset < viewBottom;
        }
    }

    @Override public void tick() {
        if (page == Page.CHEATING) {
            if (cheatingPane != null) cheatingPane.tick();
            else updateConsentButton();
        }
        if (!isDragging()) {
            if (fontStyleDue != 0 && System.nanoTime() - fontStyleDue >= 0) flushFontStyle();
            if (fontLayoutDirty) refreshFontLayout();
            if (gameFontCoverageEdited) {
                if (ConfigManager.useFontInGame) ClientUiAccess.chat(minecraft).rescaleChat();
                gameFontCoverageEdited = false;
            }
        }
        if (quoteButton != null) {
            if (!java.util.Objects.equals(displayedQuote, HomeQuote.current())) rebuildWidgets();
            else updateQuoteButton();
        }
        updateSyncNowButton();
        if (page == Page.SYNC) updateConnectionStatus();
    }

    @Override public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        mx=UiEntrance.pointer(mx,panelX+panelWidth/2d,entranceScale);
        my=UiEntrance.pointer(my,panelY+panelHeight/2d,entranceScale);
        if (cheatingPane != null && mx >= panelX + sideWidth)
            return cheatingPane.mouseScrolled(mx, my, horizontal, vertical);
        if (contentInTransition(mx, my)) return true;
        activity();
        if(insidePlayerPreview(mx,my)){playerCamera=playerCamera.zoom(vertical);return true;}
        for(var dropdown:choiceMenus)if(dropdown.menuScroll(mx,my,vertical))return true;
        if (blockingMode != null) blockingMode.closeMenu();
        if (blockingStyle != null) blockingStyle.closeMenu();
        if (StudioLayout.contains(mx, my, navigationScrollLeft(), navTop, navigationRight(), navBottom)) {
            navScroll = Math.clamp((int) Math.round(navScroll - vertical * 36), 0, maxNavScroll());
            // Separate disjoint UI regions from the full-panel background. Native GUI
            // overlap ordering otherwise searches the accumulated background subtree per quad.
            positionNavigation(); return true;
        }
        if (mx < contentX || mx > contentX + contentWidth + 10 || my < viewTop || my > viewBottom) return super.mouseScrolled(mx, my, horizontal, vertical);
        scroll = Math.clamp(scroll - vertical * 48, 0, maxScroll()); positionControls();
        if (getFocused() instanceof AbstractWidget widget && !widget.visible) setFocused(null);
        return true;
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        event=entranceEvent(event);
        if (cheatingPane != null) {
            paneFocused = event.x() >= panelX + sideWidth && cheatingPane.mouseClicked(event, doubleClick);
            if (paneFocused) { setFocused(null); return true; }
        }
        if (contentInTransition(event.x(), event.y())) return true;
        if(event.button()==ClientInput.MOUSE_LEFT&&insidePlayerPreview(event.x(),event.y())){activity();turningPlayer=true;if(doubleClick)playerCamera=WardrobeCamera.DEFAULT;return true;}
        for(var dropdown:choiceMenus)if(dropdown.menuClick(event)){activity();return true;}
        if (blockingStyle != null && blockingStyle.menuClick(event)) { activity(); return true; }
        if (blockingMode != null && blockingMode.menuClick(event)) { activity(); return true; }
        boolean closing = event.button() == ClientInput.MOUSE_LEFT && StudioLayout.contains(event.x(), event.y(),
            panelX + panelWidth - 36, panelY + 11, panelX + panelWidth - 12, panelY + 35);
        if (!closing) activity();
        positionControls();
        positionNavigation();
        if (event.button() == ClientInput.MOUSE_LEFT && maxNavScroll() > 0
            && StudioLayout.contains(event.x(), event.y(), navigationRight() - 8, navTop, navigationRight(), navBottom)) {
            var bar = navigationScrollbar();
            int thumb = bar.thumbStart(navScroll);
            scrollGrabOffset = event.y() >= thumb && event.y() < thumb + bar.thumbLength()
                ? (int) event.y() - thumb : bar.thumbLength() / 2;
            draggingNavigation = true; navScroll = bar.offsetAtPointer(event.y(), scrollGrabOffset);
            // Separate disjoint UI regions from the full-panel background. Native GUI
            // overlap ordering otherwise searches the accumulated background subtree per quad.
            positionNavigation(); return true;
        }
        if (event.button() == com.customcosmetics.compatibility.ClientInput.MOUSE_LEFT && maxScroll() > 0 && event.x() >= contentX + contentWidth + 2
                && event.x() <= contentX + contentWidth + 12 && event.y() >= viewTop && event.y() <= viewBottom) {
            var bar = contentScrollbar();
            int thumb = bar.thumbStart((int) Math.round(scroll));
            scrollGrabOffset = event.y() >= thumb && event.y() < thumb + bar.thumbLength()
                ? (int) event.y() - thumb : bar.thumbLength() / 2;
            draggingScroll = true;
            scrollToMouse(event.y());
            return true;
        }
        if (event.y() < viewTop || event.y() >= viewBottom) {
            positionedScroll=Integer.MIN_VALUE; // Input clipping changes visibility even without scrolling.
            for (Placement placement : controls) placement.widget().visible = false;
        }
        if (event.y() < navTop || event.y() >= navBottom) {
            positionedNavScroll = Integer.MIN_VALUE;
            for (NavEntry entry : sidebarControls) entry.widget().visible = false;
        }
        try { return super.mouseClicked(event, doubleClick); }
        finally { positionControls(); positionNavigation(); }
    }

    private ScrollBarLayout contentScrollbar() {
        int visible = Math.max(0, viewBottom - viewTop);
        return ScrollBarLayout.of(viewTop, visible, visible, visible + (int) Math.ceil(maxScroll()), (int) Math.ceil(maxScroll()));
    }
    private ScrollBarLayout navigationScrollbar() {
        int visible = Math.max(0, navBottom - navTop);
        return ScrollBarLayout.of(navTop, visible, visible, visible + maxNavScroll(), maxNavScroll());
    }
    private void scrollToMouse(double y) {
        scroll = contentScrollbar().offsetAtPointer(y, scrollGrabOffset);
        positionControls();
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        event=entranceEvent(event);dx/=entranceScale;dy/=entranceScale;
        activity();
        if (cheatingPane != null && paneFocused) return cheatingPane.mouseDragged(event, dx, dy);
        if(turningPlayer){playerCamera=playerCamera.drag(dx,dy);return true;}
        if (draggingNavigation) {
            navScroll = navigationScrollbar().offsetAtPointer(event.y(), scrollGrabOffset); positionNavigation(); return true;
        }
        if (draggingScroll) { scrollToMouse(event.y()); return true; }
        return super.mouseDragged(event, dx, dy);
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        event=entranceEvent(event);
        if (cheatingPane != null && paneFocused) return cheatingPane.mouseReleased(event);
        if(turningPlayer){turningPlayer=false;return true;}
        if (draggingScroll || draggingNavigation) { draggingScroll = false; draggingNavigation = false; return true; }
        return super.mouseReleased(event);
    }

    private boolean insidePlayerPreview(double x,double y){
        return page==Page.SIZE&&playerPanel!=null&&y>=viewTop&&y<viewBottom&&x>=playerPanel.previewX()&&x<playerPanel.previewX()+playerPanel.previewWidth()&&y>=playerPanel.previewY()-scroll&&y<playerPanel.previewY()-scroll+playerPanel.previewHeight();
    }

    @Override public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
        return cheatingPane != null && paneFocused ? cheatingPane.charTyped(event) : super.charTyped(event);
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (cheatingPane != null && (paneFocused || event.key() == ClientInput.ESCAPE) && cheatingPane.keyPressed(event)) return true;
        for(var dropdown:choiceMenus)if(dropdown.menuKey(event)){activity();return true;}
        if (blockingStyle != null && blockingStyle.menuKey(event)) { activity(); return true; }
        if (blockingMode != null && blockingMode.menuKey(event)) { activity(); return true; }
        if (event.key() != ClientInput.ESCAPE) activity();
        boolean handled = super.keyPressed(event);
        if (getFocused() instanceof AbstractWidget focused) {
            for (NavEntry placement : sidebarControls) {
                if (placement.widget() != focused) continue;
                if (splitNavigation() && placement.parent()==null) break;
                if (focused.getY() < navTop) navScroll -= navTop - focused.getY();
                else if (focused.getBottom() > navBottom) navScroll += focused.getBottom() - navBottom;
                navScroll = Math.clamp(navScroll, 0, maxNavScroll()); positionNavigation(); break;
            }
            for (Placement placement : controls) {
                if (placement.widget() != focused) continue;
                int inset = focused instanceof PinkUi.Field field ? field.insetY() : 0;
                if (focused.getY() - inset < viewTop) scroll -= viewTop - focused.getY() + inset;
                else if (focused.getBottom() + inset > viewBottom) scroll += focused.getBottom() + inset - viewBottom;
                scroll = Math.clamp(scroll, 0, maxScroll());
                positionControls();
                break;
            }
        }
        return handled;
    }

    private MouseButtonEvent entranceEvent(MouseButtonEvent event){
        if(entranceScale==1)return event;
        return new MouseButtonEvent(UiEntrance.pointer(event.x(),panelX+panelWidth/2d,entranceScale),UiEntrance.pointer(event.y(),panelY+panelHeight/2d,entranceScale),event.buttonInfo());
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float dt) {
        entranceScale=UiEntrance.scale(entrance.value(1,ConfigManager.uiAnimationsEnabled));
        boolean opening=entranceScale!=1;
        if(opening){
            mx=(int)Math.round(UiEntrance.pointer(mx,panelX+panelWidth/2d,entranceScale));
            my=(int)Math.round(UiEntrance.pointer(my,panelY+panelHeight/2d,entranceScale));
            ClickGuiChrome.pushEntrance(g, panelX, panelY, panelWidth, panelHeight, entranceScale, entrance.travel());
        }
        updateModuleWidth();
        int contentOffset = contentOffset();
        mouseX = contentOffset == 0 ? mx : Integer.MIN_VALUE;
        mouseY = contentOffset == 0 ? my : Integer.MIN_VALUE;
        NickRenderUtils.beginClickGuiRenderScope();
        try {
            ClickGuiChrome.drawPanel(g, panelX, panelY, panelWidth, panelHeight, 9);
            int railY = panelY + 49, railHeight = panelHeight - 58;
            ClickGuiChrome.drawRail(g, panelX + 6, railY, sideWidth - 12, railHeight);
            ClickGuiChrome.drawRail(g, panelX + sideWidth + 4, railY, visibleModuleWidth - 8, railHeight);
            int brandY=panelY+(splitNavigation() ? 11 : 16);
            g.blit(MOD_LOGO,panelX+10,brandY,panelX+38,brandY+28,0f,1f,0f,1f);
            String brand = getTitle().getString();
            int brandWidth=(splitNavigation() ? sideWidth+moduleWidth : sideWidth)-50;
            g.pose().pushMatrix();g.pose().translate(panelX+44,brandY+2);float brandScale=Math.min(1,brandWidth/(float)Math.max(1,font.width(brand)));g.pose().scale(brandScale,brandScale);g.text(font,brand,0,0,TEXT,false);g.pose().popMatrix();
            text(g,font,DISPLAY_VERSION,panelX+44,brandY+18,DIM,brandWidth);
            if (cheatingPane == null) {
                int titleWidth = Math.max(1,contentWidth-28-(resetAvailable?SettingsResetButton.WIDTH+7:0));
                String title = UiText.tr(pageTitle(page));
                if (page == Page.PERFORMANCE_HUD && font.width(title) * 1.53f > titleWidth) title = "HUD";
                UiFonts.drawTitle(g,title,contentX+contentOffset,panelY+(splitNavigation() ? 58 : 21),TEXT,titleWidth,1.53f);
            }
            // Separate disjoint UI regions from the full-panel background. Native GUI
            // overlap ordering otherwise searches the accumulated background subtree per quad.
            g.nextStratum();
            positionNavigation();
            for (int i = 0; i < sidebarControls.size(); i++) {
                var entry = sidebarControls.get(i);
                if (!entry.widget().visible) continue;
                int bottom = navClipBottom[i];
                boolean module=splitNavigation() && entry.parent()!=null;
                g.enableScissor(module ? panelX+sideWidth+1 : panelX+1,navTop,
                    (module ? navigationRight() : panelX+sideWidth)-6,bottom);
                g.nextStratum();
                var widget = entry.widget();
                UiMotionTrail.edge(g,widget.getX()+2,widget.getY()+1,widget.getWidth()-4,widget.getHeight()-2,4,
                    TEXT,0,navTravel[i]);
                entry.widget().extractRenderState(g, mx, my >= navTop && my < bottom ? my : Integer.MIN_VALUE, dt);
                if (entry.header() != null) {
                    g.text(font, !splitNavigation() && expanded == entry.header() ? "▾" : "›", panelX + sideWidth - 21, entry.widget().getY() + 8, DIM, false);
                }
                g.disableScissor();
            }
            if (maxNavScroll() > 0 && contentOffset == 0) {
                var bar = navigationScrollbar();
                rounded(g, navigationRight() - 5, navTop, 2, navBottom - navTop, 1, BORDER);
                rounded(g, navigationRight() - 5, bar.thumbStart(navScroll), 2, bar.thumbLength(), 1, PINK);
            }
            for (AbstractWidget widget : navigation) widget.extractRenderState(g, mx, my, dt);
            if (cheatingPane != null) {
                cheatingPane.extractRenderState(g, mx, my, dt);
                return;
            }
            if (contentOffset != 0) {
                g.enableScissor(panelX + sideWidth, panelY + 48, panelX + panelWidth - 7, panelY + panelHeight - 8);
                g.pose().pushMatrix();
                g.pose().translate(contentOffset, 0);
                mx = Integer.MIN_VALUE;
            }
            try {
                drawingPinned = true;
                try { for (Consumer<GuiGraphicsExtractor> draw : pinnedArt) draw.accept(g); }
                finally { drawingPinned = false; }
                for (AbstractWidget widget : pinnedControls) widget.extractRenderState(g, mx, my, dt);
                drawContent(g, mx, my, dt);
            } finally {
                if (contentOffset != 0) {
                    g.pose().popMatrix();
                    g.disableScissor();
                }
            }
        } finally { NickRenderUtils.endClickGuiRenderScope();if(opening)g.pose().popMatrix(); }
    }

    private void drawContent(GuiGraphicsExtractor g, int mx, int my, float dt) {
        g.nextStratum();
        positionControls();
        g.enableScissor(contentX - 1, viewTop, contentX + contentWidth + 1, viewBottom);
        g.pose().pushMatrix();
        g.pose().translate(0, -(float) Math.round(scroll));
        for (Consumer<GuiGraphicsExtractor> draw : art) draw.accept(g);
        g.pose().popMatrix();
        g.nextStratum();
        for (Placement p : controls) if (p.widget().visible) {
            // Widget ordering is explicit: avoid searching every preceding control
            // for intersections with each of this control's nine-slice pieces.
            g.nextStratum();
            p.widget().extractRenderState(g, mx, my >= viewTop && my < viewBottom ? my : Integer.MIN_VALUE, dt);
        }
        g.disableScissor();
        if (maxScroll() > 0) {
            var bar = contentScrollbar();
            rounded(g, contentX + contentWidth + 6, viewTop, 3, viewBottom - viewTop, 1, BORDER);
            rounded(g, contentX + contentWidth + 6, bar.thumbStart((int) Math.round(scroll)), 3, bar.thumbLength(), 1, PINK);
        }
        float reveal=pageFade.value(1,ConfigManager.uiAnimationsEnabled);
        if(reveal<1){
            g.nextStratum();
            g.fill(contentX-1,panelY+86,contentX+contentWidth+1,viewBottom,alpha(PANEL,Math.round((1-reveal)*72)));
        }
        if (System.currentTimeMillis() < noticeUntil) {
            int tw = Math.min(contentWidth, font.width(notice) + 24);
            int x = contentX + (contentWidth - tw) / 2;
            outline(g,x,viewBottom-34,tw,28,4,PINK_DARK,CARD);
            uiText(g, font, notice, x + 12, viewBottom - 24, PINK, tw - 24);
        }
        for(var dropdown:choiceMenus)dropdown.drawMenu(g,mx,my,viewTop,viewBottom);
        if (blockingMode != null) blockingMode.drawMenu(g, mx, my, viewTop, viewBottom);
        if (blockingStyle != null) blockingStyle.drawMenu(g, mx, my, viewTop, viewBottom);
    }

    @Override public boolean keepsHudVisible() { return true; }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void removed() {
        if (cheatingPane != null) cheatingPane.removed();
        flushFontStyle();
        SESSION.remember(page.name(), scroll);
        MotionBlurPort.flushPendingSave();
        ConfigManager.saveConfig();
        if (gameFontCoverageEdited && ConfigManager.useFontInGame) {
            ClientUiAccess.chat(minecraft).rescaleChat();
        }
        gameFontCoverageEdited = false;
        com.customcosmetics.sync.RealtimeSync.onSettingsClosed();
        PresenceSync.onClickGuiClosed();
    }
    @Override public void onClose() { com.customcosmetics.compatibility.ClientUiAccess.setScreen(minecraft, parent); }
}
