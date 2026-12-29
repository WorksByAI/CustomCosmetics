// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import com.mojang.blaze3d.platform.InputConstants;
import com.customcosmetics.compatibility.ClientInput;
import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.client.ModErrors;
import static com.customcosmetics.client.ModErrors.Key.PROFIT_TRACKER;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.animations.PresenceWorld;
import com.customcosmetics.gui.ProfitTrackerScreen;
import com.customcosmetics.gui.ThemedScreen;
import com.customcosmetics.gui.UiText;
import com.customcosmetics.utils.MessageUtils;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import com.customcosmetics.features.shortcuts.CsbKeybinds;
import net.fabricmc.fabric.api.client.rendering.v1.hud.*;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import java.util.*;
import java.util.regex.Pattern;

public final class ProfitTracker {
    public static final List<String> GEMSTONE_TIERS = List.of("DEFAULT", "ROUGH", "FLAWED", "FINE", "FLAWLESS");
    public record Row(ProfitCatalog.Item item, double quantity, double value, boolean priced) {}
    private static final int ACTIVITY_COUNT = ProfitCatalog.Category.values().length;
    private static final ProfitLedger LEDGER = new ProfitLedger(ProfitTracker::selected);
    private static final ProfitInventory INVENTORY = new ProfitInventory();
    private static final ProfitDungeonRewards DUNGEON_REWARDS = new ProfitDungeonRewards();
    private static final ProfitUptime UPTIME = new ProfitUptime();
    private static final ProfitPurse PURSE = new ProfitPurse();
    private static final ProfitChatDrops CHAT_DROPS = new ProfitChatDrops();
    private static final Pattern SACK_WINDOW = Pattern.compile("\\(Last ([0-9]{1,9})s\\.?\\)\\.?\\s*$");
    private static ProfitMarket.Snapshot bazaar = ProfitMarket.Snapshot.EMPTY, auction = ProfitMarket.Snapshot.EMPTY;
    private static ProfitCatalog.Catalog pendingCatalog;
    private static boolean catalogLoading, catalogCacheChecked, catalogOnlineChecked;
    private static int catalogRevision;
    private static long marketRevision;
    private static long ignoreSacksUntil, nextBazaar, nextAuction, nextHud;
    private static boolean active, fetchingBazaar, fetchingAuction, dirty = true;
    private static boolean bazaarFailureReported, auctionFailureReported;
    private static KeyMapping toggleHud;
    private static Object lastConnection;
    private static net.minecraft.client.player.LocalPlayer lastPlayer;
    private ProfitTracker() {}

