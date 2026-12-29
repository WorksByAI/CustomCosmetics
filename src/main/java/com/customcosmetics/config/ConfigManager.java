/*
 * Contains code adapted from Baity: https://github.com/raueyhs/Baity
 * Copyright (C) 2025 raueyhs
 * Modifications Copyright (C) 2026 CustomCosmetics contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 * Modified for CustomCosmetics; notices updated 2026-10-11. See LICENSE and NOTICE.
 */
package com.customcosmetics.config;

import java.util.Set;

import com.customcosmetics.client.ClientEdition;
import com.customcosmetics.features.gameplay.AutoClick;
import com.customcosmetics.features.gameplay.dungeonapi.DeviceConfig;
import com.customcosmetics.features.hud.PerformanceBorder;
import com.customcosmetics.features.hud.PerformanceChroma;
import com.customcosmetics.features.hud.PerformanceRefresh;
import com.customcosmetics.features.nickname.SkyBlockLevelColors;
import com.customcosmetics.gui.FontCoverage;
import com.customcosmetics.gui.UiFonts;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.customcosmetics.sync.SyncEndpoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.AtomicMoveNotSupportedException;

/** Local cosmetics, animation preferences and independent synchronization settings. */
public final class ConfigManager {
    private static final Logger LOGGER = LoggerFactory.getLogger("CustomSkyBlock/Config");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int CONFIG_VERSION = 4;
    private static volatile long pendingSaveAt;

