// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gametest;

import com.customcosmetics.compatibility.*;
import com.customcosmetics.config.*;
import com.customcosmetics.gui.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.AbstractWidget;
import com.google.gson.JsonParser;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicReference;

/** Click the compact controls and inspect saved files in the isolated test instance. */
final class SettingsGuiGameTest {
    static void checkFontChoiceAndTooltip(ClientGameTestContext context)throws Exception{
        context.getInput().resizeWindow(1600,1000);context.waitTicks(3);
        boolean offline = ConfigManager.offlineMode;
        boolean gameFont = ConfigManager.useFontInGame;
        try {
        var result = new java.util.concurrent.CompletableFuture<Boolean>();
        context.runOnClient(client -> {
            ConfigManager.offlineMode = true;
            ConfigManager.useFontInGame = false;

            ConfigManager.uiLanguage = "en_us";
            ConfigManager.uiAnimationsEnabled = true;
            ClientUiAccess.setScreen(client, new CosmeticsScreen(null, CosmeticsScreen.Page.FONTS));
            UiFonts.load(client, testFont(), 11, 1, result::complete);
        });
        for (int i = 0; i < 100 && !result.isDone(); i++) context.waitTicks(1);
        context.runOnClient(client -> {
            if (!result.getNow(false) || UiFonts.get(client.font) == client.font
                || UiFonts.get(client.font).width("CustomCosmetics") <= client.font.width("CustomCosmetics"))
                throw new AssertionError("Local font or metrics did not apply");
            int vanillaWidth = client.font.width("CustomCosmetics");
            ConfigManager.useFontInGame = true;
            if (client.font.width("CustomCosmetics") <= vanillaWidth)
                throw new AssertionError("Game font scope did not change Minecraft's own font metrics");
            System.out.println("SYSTEM_FONT_GAME_SCOPE_OK");
            ClientUiAccess.setScreen(client, new CosmeticsScreen(null, CosmeticsScreen.Page.FONTS));
        });
        context.waitTicks(4);
        context.takeScreenshot("font-local");
        click(context, "Use Game Font", PinkUi.Action.class);
        context.runOnClient(client -> {
            if (UiFonts.get(client.font) != client.font) throw new AssertionError("Game font not restored");
        });
        click(context, "Find System Fonts", PinkUi.Action.class);
        context.waitFor(client -> ClientUiAccess.screen(client).children().stream()
            .anyMatch(child -> child instanceof PinkUi.Action action && action.getMessage().getString().equals("Choose System Font")), 200);
        click(context, "Choose System Font", PinkUi.Action.class);
        context.runOnClient(client -> {
            var chooser = ClientUiAccess.screen(client);
            if (!(chooser instanceof ItemChoiceScreen)) throw new AssertionError("System fonts did not open the searchable list");
            int x = (int) read(chooser, "x"), w = (int) read(chooser, "w"), top = (int) read(chooser, "top"), bottom = (int) read(chooser, "bottom");
            if (((java.util.List<?>) read(chooser, "filtered")).size() > ((java.util.List<?>) read(chooser, "rows")).size()) {
                double barX = x + w - 20;
                chooser.mouseClicked(mouse(barX, top + 3), false);
                chooser.mouseDragged(mouse(barX, bottom - 2), 0, bottom - top - 5);
                chooser.mouseReleased(mouse(barX, bottom - 2));
                if ((int) read(chooser, "offset") == 0) throw new AssertionError("Dragging the font scrollbar did not scroll");
            }
            var search = (PinkUi.Field) widget(client, "Search", PinkUi.Field.class);
            String fileName = testFont().getFileName().toString();
            search.setValue(fileName);
            var matches = (java.util.List<?>) read(chooser, "filtered");
            if (matches.isEmpty() || matches.stream().anyMatch(row -> !((ItemChoiceScreen.Choice) row).label().equalsIgnoreCase(fileName))
                || (int) read(chooser, "offset") != 0)
                throw new AssertionError("System font filtering failed: " + matches);
        });
        context.takeScreenshot("font-search");
        context.runOnClient(client -> ClientUiAccess.screen(client).onClose());
        context.runOnClient(client -> ClientUiAccess.setScreen(client, new CosmeticsScreen(null, CosmeticsScreen.Page.HIT_COLOR)));
        context.waitTicks(3);
        context.runOnClient(client -> {
            var screen = ClientUiAccess.screen(client);
            var hex = (PinkUi.Field) widget(client, "Color", PinkUi.Field.class);
            var picker = screen.children().stream().filter(PinkUi.ColorPicker.class::isInstance)
                .map(PinkUi.ColorPicker.class::cast).findFirst().orElseThrow();
            int previousColor = ConfigManager.hitColor;
            var event = mouse(picker.getX() + picker.getWidth() / 2.0, picker.getY() + 5);
            if (!screen.mouseClicked(event, false)) throw new AssertionError("Hit color palette was not clickable");
            screen.mouseReleased(event);
            if (ConfigManager.hitColor == previousColor
                || !hex.getValue().equals(String.format(java.util.Locale.ROOT, "#%06X", ConfigManager.hitColor)))
                throw new AssertionError("Palette and hex entry did not stay in sync");
            hex.setValue("#123ABC");
            if (ConfigManager.hitColor != 0x123ABC) throw new AssertionError("Hex entry did not update the palette color");
        });
        context.takeScreenshot("hit-color-palette");
        System.out.println("FONT_LIST_SEARCH_AND_DRAG_AND_HIT_PALETTE_OK");
        context.runOnClient(client->{ConfigManager.uiLanguage="en_us";ClientUiAccess.setScreen(client,new CosmeticsScreen(null,CosmeticsScreen.Page.SYNC));});context.waitTicks(5);
        var pointer=context.computeOnClient(client->{var w=widget(client,"Snaplook Keybind",PinkUi.Action.class);double scale=client.getWindow().getGuiScale();return new double[]{(w.getX()+20)*scale,(w.getY()+w.getHeight()/2d)*scale};});
        context.getInput().setCursorPos(pointer[0],pointer[1]);context.waitTicks(8);context.takeScreenshot("tooltip-motion-start");
        for(int i=0;i<8;i++){context.getInput().setCursorPos(pointer[0]+i*7.5,pointer[1]);context.waitTicks(1);}
        context.runOnClient(client->{
            var screen=(ThemedScreen)ClientUiAccess.screen(client);var positioner=read(screen,"tooltipPositioner");var motion=(TooltipMotion)read(positioner,"motion");double pixels=client.getWindow().getGuiScale();
            if(motion.x(pixels)<=0||Math.rint(motion.x(pixels)*pixels)!=motion.x(pixels)*pixels)throw new AssertionError("Tooltip is not aligned to physical pixels");
        });context.takeScreenshot("tooltip-motion-following");context.runOnClient(client->ClientUiAccess.setScreen(client,null));
        System.out.println("FONT_DROPDOWN_BOTH_LANGUAGES_AND_TOOLTIP_PHYSICAL_PIXELS_OK");
        } finally {
            context.runOnClient(client -> {
                UiFonts.clear();
                ConfigManager.useFontInGame = gameFont;
                ConfigManager.offlineMode = offline;

            });
        }
    }
    private static net.minecraft.client.input.MouseButtonEvent mouse(double x, double y) {
        return new net.minecraft.client.input.MouseButtonEvent(x, y, new net.minecraft.client.input.MouseButtonInfo(ClientInput.MOUSE_LEFT, 0));
    }
    private static Path testFont() {
        var windows = System.getenv("WINDIR");
        if (windows != null) {
            var arial = Path.of(windows, "Fonts", "arial.ttf");
            if (Files.isRegularFile(arial)) return arial;
        }
        var dejavu = Path.of("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf");
        if (Files.isRegularFile(dejavu)) return dejavu;
        return UiFonts.systemFonts().stream().filter(path -> path.toString().toLowerCase(java.util.Locale.ROOT).endsWith(".ttf"))
            .findFirst().orElseThrow(() -> new AssertionError("Install a system TrueType font for this fixture"));
    }
    static void checkAccessoryEquipment(ClientGameTestContext context)throws Exception{
        var saved=new java.util.EnumMap<net.minecraft.world.entity.EquipmentSlot,net.minecraft.world.item.ItemStack>(net.minecraft.world.entity.EquipmentSlot.class);
        var previousTeam=new java.util.concurrent.atomic.AtomicReference<net.minecraft.world.scores.PlayerTeam>();
        var previousBelow=new java.util.concurrent.atomic.AtomicReference<net.minecraft.world.scores.Objective>();
        context.runOnClient(client->{
            var backend=com.mojang.blaze3d.systems.RenderSystem.getDevice().getDeviceInfo().backendName();
            System.out.println("UI_TEST_ACTUAL_BACKEND="+backend);
            if(Boolean.getBoolean("customcosmetics.requireVulkan")&&!backend.equalsIgnoreCase("Vulkan"))throw new AssertionError("Requested Vulkan fell back to "+backend);
            for(var slot:net.minecraft.world.entity.EquipmentSlot.values())saved.put(slot,client.player.getItemBySlot(slot).copy());
            var board=client.level.getScoreboard();previousTeam.set(client.player.getTeam());previousBelow.set(board.getDisplayObjective(net.minecraft.world.scores.DisplaySlot.BELOW_NAME));
            var team=board.addPlayerTeam("cc_preview_tag");team.setPlayerPrefix(net.minecraft.network.chat.Component.literal("[512] "));team.setPlayerSuffix(net.minecraft.network.chat.Component.literal(" ✦"));
            board.addPlayerToTeam(client.player.getScoreboardName(),team);
            var below=board.addObjective("cc_preview_health",net.minecraft.world.scores.criteria.ObjectiveCriteria.DUMMY,net.minecraft.network.chat.Component.literal("❤"),net.minecraft.world.scores.criteria.ObjectiveCriteria.RenderType.INTEGER,false,null);
            board.getOrCreatePlayerScore(client.player,below).set(4347);board.setDisplayObjective(net.minecraft.world.scores.DisplaySlot.BELOW_NAME,below);
            client.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE));
            client.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_LEGGINGS));
            client.player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_BOOTS));
            client.player.setInvisible(true);
            try{
                var renderer=client.getEntityRenderDispatcher();
                var extract=java.util.Arrays.stream(renderer.getClass().getMethods()).filter(m->m.getName().equals("extractEntity")&&m.getParameterCount()==2).findFirst().orElseThrow();
                var state=(net.minecraft.client.renderer.entity.state.AvatarRenderState)extract.invoke(renderer,client.player,1f);
                state.nameTag=net.minecraft.network.chat.Component.literal("Preview name");state.scoreText=net.minecraft.network.chat.Component.literal("4347 ❤");
                var prepare=CapePreview.class.getDeclaredMethod("prepareState",net.minecraft.client.renderer.entity.state.AvatarRenderState.class,boolean.class);prepare.setAccessible(true);prepare.invoke(null,state,false);
                if(!state.chestEquipment.is(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE)||!state.legsEquipment.is(net.minecraft.world.item.Items.DIAMOND_LEGGINGS)||!state.feetEquipment.is(net.minecraft.world.item.Items.DIAMOND_BOOTS)||state.isInvisible||state.isInvisibleToPlayer)throw new AssertionError("Accessory preview lost equipment or inherited invisibility");
                if(!"Preview name".equals(state.nameTag.getString())||!"4347 ❤".equals(state.scoreText.getString()))throw new AssertionError("Accessory preview discarded or confused the actual name and below-name score");
                state.nameTag=null;state.nameTagAttachment=null;
                var names=CapePreview.class.getDeclaredMethod("prepareNames",net.minecraft.client.renderer.entity.state.EntityRenderState.class,net.minecraft.client.player.AbstractClientPlayer.class);names.setAccessible(true);names.invoke(null,state,client.player);
                if(!state.nameTag.equals(client.player.getDisplayName())||state.nameTagAttachment==null||!"4347 ❤".equals(state.scoreText.getString()))throw new AssertionError("Self preview fallback lost the actual display name, attachment or separate score");
            }catch(ReflectiveOperationException error){throw new AssertionError(error);}
            ConfigManager.uiLanguage="zh_cn";ConfigManager.uiThemeMode="light";
            ClientUiAccess.setScreen(client,new CosmeticsScreen(null,CosmeticsScreen.Page.ACCESSORIES));
        });
        context.waitTicks(10);context.takeScreenshot("wenkai-accessory-preview-preserves-armor");
        context.runOnClient(client->{
            if(!(ClientUiAccess.screen(client) instanceof WardrobeScreen))throw new AssertionError("Equipment entry did not route directly to the wardrobe");
            @SuppressWarnings("unchecked") var widgets=(java.util.List<net.minecraft.client.gui.components.AbstractWidget>)read(ClientUiAccess.screen(client),"widgets");
            var block=widgets.stream().filter(widget->widget.getMessage().getString().equals("Block Other Players' Equipments")).findFirst().orElseThrow();
            for(var other:widgets)if(other!=block&&other.getY()<block.getBottom()&&other.getBottom()>block.getY()&&other.getX()<block.getRight()&&other.getRight()>block.getX())throw new AssertionError("Wardrobe block entry overlaps another header control");
        });
        click(context,"Block Other Players' Equipments",PinkUi.Action.class);context.waitTicks(3);
        context.runOnClient(client->{if(!(ClientUiAccess.screen(client) instanceof CosmeticsScreen)||read(ClientUiAccess.screen(client),"page")!=CosmeticsScreen.Page.BLOCKED_ACCESSORIES)throw new AssertionError("Wardrobe block entry opened the wrong page");ClientUiAccess.screen(client).onClose();});context.waitTicks(3);
        context.runOnClient(client->{if(!(ClientUiAccess.screen(client) instanceof WardrobeScreen))throw new AssertionError("Block list did not return to the same wardrobe");});
        context.runOnClient(client->{for(var entry:saved.entrySet())client.player.setItemSlot(entry.getKey(),entry.getValue());client.player.setInvisible(false);
            var board=client.level.getScoreboard();board.setDisplayObjective(net.minecraft.world.scores.DisplaySlot.BELOW_NAME,previousBelow.get());
            var below=board.getObjective("cc_preview_health");if(below!=null)board.removeObjective(below);var team=board.getPlayerTeam("cc_preview_tag");if(team!=null)board.removePlayerTeam(team);
            if(previousTeam.get()!=null)board.addPlayerToTeam(client.player.getScoreboardName(),previousTeam.get());
            ConfigManager.uiLanguage="en_us";ClientUiAccess.setScreen(client,null);});
        System.out.println("ACCESSORY_PREVIEW_EQUIPMENT_AND_INVISIBILITY_OK");
    }
    static void check(ClientGameTestContext context) throws Exception {
        context.runOnClient(client -> {
            ConfigManager.syncEnabled = false;
            var overrides = CosmeticsConfigDir.getCosmeticsConfigDir().resolve("customremoteserver.json");
            Files.deleteIfExists(overrides);
            RemoteServerConfig.init(overrides);
            client.options.guiScale().set(2);
        });
        context.getInput().resizeWindow(1600,1000); context.waitTicks(3);
        var oldNickname = new AtomicReference<String>(); var oldNickEnabled = new AtomicReference<Boolean>();
        context.runOnClient(client -> {
            oldNickname.set(ConfigManager.nickTweaksNickChanger); oldNickEnabled.set(ConfigManager.nickTweaksEnabled);
            ConfigManager.nickTweaksEnabled = true; ConfigManager.nickTweaksNickChanger = "LongNicknamePreviewABCDEFGHIJKLMNOPQRSTUVWXYZ";
            ConfigManager.smolpeopleMode = true;
        });
        context.runOnClient(client -> ClientUiAccess.setScreen(client,new CosmeticsScreen(null,CosmeticsScreen.Page.SIZE)));
        context.waitTicks(3);
        context.runOnClient(client -> {
            if ((Integer)read(ClientUiAccess.screen(client),"panelWidth") != StudioLayout.of(client.getWindow().getGuiScaledWidth(), client.getWindow().getGuiScaledHeight(), ConfigManager.uiGlassTheme).width()) throw new AssertionError("Preview panel was not widened");
            for (var child : ClientUiAccess.screen(client).children())
                if (child instanceof AbstractWidget widget && widget.getMessage().getString().contains("Friends"))
                    throw new AssertionError("Removed Friends control is still visible");
        });
        context.getInput().setCursorPos(970,150); context.waitTicks(3);
        context.takeScreenshot("smol-preview-wide-pink-full-name-front");
        context.getInput().setCursorPos(1580,990); context.waitTicks(3);
        context.takeScreenshot("smol-preview-wide-pink-full-name-turned");
        context.getInput().resizeWindow(854,480); context.waitTicks(3);
        context.runOnClient(client -> {
            var screen = ClientUiAccess.screen(client);
            int previewHeight = (Integer) read(screen, "playerPreviewHeight");
            var panel=(PreviewLayout.PlayerPanel)read(screen,"playerPanel");
            int contentX=(Integer)read(screen,"contentX"),contentWidth=(Integer)read(screen,"contentWidth");
            if(panel.sideBySide()||previewHeight!=panel.previewHeight()||previewHeight<=panel.previewWidth()||panel.previewWidth()>180)
                throw new AssertionError("Compact player preview is not a centered portrait");
            if(panel.previewX()!=contentX+(contentWidth-panel.previewWidth())/2||panel.controlsY()<panel.previewY()+panel.previewHeight()+14)
                throw new AssertionError("Compact portrait overlaps its controls or is not centered");
        });
        context.takeScreenshot("smol-preview-narrow-full-name");
        context.getInput().resizeWindow(1600,1000); context.waitTicks(3);
        bottom(context); context.takeScreenshot("smol-credit");
        context.runOnClient(client -> {
            ConfigManager.nickTweaksNickChanger = oldNickname.get(); ConfigManager.nickTweaksEnabled = oldNickEnabled.get();
            ConfigManager.smolpeopleMode = false;
        });
        click(context,"Nick Changer",PinkUi.Action.class);
        String longNickname = "&d" + "Cherry".repeat(10);
        type(context,"Custom Nickname",longNickname);
        context.runOnClient(client -> {
            if (!ConfigManager.nickTweaksNickChanger.equals(longNickname.substring(0,30)))
                throw new AssertionError("Nickname input is not capped at 30 raw characters including format codes");
        });
        System.out.println("NICKNAME_GUI_THIRTY_RAW_CHARACTERS_OK");
        bottom(context); context.takeScreenshot("nick-options-capitalized");
        click(context,"Chroma",PinkUi.Action.class);
        context.runOnClient(client -> {
            for (var child : ClientUiAccess.screen(client).children()) if (child instanceof PinkUi.Slider slider)
                if (!Character.isUpperCase(slider.getMessage().getString().charAt(0))) throw new AssertionError("Lowercase Nick Changer option");
        });
        bottom(context); context.takeScreenshot("chroma-options-capitalized");
        click(context,"Animations",PinkUi.Action.class);
        context.runOnClient(client -> ConfigManager.swordBlockingListsApplyToOthers = false);
        click(context,"Apply Lists to Other Players",PinkUi.Toggle.class);
        context.runOnClient(client -> { if (!ConfigManager.swordBlockingListsApplyToOthers) throw new AssertionError("Remote list toggle cannot be enabled"); });
        context.takeScreenshot("blocking-lists-apply-to-others");
        click(context,"Apply Lists to Other Players",PinkUi.Toggle.class);
        context.runOnClient(client -> { if (ConfigManager.swordBlockingListsApplyToOthers) throw new AssertionError("Remote list toggle cannot be disabled"); });
        context.runOnClient(client -> {
            var x = widget(client,"Position X value",PinkUi.Field.class);
            var y = widget(client,"Position Y value",PinkUi.Field.class);
            int width = (Integer)read(ClientUiAccess.screen(client),"contentWidth");
            if (width >= 300 ? x.getY() != y.getY() || x.getX() >= y.getX() : x.getY() >= y.getY())
                throw new AssertionError("Animation controls do not follow the available grid width");
            if (x.getWidth() + 12 != 48) throw new AssertionError("Numeric field has not been compacted");
        });
        type(context,"Position X value","1.25");
        context.runOnClient(client -> { if (Math.abs(ConfigManager.animationX - 1.25) > .001) throw new AssertionError("Compact numeric field cannot be clicked and edited"); });
        double[] resetPosition=context.computeOnClient(client->{
            var field=widget(client,"Position X value",PinkUi.Field.class);
            var reset=ClientUiAccess.screen(client).children().stream().filter(PinkUi.Action.class::isInstance)
                .map(PinkUi.Action.class::cast).filter(button->button.getMessage().getString().equals("Reset")
                    && button.getX()>=field.getRight() && button.getX()-field.getRight()<16
                    && Math.abs(button.getY()-field.getY())<8).findFirst().orElseThrow();
            double scale=client.getWindow().getGuiScale();
            return new double[]{(reset.getX()+reset.getWidth()/2.0)*scale,(reset.getY()+reset.getHeight()/2.0)*scale};
        });
        context.getInput().setCursorPos(resetPosition[0],resetPosition[1]);
        context.getInput().pressMouse(ClientInput.MOUSE_LEFT);context.waitTicks(2);
        context.runOnClient(client -> { if (ConfigManager.animationX != 0) throw new AssertionError("Compact reset button does not reset its cell"); });
        context.takeScreenshot("animations-two-columns");
        bottom(context);
        var remembered = new AtomicReference<Double>();
        context.runOnClient(client -> remembered.set((Double) read(ClientUiAccess.screen(client),"scroll")));
        context.getInput().pressKey(ClientInput.ESCAPE);
        context.runOnClient(client -> {
            ClientUiAccess.setScreen(client,new CosmeticsScreen(null,CosmeticsScreen.Page.MAIN));
            var screen = ClientUiAccess.screen(client);
            if (read(screen,"page") != CosmeticsScreen.Page.ANIMATIONS || !read(screen,"scroll").equals(remembered.get()))
                throw new AssertionError("Closing and reopening does not restore the page and scroll");
        });
        context.runOnClient(client -> {
            var sessionField = CosmeticsScreen.class.getDeclaredField("SESSION"); sessionField.setAccessible(true);
            var session = sessionField.get(null); var time = ScreenSession.class.getDeclaredField("lastInteraction"); time.setAccessible(true);
            time.setLong(session,System.currentTimeMillis() - ScreenSession.IDLE_MILLIS - 1);
        });
        context.getInput().pressKey(ClientInput.ESCAPE);
        context.runOnClient(client -> {
            ClientUiAccess.setScreen(client,new CosmeticsScreen(null,CosmeticsScreen.Page.MAIN));
            var screen = ClientUiAccess.screen(client);
            if (read(screen,"page") != CosmeticsScreen.Page.MAIN || (Double) read(screen,"scroll") != 0)
                throw new AssertionError("One minute of inactivity does not reset the GUI");
        });
        click(context,"Settings",PinkUi.Action.class);
        type(context,"Proxy Host","127.0.0.1"); type(context,"Proxy Port","7890"); type(context,"Proxy Auth","fixture:secret");
        click(context,"Proxy Source:",PinkUi.Action.class);
        context.runOnClient(client -> {
            if (!ConfigManager.syncProxyHost.equals("127.0.0.1") || ConfigManager.syncProxyPort != 7890
                || !ConfigManager.syncProxyAuth.equals("fixture:secret") || !ConfigManager.syncProxySource.equals("manual"))
                throw new AssertionError("Developer proxy controls do not update settings");
        });
        click(context,"Fallback Direct",PinkUi.Toggle.class);
        context.runOnClient(client -> { if (ConfigManager.syncProxyFallbackDirect) throw new AssertionError("Proxy fallback toggle has no effect"); });
        context.takeScreenshot("sync-dev-proxy-settings");
        context.runOnClient(client -> {
            ConfigManager.syncProxyHost = ""; ConfigManager.syncProxyPort = 0; ConfigManager.syncProxyAuth = "";
            ConfigManager.syncProxyFallbackDirect = true; ConfigManager.syncProxySource = "none";
            ConfigManager.saveConfig();
        });
        // Disk assertions run after the asynchronous writer drains, never on the client thread.
        ConfigManager.awaitPendingSaves();
        var file = CosmeticsConfigDir.getCosmeticsConfigDir();
        var settings = JsonParser.parseString(Files.readString(file.resolve("config.json"))).getAsJsonObject().getAsJsonObject("settings");
        for(String field:java.util.List.of("swordBlockingListMode","swordBlockingBlacklist","swordBlockingWhitelist","swordBlockingListsApplyToOthers"))
            if(settings.has(field))throw new AssertionError("List preference remained in config.json: "+field);
        var lists=JsonParser.parseString(Files.readString(file.resolve("sword-blocking-lists.json"))).getAsJsonObject();
        if(lists.get("version").getAsInt()!=1||!lists.has("mode")||!lists.has("applyToOthers")||!lists.get("blacklist").isJsonArray()||!lists.get("whitelist").isJsonArray())
            throw new AssertionError("Independent sword blocking lists were not saved");
        System.out.println("SWORD_BLOCKING_LISTS_SEPARATE_JSON_NATIVE_SAVE_OK");
        for (String key : new String[]{"smolFriendList","smolFriendsEnabled","syncServerIp","syncServerPort","syncServerHttps","syncServerSni","syncUdpHost","syncUdpPort"})
            if (settings.has(key)) throw new AssertionError("Main configuration still writes " + key);
        var overrides = JsonParser.parseString(Files.readString(file.resolve("customremoteserver.json"))).getAsJsonObject();
        if (overrides.size() != 7 || overrides.entrySet().stream().anyMatch(entry -> !entry.getValue().getAsString().isEmpty()))
            throw new AssertionError("Custom server template is not blank");
        context.runOnClient(client -> ClientUiAccess.setScreen(client,null));
        checkStudioRedesign(context);
        checkTheme(context);
        context.getInput().resizeWindow(854,480); context.waitTicks(3);
        System.out.println("SETTINGS_GUI_MEMORY_DEV_LAYOUT_AND_FILES_OK");
    }

    public static void checkLocalizationAndEntrance(ClientGameTestContext context)throws Exception{
        context.getInput().resizeWindow(1600,1000);context.waitTicks(3);
        String gameLanguage=context.computeOnClient(client->client.options.languageCode);
        context.runOnClient(client->{ConfigManager.uiLanguage="auto";ConfigManager.uiAnimationsEnabled=true;ClientUiAccess.setScreen(client,new CosmeticsScreen(null,CosmeticsScreen.Page.SYNC));});
        context.waitFor(client->{try{return (Float)read(ClientUiAccess.screen(client),"entranceScale")<.999f;}catch(Exception e){throw new AssertionError(e);}},20);
        context.takeScreenshot("interface-opening-spring");
        // Click at the visible transformed position, while the entrance is still moving.
        var point=context.computeOnClient(client->{var screen=ClientUiAccess.screen(client);var w=widget(client,"Interface",PinkUi.Action.class);double scale=(Float)read(screen,"entranceScale"),cx=(Integer)read(screen,"panelX")+(Integer)read(screen,"panelWidth")/2d,cy=(Integer)read(screen,"panelY")+(Integer)read(screen,"panelHeight")/2d,pixels=client.getWindow().getGuiScale();return new double[]{(cx+(w.getX()+w.getWidth()/2d-cx)*scale)*pixels,(cy+(w.getY()+w.getHeight()/2d-cy)*scale)*pixels};});
        context.getInput().setCursorPos(point[0],point[1]);context.getInput().pressMouse(ClientInput.MOUSE_LEFT);context.waitTicks(5);
        context.runOnClient(client->{if(read(ClientUiAccess.screen(client),"page")!=CosmeticsScreen.Page.THEME)throw new AssertionError("Opening transform broke pointer dispatch");});
        click(context,"Settings",PinkUi.Action.class);click(context,"Language:",PinkUi.Action.class);context.getInput().setCursorPos(1595,995);context.waitTicks(5);
        context.runOnClient(client->{
            if(!ConfigManager.uiLanguage.equals("zh_cn")||!UiText.language().equals("zh_cn"))throw new AssertionError("Language switch did not take effect immediately");
            if(!gameLanguage.equals(client.options.languageCode))throw new AssertionError("Mod language altered Minecraft's language");
            var action=widget(client,"Settings",PinkUi.Action.class);if(!"设置".equals(read(action,"cachedLabel")))throw new AssertionError("Sidebar still rendered its English label");
            if(!com.customcosmetics.utils.MessageUtils.createMessageWithPrefix("Syncing remote data...").getString().contains("正在同步"))throw new AssertionError("Mod feedback was not translated");
        });context.takeScreenshot("interface-chinese-settings");
        click(context,"Interface",PinkUi.Action.class);click(context,"Mode: Dark",PinkUi.Action.class);context.getInput().setCursorPos(1595,995);context.waitTicks(4);context.takeScreenshot("interface-chinese-light-theme");
        click(context,"Mode: Light",PinkUi.Action.class);click(context,"Settings",PinkUi.Action.class);
        type(context,"Search Settings","自定义物品");context.waitTicks(4);context.takeScreenshot("interface-chinese-search");
        click(context,"Customize Items",PinkUi.Action.class);
        context.runOnClient(client->{if(read(ClientUiAccess.screen(client),"page")!=CosmeticsScreen.Page.ITEMS)throw new AssertionError("Chinese search did not reach the setting");});
        click(context,"Nick Changer",PinkUi.Action.class);
        context.runOnClient(client->{ConfigManager.nickTweaksNickChanger="Settings";ClientUiAccess.setScreen(client,new CosmeticsScreen(null,CosmeticsScreen.Page.NICK));});context.waitTicks(3);
        context.runOnClient(client->{if(!((PinkUi.Field)widget(client,"Custom Nickname",PinkUi.Field.class)).getValue().equals("Settings"))throw new AssertionError("Localization changed user text");});
        context.takeScreenshot("interface-chinese-nickname");
        click(context,"Hypixel Rank",PinkUi.Action.class);context.waitTicks(4);
        context.runOnClient(client->{
            for(var color:com.customcosmetics.features.nickname.RankSettings.PlusColor.values()){
                var button=widget(client,color.label,PinkUi.Action.class);
                if(!UiText.tr(color.label).equals(read(button,"cachedLabel")))throw new AssertionError("Rank color still English: "+color.label);
            }
            var own=UiFonts.get(client.font);
            String sample="霞鹜文楷中文护符设置";
            int actual=own.width(sample);
            if(actual<=0||actual!=client.font.width(sample))throw new AssertionError("Game font fallback was not used");
        });context.takeScreenshot("interface-chinese-rank-font");
        context.runOnClient(client->ClientUiAccess.setScreen(client,new WardrobeScreen(null,"back")));context.waitTicks(4);
        context.runOnClient(client->{if(ClientUiAccess.screen(client).children().stream().filter(PinkUi.Action.class::isInstance).map(PinkUi.Action.class::cast).noneMatch(w->w.getMessage().getString().equals("背部")))throw new AssertionError("Body slot was translated as navigation Back");});
        context.takeScreenshot("interface-chinese-wardrobe");
        context.runOnClient(client->ClientUiAccess.setScreen(client,new CosmeticsScreen(null,CosmeticsScreen.Page.RANK)));context.waitTicks(4);
        click(context,"Settings",PinkUi.Action.class);click(context,"Language:",PinkUi.Action.class);context.waitTicks(4);
        context.runOnClient(client->{if(!ConfigManager.uiLanguage.equals("en_us")||!UiText.tr("Settings").equals("Settings"))throw new AssertionError("Explicit English selection failed");ConfigManager.nickTweaksNickChanger="";ClientUiAccess.setScreen(client,null);});
        ConfigManager.awaitPendingSaves();var settings=JsonParser.parseString(Files.readString(CosmeticsConfigDir.getCosmeticsConfigDir().resolve("config.json"))).getAsJsonObject().getAsJsonObject("settings");
        if(!settings.get("uiLanguage").getAsString().equals("en_us"))throw new AssertionError("Language choice was not saved");
        context.runOnClient(client->{ConfigManager.uiAnimationsEnabled=false;ClientUiAccess.setScreen(client,new CosmeticsScreen(null,CosmeticsScreen.Page.SYNC));});context.waitTicks(2);
        context.runOnClient(client->{if((Float)read(ClientUiAccess.screen(client),"entranceScale")!=1)throw new AssertionError("Reduced motion still scaled the panel");ConfigManager.uiAnimationsEnabled=true;ClientUiAccess.setScreen(client,null);});
        System.out.println("CHINESE_ENGLISH_LANGUAGE_OVERRIDE_SEARCH_USER_TEXT_PERSISTENCE_AND_OPENING_INPUT_OK");
    }

    /** A real pack changes W into a wide space; preview pixels follow it even with a local UI font. */
    public static void checkPreviewGameFont(ClientGameTestContext context)throws Exception{
        String language=ConfigManager.uiLanguage,nick=ConfigManager.nickTweaksNickChanger;
        boolean enabled=ConfigManager.nickTweaksEnabled,bold=ConfigManager.nickTweaksBoldSelf,
            custom=ConfigManager.nickTweaksCustomNickColorEnabled,chroma=ConfigManager.nickTweaksChromaEnabled,
            motion=ConfigManager.uiAnimationsEnabled;
        var selected=context.computeOnClient(client->new java.util.ArrayList<>(client.getResourcePackRepository().getSelectedIds()));
        int original=context.computeOnClient(client->client.font.width("WWW"));
        var pack=context.computeOnClient(client->client.getResourcePackDirectory().resolve("cc-preview-font-test"));
        var format=net.minecraft.SharedConstants.getCurrentVersion().packVersion(net.minecraft.server.packs.PackType.CLIENT_RESOURCES);
        Files.createDirectories(pack.resolve("assets/minecraft/font"));
        Files.writeString(pack.resolve("pack.mcmeta"),"{\"pack\":{\"description\":\"Preview font regression fixture\",\"min_format\":["+format.major()+","+format.minor()+"],\"max_format\":["+format.major()+","+format.minor()+"]}}");
        Files.writeString(pack.resolve("assets/minecraft/font/default.json"),"{\"providers\":[{\"type\":\"space\",\"advances\":{\"W\":19}},{\"type\":\"reference\",\"id\":\"minecraft:uniform\"}]}");
        boolean offline = ConfigManager.offlineMode;
        boolean gameFont = ConfigManager.useFontInGame;
        var loaded = new java.util.concurrent.CompletableFuture<Boolean>();
        try {
            context.runOnClient(client -> {
                ConfigManager.offlineMode = true;
                ConfigManager.useFontInGame = false;
                UiFonts.load(client, testFont(), 11, 1, loaded::complete);
            });
            context.waitFor(client -> loaded.isDone(), 100);
            if (!loaded.join()) throw new AssertionError("Local interface font did not load");
        try{
            context.runOnClient(client->{
                ConfigManager.uiLanguage="zh_cn";ConfigManager.nickTweaksEnabled=true;ConfigManager.nickTweaksNickChanger="WWW";
                ConfigManager.nickTweaksBoldSelf=false;ConfigManager.nickTweaksCustomNickColorEnabled=false;ConfigManager.nickTweaksChromaEnabled=false;ConfigManager.uiAnimationsEnabled=false;
                com.customcosmetics.utils.NickRenderUtils.invalidateLocalTargetsCache();
                ClientUiAccess.setScreen(client,new CosmeticsScreen(null,CosmeticsScreen.Page.NICK));
                var repo=client.getResourcePackRepository();repo.reload();var ids=new java.util.ArrayList<>(selected);ids.add("file/cc-preview-font-test");repo.setSelected(ids);
                if(!repo.getSelectedIds().contains("file/cc-preview-font-test"))throw new AssertionError("Font pack was not selected");
            });
            var reload=context.computeOnClient(client->client.reloadResourcePacks());context.waitFor(client->reload.isDone(),600);reload.join();context.waitFor(client->overlayCleared(client),600);context.waitTicks(3);
            context.runOnClient(client->{
                if(client.font.width("WWW")!=57)throw new AssertionError("Default game font did not apply pack advances");
                var method=ThemedScreen.class.getDeclaredMethod("previewFont");method.setAccessible(true);
                if(method.invoke(ClientUiAccess.screen(client))!=client.font)throw new AssertionError("Preview is using the themed UI font");
                if(UiFonts.get(client.font).width("WWW")==57)throw new AssertionError("Fixture did not distinguish UI and game fonts");
            });
            if(previewInk(context)!=0)throw new AssertionError("Preview drew GUI W glyphs instead of the active pack's spaces");
            context.takeScreenshot("preview-game-font-resource-pack");
        }finally{
            context.runOnClient(client->client.getResourcePackRepository().setSelected(selected));
            var reload=context.computeOnClient(client->client.reloadResourcePacks());context.waitFor(client->reload.isDone(),600);reload.join();context.waitFor(client->overlayCleared(client),600);context.waitTicks(3);
        }
        try{
            context.runOnClient(client->{if(client.font.width("WWW")!=original)throw new AssertionError("Default font did not recover after pack removal");});
            if(previewInk(context)<30)throw new AssertionError("Restored game font did not draw the preview");
            context.runOnClient(client->{ConfigManager.nickTweaksNickChanger="测试Player";com.customcosmetics.utils.NickRenderUtils.invalidateLocalTargetsCache();});context.waitTicks(3);
            context.takeScreenshot("preview-active-game-font");
            System.out.println("PREVIEW_ACTIVE_DEFAULT_FONT_RESOURCE_PACK_PIXELS_AND_RELOAD_OK");
        }finally{
            context.runOnClient(client->{
                ConfigManager.uiLanguage=language;ConfigManager.nickTweaksNickChanger=nick;ConfigManager.nickTweaksEnabled=enabled;ConfigManager.nickTweaksBoldSelf=bold;
                ConfigManager.nickTweaksCustomNickColorEnabled=custom;ConfigManager.nickTweaksChromaEnabled=chroma;ConfigManager.uiAnimationsEnabled=motion;
                com.customcosmetics.utils.NickRenderUtils.invalidateLocalTargetsCache();ClientUiAccess.setScreen(client,null);UiLocale.refresh();
            });
        }
        } finally {
            context.runOnClient(client -> {
                UiFonts.clear();
                ConfigManager.useFontInGame = gameFont;
                ConfigManager.offlineMode = offline;
            });
        }
    }
    private static boolean overlayCleared(net.minecraft.client.Minecraft client){
        try{return client.gui.getClass().getMethod("overlay").invoke(client.gui)==null;}
        catch(NoSuchMethodException legacy){try{return client.getClass().getMethod("getOverlay").invoke(client)==null;}catch(ReflectiveOperationException error){throw new AssertionError(error);}}
        catch(ReflectiveOperationException error){throw new AssertionError(error);}
    }
    private static int previewInk(ClientGameTestContext context)throws Exception{
        var count=new java.util.concurrent.CompletableFuture<Integer>();
        context.runOnClient(client->{
            var screen=ClientUiAccess.screen(client);double scale=client.getWindow().getGuiScale();
            var layout=StudioLayout.of(client.getWindow().getGuiScaledWidth(),client.getWindow().getGuiScaledHeight());
            int left=(int)(((Integer)read(screen,"contentX")+16)*scale),top=(int)((layout.contentTop()+35)*scale);
            java.lang.reflect.Method method;
            try{method=client.gameRenderer.getClass().getMethod("mainRenderTarget");}catch(NoSuchMethodException legacy){method=client.getClass().getMethod("getMainRenderTarget");}
            var target=method.invoke(method.getDeclaringClass().isInstance(client.gameRenderer)?client.gameRenderer:client);
            net.minecraft.client.Screenshot.takeScreenshot((com.mojang.blaze3d.pipeline.RenderTarget)target,image->{try(image){int ink=0;
                for(int y=top;y<top+(int)(17*scale);y++)for(int x=left;x<left+(int)(120*scale);x++){
                    int c=image.getPixel(x,y);if((c>>16&255)>140&&(c>>8&255)>140&&(c&255)>140)ink++;
                }count.complete(ink);
            }catch(Throwable error){count.completeExceptionally(error);}});
        });context.waitFor(client->count.isDone());return count.join();
    }

    public static void checkUpdateOffer(ClientGameTestContext context)throws Exception{
        var type=com.customcosmetics.update.UpdateChecker.class;var field=type.getDeclaredField("check");field.setAccessible(true);Object original=field.get(null);
        boolean enabled=ConfigManager.updateCheckEnabled,offline=ConfigManager.offlineMode;String language=ConfigManager.uiLanguage;
        try{
            var fake=new com.customcosmetics.update.GitHubUpdateCheck("2.0.0-dev.6", com.customcosmetics.client.ClientEdition.installed(), () -> true);
            var start=fake.getClass().getDeclaredMethod("start",java.util.function.Supplier.class,java.util.concurrent.Executor.class);start.setAccessible(true);
            start.invoke(fake,(java.util.function.Supplier<java.util.Optional<String>>)()->java.util.Optional.of("2.0.0"),(java.util.concurrent.Executor)Runnable::run);field.set(null,fake);
            context.runOnClient(client->{ConfigManager.updateCheckEnabled=true;ConfigManager.offlineMode=false;ConfigManager.uiLanguage="zh_cn";ClientUiAccess.setScreen(client,new net.minecraft.client.gui.screens.TitleScreen());com.customcosmetics.update.UpdateChecker.tick(client);});
            context.runOnClient(client->{if(!(ClientUiAccess.screen(client) instanceof UpdateScreen))throw new AssertionError("No update popup on title screen");});context.waitTicks(4);context.takeScreenshot("startup-update-popup");
            popupClick(context,"Update after next launch");context.runOnClient(client->{if(!ConfigManager.updateOnNextLaunch||!(ClientUiAccess.screen(client) instanceof net.minecraft.client.gui.screens.TitleScreen))throw new AssertionError("Deferred update choice was not retained");});
            context.runOnClient(client->ClientUiAccess.setScreen(client,new UpdateScreen(ClientUiAccess.screen(client),"2.0.0-dev.6","2.0.0",false)));
            popupClick(context,"Update Later");context.runOnClient(client->{if(ConfigManager.updateOnNextLaunch)throw new AssertionError("Later did not clear automatic opt-in");});
            context.runOnClient(client->{if(!net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment())throw new AssertionError("Download test requires an isolated development client");ClientUiAccess.setScreen(client,new UpdateScreen(ClientUiAccess.screen(client),"2.0.0-dev.6","2.0.0",false));});
            popupClick(context,"Update Now");context.waitFor(client->{try{return !(Boolean)read(ClientUiAccess.screen(client),"busy");}catch(Exception error){throw new AssertionError(error);}},200);
            context.runOnClient(client->{if(!read(ClientUiAccess.screen(client),"status").equals("Update failed. Your installed mod is unchanged."))throw new AssertionError("Development update was not rejected safely");ClientUiAccess.screen(client).onClose();});
            context.runOnClient(client->{
                var parent=ClientUiAccess.screen(client);var screen=new UpdateScreen(parent,"3.2.0","3.2.1",false);
                ClientUiAccess.setScreen(client,screen);
                var download=new java.util.concurrent.CompletableFuture<>();
                var task=UpdateScreen.class.getDeclaredField("downloadTask");task.setAccessible(true);task.set(screen,download);
                var busy=UpdateScreen.class.getDeclaredField("busy");busy.setAccessible(true);busy.set(screen,true);
                screen.onClose();if(!download.isCancelled()||ClientUiAccess.screen(client)!=parent)throw new AssertionError("Closing the update screen did not cancel its download");
                ClientUiAccess.setScreen(client,screen);if((Boolean)busy.get(screen))throw new AssertionError("Restoring the update screen left it permanently busy");
                ClientUiAccess.setScreen(client,parent);
                var second=new UpdateScreen(parent,"3.2.0","3.2.1",false);ClientUiAccess.setScreen(client,second);
                var preparation=new java.util.concurrent.CompletableFuture<>();
                var arm=UpdateScreen.class.getDeclaredField("armingTask");arm.setAccessible(true);arm.set(second,preparation);
                ClientUiAccess.setScreen(client,parent);if(!preparation.isCancelled())throw new AssertionError("Replacing the update screen left its restart preparation running");
            });
            System.out.println("TITLE_UPDATE_THREE_CHOICES_DEFER_LATER_AND_SAFE_DEVELOPMENT_GUARD_OK");
            System.out.println("UPDATE_SCREEN_CLOSE_AND_REPLACEMENT_CANCEL_BACKGROUND_WORK_OK");
        }finally{field.set(null,original);context.runOnClient(client->{ConfigManager.updateCheckEnabled=enabled;ConfigManager.offlineMode=offline;ConfigManager.uiLanguage=language;ConfigManager.updateOnNextLaunch=false;UiLocale.refresh();ClientUiAccess.setScreen(client,new net.minecraft.client.gui.screens.TitleScreen());});}
    }
    private static void popupClick(ClientGameTestContext context,String title)throws Exception{
        var point=context.computeOnClient(client->{var button=widget(client,title,PinkUi.Action.class);double scale=client.getWindow().getGuiScale();return new double[]{(button.getX()+button.getWidth()/2d)*scale,(button.getY()+button.getHeight()/2d)*scale};});
        context.getInput().setCursorPos(point[0],point[1]);context.getInput().pressMouse(ClientInput.MOUSE_LEFT);context.waitTicks(2);
    }

    /** Clicking beyond one pane must not leave that pane hidden by the input clipping mask. */
    public static void checkViewportVisibility(ClientGameTestContext context) throws Exception {
        context.getInput().resizeWindow(1280,800);context.waitTicks(3);
        for(String mode:java.util.List.of("light","dark")){
            context.runOnClient(client->{client.options.guiScale().set(2);ConfigManager.uiThemeMode=mode;ConfigManager.uiAnimationsEnabled=false;
                ClientUiAccess.setScreen(client,new CosmeticsScreen(null,CosmeticsScreen.Page.THEME));});
            click(context,"Accent Color",PinkUi.Field.class);
            context.runOnClient(client->{
                var screen=ClientUiAccess.screen(client);var field=widget(client,"Accent Color",PinkUi.Field.class);
                if(field.getY()+field.getHeight()/2<=(Integer)read(screen,"navBottom"))throw new AssertionError("Fixture did not click beyond the sidebar viewport");
                assertPaneVisibility(screen,"sidebarControls",(Integer)read(screen,"navTop"),(Integer)read(screen,"navBottom"));
            });
            click(context,"Search Settings",PinkUi.Field.class);
            context.runOnClient(client->{var screen=ClientUiAccess.screen(client);
                assertPaneVisibility(screen,"controls",(Integer)read(screen,"viewTop"),(Integer)read(screen,"viewBottom"));
                assertPaneVisibility(screen,"sidebarControls",(Integer)read(screen,"navTop"),(Integer)read(screen,"navBottom"));});
            context.getInput().setCursorPos(1270,790);context.waitTicks(3);
            assertSidebarPixels(context,mode);
            context.takeScreenshot("theme-"+mode+"-sidebar-after-field-and-search-clicks");
        }
        context.runOnClient(client->{ConfigManager.uiThemeMode="dark";ConfigManager.uiAnimationsEnabled=true;ClientUiAccess.setScreen(client,null);});
        System.out.println("THEME_LIGHT_DARK_SIDEBAR_PIXELS_AND_CLIPPED_INPUT_VISIBILITY_RESTORE_OK");
    }
    private static void assertPaneVisibility(Object screen,String listName,int top,int bottom)throws Exception{
        for(Object placement:(java.util.List<?>)read(screen,listName)){
            var method=placement.getClass().getDeclaredMethod("widget");method.setAccessible(true);var w=(AbstractWidget)method.invoke(placement);
            int inset=listName.equals("controls")&&w instanceof PinkUi.Field field?field.insetY():0;
            boolean expected=w.getBottom()+inset>top&&w.getY()-inset<bottom;
            if(w.visible!=expected)throw new AssertionError(listName+" visibility was not restored after a clipped click: "+w.getMessage().getString());
        }
    }
    private static void assertSidebarPixels(ClientGameTestContext context,String mode)throws Exception{
        var count=new java.util.concurrent.CompletableFuture<Integer>();
        context.runOnClient(client->{
            var w=widget(client,"Nick Changer",PinkUi.Action.class);double scale=client.getWindow().getGuiScale();
            int expected=PinkUi.TEXT,left=(int)((w.getX()+11)*scale),top=(int)((w.getY()+(w.getHeight()-9)/2)*scale);
            java.lang.reflect.Method method;
            try{method=client.gameRenderer.getClass().getMethod("mainRenderTarget");}catch(NoSuchMethodException legacy){method=client.getClass().getMethod("getMainRenderTarget");}
            var target=method.invoke(method.getDeclaringClass().isInstance(client.gameRenderer)?client.gameRenderer:client);
            net.minecraft.client.Screenshot.takeScreenshot((com.mojang.blaze3d.pipeline.RenderTarget)target,image->{try(image){int found=0;
                for(int y=top;y<top+(int)(9*scale);y++)for(int x=left;x<left+(int)(client.font.width("Nick Changer")*scale);x++){
                    int c=image.getPixel(x,y);if(Math.abs((c>>16&255)-(expected>>16&255))<15&&Math.abs((c>>8&255)-(expected>>8&255))<15&&Math.abs((c&255)-(expected&255))<15)found++;
                }count.complete(found);
            }catch(Throwable error){count.completeExceptionally(error);}});
        });context.waitFor(client->count.isDone());
        if(count.join()<40)throw new AssertionError(mode+" sidebar label is not visibly rendered in the theme text color: "+count.join());
    }

    /** Native theme editing, persistent local preferences, and both high/low contrast modes. */
    private static void checkTheme(ClientGameTestContext context) throws Exception {
        context.getInput().resizeWindow(1600,1000);context.waitTicks(3);
        context.runOnClient(client->{
            ConfigManager.uiThemeMode="dark";ConfigManager.uiAccentColor=0x6DB29A;
            ConfigManager.uiAnimationsEnabled=true;ConfigManager.uiBackgroundBlur=false;
            ClientUiAccess.setScreen(client,new CosmeticsScreen(null,CosmeticsScreen.Page.THEME));
        });context.getInput().setCursorPos(1595,995);context.waitTicks(5);context.takeScreenshot("interface-dark");
        var hoverBounds=context.computeOnClient(client->{var w=widget(client,"Ocean",PinkUi.Action.class);return new int[]{w.getX(),w.getY(),w.getWidth(),w.getHeight()};});
        var hoverPoint=context.computeOnClient(client->{double scale=client.getWindow().getGuiScale();return new double[]{(hoverBounds[0]+hoverBounds[2]/2d)*scale,(hoverBounds[1]+hoverBounds[3]/2d)*scale};});
        context.getInput().setCursorPos(hoverPoint[0],hoverPoint[1]);context.waitTicks(6);
        context.runOnClient(client->{var w=widget(client,"Ocean",PinkUi.Action.class);
            if(w.getX()!=hoverBounds[0]||w.getY()!=hoverBounds[1]||w.getWidth()!=hoverBounds[2]||w.getHeight()!=hoverBounds[3]||!w.isMouseOver(hoverBounds[0]+1,hoverBounds[1]+1))
                throw new AssertionError("Hover feedback moved the logical button bounds or broke edge clicks");
        });
        context.takeScreenshot("interface-spring-hover-fixed-hitbox");
        type(context,"Accent Color","#729FD4");
        context.runOnClient(client->{if(ConfigManager.uiAccentColor!=0x729FD4||PinkUi.PINK!=0xFF729FD4)throw new AssertionError("Typed theme color was not applied");});
        type(context,"Accent Color","#invalid");
        context.runOnClient(client->{if(ConfigManager.uiAccentColor!=0x729FD4)throw new AssertionError("Invalid color overwrote the theme");});
        type(context,"Accent Color","#729FD4");
        click(context,"Mode: Dark",PinkUi.Action.class);context.waitTicks(5);
        context.runOnClient(client->{if(!ConfigManager.uiThemeMode.equals("light")||PinkUi.PANEL!=0xFFFAFBFC)throw new AssertionError("Light palette was not rebuilt");});
        context.takeScreenshot("interface-light");
        click(context,"Interface Animations",PinkUi.Toggle.class);
        context.runOnClient(client->{if(ConfigManager.uiAnimationsEnabled)throw new AssertionError("Reduced motion did not apply");});
        click(context,"Background Blur",PinkUi.Toggle.class);
        context.runOnClient(client->{if(!ConfigManager.uiBackgroundBlur)throw new AssertionError("Optional blur did not apply");});
        context.getInput().pressKey(ClientInput.ESCAPE);context.waitTicks(3);
        ConfigManager.awaitPendingSaves();
        var saved=JsonParser.parseString(Files.readString(CosmeticsConfigDir.getCosmeticsConfigDir().resolve("config.json"))).getAsJsonObject().getAsJsonObject("settings");
        if(!saved.get("uiThemeMode").getAsString().equals("light")||saved.get("uiAccentColor").getAsInt()!=0x729FD4||saved.get("uiAnimationsEnabled").getAsBoolean()||!saved.get("uiBackgroundBlur").getAsBoolean())
            throw new AssertionError("Closing the theme menu failed to persist preferences");
        context.runOnClient(client->ClientUiAccess.setScreen(client,new CosmeticsScreen(null,CosmeticsScreen.Page.THEME)));
        click(context,"Reset Theme",PinkUi.Action.class);
        context.runOnClient(client->{if(!ConfigManager.uiAnimationsEnabled||ConfigManager.uiBackgroundBlur||!ConfigManager.uiThemeMode.equals("light")||!ConfigManager.uiGlassTheme||ConfigManager.uiAccentColor!=0xFFA8CA)throw new AssertionError("Theme reset failed");});
        click(context,"Overview",PinkUi.Action.class);context.getInput().setCursorPos(1595,995);context.waitTicks(5);context.takeScreenshot("interface-home");
        click(context,"Animations",PinkUi.Action.class);context.getInput().setCursorPos(1595,995);context.waitTicks(5);context.takeScreenshot("interface-settings");
        context.runOnClient(client->ClientUiAccess.setScreen(client,null));context.waitTicks(5);
        System.out.println("UI_THEME_NATIVE_EDIT_INVALID_INPUT_LIGHT_DARK_REDUCED_MOTION_BLUR_PERSISTENCE_AND_RESET_OK");
    }

    /** Exercise clipping, independent navigation and catalogue destinations at real GUI scales. */
    public static void checkStudioRedesign(ClientGameTestContext context) throws Exception {
        for (int[] size : new int[][]{{1600, 1000}, {854, 480}, {640, 480}}) {
            context.getInput().resizeWindow(size[0], size[1]); context.waitTicks(3);
            context.runOnClient(client -> {
                client.options.guiScale().set(2);
                ClientUiAccess.setScreen(client, new CosmeticsScreen(null, CosmeticsScreen.Page.SIZE));
            });
            click(context, "Overview", PinkUi.Action.class);
            context.runOnClient(client -> {
                var screen = ClientUiAccess.screen(client);
                if (read(screen, "page") != CosmeticsScreen.Page.MAIN) throw new AssertionError("Overview did not open");
                if (screen.children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast)
                    .anyMatch(widget -> widget.getMessage().getString().toLowerCase(java.util.Locale.ROOT).contains("waypoint")
                        || widget.getMessage().getString().toLowerCase(java.util.Locale.ROOT).contains("shortcuts")))
                    throw new AssertionError("Command tools gained unwanted GUI buttons");
                int contentX = (Integer) read(screen, "contentX"), contentWidth = (Integer) read(screen, "contentWidth");
                if (contentWidth < 160) throw new AssertionError("Minimum studio content width was lost");
                for (var child : screen.children()) if (child instanceof AbstractWidget widget && widget.getX() >= contentX
                    && !widget.getMessage().getString().equals("×") && widget.getRight() > contentX + contentWidth)
                    throw new AssertionError("Overview control overflows its content area: " + widget.getMessage().getString());
            });
            context.waitTicks(2); context.takeScreenshot("studio-overview-" + size[0]);
            click(context, "Connections", PinkUi.Action.class);
            context.waitTicks(8);
            context.runOnClient(client -> {
                var screen = (CosmeticsScreen) ClientUiAccess.screen(client);
                int x = (Integer) read(screen, "panelX") + 20, top = (Integer) read(screen, "navTop");
                screen.mouseScrolled(x, top + 20, 0, -100);
                var maximum=CosmeticsScreen.class.getDeclaredMethod("maxNavScroll");maximum.setAccessible(true);
                if ((Integer)read(screen,"navScroll") != ((Number)maximum.invoke(screen)).intValue())
                    throw new AssertionError("Sidebar did not reach the bottom");
                screen.mouseScrolled(x, top + 20, 0, 100);
                if ((Integer) read(screen, "navScroll") != 0) throw new AssertionError("Sidebar did not return to top");
            });
            click(context, "Party Sharing", PinkUi.Action.class);
            context.runOnClient(client -> {
                if (read(ClientUiAccess.screen(client), "page") != CosmeticsScreen.Page.PARTY)
                    throw new AssertionError("Sidebar did not open Party Sharing at " + size[0]);
            });
        }
        context.getInput().resizeWindow(1600, 1000); context.waitTicks(3);
        var missingSettings = new java.util.LinkedHashSet<String>();
        for (var page : java.util.List.of(CosmeticsScreen.Page.SIZE, CosmeticsScreen.Page.NICK, CosmeticsScreen.Page.COLOR,
            CosmeticsScreen.Page.CHROMA, CosmeticsScreen.Page.PRESETS, CosmeticsScreen.Page.ANIMATIONS, CosmeticsScreen.Page.DAMAGE,
            CosmeticsScreen.Page.ITEMS, CosmeticsScreen.Page.ACCESSORIES, CosmeticsScreen.Page.PARTY, CosmeticsScreen.Page.LOCATION_SHARING, CosmeticsScreen.Page.SKINS,
            CosmeticsScreen.Page.MAP, CosmeticsScreen.Page.SYNC, CosmeticsScreen.Page.MODULES, CosmeticsScreen.Page.THEME)) {
            context.runOnClient(client -> {
                ClientUiAccess.setScreen(client, new CosmeticsScreen(null, page));
                if(page==CosmeticsScreen.Page.ACCESSORIES){if(!(ClientUiAccess.screen(client) instanceof WardrobeScreen))throw new AssertionError("Legacy equipment destination still opens an intermediate page");return;}
                @SuppressWarnings("unchecked") var options = (java.util.List<SettingsSearch.Entry>) read(ClientUiAccess.screen(client), "searchOptions");
                for (var option : options) if (SettingsCatalog.entries().stream().noneMatch(entry -> entry.page().equals(page.name())
                    && SettingsSearch.sameSetting(option.title(), entry.title())))
                    missingSettings.add(page + " / " + option.title());
            });
        }
        if (!missingSettings.isEmpty()) throw new AssertionError("Settings missing from catalogue: " + missingSettings);
        checkSelectedCreatureSearch(context);
        context.runOnClient(client -> ClientUiAccess.setScreen(client, new CosmeticsScreen(null, CosmeticsScreen.Page.SIZE)));
        type(context, "Search Settings", "Location Tracer Color");
        click(context, "Location Tracer Color", PinkUi.Action.class);
        context.runOnClient(client -> {
            var screen = ClientUiAccess.screen(client);
            var target = widget(client, "Location Tracer Color", PinkUi.Field.class);
            if (read(screen, "page") != CosmeticsScreen.Page.LOCATION_SHARING || !target.visible
                || target.getY() < (Integer) read(screen, "viewTop") || target.getBottom() > (Integer) read(screen, "viewBottom"))
                throw new AssertionError("Search did not reveal the current setting location");
            // A thumb press must retain the original grab point instead of recentering the list.
            var offset = CosmeticsScreen.class.getDeclaredField("scroll"); offset.setAccessible(true);
            var maximum = CosmeticsScreen.class.getDeclaredMethod("maxScroll"); maximum.setAccessible(true);
            var apply = CosmeticsScreen.class.getDeclaredMethod("positionControls"); apply.setAccessible(true);
            double max = (Double) maximum.invoke(screen); offset.setDouble(screen, Math.floor(max / 2)); apply.invoke(screen);
            var barMethod = CosmeticsScreen.class.getDeclaredMethod("contentScrollbar"); barMethod.setAccessible(true);
            Object bar = barMethod.invoke(screen);
            var startMethod = bar.getClass().getDeclaredMethod("thumbStart", int.class); startMethod.setAccessible(true);
            int thumbTop = (Integer) startMethod.invoke(bar, (int) offset.getDouble(screen));
            int x = (Integer) read(screen, "contentX") + (Integer) read(screen, "contentWidth") + 8;
            double before = offset.getDouble(screen);
            var info = new net.minecraft.client.input.MouseButtonInfo(ClientInput.MOUSE_LEFT, 0);
            var press = new net.minecraft.client.input.MouseButtonEvent(x, thumbTop + 2, info);
            if (!screen.mouseClicked(press, false)) throw new AssertionError("Scrollbar thumb was not clickable");
            if (Math.abs(offset.getDouble(screen) - before) > max / Math.max(1, (Integer) read(screen, "viewBottom") - (Integer) read(screen, "viewTop")) + 1)
                throw new AssertionError("Scrollbar jumped when grabbed away from its center");
            var end = new net.minecraft.client.input.MouseButtonEvent(x, (Integer) read(screen, "viewBottom") + 100, info);
            screen.mouseDragged(end, 0, 500); screen.mouseReleased(end);
            if (offset.getDouble(screen) != max) throw new AssertionError("Scrollbar drag did not reach the end");
        });
        context.takeScreenshot("studio-search-destination");
        context.runOnClient(client -> ClientUiAccess.setScreen(client, null));
        System.out.println("STUDIO_OVERVIEW_RESPONSIVE_NAVIGATION_AND_LIGHTWEIGHT_SEARCH_OK");
    }
    private static void checkSelectedCreatureSearch(ClientGameTestContext context) throws Exception {
        String previous = context.computeOnClient(client -> ConfigManager.creatureModel);
        try {
            context.runOnClient(client -> {
                ConfigManager.creatureModel = "chicken";
                ClientUiAccess.setScreen(client, new CosmeticsScreen(null, CosmeticsScreen.Page.SYNC));
            });
            type(context, "Search Settings", "Chicken");
            click(context, "Chicken", PinkUi.Action.class);
            context.runOnClient(client -> {
                var screen = ClientUiAccess.screen(client);
                var target=widget(client,"Chicken",PinkUi.Action.class);
                if(!(screen instanceof CreatureModelScreen)||!target.visible||screen.children().size()>30)throw new AssertionError("Search did not open the compact creature picker");
            });
        } finally {
            context.runOnClient(client -> {
                ConfigManager.creatureModel = previous;
                ClientUiAccess.setScreen(client, null);
            });
        }
    }
    private static Object read(Object object,String name) throws Exception {
        for(Class<?> type=object.getClass();type!=null;type=type.getSuperclass())try{var field=type.getDeclaredField(name);field.setAccessible(true);return field.get(object);}catch(NoSuchFieldException missing){}
        throw new NoSuchFieldException(name);
    }
    private static AbstractWidget widget(net.minecraft.client.Minecraft client,String prefix,Class<?> type) {
        return ClientUiAccess.screen(client).children().stream().filter(type::isInstance).map(child -> (AbstractWidget) child)
            .filter(child -> child.getMessage().getString().startsWith(prefix)).findFirst().orElseThrow(() -> new AssertionError("Missing control " + prefix));
    }
    private static void click(ClientGameTestContext context,String prefix,Class<?> type) throws Exception {
        var parentLabel = new AtomicReference<String>();
        context.runOnClient(client -> {
            var screen=ClientUiAccess.screen(client);
            if (!(screen instanceof CosmeticsScreen)) return;
            var target=widget(client,prefix,type);
            for(var entry:(java.util.List<?>)read(screen,"sidebarControls")){
                if(read(entry,"widget")!=target) continue;
                var parent=read(entry,"parent");
                if(parent!=null && parent!=read(screen,"expanded")) parentLabel.set((String)read(parent,"label"));
                break;
            }
        });
        if(parentLabel.get()!=null){
            click(context,parentLabel.get(),PinkUi.Action.class);
            context.waitTicks(8);
        }
        var position = new AtomicReference<double[]>();
        context.runOnClient(client -> {
            var screen = ClientUiAccess.screen(client); var widget = widget(client,prefix,type);
            if (!(screen instanceof CosmeticsScreen)) {
                // Child screens position their controls directly; they do not own studio scroll fields.
            } else if (widget.getX() < (Integer) read(screen, "contentX")) {
                if (widget instanceof RepositoryButton || widget.getMessage().getString().equals("Settings")) {
                    // Footer controls are fixed outside both scroll viewports.
                } else if (widget.getY() < (Integer) read(screen, "navTop") || widget.getBottom() > (Integer) read(screen, "navBottom")) {
                    var offset = CosmeticsScreen.class.getDeclaredField("navScroll"); offset.setAccessible(true);
                    var maximum = CosmeticsScreen.class.getDeclaredMethod("maxNavScroll"); maximum.setAccessible(true);
                    offset.setInt(screen, Math.clamp(offset.getInt(screen) + widget.getY() - (Integer) read(screen, "navTop"), 0, (Integer) maximum.invoke(screen)));
                    var apply = CosmeticsScreen.class.getDeclaredMethod("positionNavigation"); apply.setAccessible(true); apply.invoke(screen);
                }
            } else if (!(widget instanceof PinkUi.Field && widget.getMessage().getString().equals("Search Settings"))
                && (widget.getY() < (Integer)read(screen,"viewTop") || widget.getBottom() > (Integer)read(screen,"viewBottom"))) {
                var scroll = CosmeticsScreen.class.getDeclaredField("scroll"); scroll.setAccessible(true);
                var maximum = CosmeticsScreen.class.getDeclaredMethod("maxScroll"); maximum.setAccessible(true);
                scroll.setDouble(screen,Math.clamp((Double)scroll.get(screen) + widget.getY() - (Integer)read(screen,"viewTop") - 20,0,(Double)maximum.invoke(screen)));
                var apply = CosmeticsScreen.class.getDeclaredMethod("positionControls"); apply.setAccessible(true); apply.invoke(screen);
            }
            double scale = client.getWindow().getGuiScale();
            position.set(new double[]{(widget.getX() + widget.getWidth()/2.0)*scale,(widget.getY() + widget.getHeight()/2.0)*scale});
        });
        context.getInput().setCursorPos(position.get()[0],position.get()[1]); context.getInput().pressMouse(ClientInput.MOUSE_LEFT); context.waitTicks(2);
    }
    private static void type(ClientGameTestContext context,String name,String value) throws Exception {
        click(context,name,PinkUi.Field.class);
        context.runOnClient(client -> {
            var field = (PinkUi.Field)widget(client,name,PinkUi.Field.class);
            if (!field.isFocused()) throw new AssertionError("Click did not focus " + name);
            field.setValue("");
        });
        context.getInput().typeChars(value); context.waitTicks(2);
    }
    private static void bottom(ClientGameTestContext context) {
        context.getInput().setCursorPos(950,500); context.getInput().scroll(-100); context.waitTicks(2);
    }
}