    public static void init() {
        toggleHud=CsbKeybinds.register("key.customcosmetics.profit_tracker_hud",
            InputConstants.UNKNOWN.getValue(),KeyMapping.Category.register(Identifier.fromNamespaceAndPath("customcosmetics","profit_tracker")));
        ClientReceiveMessageEvents.GAME.register(ProfitTracker::onGameMessage);
        ClientReceiveMessageEvents.GAME_CANCELED.register(ProfitTracker::onGameMessage);
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
            Identifier.fromNamespaceAndPath("customcosmetics","profit_tracker"), (graphics, tick) -> {
                var screen = ClientUiAccess.screen(Minecraft.getInstance());
                if (visible() && (screen==null || screen instanceof ChatScreen
                    || screen instanceof ThemedScreen themed && themed.keepsHudVisible()))
                    ModErrors.run(PROFIT_TRACKER,() -> ProfitTrackerHud.draw(graphics));
            });
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (ProfitInventory.isExternalContainer(screen)) {
                var transfer=ProfitPurse.menu(screen.getTitle().getString().toLowerCase(Locale.ROOT));
                if (enabled()) guardContainer(transfer,System.currentTimeMillis());
                ScreenEvents.remove(screen).register(removed -> {
                    if (enabled()) ModErrors.run(PROFIT_TRACKER,() -> guardContainer(transfer,System.currentTimeMillis()));
                });
            }
            if (screen instanceof ChatScreen) ScreenMouseEvents.allowMouseClick(screen).register((current,event) -> {
                if (event.button() != ClientInput.MOUSE_LEFT || !visible() || !ProfitTrackerHud.contains(event.x(),event.y())) return true;
                client.execute(() -> ModErrors.run(PROFIT_TRACKER,() -> ClientUiAccess.setScreen(client,new ProfitTrackerScreen(current))));
                return false;
            });
            if (screen instanceof AbstractContainerScreen<?> && screen instanceof ProfitTrackerHud.InventoryInput input) {
                ScreenMouseEvents.allowMouseClick(screen).register((current,event) -> ModErrors.orElse(PROFIT_TRACKER,() -> !input.csb$miningProfitClick(event),true));
                ScreenMouseEvents.allowMouseDrag(screen).register((current,event,dx,dy) -> ModErrors.orElse(PROFIT_TRACKER,() -> !input.csb$miningProfitDragging(event),true));
                ScreenMouseEvents.allowMouseRelease(screen).register((current,event) -> ModErrors.orElse(PROFIT_TRACKER,() -> !input.csb$miningProfitRelease(event.button()),true));
                ScreenMouseEvents.allowMouseScroll(screen).register((current,x,y,horizontal,vertical) -> ModErrors.orElse(PROFIT_TRACKER,() -> !input.csb$profitScroll(x,y,vertical),true));
                ScreenKeyboardEvents.allowKeyPress(screen).register((current,event) -> ModErrors.orElse(PROFIT_TRACKER,() -> !input.csb$profitKey(event),true));
            }
        });
    }

    private static boolean enabled() { return ConfigManager.miningProfitEnabled && ModErrors.active(PROFIT_TRACKER); }
    static boolean visible() { return active && enabled() && ConfigManager.profitTrackerHudVisible; }
    static boolean recentlyGained(String id,long now) { return LEDGER.recentlyGained(id,now); }

    public static void observeThrow(net.minecraft.world.entity.player.Inventory inventory, boolean entireStack) {
        if (active && enabled() && lastPlayer != null && inventory == lastPlayer.getInventory()) {
            INVENTORY.expectDrop(inventory.getSelectedItem(),entireStack,System.currentTimeMillis());
        }
    }

    public static void tick(Minecraft client) {
        while (toggleHud!=null && toggleHud.consumeClick()) {
            if (ClientUiAccess.screen(client)==null && enabled()) {
                ConfigManager.profitTrackerHudVisible=!ConfigManager.profitTrackerHudVisible;
                ConfigManager.requestSave();
            }
        }
        if (!enabled()) { endObservation(); return; }
        refreshCatalog(client);
        var connection = client.getConnection();
        if (connection != lastConnection) {
            if (lastConnection != null) reset();
            lastConnection = connection;
            active = false;
        }
        if (client.player == null || client.level == null || !PresenceWorld.isHypixel(client)
                || !PresenceWorld.isSkyblock(client)) { endObservation(); return; }
        long now = System.currentTimeMillis();
        if (!active || lastPlayer!=client.player) {
            INVENTORY.start(now);
            PURSE.rebase();
            lastPlayer=client.player;
            active=true;
        }
        resetIfIdle(now);
        CHAT_DROPS.flush(now,drop -> recordChatDrop(drop,now));
        if (ClientUiAccess.screen(client) instanceof AbstractContainerScreen<?> screen) {
            String title = screen.getTitle().getString().toLowerCase(Locale.ROOT);
            excludeTransfer(ProfitPurse.menu(title),now);
            if (title.contains("sack") || title.contains("compactor"))
                ignoreSacksUntil=now+35_000;
        }
        if (trackingPurse() && PURSE.sample(client,now)) {
            UPTIME.gain(now,idleMillis());
            dirty=true;
        }
        var batch=INVENTORY.sample(client,now);
        if (batch!=null) {
            record(ProfitLedger.Source.INVENTORY,batch.changes(),now,batch.acceptsPickups(),0);
            confirmDungeonRewards(now);
        }
        if (dirty || now >= nextHud) {
            updateHud(now);
            nextHud = now + 1_000;
            dirty = false;
        }
        if (!ConfigManager.offlineMode && (ConfigManager.profitTrackerInventoryDrops || !ConfigManager.miningProfitNpcPrices))
            refreshPrices(client,now);
    }

    private static void refreshCatalog(Minecraft client) {
        if (pendingCatalog!=null && LEDGER.isEmpty()) {
            ProfitCatalog.install(pendingCatalog);
            pendingCatalog=null;
            catalogRevision++;
            dirty=true;
        }
        boolean offline=ConfigManager.offlineMode;
        if (catalogLoading || (offline ? catalogCacheChecked : catalogOnlineChecked)) return;
        catalogCacheChecked=true;
        if (!offline) catalogOnlineChecked=true;
        catalogLoading=true;
        ProfitCatalogSync.load(offline,catalog->client.execute(()->pendingCatalog=catalog))
            .whenComplete((ignored,error)->client.execute(()->catalogLoading=false));
    }

    public static int catalogRevision() { return catalogRevision; }

    public static long marketRevision() {
        long now=System.currentTimeMillis();
        return marketRevision << 2 | (latest(bazaar,now).isEmpty() ? 0 : 1) | (latest(auction,now).isEmpty() ? 0 : 2);
    }

    private static void endObservation() {
        if (active) {
            PURSE.rebase();
            CHAT_DROPS.reset();
        }
        active=false;
    }

    private static void guardContainer(ProfitPurse.Transfer transfer,long now) {
        INVENTORY.guardContainer(now);
        excludeTransfer(transfer,now);
    }

    private static void excludeTransfer(ProfitPurse.Transfer transfer,long now) {
        if (transfer==ProfitPurse.Transfer.NONE) return;
        if (ConfigManager.profitTrackerTrackPurse) PURSE.excludeTransfer(now);
        if (transfer==ProfitPurse.Transfer.MARKET) {
            INVENTORY.guardContainer(now);
            ignoreSacksUntil=Math.max(ignoreSacksUntil,now+6_000);
        }
    }

    private static void refreshPrices(Minecraft client,long now) {
        if (!fetchingBazaar && now>=nextBazaar) {
            fetchingBazaar=true;
            ProfitMarket.bazaar().whenComplete((value,error)->client.execute(() -> ModErrors.run(PROFIT_TRACKER,() -> completePriceRequest(true,value,error))));
        }
        if (!fetchingAuction && now>=nextAuction) {
            fetchingAuction=true;
            ProfitMarket.auction().whenComplete((value,error)->client.execute(() -> ModErrors.run(PROFIT_TRACKER,() -> completePriceRequest(false,value,error))));
        }
    }

    private static void completePriceRequest(boolean bazaarFeed,ProfitMarket.Snapshot prices,Throwable error) {
        long now=System.currentTimeMillis();
        if (bazaarFeed) {
            fetchingBazaar=false;
            nextBazaar=now+(error==null ? 60_000 : 120_000);
        } else {
            fetchingAuction=false;
            nextAuction=now+(error==null ? 120_000 : 180_000);
        }
        if (error==null) {
            if (bazaarFeed) bazaarFailureReported=false;
            else auctionFailureReported=false;
            applyPrices(prices,bazaarFeed);
            return;
        }
        if (!active || !enabled() || ConfigManager.offlineMode
                || (bazaarFeed ? bazaarFailureReported : auctionFailureReported)) return;
        if (bazaarFeed) bazaarFailureReported=true;
        else auctionFailureReported=true;
        String message=bazaarFeed ? "Failed to download Bazaar prices." : "Failed to download Auction House prices.";
        MessageUtils.sendMessage(UiText.tr(message) + " (" + UiText.tr(ProfitMarket.failureDescription(error)) + ")");
    }

    private static void applyPrices(ProfitMarket.Snapshot prices,boolean bazaarFeed) {
        var current=bazaarFeed ? bazaar : auction;
        if (prices.updatedAt()<current.updatedAt() || prices.equals(current)) return;
        if (bazaarFeed) bazaar=prices;
        else auction=prices;
        marketRevision++;
        dirty=true;
    }

    private static void onGameMessage(Component message,boolean overlay) {
        if (!overlay && enabled() && active) ModErrors.run(PROFIT_TRACKER,() -> readMessage(message));
    }

    private static void readMessage(Component message) {
        String text = message.getString();
        long now = System.currentTimeMillis();
        resetIfIdle(now);
        excludeTransfer(ProfitPurse.message(text),now);
        if (ConfigManager.profitTrackerInventoryDrops && DUNGEON_REWARDS.read(text,now)) confirmDungeonRewards(now);
        CHAT_DROPS.accept(message,text,now,drop -> recordChatDrop(drop,now));
        if (text.startsWith("You Supercrafted ")) { INVENTORY.suppressCraftOutputs(now); return; }
        if (text.equals("You have successfully transferred your items from this stash to your sacks!")) {
            ignoreSacksUntil=now+35_000;
            return;
        }
        if (!text.startsWith("[Sacks]") && !ProfitCatalog.LEGACY.matcher(text).replaceAll("").startsWith("[Sacks]")) return;
        var hover = new LinkedHashSet<String>();
        message.visit((style,value) -> {
            if (style.getHoverEvent() instanceof HoverEvent.ShowText details) hover.add(details.value().getString());
            return Optional.empty();
        },Style.EMPTY);
        boolean acceptsPickups=now>=ignoreSacksUntil && !INVENTORY.craftingRecently(now);
        record(ProfitLedger.Source.SACK,ProfitCatalog.changes(hover),now,acceptsPickups,
            acceptsPickups ? sackWindowMillis(text) : 0);
    }

    static long sackWindowMillis(String text) {
        var window=SACK_WINDOW.matcher(ProfitCatalog.LEGACY.matcher(text).replaceAll(""));
        return window.find() ? Long.parseLong(window.group(1))*1_000 : 0;
    }

    private static void confirmDungeonRewards(long now) {
        if (ConfigManager.profitTrackerInventoryDrops && DUNGEON_REWARDS.reconcile(LEDGER,now)) {
            if (ConfigManager.profitTrackerNaturalDrops) UPTIME.gain(now,idleMillis());
            dirty=true;
        }
    }

    private static void recordChatDrop(ProfitChatDrops.Drop drop,long now) {
        LEDGER.announce(drop,now);
        if (ConfigManager.profitTrackerNaturalDrops && selected(drop.id())) UPTIME.gain(now,idleMillis());
        dirty=true;
    }

    private static void record(ProfitLedger.Source source,Map<String,Long> deltas,long now,boolean acceptsPickups,long sackWindowMillis) {
        if (deltas.isEmpty()) return;
        boolean sourceEnabled=source==ProfitLedger.Source.SACK ? ConfigManager.profitTrackerSackDrops
            : ConfigManager.profitTrackerInventoryDrops;
        if (LEDGER.record(source,deltas,now,acceptsPickups,
                id -> sourceEnabled && includeSource(ProfitCatalog.item(id),source==ProfitLedger.Source.SACK))) {
            UPTIME.gain(now,idleMillis(),sackWindowMillis);
        }
        dirty = true;
    }

    private static boolean includeSource(ProfitCatalog.Item item, boolean sackEvent) {
        return ProfitItemSources.includes(item,sackEvent,ConfigManager.profitTrackerNaturalDrops,
            ConfigManager.profitTrackerCraftedItems);
    }

    public static boolean tracked(String id) {
        return ConfigManager.miningProfitTrackAll != ConfigManager.miningProfitItems.contains(id);
    }
    public static boolean filteringActivities() {
        int count = ConfigManager.profitTrackerCategories.size();
        return count > 0 && count < ACTIVITY_COUNT;
    }
    static boolean trackingPurse() {
        return ConfigManager.profitTrackerTrackPurse && !filteringActivities();
    }
    static boolean selected(String id) {
        return tracked(id) && matchesCategories(ProfitCatalog.item(id));
    }
    public static boolean matchesCategories(ProfitCatalog.Item item) {
        if (!filteringActivities()) return true;
        if (item == null) return false;
        var groups = ProfitItemSources.activities(item);
        if (ConfigManager.profitTrackerExclusiveDrops && (groups.size() != 1 || groups.contains(ProfitCatalog.Category.OTHER)))
            return false;
        return !Collections.disjoint(ConfigManager.profitTrackerCategories, groups);
    }
    public static void exclusiveDrops(boolean value) {
        ConfigManager.profitTrackerExclusiveDrops = value;
        displayChanged();
    }
    private static void activities(Set<ProfitCatalog.Category> selection) {
        boolean wasFiltered = filteringActivities();
        ConfigManager.profitTrackerCategories = Set.copyOf(selection);
        if (wasFiltered != filteringActivities()) PURSE.rebase();
        displayChanged();
    }
    public static void toggleCategory(ProfitCatalog.Category category) {
        var selection=new HashSet<>(ConfigManager.profitTrackerCategories);
        if (!selection.add(category)) selection.remove(category);
        activities(selection);
    }
    public static void allCategories() { activities(Set.of()); }
    public static void trackAll(boolean value) {
        ConfigManager.miningProfitTrackAll = value;
        ConfigManager.miningProfitItems = Set.of();
        changed();
    }
    public static void toggle(String id) {
        var selected = new HashSet<>(ConfigManager.miningProfitItems);
        if (!selected.add(id)) selected.remove(id);
        ConfigManager.miningProfitItems = Set.copyOf(selected);
        changed();
    }
    public static void remove(String id) {
        LEDGER.remove(id);
        ProfitTrackerHud.forget(id);
        ProfitTrackerHud.clearPausedRate();
        refreshHud();
    }

    static void removePurse() {
        PURSE.clearTotal();
        ProfitTrackerHud.forget(ProfitTrackerHud.PURSE_ROW);
        ProfitTrackerHud.clearPausedRate();
        refreshHud();
    }
    public static void reset() {
        LEDGER.clear();
        DUNGEON_REWARDS.reset();
        UPTIME.reset();
        PURSE.reset();
        CHAT_DROPS.reset();
        ignoreSacksUntil=0;
        ProfitTrackerHud.reset();
        dirty = true;
    }
    private static void changed() { ProfitTrackerHud.clearPausedRate(); dirty=true; ConfigManager.requestSave(); }
    public static void idleSeconds(int seconds) {
        ConfigManager.profitTrackerIdleSeconds=Math.clamp(seconds,15,120);
        changed();
    }
    private static long idleMillis() { return ConfigManager.profitTrackerIdleSeconds*1_000L; }
    static boolean manuallyPaused() { return UPTIME.manuallyPaused(); }
    static void togglePause() {
        long now=System.currentTimeMillis();
        UPTIME.togglePause(now,idleMillis());
        dirty=true;
        ModErrors.run(PROFIT_TRACKER,() -> updateHud(now));
    }
    private static void resetIfIdle(long now) {
        if (ConfigManager.miningProfitResetWhenIdle && UPTIME.idle(now,idleMillis())) reset();
    }

    public static void displayChanged() {
        changed();
        refreshHud();
    }

    static String bazaarPriceLabel() {
        return "instant_buy".equals(ConfigManager.profitTrackerBazaarPrice) ? "Bazaar Instant Buy" : "Bazaar Instant Sell";
    }

    public static void trackPurse(boolean enabled) {
        ConfigManager.profitTrackerTrackPurse=enabled;
        PURSE.rebase();
        displayChanged();
    }

    static void refreshHud() { ModErrors.run(PROFIT_TRACKER,() -> updateHud(System.currentTimeMillis())); }

    public static List<Row> rows(boolean foundOnly) {
        long now = System.currentTimeMillis();
        var bazaarPrices = latest(bazaar,now);
        var selectedPrices = bazaarValuation(bazaarPrices);
        var listings = latest(auction,now).prices();
        var rows = new ArrayList<Row>();
        Collection<ProfitCatalog.Item> items=foundOnly ? LEDGER.ids().stream().map(ProfitCatalog::item).filter(Objects::nonNull).toList() : ProfitCatalog.items();
        for (var item : items) {
            if (!matchesCategories(item)) continue;
            String id=item.id();
            double priceMarket=marketPrice(item,selectedPrices,listings,ConfigManager.miningProfitGemstoneTier);
            boolean hasMarket=bazaarPrices.prices().containsKey(id) || bazaarPrices.instantBuyPrices().containsKey(id) || listings.containsKey(id);
            boolean trackInventory = ConfigManager.profitTrackerInventoryDrops && hasMarket;
            boolean naturalDrops = ConfigManager.profitTrackerNaturalDrops;
            double quantity = LEDGER.quantity(id,
                ConfigManager.profitTrackerSackDrops && includeSource(item,true),
                trackInventory && includeSource(item,false),naturalDrops,trackInventory && naturalDrops);
            if (foundOnly && quantity <= 0) continue;
            double price=ConfigManager.miningProfitNpcPrices || priceMarket<=0 ? item.npc() : priceMarket;
            rows.add(new Row(item,quantity,quantity * price,price > 0));
        }
        return rows;
    }

    private static void updateHud(long now) {
        double purse=trackingPurse() ? PURSE.total() : 0;
        if (LEDGER.isEmpty() && purse==0) { ProfitTrackerHud.clear(); return; }
        var items = rows(true);
        items.removeIf(row -> !tracked(row.item().id()));
        if (items.isEmpty() && purse==0) { ProfitTrackerHud.clear(); return; }
        long limit=idleMillis();
        boolean paused=UPTIME.manuallyPaused() || UPTIME.idle(now,limit);
        ProfitTrackerHud.update(items,UPTIME.elapsed(now,limit),UPTIME.minimumRateMillis(limit),paused,
            ConfigManager.miningProfitNpcPrices || (bazaarValuation(latest(bazaar,now)).isEmpty() && latest(auction,now).prices().isEmpty()),purse);
    }

    private static ProfitMarket.Snapshot latest(ProfitMarket.Snapshot snapshot,long now) {
        return now-snapshot.updatedAt()<900_000 ? snapshot : ProfitMarket.Snapshot.EMPTY;
    }

    static Map<String,Double> bazaarValuation(ProfitMarket.Snapshot snapshot) {
        return "instant_buy".equals(ConfigManager.profitTrackerBazaarPrice) ? snapshot.instantBuyPrices() : snapshot.prices();
    }

    static double marketPrice(ProfitCatalog.Item item,Map<String,Double> bids,Map<String,Double> listings,String tier) {
        double bazaar=price(item,bids,tier);
        return bazaar>0 ? bazaar : listings.getOrDefault(item.id(),0d);
    }

    static double price(ProfitCatalog.Item item, Map<String,Double> prices, String tier) {
        String id = item.id();
        int target = tier == null ? -1 : GEMSTONE_TIERS.indexOf(tier);
        if (target > 0 && id.endsWith("_GEM")) {
            int separator = id.indexOf('_');
            int source = GEMSTONE_TIERS.indexOf(id.substring(0,separator));
            if (source > 0) {
                Double normalized = prices.get(tier+id.substring(separator));
                if (normalized != null) return normalized * Math.pow(80, source-target);
            }
        }
        return prices.getOrDefault(id,0d);
    }

    public static String compact(double value) {
        if (value<0) return "-"+compact(-value);
        if (value >= 1_000_000_000) return String.format(Locale.ROOT,"%.2fB",value/1_000_000_000);
        if (value >= 1_000_000) return String.format(Locale.ROOT,"%.2fM",value/1_000_000);
        if (value >= 1_000) return String.format(Locale.ROOT,"%.2fK",value/1_000);
        return value == Math.rint(value) ? Long.toString((long)value) : String.format(Locale.ROOT,"%.2f",value);
    }

    public static String quantity(double value) {
        if (value==Math.rint(value)) return String.format(Locale.ROOT,"%,.0f",value);
        return String.format(Locale.ROOT,"%,.8f",value).replaceFirst("\\.?0+$","");
    }

    public static String displayQuantity(double quantity) {
        return ConfigManager.profitTrackerCompactQuantities && quantity>=1_000 ? compact(quantity) : quantity(quantity);
    }

    public static String displayItemValue(double amount) {
        return displayValue(amount,ConfigManager.miningProfitFullValues);
    }

    static String displayTotalValue(double amount) {
        return displayValue(amount,ConfigManager.profitTrackerFullTotals);
    }

    private static String displayValue(double amount,boolean full) {
        if (!full) return compactCoins(amount);
        return String.format(Locale.ROOT,amount==Math.rint(amount) ? "%,.0f" : "%,.2f",amount);
    }

    static String compactCoins(double amount) {
        double magnitude=Math.abs(amount);
        if (magnitude>=999_950_000) return String.format(Locale.ROOT,"%.2fb",amount/1_000_000_000);
        if (magnitude>=999_500) return String.format(Locale.ROOT,"%.1fm",amount/1_000_000);
        if (magnitude>=1_000) return String.format(Locale.ROOT,"%.0fk",amount/1_000);
        return compact(amount);
    }

}