    public static boolean smolpeopleMode = false;
    private static final java.util.List<String> DEFAULT_HOME_PINS = java.util.List.of("NICK", "ACCESSORIES", "ANIMATIONS", "FONTS", "THEME", "MODULES");
    public static java.util.List<String> defaultHomePins() { return DEFAULT_HOME_PINS; }
    public static java.util.List<String> pinnedLegitModules = DEFAULT_HOME_PINS, pinnedCheatingModules = DEFAULT_HOME_PINS;
    public static java.util.List<String> recentLegitModules = java.util.List.of();
    public static java.util.List<String> recentCheatingModules = java.util.List.of();
    public static volatile int disabledModules=0;
    public static String uiThemeMode = "light";
    public static String uiLanguage="auto";
    public static String uiFontPath = "";
    public static String uiFontCoverage = "all", uiFontCharacters = "";
    public static Boolean uiFontBold;
    public static float uiFontSize = 9, uiFontSpacing = 0;
    public static boolean uiFontLinearSampling = true, uiFontFractionalMetrics = true;
    public static UiFonts.Preference uiFontChinese = UiFonts.Preference.EMPTY;
    public static UiFonts.Preference uiFontEnglish = UiFonts.Preference.EMPTY;
    public static UiFonts.Preference uiFontSettings = UiFonts.Preference.EMPTY;
    public static boolean uiFontCleanNametags = true;
    public static boolean droppedItems2dEnabled=false;
    public static boolean fastIpPingEnabled = false;
    public static boolean preventClosingScreens = true;
    public static boolean resourceReloadHideOverlay;
    public static boolean resourceReloadShowProgress = true;
    public static boolean freecamEnabled = false, freecamCollision = false, freecamExitOnDamage = true;
    public static double freecamSpeed = 12, freecamVerticalSpeed = 12;
    public static String fullscreenStyle = "vanilla";
    public static String windowTitle = "";
    public static boolean hitColorEnabled = false;
    public static int hitColor = 0xFF5555;
    public static float hitOpacity = 0.5f;
    public static boolean hitColorBody = true, hitColorArmor, hitColorTrims, hitColorItems, hitColorCape, hitColorChroma;
    public static int hitColorChromaSpeed = 50;
    public static boolean seymourEnabled, seymourFadeDyes = true;
    public static boolean tooltipHideGearScore, tooltipHideVanillaEnchants, tooltipShowAge, tooltipShowHex;
    public static boolean tooltipColorHex, tooltipColorBox = true, tooltipCakeYears, tooltipItemStars;
    public static int tooltipStarColor = 0xFF5555;
    public static String tooltipAgeStyle = "&7Age: &c#age &8(#time)", tooltipHexStyle = "<gray>Color: #hex";
    public static boolean zoomEnabled, zoomToggle, zoomHands;
    public static boolean zoomScroll = true, zoomScrollBelowInitial = true, zoomSensitivity = true, zoomAnimate = true;
    public static double zoomFactor = 4, zoomInSeconds = 0.25, zoomOutSeconds = 0.25;
    public static boolean hudLayoutEnabled=false;
    public static boolean paperDollEnabled, paperDollHideArmor, paperDollHeadRestore, paperDollLivePose = true;
    public static float paperDollHeadRestoreSpeed = 1f, paperDollFacingAngle = 20f,
        paperDollHeadYawRange = 30f, paperDollHeadPitchRange = 50f;
    public static boolean performanceFpsEnabled, performanceFpsShadow = true;
    public static int performanceFpsUpdateMs = PerformanceRefresh.DEFAULT_MS;
    public static boolean performanceFpsFollowClickGuiFont = true;
    public static String performanceFpsBracket = "none", performanceFpsPrefix = "FPS: ", performanceFpsSuffix = "", performanceFpsFormat = "#fps";
    public static int performanceFpsLabelColor = 0xE8EFFA, performanceFpsValueColor = 0xFFFFFF, performanceFpsBackgroundColor = 0x000000;
    public static float performanceFpsTextOpacity = 1f, performanceFpsBackgroundOpacity = 0f;
    public static PerformanceBorder performanceFpsBorder = PerformanceBorder.DEFAULT;
    public static Set<PerformanceChroma> performanceFpsChroma = Set.of();
    public static volatile boolean performanceTpsEnabled;
    public static int performanceTpsUpdateMs = PerformanceRefresh.DEFAULT_MS;
    public static boolean performanceTpsShadow = true;
    public static boolean performanceTpsFollowClickGuiFont = true;
    public static int performanceTpsDecimals = 1;
    public static boolean performanceTpsTrailingZeros = true;
    public static String performanceTpsBracket = "none", performanceTpsPrefix = "TPS: ", performanceTpsSuffix = "", performanceTpsFormat = "#tps";
    public static int performanceTpsLabelColor = 0xE8EFFA, performanceTpsValueColor = 0xFFFFFF, performanceTpsBackgroundColor = 0x000000;
    public static float performanceTpsTextOpacity = 1f, performanceTpsBackgroundOpacity = 0f;
    public static PerformanceBorder performanceTpsBorder = PerformanceBorder.DEFAULT;
    public static Set<PerformanceChroma> performanceTpsChroma = Set.of();
    public static boolean performancePingEnabled, performancePingShadow = true;
    public static int performancePingUpdateMs = PerformanceRefresh.DEFAULT_MS;
    public static boolean performancePingFollowClickGuiFont = true;
    public static String performancePingBracket = "none", performancePingPrefix = "Ping: ", performancePingSuffix = "", performancePingFormat = "#pingms";
    public static int performancePingLabelColor = 0xE8EFFA, performancePingValueColor = 0xFFFFFF, performancePingBackgroundColor = 0x000000;
    public static float performancePingTextOpacity = 1f, performancePingBackgroundOpacity = 0f;
    public static PerformanceBorder performancePingBorder = PerformanceBorder.DEFAULT;
    public static Set<PerformanceChroma> performancePingChroma = Set.of();
    public static boolean performanceCpsEnabled, performanceCpsShadow = true;
    public static boolean performanceCpsFollowClickGuiFont = true;
    public static String performanceCpsBracket = "none", performanceCpsPrefix = "", performanceCpsSuffix = " CPS", performanceCpsFormat = "#left | #right";
    public static int performanceCpsLabelColor = 0xE8EFFA, performanceCpsValueColor = 0xFFFFFF, performanceCpsBackgroundColor = 0;
    public static float performanceCpsTextOpacity = 1f, performanceCpsBackgroundOpacity = .45f;
    public static PerformanceBorder performanceCpsBorder = PerformanceBorder.DEFAULT;
    public static Set<PerformanceChroma> performanceCpsChroma = Set.of();
    public static boolean performanceKeystrokesEnabled;
    public static boolean performanceKeystrokesMovement = true, performanceKeystrokesMouse = true, performanceKeystrokesJump = true;
    public static boolean performanceKeystrokesShowCps = true, performanceKeystrokesFollowClickGuiFont = true, performanceKeystrokesShadow = true;
    public static int performanceKeystrokesTextColor = 0xFFFFFF, performanceKeystrokesPressedTextColor = 0x141414;
    public static int performanceKeystrokesBackgroundColor = 0, performanceKeystrokesPressedColor = 0xFFFFFF;
    public static float performanceKeystrokesTextOpacity = 1f, performanceKeystrokesBackgroundOpacity = .5f, performanceKeystrokesPressedOpacity = .9f;
    public static PerformanceBorder performanceKeystrokesBorder = PerformanceBorder.DEFAULT;
    public static Set<PerformanceChroma> performanceKeystrokesChroma = Set.of();
    public static boolean miningProfitEnabled, miningProfitTrackAll = true;
    public static Set<String> miningProfitItems = Set.of();
    public static String miningProfitGemstoneTier = "DEFAULT";
    public static boolean miningProfitNpcPrices, miningProfitResetWhenIdle, miningProfitAscending,
        miningProfitFullValues, miningProfitCompactRows;
    public static String miningProfitBackground = "off", miningProfitTextShadow = "vanilla";
    public static float miningProfitBackgroundOpacity = .4f;
    public static boolean profitTrackerSackDrops = true, profitTrackerInventoryDrops = true,
        profitTrackerHudVisible = true, profitTrackerTrackPurse = true;
    public static boolean profitTrackerNaturalDrops = true, profitTrackerCraftedItems;
    public static boolean profitTrackerCompactQuantities, profitTrackerFullTotals;
    public static String profitTrackerBazaarPrice = "instant_sell";
    public static int profitTrackerIdleSeconds = 60;
    public static Set<com.customcosmetics.features.hud.ProfitCatalog.Category> profitTrackerCategories = Set.of();
    public static boolean profitTrackerExclusiveDrops;
    public static boolean hudLayoutGrid;
    public static java.util.EnumMap<com.customcosmetics.features.hud.HudLayout.Element,com.customcosmetics.features.hud.HudLayout.Options> hudLayout=
        new java.util.EnumMap<>(com.customcosmetics.features.hud.HudLayout.Element.class);
    public static boolean customSkyEnabled=false,customSkyDisc=true,customSkySunMoon=true,customSkyStars=false,customSkyFallback=true,customSkyDebug=false;
    public static boolean customSkyLinearFiltering = false, customSkyPreloadTextures = false;
    public static int uiAccentColor=0xFFA8CA;
    public static boolean uiAnimationsEnabled=true;
    public static boolean uiBackgroundBlur=false;
    public static boolean uiGlassTheme = true;
    public static int uiGlassOpacity = com.customcosmetics.gui.UiTheme.DEFAULT_GLASS_OPACITY;
    public static boolean inventoryBlurEnabled = false;
    public static boolean longSignTextEnabled = false;
    public static int inventoryDimPercent = 80;
    public static boolean hideHypixelSkyBlockPack = false;
    public static boolean hypixelPackTextColors = false;
    public static boolean hypixelPackTooltipBackground = false;
    public static boolean customTextColorsEnabled = false;
    public static java.util.Map<String, String> customTextColors = java.util.Map.of();
    public static boolean textReplacementsEnabled = false;
    public static java.util.Map<String, String> textReplacements = java.util.Map.of();
    public static boolean nickHiderPlayers, nickHiderDungeon, nickHiderSelf, nickHiderSelfSkin;
    public static boolean skyBlockLevelEnabled;
    public static boolean purseDisplayEnabled;
    public static String purseDisplayOffset = "0";
    public static boolean itemCooldownEnabled, itemCooldownReady;
    public static boolean mineshaftAnnounceEnabled;
    public static String itemCooldownDecimals = "final", itemCooldownDisplay = "text";
    public static int itemCooldownX, itemCooldownY, itemCooldownColor = 0xFFFF55;
    public static int itemCooldownBackgroundColor = 0xFFFF55;
    public static int itemCooldownLeftX, itemCooldownLeftY;
    public static int skyBlockLevelValue = 40, skyBlockLevelColor = 0xFFFFFF;
    public static String skyBlockLevelColorMode = "auto";
    public static java.util.List<Integer> skyBlockLevelDigitColors = java.util.List.of();
    public static java.util.Map<String, SkyBlockLevelColors> skyBlockLevelColorPresets = java.util.Map.of();
    public static String nickHiderPrefix = "Player", nickHiderSelfAlias = "";
    public static String nickHiderSelfSkinMode = "auto";
    public static boolean nickHiderSelfSkinSlim;
    public static java.util.Set<String> hypixelPackWhitelist = java.util.Set.of();
    public static java.util.Map<String, String> hypixelPackReplacements = java.util.Map.of();
    public static java.util.Map<String, Boolean> hypixelPackGlints = java.util.Map.of();
    public static java.util.Map<String, Integer> hypixelPackArmorColors = java.util.Map.of();
    public static boolean useFontInGame;
    public static int uiFontOversample = com.customcosmetics.gui.UiFonts.DEFAULT_SAMPLING;
    public static float uiFontBaseline = 0;
    public static float uiFontShadow = com.customcosmetics.gui.UiFonts.DEFAULT_SHADOW;
    public static boolean damageSplashEnabled=false, damageSplashBold=true, damageSplashCompact=false;
    public static boolean damageSplashStyleNormal=false, damageSplashShadow=true;
    public static String damageSplashStyle="default", damageSplashSymbol="✧", damageSplashSeparator="comma";
    public static int damageSplashStartColor=0xFFFF55, damageSplashEndColor=0xFF5555;
    public static String damageSplashColorMode="gradient";
    public static double damageSplashRainbowSpeed=1;
    public static double damageSplashSize=1, damageSplashDuration=1.2;
    public static double smolLimbSwingSpeed = 2.5;
    public static com.customcosmetics.features.accessories.AccessoriesSettings accessories=com.customcosmetics.features.accessories.AccessoriesSettings.NONE;
    public static java.util.List<PlayerBlocklist.Entry> accessoriesBlockedPlayers = java.util.List.of();
    public static boolean playerSizeEnabled=false;
    public static double playerSizeX=1,playerSizeY=1,playerSizeZ=1;
    public static String creatureModel="player";
    public static boolean nickTweaksEnabled = false;
    public static String nickTweaksNickChanger = "";
    public static String nickTweaksPrefix = "";
    public static String nickTweaksPrefixColor = "";
    public static String nickTweaksSuffix = "";
    public static String nickTweaksSuffixColor = "";
    public static boolean nickTweaksRankEnabled = false;
    public static String nickTweaksRankPlusColor = "red";
    public static String nickTweaksRankType = "mvp_plus";
    public static String nickTweaksRankTagColor = "gold";
    public static java.util.List<com.customcosmetics.config.PlayerBlocklist.Entry> nickTweaksBlockedPlayers = java.util.List.of();
    public static boolean nickTweaksChromaEnabled = false;
    public static boolean nickTweaksChromaStatic = false;
    public static double nickTweaksChromaStartHue = 0;
    public static boolean nickTweaksCustomNickColorEnabled = false;
    public static boolean nickTweaksBoldSelf = false;
    public static boolean nickTweaksItalicSelf = false;
    public static boolean nickTweaksLegacyNametagOrder = false;
    public static boolean nickTweaksNametagAntialiasing = false;
    public static double nickTweaksChromaLightness = 0.8;
    public static double nickTweaksChromaChroma = 0.2;
    public static double nickTweaksChromaSize = 3.1;
    public static double nickTweaksChromaSpeed = 1.0;
    public static int nickTweaksGradientStartColor = 0xFFFFFF;
    public static int nickTweaksGradientEndColor = 0xFFFFFF;
    public static String nickTweaksGradientStyle = "character";
    public static java.util.List<com.customcosmetics.features.nickname.NicknameSegments.Segment> nickTweaksGradientSegments = java.util.List.of();
    public static int nickTweaksShimmerColor = 0xFFCF64;
    public static int nickTweaksShimmerHighlightColor = 0xFFF0BB;
    public static double nickTweaksShimmerSpeed = 1.0;
    public static double nickTweaksShimmerSize = 0.16;
    public static double nickTweaksShimmerInterval = 2;
    public static volatile boolean offlineMode = false;
    public static volatile boolean updateCheckEnabled = true;
    public static boolean updateOnNextLaunch=false;
    public static String skippedUpdateVersion = "";
    public static boolean commandTooltipsEnabled=true;
    public static boolean waypointShowLabels=true,waypointShowDistance=false;
    public static boolean waypointRenderLine=true,waypointAllowSkipping=true,waypointAllowBackwards=true;
    public static double waypointLineWidth=5;
    public static int waypointLineColor=0xff00ff00;
    public static int waypointMaxRendered=64,waypointMaxDistance=0;
    public static double waypointMarkerSize=1,waypointOpacity=.5,waypointActivationRadius=2;
    public static boolean snaplookEnabled=true;
    public static String snaplookPerspective="back";
    public static int avatarSizePercent = 100;
    public enum AvatarPosition { ABOVE, LEFT, RIGHT }
    public static AvatarPosition avatarPosition = AvatarPosition.ABOVE;
    public static boolean avatarNametag = true;
    public static boolean avatarParty = true;
    public static boolean avatarLocation = true;
    public static boolean capeEnabled = true;
    public static boolean showLocalCape = true;
    public static boolean localSkinEnabled=true,localSkinSlim=false,skinP2pSharing=true,skinP2pReceiving=true;
    public static volatile java.util.List<PlayerBlocklist.Entry> skinBlockedPlayers=java.util.List.of();
    public static volatile String otherPlayerSkinMode="original";
    public static boolean otherPlayerSkinSlim=false;
    public static java.util.List<PlayerBlocklist.Entry> capeBlockedPlayers = java.util.List.of();
    public static boolean partyEspEnabled=true,partyChatEnabled=true;
    public static boolean partyChatSoundEnabled=false;
    public static String partyChatSound="minecraft:block.note_block.pling";
    public static double partyChatSoundVolume=.5,partyChatSoundPitch=1;
    public static boolean partyConnectionNotifications=true;
    public static volatile int syncP2pPort=0;
    public static boolean gameplayPanelConfirmed;
    public static boolean gameplayToggleNotifications = true;
    public static boolean motionBlurEnabled, motionBlurThirdPerson;
    public static boolean motionBlurRefreshRate = true, motionBlurWeighted, motionBlurDepthPass = true;
    public static float motionBlurStrength = 1;
    public static boolean spinHeadEnabled, spinBodyEnabled;
    public static float spinHeadSpeed = 1, spinBodySpeed = 1;
    public static boolean missingEnchantsEnabled, missingEnchantsRequireShift = true;
    public static boolean enabledModulesHud;
    public static boolean enabledModulesShadow = true, enabledModulesBackground;
    public static float enabledModulesX = .8f, enabledModulesY = .05f, enabledModulesScale = 1f;
    public static float enabledModulesAnchorWidth = -1, enabledModulesAnchorHeight = -1;
    public static int enabledModulesColor = 0xFFFFA6CF, enabledModulesBackgroundColor = 0x88000000;
    public static boolean enabledModulesChroma;
    public static int enabledModulesSort, enabledModulesSpacing = 2;
    public static boolean enabledModulesRightAlign = true;
    public static boolean enabledModulesUseClickGuiFont = true;
    public static Set<String> enabledModulesHidden = Set.of();
    public static Set<String> gameplayModules = Set.of();
    public static boolean gameplayDeviceEnabled;
    public static java.util.Map<String, String> csbKeybinds = java.util.Map.of();
    public static java.util.Map<String, com.customcosmetics.features.gameplay.GameplayModule> gameplayKeybinds = java.util.Map.of();
    public static boolean hideAllPlayers, hidePlayersDungeonOnly, hidePlayersBossOnly, hidePlayersAtDevices, hidePlayersClickThrough;
    public static boolean autoClickerBreakBlocks = true, autoClickerBlockDungeonBreaker = true, autoClickerWhitelistOnly;
    public static boolean autoClickerRequireKey, autoClickerReverseKey, autoClickerClickInGui;
    public static Set<String> autoClickerLeftItems = Set.of(), autoClickerRightItems = Set.of();
    public static boolean autoI4Precise = true, autoI4Predict = true;
    public static boolean autoI4Rod = false, autoI4Mask = false, autoI4Leap = false, autoI4LeapToMelody = false;
    public static int autoI4RotationTime = 170, autoI4SwapOrder = 0, autoI4LeapPriority = 0;
    public static int bookCombineResultDelay = 10;
    public static int experimentMinDelay = 200, experimentMaxDelay = 250, experimentSerums;
    public static boolean experimentAutoClose, experimentGetMax;
    public static boolean experimentChronoHints = true;
    public static boolean bookCombineDisableAfterFinish = true, bookCombineCloseAfterFinish;
    public static boolean trajectoryLine = true, trajectoryBox, trajectoryPlane, trajectoryDepth = true;
    public static int trajectoryTicks = 40;
    public static double trajectoryLineWidth = 1, trajectoryBoxSize = .5, trajectoryPlaneSize = 2;
    public static int trajectoryColor = 0x66DDFF;
    public static boolean crystalLookOnly, crystalInMenus, terminalLookOnly, terminalGroundOnly;
    public static boolean terminalLeapDelay;
    public static int terminalAuraFov = 360;
    public static double terminalLeapDelaySeconds = .5;
    public static boolean relicPickup = true, relicPlacement = true, arrowLookOnly, arrowSneakPause = true;
    public static int crystalDelay = 7, terminalDelayMs = 750, relicDelayMs = 200, simonDelayMs = 200, arrowDelayMs = 200;
    public static boolean simonSolver, simonAuto = true, simonAnnounce;
    public static int simonStartClicks = 3, simonStartDelay = 150, simonRotation = 0, simonRotationTime = 180;
    public static int simonFirstColor = 0x55FF55, simonSecondColor = 0xFFFF55, simonThirdColor = 0xFF5555;
    public static double simonHintOpacity = .5;
    public static double crystalRange = 3, terminalRange = 4, relicRange = 4.5, arrowRange = 4.5;
    public static int doorRetryMs = 500;
    public static boolean doorSwing = true, doorInMenus, doorAura;
    public static double doorAuraRange = 5;
    public static boolean mirrorverseLavaMaze = false, mirrorverseLavaParkour = false, mirrorverseTubulator = false;
    public static boolean mirrorverseRedGreen = false, mirrorverseTinyDancer = false, mirrorverseShowMobs = true, mirrorverseShowRecipes = true;
    public static int mirrorverseRedGreenActionDelay = 3, mirrorverseRedGreenInteractDelay = 0;
    public static int mirrorverseSneakDelay = 2, mirrorverseJumpDelay = 2, mirrorversePunchDelay = 4;
    public static boolean dojoForceHighlight = true, dojoForceBlock = true;
    public static boolean dojoDisciplineHighlight = true, dojoDisciplineTracer = false, dojoDisciplineBlock = true, dojoDisciplineSwap = false;
    public static boolean dojoControlHighlight = true, dojoControlAim = false, dojoControlCenter = false;
    public static boolean dojoMasteryTracer = true, dojoMasteryAuto = false, dojoMasterySneakStops = true;
    public static boolean dojoSwiftnessAuto = false, dojoSwiftnessStop = false;
    public static boolean dojoTenacityHighlight = true, dojoTenacityLine = true;
    public static int dojoForceColor = 0xFF5555, dojoDisciplineColor = 0x55FF55, dojoControlColor = 0x55FF55, dojoTenacityColor = 0xFF5555;
    public static int dojoControlPrediction = 5, dojoMasteryAmount = 3, dojoMasteryOffset = 500, dojoSwiftnessRotation = 150;
    public static int dojoSwiftnessCurve = 0;
    public static double dojoSwiftnessLead = .3, dojoSwiftnessTurnDistance = 9;
    public static boolean trevorEsp, trevorTracer, trevorAutoCall, trevorAutoAccept, trevorCooldownAlert;
    public static boolean trevorCooldownTimer = true;
    public static int trevorCallDelay = 1, trevorAcceptDelay = 1;
    public static double trevorCallEarly = 2;
    public static String trevorAlertMessage = "Cooldown ended!", trevorAlertSound = "";
    public static java.util.Map<String, Integer> trevorColors = java.util.Map.of();
    public static float trevorHudX = .02f, trevorHudY = .26f;
    public static float[] gameplayHudScales = {};
    public static double secretAuraRange = 6.2, secretAuraSkullRange = 4.7, secretAuraBossRange = 5.7;
    public static int secretAuraDelay = 150, secretAuraFov = 360, secretAuraSwap = 1, secretAuraSlot = 1;
    public static boolean secretAuraSwapBack = true, secretAuraSwing, secretAuraInBoss = true, secretAuraInContainer;
    public static int lapisCorpseColor = 0x306BFF, tungstenCorpseColor = 0xAAAAAA,
        umberCorpseColor = 0xB56222, vanguardCorpseColor = 0xF224B8;
    public static boolean lapisCorpse = true, tungstenCorpse = true, umberCorpse = true, vanguardCorpse = true;
    public static int playerNametagRange = 256, playerNametagScale = 153, playerNametagHideDistance;
    public static int playerNametagBackgroundColor, playerNametagBackgroundOpacity = 15, playerNametagTracerColor = 0xFFFFFF;
    public static boolean playerNametagHideNpc = true, playerNametagDistance = true, playerNametagCustomSize, playerNametagTracer,
        playerNametagBackground = true, playerNametagShadow = true, playerNametagVanillaStyle, playerNametagMigrated;
    public static boolean corpseOutline = true, corpseFill = true, corpseCube, corpseDepth, corpseTracer = true;
    public static boolean corpseName = true, corpseDistance = true, corpseHideClaimed = true;
    public static double corpseLineWidth = 2;
    public static int pestEspColor = 0xFAB387, pestEspThickness = 2;
    public static boolean pestEspDepth, pestEspTracer;
    public static boolean renderHideArm, renderHideEffects = true, renderHidePlayerArmor, renderHideSelfArmor = true;
    public static boolean renderHideOtherArmor, renderHideMobArmor, renderHideGlow, renderHideFog = true;
    public static boolean renderHideLava = true, renderHideFire = true, renderHideEntityFire = true;
    public static java.util.EnumMap<com.customcosmetics.features.gameplay.WorldScannerSettings.Target, com.customcosmetics.features.gameplay.WorldScannerSettings.Options> scannerOptions =
        new java.util.EnumMap<>(com.customcosmetics.features.gameplay.WorldScannerSettings.Target.class);
    public static boolean scannerShowJasperCount = true;
    public static double scannerJasperBackground = .5;
    public static boolean chocolateClick, chocolateTower, chocolateUpgrade, chocolateStrays, chocolateMute, chocolateEggs;
    public static int chocolateDelay = 150, chocolateUpgradeDelay = 500, carnivalShotDelay = 100;
    public static boolean spookMath, spookSpeaking, spookCommitment, spookTitle, spookDungeon;
    public static int spookDelay;
    public static boolean safariFloorDrops = true, safariFloorDropsCurrentBiome = true;
    public static int safariFloorDropColor = 0x00FF00;
    public static Set<String> safariDisabledBiomes = Set.of(), safariAcrossBiomes = Set.of(), safariDisabledSpecies = Set.of();
    public static java.util.Map<String, Integer> safariSpeciesColors = java.util.Map.of();
    public static boolean trajectoryBows, trajectoryPearls = true;
    public static boolean autoClickerLeft, autoClickerRight;
    public static int autoClickerLeftCps = 5, autoClickerRightCps = 5, autoClickerJitter = 2;
    public static boolean refillPearls, refillSuperboom, refillJerries, refillLeaps;
    public static boolean refillTimed, refillDungeonsOnly;
    public static int refillPercent = 50, refillIntervalSeconds = 5;
    public static String fastLeapTarget = "";
    public static Set<String> fastLeapTriggers = Set.of();
    public static java.util.Map<String, String> fastLeapNames = java.util.Map.of("p1", "P1");
    public static java.util.Map<String, String> fastLeapClasses = java.util.Map.of();
    public static boolean fastLeapAfterBlood, fastLeapMelody;
    public static Set<String> autoLeapTriggers = Set.of();
    public static java.util.Map<String, String> autoLeapNames = java.util.Map.of("p1", "P1");
    public static java.util.Map<String, String> autoLeapClasses = java.util.Map.of();
    public static java.util.Map<String, com.customcosmetics.features.gameplay.AutoLeapPreset> autoLeapPresets = java.util.Map.of();
    public static boolean autoLeapByName, autoLeapSwapBack, autoLeapGate, autoLeapMelody, autoLeapAfterBlood;
    public static int autoLeapDelay = 1;
    public static boolean secretSwapItem, secretSwapBack;
    public static int secretSwapSlot = 1, secretInteractDelay;
    public static int harpClickDelay = 1;
    public static double hideNearbyPlayersRadius = 3;
    public static int starredMobColor = 0xF8CC50;
    public static boolean f7TimerTicks;
    public static float f7HudX = .02f, f7HudY = .08f;
    public static boolean partyTracersEnabled=false;
    public static int partyTracerColor=0xFFA6CF;
    public static boolean locationTracersEnabled=false;
    public static boolean sharingChamsEnabled=false;
    public static int locationTracerColor=0xFFA6CF;
    public static String partyChatPrefix="`";
    public static String partyEspStyle="outline";
    public static int partyEspColor=0xFFA6CF;
    public static double partyEspOpacity=.2,partyEspLineWidth=1.5;
    public static boolean partyFarMarkers=true,partyShowNames=true;
    public static String partyNametagMode="fixed";
    public static String partyNametagStyle="simple";
    public static int partyNametagBackgroundOpacity = 25;
    public static boolean partyNametagShadow;
    public static double partyNametagSize=1;
    public static double partyNametagHideDistance=8;
    public static double partyMaxDisplayDistance=0;
    public static int locationVisualsVersion=1;
    public static boolean locationEspEnabled=true,locationChamsEnabled=false,locationFarMarkers=true,locationShowNames=true;
    public static String locationEspStyle="outline",locationNametagMode="fixed",locationNametagStyle="simple";
    public static int locationEspColor=0xFFA6CF;
    public static int locationNametagBackgroundOpacity = 25;
    public static boolean locationNametagShadow;
    public static double locationEspOpacity=.2,locationEspLineWidth=1.5,locationNametagSize=1,locationNametagHideDistance=8,locationMaxDisplayDistance=0;
    public static boolean positionSharingEnabled=false,positionSharingReceive=false;
    public static String positionSharingMode="public";
    public static java.util.List<PlayerBlocklist.Entry> positionSharingTargets=java.util.List.of();
    public static double blockingX=0, blockingY=0, blockingZ=0;
    public static double blockingRotationX=0, blockingRotationY=0, blockingRotationZ=0;
    public static boolean swordBlockingEnabled = false;
    public static String swordBlockingStyle = "default";
    public static boolean swordBlockingSyncEnabled = true;
    public static boolean swordBlockingListsApplyToOthers = false;
    public static String swordBlockingListMode = "off";
    public static String[] swordBlockingBlacklist = {"skyblock:ASPECT_OF_THE_VOID"};
    public static String[] swordBlockingWhitelist = new String[0];
    public static transient volatile String syncUdpHost = "cc.toryhi.com";
    public static transient volatile int syncUdpPort = 25578;
    public static boolean animationsEnabled = true;
    public static double animationItemScale = 1.0;
    public static double animationX = 0, animationY = 0, animationZ = 0;
    public static double animationRotationX = 0, animationRotationY = 0, animationRotationZ = 0;
    public static double animationSwingX = 1, animationSwingY = 1, animationSwingZ = 1;
    public static double animationSwingSpeed = 0;
    public static boolean legacyHeldSkull;
    public static boolean animationDisableHandMove = false, animationDisableEquip = false;
    public static boolean animationDisableSwing = false, animationTerminatorOnly = false, animationIgnoreHaste = false;

    // Runtime connection values are loaded only from the separate override file.
    public static transient volatile String syncServerIp = "cc.toryhi.com";
    public static transient volatile int syncServerPort = 443;
    public static transient volatile boolean syncServerHttps = true;
    public static transient volatile boolean syncServerSni = true;
    public static transient volatile String syncBlockingTransport = "auto";
    public static volatile int syncRefreshIntervalSeconds = 30;
    public static volatile boolean syncEnabled = true;
    public static volatile boolean syncNotifications = false;
    public static volatile String syncProxyHost = "";
    public static volatile int syncProxyPort = 0;
    public static volatile String syncProxyAuth = "";
    public static volatile boolean syncProxyFallbackDirect = true;
    public static volatile String syncProxySource = "none";

    private static String performanceHudBracket(String value) {
        if (value == null) return "none";
        return switch (value) {
            case "square", "round", "curly", "angle" -> value;
            default -> "none";
        };
    }

    private static String performanceHudText(String value, String fallback, int limit) {
        if (value == null) return fallback;
        String text = value.replace('\r', ' ').replace('\n', ' ');
        if (text.length() <= limit) return text;
        return text.substring(0, Character.isHighSurrogate(text.charAt(limit - 1)) ? limit - 1 : limit);
    }

    private static float performanceHudOpacity(float value, float fallback) {
        return Float.isFinite(value) ? Math.clamp(value, 0f, 1f) : fallback;
    }

    private static float paperDollSetting(float value, float min, float max, float fallback) {
        return Float.isFinite(value) ? Math.clamp(value, min, max) : fallback;
    }

    private static void normalizePaperDollSettings() {
        paperDollHeadRestoreSpeed = paperDollSetting(paperDollHeadRestoreSpeed, .25f, 2f, 1f);
        paperDollFacingAngle = paperDollSetting(paperDollFacingAngle, -180f, 180f, 20f);
        paperDollHeadYawRange = paperDollSetting(paperDollHeadYawRange, 0f, 90f, 30f);
        paperDollHeadPitchRange = paperDollSetting(paperDollHeadPitchRange, 0f, 90f, 50f);
    }

    private static void normalizePerformanceHudSettings() {
        performanceFpsUpdateMs = PerformanceRefresh.normalize(performanceFpsUpdateMs);
        performanceTpsUpdateMs = PerformanceRefresh.normalize(performanceTpsUpdateMs);
        performancePingUpdateMs = PerformanceRefresh.normalize(performancePingUpdateMs);
        performanceFpsBracket = performanceHudBracket(performanceFpsBracket);
        performanceFpsPrefix = performanceHudText(performanceFpsPrefix, "FPS: ", 32);
        performanceFpsSuffix = performanceHudText(performanceFpsSuffix, "", 32);
        performanceFpsFormat = performanceHudText(performanceFpsFormat, "#fps", 48);
        performanceFpsLabelColor &= 0xFFFFFF; performanceFpsValueColor &= 0xFFFFFF; performanceFpsBackgroundColor &= 0xFFFFFF;
        performanceFpsTextOpacity = performanceHudOpacity(performanceFpsTextOpacity, 1f);
        performanceFpsBackgroundOpacity = performanceHudOpacity(performanceFpsBackgroundOpacity, 0f);
        performanceTpsDecimals = Math.clamp(performanceTpsDecimals, 0, 3);
        performanceTpsBracket = performanceHudBracket(performanceTpsBracket);
        performanceTpsPrefix = performanceHudText(performanceTpsPrefix, "TPS: ", 32);
        performanceTpsSuffix = performanceHudText(performanceTpsSuffix, "", 32);
        performanceTpsFormat = performanceHudText(performanceTpsFormat, "#tps", 48);
        performanceTpsLabelColor &= 0xFFFFFF; performanceTpsValueColor &= 0xFFFFFF; performanceTpsBackgroundColor &= 0xFFFFFF;
        performanceTpsTextOpacity = performanceHudOpacity(performanceTpsTextOpacity, 1f);
        performanceTpsBackgroundOpacity = performanceHudOpacity(performanceTpsBackgroundOpacity, 0f);
        performancePingBracket = performanceHudBracket(performancePingBracket);
        performancePingPrefix = performanceHudText(performancePingPrefix, "Ping: ", 32);
        performancePingSuffix = performanceHudText(performancePingSuffix, "", 32);
        performancePingFormat = performanceHudText(performancePingFormat, "#pingms", 48);
        performancePingLabelColor &= 0xFFFFFF; performancePingValueColor &= 0xFFFFFF; performancePingBackgroundColor &= 0xFFFFFF;
        performancePingTextOpacity = performanceHudOpacity(performancePingTextOpacity, 1f);
        performancePingBackgroundOpacity = performanceHudOpacity(performancePingBackgroundOpacity, 0f);
        performanceCpsBracket = performanceHudBracket(performanceCpsBracket);
        performanceCpsPrefix = performanceHudText(performanceCpsPrefix, "", 32);
        performanceCpsSuffix = performanceHudText(performanceCpsSuffix, " CPS", 32);
        performanceCpsFormat = performanceHudText(performanceCpsFormat, "#left | #right", 48);
        performanceCpsLabelColor &= 0xFFFFFF; performanceCpsValueColor &= 0xFFFFFF; performanceCpsBackgroundColor &= 0xFFFFFF;
        performanceCpsTextOpacity = performanceHudOpacity(performanceCpsTextOpacity, 1f);
        performanceCpsBackgroundOpacity = performanceHudOpacity(performanceCpsBackgroundOpacity, .45f);
        performanceKeystrokesTextColor &= 0xFFFFFF;
        performanceKeystrokesPressedTextColor &= 0xFFFFFF;
        performanceKeystrokesBackgroundColor &= 0xFFFFFF;
        performanceKeystrokesPressedColor &= 0xFFFFFF;
        performanceKeystrokesTextOpacity = performanceHudOpacity(performanceKeystrokesTextOpacity, 1f);
        performanceKeystrokesBackgroundOpacity = performanceHudOpacity(performanceKeystrokesBackgroundOpacity, .5f);
        performanceKeystrokesPressedOpacity = performanceHudOpacity(performanceKeystrokesPressedOpacity, .9f);
    }

    private static final java.util.Map<Field, Object> DEFAULT_SETTINGS = captureDefaults();

    private static java.util.Map<Field, Object> captureDefaults() {
        var defaults = new java.util.LinkedHashMap<Field, Object>();
        try {
            for (Field field : ConfigManager.class.getFields()) {
                int modifiers = field.getModifiers();
                if (Modifier.isStatic(modifiers) && !Modifier.isTransient(modifiers) && !Modifier.isFinal(modifiers)) {
                    defaults.put(field, copyDefault(field.get(null)));
                }
            }
        } catch (IllegalAccessException error) { throw new IllegalStateException("Could not capture setting defaults", error); }
        return defaults;
    }

    private static Object copyDefault(Object value) {
        return switch (value) {
            case Object[] array -> array.clone();
            case float[] array -> array.clone();
            case java.util.EnumMap<?, ?> map -> map.clone();
            case null, default -> value;
        };
    }

    /** Reset only the exact fields or explicitly named field families owned by the module. */
    public static void resetSettings(String... selectors) {
        var selected = new java.util.LinkedHashSet<Field>();
        for (String selector : selectors) {
            boolean prefix = selector.endsWith("*");
            String name = prefix ? selector.substring(0, selector.length() - 1) : selector;
            if (name.isEmpty()) throw new IllegalArgumentException("Empty reset selector");
            boolean matched = false;
            for (Field field : DEFAULT_SETTINGS.keySet()) {
                if (prefix ? field.getName().startsWith(name) : field.getName().equals(name)) {
                    selected.add(field);
                    matched = true;
                }
            }
            if (!matched) throw new IllegalArgumentException("Unknown reset settings: " + selector);
        }
        try {
            for (Field field : selected) field.set(null, copyDefault(DEFAULT_SETTINGS.get(field)));
        } catch (IllegalAccessException error) { throw new IllegalStateException("Could not reset settings", error); }
        requestSave();
    }

    private ConfigManager() {}

    private static int readAutoClickCps(com.google.gson.JsonObject settings, String side, int fallback) {
        String prefix = "autoClicker" + side;
        if (!settings.has(prefix + "Cps")) {
            int legacy = readNumber(settings, "autoClickerCps", fallback);
            int minimum = readNumber(settings, prefix + "Min", legacy);
            int maximum = readNumber(settings, prefix + "Max", minimum);
            fallback = (Math.clamp(minimum, 1, AutoClick.MAX_CPS) + Math.clamp(maximum, 1, AutoClick.MAX_CPS) + 1) / 2;
        }
        return fallback;
    }

    public static void normalizeAutoClicker() {
        autoClickerLeftCps = Math.clamp(autoClickerLeftCps, 5, AutoClick.MAX_CPS);
        autoClickerRightCps = Math.clamp(autoClickerRightCps, 5, AutoClick.MAX_CPS);
        autoClickerJitter = Math.clamp(autoClickerJitter, 1, 3);
    }

    private static int readNumber(com.google.gson.JsonObject settings, String key, int fallback) {
        return settings.get(key) instanceof com.google.gson.JsonPrimitive value && value.isNumber()
            ? value.getAsInt() : fallback;
    }

    private static String readCooldownDisplay(JsonObject settings) {
        if (settings.get("itemCooldownDisplay") instanceof com.google.gson.JsonPrimitive mode && mode.isString()) {
            String value = mode.getAsString();
            if (value.equals("text") || value.equals("both") || value.equals("background")) return value;
        }
        if (new com.google.gson.JsonPrimitive(true).equals(settings.get("itemCooldownBackgroundOnly"))) return "background";
        return new com.google.gson.JsonPrimitive(true).equals(settings.get("itemCooldownHighlight")) ? "both" : "text";
    }

    public static int getSyncRefreshIntervalSeconds() {
        return Math.clamp(syncRefreshIntervalSeconds, 30, 7200);
    }

    public static int getSyncServerPort() {
        return syncServerPort >= 1 && syncServerPort <= 65535 ? syncServerPort : (syncServerHttps ? 443 : 80);
    }

    public static int getSyncP2pPort() { return syncP2pPort>=0&&syncP2pPort<=65535?syncP2pPort:0; }

    public static void loadConfig() {
        separateDeviceConfig = ClientEdition.hasCheating();
        load(CosmeticsConfigDir.getCosmeticsConfigDir().resolve("config.json"));
        RemoteServerConfig.init(CosmeticsConfigDir.getCosmeticsConfigDir().resolve("customremoteserver.json"));
    }

    private static boolean separateDeviceConfig;

    public static UiFonts.Preference fontPreference(UiFonts.Profile profile) {
        return switch (profile) {
            case CHINESE -> uiFontChinese;
            case ENGLISH -> uiFontEnglish;
            case SETTINGS -> uiFontSettings.path().isBlank()
                ? new UiFonts.Preference(UiFonts.BUILTIN_FONT, uiFontSettings.bold(), uiFontSettings.style())
                : uiFontSettings;
            case DEFAULT -> new UiFonts.Preference(uiFontPath, uiFontBold,
                new UiFonts.Style(uiFontSize, uiFontSpacing, uiFontOversample,
                    uiFontBaseline, uiFontShadow, uiFontLinearSampling, uiFontFractionalMetrics));
        };
    }

    public static void setFontPreference(UiFonts.Profile profile, UiFonts.Preference preference) {
        switch (profile) {
            case CHINESE -> uiFontChinese = preference;
            case ENGLISH -> uiFontEnglish = preference;
            case SETTINGS -> uiFontSettings = preference;
            case DEFAULT -> {
                uiFontPath = preference.path();
                uiFontBold = preference.bold();
                var style = preference.style();
                uiFontSize = style.size();
                uiFontSpacing = style.spacing();
                uiFontOversample = style.oversample();
                uiFontBaseline = style.baseline();
                uiFontShadow = style.shadow();
                uiFontLinearSampling = style.linearSampling();
                uiFontFractionalMetrics = style.fractionalMetrics();
            }
        }
    }

    static void load(Path path) {
        boolean legacyMainExists = Files.exists(path);
        if (!legacyMainExists && (!separateDeviceConfig
                || !DeviceConfig.exists(path.getParent()))) {
            loadBlockingLists(path);
            return;
        }
        try {
            JsonObject root = legacyMainExists
                ? JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject()
                : new JsonObject();
            JsonObject settings = legacyMainExists ? root.getAsJsonObject("settings") : new JsonObject();
            if (settings == null) return;
            boolean migrateDevice = separateDeviceConfig && restoreDeviceSettings(path.getParent(), settings);
            for (var profile : UiFonts.Profile.values()) {
                setFontPreference(profile, UiFonts.Preference.EMPTY);
            }
            useFontInGame = false;
            for (Field field : ConfigManager.class.getFields()) {
                if (!Modifier.isStatic(field.getModifiers()) || Modifier.isTransient(field.getModifiers()) || !settings.has(field.getName())
                        || settings.get(field.getName()).isJsonNull()) continue;
                try {
                    Object value = GSON.fromJson(settings.get(field.getName()), field.getGenericType());
                    if (value instanceof Double number && !Double.isFinite(number)) continue;
                    field.set(null, value);
                } catch (RuntimeException | IllegalAccessException e) {
                    LOGGER.warn("Ignoring invalid setting {}", field.getName());
                }
            }
            hudLayout.values().removeIf(java.util.Objects::isNull);
            normalizePaperDollSettings();
            normalizePerformanceHudSettings();
            avatarSizePercent = Math.clamp(avatarSizePercent, 50, 200);
            if (!settings.has("avatarPosition")) {
                avatarPosition = new com.google.gson.JsonPrimitive(true).equals(settings.get("avatarLeftOfNametag"))
                    ? AvatarPosition.LEFT : AvatarPosition.ABOVE;
            } else if (!(settings.get("avatarPosition") instanceof com.google.gson.JsonPrimitive position && position.isString())
                    || avatarPosition == null) avatarPosition = AvatarPosition.ABOVE;
            miningProfitItems=miningProfitItems.stream().filter(java.util.Objects::nonNull)
                .map(com.customcosmetics.features.hud.ProfitCatalog::savedItemId).collect(java.util.stream.Collectors.toUnmodifiableSet());
            profitTrackerCategories=profitTrackerCategories.stream().filter(java.util.Objects::nonNull)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
            profitTrackerIdleSeconds=Math.clamp(profitTrackerIdleSeconds,15,120);
            profitTrackerBazaarPrice="instant_buy".equals(profitTrackerBazaarPrice) ? "instant_buy" : "instant_sell";
            if (!settings.has("profitTrackerFullTotals") || settings.get("profitTrackerFullTotals").isJsonNull())
                profitTrackerFullTotals=miningProfitFullValues;
            if(accessories==null)accessories=com.customcosmetics.features.accessories.AccessoriesSettings.NONE;
            uiThemeMode = "dark".equals(uiThemeMode) ? "dark" : "light";
            uiGlassOpacity = Math.clamp(uiGlassOpacity, 0, com.customcosmetics.gui.UiTheme.MAX_GLASS_OPACITY);
            uiLanguage=com.customcosmetics.gui.UiText.normalize(uiLanguage);
            try { if (uiFontPath == null || uiFontPath.length() > 4096 || !uiFontPath.isEmpty()
                    && java.nio.file.Path.of(uiFontPath).getFileName() == null) uiFontPath = ""; }
            catch (java.nio.file.InvalidPathException invalid) { uiFontPath = ""; }
            if (useFontInGame && readNumber(root, "version", 1) < 4 && uiFontPath.isBlank()
                    && uiFontEnglish.path().isBlank() && uiFontChinese.path().isBlank()) {
                // Old defaults enabled the switch even before a game font was selected.
                useFontInGame = false;
                requestSave();
            }
            uiFontCoverage = FontCoverage.normalizeMode(uiFontCoverage);
            uiFontCharacters = FontCoverage.normalizeCharacters(uiFontCharacters);
            fullscreenStyle = "borderless".equals(fullscreenStyle) ? "borderless" : "vanilla";
            windowTitle = com.customcosmetics.features.window.WindowAppearance.normalizeTitle(windowTitle);
            freecamSpeed = com.customcosmetics.features.map.Freecam.validSpeed(freecamSpeed);
            freecamVerticalSpeed = com.customcosmetics.features.map.Freecam.validSpeed(freecamVerticalSpeed);
            hitColor &= 0xFFFFFF;
            hitOpacity = Float.isFinite(hitOpacity) ? Math.clamp(hitOpacity, 0, 1) : 0.5f;
            hitColorChromaSpeed = Math.clamp(hitColorChromaSpeed, 1, 100);
            textReplacements = com.customcosmetics.features.text.TextReplacements.normalize(textReplacements);
            com.customcosmetics.features.text.TextReplacements.setRules(textReplacements);
            inventoryDimPercent = Math.clamp(inventoryDimPercent, 0, 100);
            uiFontOversample = Math.clamp(uiFontOversample, 1, com.customcosmetics.gui.UiFonts.MAX_SAMPLING);
            uiFontBaseline = Float.isFinite(uiFontBaseline) ? Math.clamp(uiFontBaseline, -2, 2) : 0;
            uiFontShadow = Float.isFinite(uiFontShadow) ? Math.clamp(uiFontShadow, 0, 2) : com.customcosmetics.gui.UiFonts.DEFAULT_SHADOW;
            uiFontSize = Float.isFinite(uiFontSize) ? Math.clamp(uiFontSize, 7, 12) : 9;
            uiFontSpacing = Float.isFinite(uiFontSpacing) ? Math.clamp(uiFontSpacing, -1, 2) : 0;
            uiAccentColor&=0xFFFFFF;
            damageSplashStyle=com.customcosmetics.features.damage.DamageAnimation.normalize(damageSplashStyle);
            damageSplashColorMode=com.customcosmetics.features.damage.DamageColors.normalize(damageSplashColorMode);
            damageSplashRainbowSpeed=com.customcosmetics.features.damage.DamageColors.speed(damageSplashRainbowSpeed);
            snaplookPerspective=com.customcosmetics.features.camera.Snaplook.normalize(snaplookPerspective);
            damageSplashSymbol=com.customcosmetics.features.damage.DamageText.symbol(damageSplashSymbol);
            damageSplashSeparator=damageSplashSeparator!=null&&java.util.List.of("none","comma","space","underscore").contains(damageSplashSeparator)?damageSplashSeparator:"comma";
            damageSplashSize=com.customcosmetics.features.damage.DamageAnimation.bounded(damageSplashSize,1,.25,3);
            damageSplashDuration=com.customcosmetics.features.damage.DamageAnimation.bounded(damageSplashDuration,1.2,.3,3);
            damageSplashStartColor&=0xFFFFFF;damageSplashEndColor&=0xFFFFFF;
            nickTweaksNickChanger = NicknameLimit.limit(nickTweaksNickChanger);
            nickTweaksPrefix = NicknameLimit.limitPrefix(nickTweaksPrefix);
            nickTweaksSuffix = NicknameLimit.limitPrefix(nickTweaksSuffix);
            nickTweaksPrefixColor = com.customcosmetics.features.nickname.NicknameAffixes.normalizeColor(nickTweaksPrefixColor);
            nickTweaksSuffixColor = com.customcosmetics.features.nickname.NicknameAffixes.normalizeColor(nickTweaksSuffixColor);
            nickTweaksRankType = com.customcosmetics.features.nickname.RankSettings.normalizeType(nickTweaksRankType);
            nickTweaksRankTagColor = com.customcosmetics.features.nickname.RankSettings.normalizeTagColor(nickTweaksRankTagColor);
            nickTweaksRankPlusColor = com.customcosmetics.features.nickname.RankSettings.PlusColor.parse(nickTweaksRankPlusColor).id();
            nickTweaksBlockedPlayers = com.customcosmetics.config.PlayerBlocklist.normalize(nickTweaksBlockedPlayers);
            accessoriesBlockedPlayers = PlayerBlocklist.normalize(accessoriesBlockedPlayers);
            capeBlockedPlayers = PlayerBlocklist.normalize(capeBlockedPlayers);
            skinBlockedPlayers = PlayerBlocklist.normalize(skinBlockedPlayers);
            otherPlayerSkinMode = com.customcosmetics.features.skins.SkinRules.mode(otherPlayerSkinMode);
            nickHiderPrefix = com.customcosmetics.features.nickname.NickHider.prefix(nickHiderPrefix);
            com.customcosmetics.features.nickname.SkyBlockLevel.normalizeConfig();
            purseDisplayOffset = com.customcosmetics.features.hud.PurseDisplay.normalizeOffset(purseDisplayOffset);
            itemCooldownDecimals = com.customcosmetics.features.hud.ItemCooldown.normalizeDecimals(itemCooldownDecimals);
            itemCooldownDisplay = readCooldownDisplay(settings);
            itemCooldownX = Math.clamp(itemCooldownX, -24, 24);
            itemCooldownY = Math.clamp(itemCooldownY, -24, 24);
            itemCooldownLeftX = Math.clamp(readNumber(settings, "itemCooldownLeftX", readNumber(settings, "itemCooldownX", 0)), -24, 24);
            itemCooldownLeftY = Math.clamp(readNumber(settings, "itemCooldownLeftY", readNumber(settings, "itemCooldownY", 0)), -24, 24);
            itemCooldownColor &= 0xFFFFFF;
            itemCooldownBackgroundColor = readNumber(settings, "itemCooldownBackgroundColor",
                readNumber(settings, "itemCooldownColor", 0xFFFF55)) & 0xFFFFFF;
            nickHiderSelfAlias = com.customcosmetics.features.nickname.NickHider.selfAlias(nickHiderSelfAlias);
            nickHiderSelfSkinMode = com.customcosmetics.features.skins.LocalSkins.selfMaskMode(nickHiderSelfSkinMode);
            smolLimbSwingSpeed = Math.clamp(smolLimbSwingSpeed, 0.5, 5.0);
            playerSizeX=com.customcosmetics.features.playersize.PlayerSizeSettings.bounded(playerSizeX);
            playerSizeY=com.customcosmetics.features.playersize.PlayerSizeSettings.bounded(playerSizeY);
            playerSizeZ=com.customcosmetics.features.playersize.PlayerSizeSettings.bounded(playerSizeZ);
            creatureModel=com.customcosmetics.features.creature.CreatureModels.parse(creatureModel).id;
            syncRefreshIntervalSeconds = getSyncRefreshIntervalSeconds();
            syncP2pPort=getSyncP2pPort();
            Set<String> availableModules = java.util.Arrays.stream(com.customcosmetics.features.gameplay.GameplayModule.values())
                .map(Enum::name).collect(java.util.stream.Collectors.toUnmodifiableSet());
            gameplayModules = gameplayModules == null ? Set.of() : gameplayModules.stream()
                .filter(name -> name != null && availableModules.contains(name))
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
            if (gameplayHudScales == null) gameplayHudScales = new float[0];
            if (trevorColors == null) trevorColors = java.util.Map.of();
            trevorCallDelay = Math.clamp(trevorCallDelay, 0, 5);
            trevorAcceptDelay = Math.clamp(trevorAcceptDelay, 0, 5);
            trevorCallEarly = Double.isFinite(trevorCallEarly) ? Math.clamp(trevorCallEarly, 0, 5) : 2;
            secretAuraRange = Math.clamp(secretAuraRange, 2.1, 6.5);
            secretAuraSkullRange = Math.clamp(secretAuraSkullRange, 2.1, 4.7);
            secretAuraBossRange = Math.clamp(secretAuraBossRange, 2.1, 6.5);
            secretAuraFov = Math.clamp(secretAuraFov, 10, 360);
            secretAuraDelay = Math.clamp(secretAuraDelay, 100, 4000);
            secretAuraSlot = Math.clamp(secretAuraSlot, 1, 9);
            secretAuraSwap = Math.clamp(secretAuraSwap, 0, 2);
            chocolateDelay = Math.clamp(chocolateDelay, 50, 1500);
            chocolateUpgradeDelay = Math.clamp(chocolateUpgradeDelay, 300, 2000);
            carnivalShotDelay = Math.clamp(carnivalShotDelay, 50, 500);
            spookDelay = Math.clamp(spookDelay, 0, 10);
            if (scannerOptions == null) scannerOptions = new java.util.EnumMap<>(com.customcosmetics.features.gameplay.WorldScannerSettings.Target.class);
            gameplayKeybinds = com.customcosmetics.features.gameplay.GameplayKeybinds.normalize(gameplayKeybinds);
            autoLeapTriggers = autoLeapTriggers == null ? Set.of() : Set.copyOf(autoLeapTriggers);
            autoLeapNames = autoLeapNames == null ? java.util.Map.of() : java.util.Map.copyOf(autoLeapNames);
            autoLeapClasses = autoLeapClasses == null ? java.util.Map.of() : java.util.Map.copyOf(autoLeapClasses);
            autoLeapPresets = autoLeapPresets == null ? java.util.Map.of() : java.util.Map.copyOf(autoLeapPresets);
            fastLeapTriggers = fastLeapTriggers == null ? Set.of() : Set.copyOf(fastLeapTriggers);
            fastLeapNames = fastLeapNames == null ? java.util.Map.of() : java.util.Map.copyOf(fastLeapNames);
            fastLeapClasses = fastLeapClasses == null ? java.util.Map.of() : java.util.Map.copyOf(fastLeapClasses);
            autoLeapDelay = Math.clamp(autoLeapDelay, 0, 10);
            secretSwapSlot = Math.clamp(secretSwapSlot, 1, 9);
            secretInteractDelay = Math.clamp(secretInteractDelay, 0, 5);
            refillPercent = Math.clamp(refillPercent, 5, 95);
            refillIntervalSeconds = Math.clamp(refillIntervalSeconds, 1, 60);
            trajectoryTicks = Math.clamp(trajectoryTicks, 1, 120);
            trajectoryLineWidth = Math.clamp(trajectoryLineWidth, .1, 5);
            trajectoryBoxSize = Math.clamp(trajectoryBoxSize, .5, 3);
            trajectoryPlaneSize = Math.clamp(trajectoryPlaneSize, .1, 5);
            crystalDelay = Math.clamp(crystalDelay, 1, 20);
            crystalRange = Math.clamp(crystalRange, 1, 5);
            terminalDelayMs = Math.clamp(terminalDelayMs, 0, 2000);
            terminalAuraFov = Math.clamp(terminalAuraFov, 10, 360);
            simonStartClicks = Math.clamp(simonStartClicks, 1, 10);
            simonStartDelay = Math.clamp(simonStartDelay, 50, 1250);
            simonRotation = Math.clamp(simonRotation, 0, 2);
            simonRotationTime = Math.clamp(simonRotationTime, 50, 500);
            simonHintOpacity = Math.clamp(simonHintOpacity, 0, 1);
            terminalLeapDelaySeconds = Math.clamp(terminalLeapDelaySeconds, .1, 5);
            terminalRange = Math.clamp(terminalRange, 0, 4);
            relicDelayMs = Math.clamp(relicDelayMs, 50, 1000);
            relicRange = Math.clamp(relicRange, 1, 4.5);
            simonDelayMs = Math.clamp(simonDelayMs, 50, 500);
            arrowDelayMs = Math.clamp(arrowDelayMs, 70, 500);
            arrowRange = Math.clamp(arrowRange, 2.1, 6.5);
            doorRetryMs = Math.clamp(doorRetryMs, 100, 2000);
            doorAuraRange = Math.clamp(doorAuraRange, 2, 6);
            corpseLineWidth = Math.clamp(corpseLineWidth, 1, 10);
            pestEspThickness = Math.clamp(pestEspThickness, 1, 10);
            fastLeapTarget = fastLeapTarget != null && fastLeapTarget.matches("[A-Za-z0-9_]{1,16}") ? fastLeapTarget : "";
            autoClickerLeftCps = readAutoClickCps(settings, "Left", autoClickerLeftCps);
            autoClickerRightCps = readAutoClickCps(settings, "Right", autoClickerRightCps);
            normalizeAutoClicker();
            autoI4RotationTime = Math.clamp(autoI4RotationTime, 0, 250);
            autoI4SwapOrder = Math.clamp(autoI4SwapOrder, 0, 1);
            autoI4LeapPriority = Math.clamp(autoI4LeapPriority, 0, 3);
            bookCombineResultDelay = Math.clamp(bookCombineResultDelay, 2, 40);
            experimentMinDelay = Math.clamp(experimentMinDelay, 100, 1000);
            experimentMaxDelay = Math.clamp(experimentMaxDelay, experimentMinDelay, 1000);
            experimentSerums = Math.clamp(experimentSerums, 0, 3);
            harpClickDelay = Math.clamp(harpClickDelay, 0, 5);
            hideNearbyPlayersRadius = Math.clamp(hideNearbyPlayersRadius, 0, 32);
            motionBlurStrength = Float.isFinite(motionBlurStrength) ? Math.clamp(motionBlurStrength, 0, 2) : 1;
            zoomFactor = Double.isFinite(zoomFactor) ? Math.clamp(zoomFactor, 1.25, 16) : 4;
            if (settings.has("zoomSmoothing") && !settings.has("zoomInSeconds") && !settings.has("zoomOutSeconds")) {
                try {
                    double legacy = settings.get("zoomSmoothing").getAsDouble();
                    if (Double.isFinite(legacy)) zoomInSeconds = zoomOutSeconds = legacy;
                } catch (IllegalStateException | UnsupportedOperationException | NumberFormatException ignored) {
                    // Keep the default durations when the old value cannot be read.
                }
            }
            zoomInSeconds = Math.clamp(zoomInSeconds, 0, 2);
            zoomOutSeconds = Math.clamp(zoomOutSeconds, 0, 2);
            nickTweaksChromaStartHue = Double.isFinite(nickTweaksChromaStartHue) ? Math.clamp(nickTweaksChromaStartHue, 0, 1) : 0;
            nickTweaksChromaSpeed = Math.clamp(nickTweaksChromaSpeed, 0.0, 8.0);
            nickTweaksChromaSize = Math.clamp(nickTweaksChromaSize, 0.1, 12.0);
            nickTweaksChromaChroma = Math.clamp(nickTweaksChromaChroma, 0.0, 0.4);
            nickTweaksChromaLightness = Math.clamp(nickTweaksChromaLightness, 0.2, 1.0);
            nickTweaksGradientStyle = com.customcosmetics.features.nickname.NicknameGradient.normalizeStyle(nickTweaksGradientStyle);
            nickTweaksGradientSegments = com.customcosmetics.features.nickname.NicknameSegments.normalize(nickTweaksGradientSegments);
            nickTweaksShimmerSpeed = Double.isFinite(nickTweaksShimmerSpeed) ? Math.clamp(nickTweaksShimmerSpeed, 0, 4) : 1;
            nickTweaksShimmerSize = com.customcosmetics.features.nickname.NicknameGradient.normalizeSize(nickTweaksShimmerSize);
            nickTweaksShimmerInterval = com.customcosmetics.features.nickname.NicknameGradient.normalizeInterval(nickTweaksShimmerInterval);
            clampAnimations();
            partyEspStyle=java.util.Set.of("none","fill","outline","both").contains(partyEspStyle)?partyEspStyle:"outline";
            partyNametagStyle=com.customcosmetics.features.party.SharingNametag.normalize(partyNametagStyle);
            partyEspOpacity=Math.clamp(partyEspOpacity,.05,.75);partyEspLineWidth=Math.clamp(partyEspLineWidth,.5,4);
            waypointMaxRendered=Math.clamp(waypointMaxRendered,16,256);
            waypointMaxDistance=Math.clamp(waypointMaxDistance,0,2048);
            waypointMarkerSize=Double.isFinite(waypointMarkerSize)?Math.clamp(waypointMarkerSize,.5,2):1;
            waypointOpacity=Double.isFinite(waypointOpacity)?Math.clamp(waypointOpacity,.1,.85):.5;
            waypointActivationRadius=Double.isFinite(waypointActivationRadius)?Math.clamp(waypointActivationRadius,1,10):1.5;
            waypointLineWidth=Double.isFinite(waypointLineWidth)?Math.clamp(waypointLineWidth,1,15):5;
            partyNametagMode=com.customcosmetics.features.party.PartyNametagScale.mode(partyNametagMode);
            partyNametagSize=com.customcosmetics.features.party.PartyNametagScale.size(partyNametagSize);
            partyNametagHideDistance=com.customcosmetics.features.party.PartyDisplayRange.normalize(partyNametagHideDistance);
            partyMaxDisplayDistance=com.customcosmetics.features.party.PartyDisplayRange.normalize(partyMaxDisplayDistance);
            if(!settings.has("locationVisualsVersion")||locationVisualsVersion<1){
                locationEspEnabled=partyEspEnabled;locationChamsEnabled=sharingChamsEnabled;
                locationEspStyle=partyEspStyle;locationEspColor=partyEspColor;locationEspOpacity=partyEspOpacity;locationEspLineWidth=partyEspLineWidth;
                locationFarMarkers=partyFarMarkers;locationShowNames=partyShowNames;locationNametagMode=partyNametagMode;locationNametagStyle=partyNametagStyle;
                locationNametagSize=partyNametagSize;locationNametagHideDistance=partyNametagHideDistance;locationMaxDisplayDistance=partyMaxDisplayDistance;locationVisualsVersion=1;
            }
            locationEspStyle=java.util.Set.of("none","fill","outline","both").contains(locationEspStyle)?locationEspStyle:"outline";
            locationEspColor&=0xFFFFFF;
            locationEspOpacity=Double.isFinite(locationEspOpacity)?Math.clamp(locationEspOpacity,.05,.75):.2;
            locationEspLineWidth=Double.isFinite(locationEspLineWidth)?Math.clamp(locationEspLineWidth,.5,4):1.5;
            locationNametagMode=com.customcosmetics.features.party.PartyNametagScale.mode(locationNametagMode);
            locationNametagStyle=com.customcosmetics.features.party.SharingNametag.normalize(locationNametagStyle);
            locationNametagSize=com.customcosmetics.features.party.PartyNametagScale.size(locationNametagSize);
            locationNametagHideDistance=com.customcosmetics.features.party.PartyDisplayRange.normalize(locationNametagHideDistance);
            locationMaxDisplayDistance=com.customcosmetics.features.party.PartyDisplayRange.normalize(locationMaxDisplayDistance);
            partyChatPrefix=com.customcosmetics.features.party.PartyChatRules.prefix(partyChatPrefix);
            partyChatSound=com.customcosmetics.features.party.PartyChatSound.sound(partyChatSound);
            partyChatSoundVolume=com.customcosmetics.features.party.PartyChatSound.volume(partyChatSoundVolume);
            partyChatSoundPitch=com.customcosmetics.features.party.PartyChatSound.pitch(partyChatSoundPitch);
            positionSharingMode=com.customcosmetics.features.party.PositionAudience.mode(positionSharingMode);
            positionSharingTargets=com.customcosmetics.features.party.PositionAudience.targets(positionSharingTargets);
            swordBlockingStyle = com.customcosmetics.features.blocking.BlockingStyle.parse(swordBlockingStyle).value();
            swordBlockingListMode = com.customcosmetics.features.blocking.BlockingRules.Mode.parse(swordBlockingListMode).value();
            swordBlockingBlacklist = com.customcosmetics.features.blocking.BlockingRules.sanitize(swordBlockingBlacklist);
            swordBlockingWhitelist = com.customcosmetics.features.blocking.BlockingRules.sanitize(swordBlockingWhitelist);
            if (legacyMainExists && readNumber(root, "version", 1) < 3 && settings.has("disabledModules")
                    && !FeatureModules.enabled(FeatureModules.Feature.NICK)) {
                FeatureModules.set(FeatureModules.Feature.RANK, false);
                requestSave();
            }
            if (legacyMainExists && readNumber(root, "version", 1) < 2) {
                uiThemeMode = "light";
                uiGlassTheme = true;
                requestSave();
            }
            if (migrateDevice) requestSave();
        } catch (IOException | RuntimeException e) {
            LOGGER.error("Failed to read config {}", path, e);
        } finally {
            loadBlockingLists(path);
        }
    }

    private static boolean restoreDeviceSettings(Path directory, JsonObject settings) {
        try {
            var device = DeviceConfig.read(directory);
            return DeviceConfig.restoreStartup(directory, settings, device);
        } catch (IOException | RuntimeException error) {
            LOGGER.error("Could not read Device settings", error);
            return false;
        }
    }
    private static void loadBlockingLists(Path main){
        Path lists=SwordBlockingLists.path(main);
        SwordBlockingLists.apply(SwordBlockingLists.capture());
        try{
            if(Files.exists(lists))SwordBlockingLists.apply(SwordBlockingLists.read(lists));
            else{var migrated=SwordBlockingLists.capture();SwordBlockingLists.write(lists,migrated);SwordBlockingLists.apply(migrated);}
        }catch(IOException|RuntimeException error){LOGGER.error("Sword blocking lists {} were retained unchanged; using legacy/default lists. Saving will back up a damaged file before replacement.",lists,error);}
    }

    private record SaveRequest(Path path, JsonObject snapshot,SwordBlockingLists.Data lists) {}
    private static final java.util.concurrent.ExecutorService WRITER=java.util.concurrent.Executors.newSingleThreadExecutor(task->{
        var thread=new Thread(task,"CustomSkyBlock-config-writer");thread.setDaemon(true);return thread;
    });
    private static SaveRequest queuedSave;
    private static boolean writing;

    public static synchronized void saveConfig() {
        queueSave(CosmeticsConfigDir.getCosmeticsConfigDir().resolve("config.json"));
        pendingSaveAt = 0;
    }

    static synchronized void queueSave(Path path) {
        var snapshot=snapshot();if(snapshot==null)return;
        queuedSave=new SaveRequest(path,snapshot,SwordBlockingLists.capture());
        if(writing)return;
        writing=true;
        WRITER.execute(()->{
            while(true){
                SaveRequest request;
                synchronized(ConfigManager.class){
                    request=queuedSave;queuedSave=null;
                    if(request==null){writing=false;return;}
                }
                write(request.path(),request.snapshot(),request.lists());
            }
        });
    }

    /** Only shutdown waits for queued saves; editing never waits for the filesystem. */
    public static void awaitPendingSaves() {
        try { WRITER.submit(()->{}).get(); }
        catch(InterruptedException interrupted){Thread.currentThread().interrupt();}
        catch(java.util.concurrent.ExecutionException failure){LOGGER.error("Failed to finish config saves",failure);}
    }

    static void save(Path path) {
        var snapshot=snapshot();if(snapshot!=null)write(path,snapshot,SwordBlockingLists.capture());
    }
    private static JsonObject snapshot() {
        try {
            nickTweaksNickChanger = NicknameLimit.limit(nickTweaksNickChanger);
            nickTweaksPrefix = NicknameLimit.limitPrefix(nickTweaksPrefix);
            nickTweaksSuffix = NicknameLimit.limitPrefix(nickTweaksSuffix);
            nickTweaksPrefixColor = com.customcosmetics.features.nickname.NicknameAffixes.normalizeColor(nickTweaksPrefixColor);
            nickTweaksSuffixColor = com.customcosmetics.features.nickname.NicknameAffixes.normalizeColor(nickTweaksSuffixColor);
            JsonObject settings = new JsonObject();
            for (Field field : ConfigManager.class.getFields()) {
                if (Modifier.isStatic(field.getModifiers()) && !Modifier.isTransient(field.getModifiers())&&!SwordBlockingLists.separate(field.getName())) {
                    settings.add(field.getName(), GSON.toJsonTree(field.get(null)));
                }
            }
            JsonObject root = new JsonObject();
            root.addProperty("version", CONFIG_VERSION);root.add("settings", settings);return root;
        } catch(IllegalAccessException error){LOGGER.error("Failed to capture config",error);return null;}
    }
    private static void write(Path path,JsonObject root,SwordBlockingLists.Data lists) {
        try {
            if (separateDeviceConfig) {
                var settings = root.getAsJsonObject("settings").deepCopy();
                var device = DeviceConfig.takeLocal(settings);
                try {
                    DeviceConfig.merge(path.getParent(), device);
                    root.add("settings", settings);
                } catch (IOException | RuntimeException error) {
                    LOGGER.error("Could not save Device settings. Keeping Auto I4 settings in the main config.", error);
                }
            }
            // Persist the lists first: never discard the only legacy copy after a list-write failure.
            SwordBlockingLists.write(SwordBlockingLists.path(path),lists);
            Files.createDirectories(path.getParent());
            Path temporary = path.resolveSibling(path.getFileName() + ".tmp");
            Files.writeString(temporary, GSON.toJson(root), StandardCharsets.UTF_8);
            try {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | RuntimeException e) {
            LOGGER.error("Failed to save config {}", path, e);
        }
    }

    public static synchronized void requestSave() {
        pendingSaveAt = System.currentTimeMillis() + 750;
    }

    public static void clampAnimations() {
        animationItemScale = Math.clamp(animationItemScale, 0.1, 2.5);
        animationX = Math.clamp(animationX, -2, 2); animationY = Math.clamp(animationY, -2, 2); animationZ = Math.clamp(animationZ, -2, 2);
        animationRotationX = Math.clamp(animationRotationX, -50, 50);
        animationRotationY = Math.clamp(animationRotationY, -50, 50);
        animationRotationZ = Math.clamp(animationRotationZ, -50, 50);
        animationSwingX = Math.clamp(animationSwingX, 0, 2); animationSwingY = Math.clamp(animationSwingY, 0, 2); animationSwingZ = Math.clamp(animationSwingZ, 0, 2);
        animationSwingSpeed = Math.clamp(animationSwingSpeed, -2, 1);
    }

    public static void resetAnimations() {
        animationsEnabled = true; animationItemScale = 1;
        animationX = animationY = animationZ = 0;
        animationRotationX = animationRotationY = animationRotationZ = 0;
        animationSwingX = animationSwingY = animationSwingZ = 1;
        animationSwingSpeed = 0;
        animationDisableHandMove = animationDisableEquip = animationDisableSwing = animationTerminatorOnly = animationIgnoreHaste = false;
    }

    public static synchronized void flushPendingSave() {
        if (pendingSaveAt != 0 && System.currentTimeMillis() >= pendingSaveAt) saveConfig();
    }
}
