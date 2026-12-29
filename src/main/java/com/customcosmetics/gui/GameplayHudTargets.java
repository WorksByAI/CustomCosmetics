// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.gameplay.*;
import com.customcosmetics.features.gameplay.dungeonapi.DungeonMenu;
import com.customcosmetics.features.hud.HudEditTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import java.util.ArrayList;
import java.util.List;

public final class GameplayHudTargets {
    private GameplayHudTargets() {}
    public static void init() {
        HudLayoutEditor.installModuleSupport(GameplayHudTargets::entries, new GameplayTarget(2),
            GameplayHudTargets::settings);
    }

    private static Screen settings(Screen parent, HudEditTarget target) {
        if (target instanceof GameplayTarget local && local.id() == 2) return new CheatingConfigScreen(parent, true);
        if (target instanceof GameplayTarget || target instanceof MapTarget)
            return CosmeticsScreen.forHudModule(parent, target.name());
        if (target instanceof DungeonTarget dungeon)
            return CosmeticsScreen.forHudModule(parent, dungeon.moduleName());
        var addon = CheatingAddons.hudOwner(target);
        if (addon == null) return parent;
        return CosmeticsScreen.forHudAddon(parent, () -> CheatingScreen.addonSettings(parent, addon, target.name()));
    }

    static List<HudEditTarget> entries() {
        var result=new ArrayList<HudEditTarget>();
        var menu=DungeonIntegration.menu();
        if (menu!=null) {
            result.add(new MapTarget(menu,menu.hollowsHud()));
            for (var target : menu.hudTargets()) result.add(new DungeonTarget(menu,target));
        }
        if (GameplayModule.F7_TIMER.localControl()) result.add(new GameplayTarget(0));
        result.add(new GameplayTarget(1));
        for (var hud : CheatingAddons.huds()) result.add(hud.target());
        return List.copyOf(result);
    }
    private record DungeonTarget(DungeonMenu menu,DungeonMenu.PositionHud hud) implements HudEditTarget {
        public String name() { return hud.name(); }
        String moduleName() {
            // CsbDungeonMenu names a position HUD "Module · HUD" in every bundled variant.
            String title = hud.name();
            for (var entry : menu.modules()) {
                if (title.equals(entry.name()) || title.startsWith(entry.name() + " · ")) return entry.name();
            }
            return null;
        }
        public boolean enabled() { return true; }
        public Bounds bounds(int width,int height) {
            var b=hud.bounds(width,height);
            return new Bounds(b.x(),b.y(),b.width(),b.height());
        }
        public float scale() { return hud.scale(); }
        public void move(int x,int y,int width,int height) { hud.move(x,y,width,height); }
        public void scale(double amount) {
            hud.setScale(Math.clamp(Math.round((scale()+Math.signum(amount)*.1)*10)/10f,.3f,5f));
        }
        public void save() { menu.save(); }
        public void reset() { hud.reset(); }
    }
    private record MapTarget(DungeonMenu menu,DungeonMenu.HollowsHud map) implements HudEditTarget {
        public String name() { return "Crystal Hollows Map"; }
        public boolean enabled() { return map.enabled(); }
        public Bounds bounds(int width,int height) {
            var b=map.bounds(width,height);
            return new Bounds(b.x(),b.y(),b.size(),b.size());
        }
        public float scale() { return map.scale(); }
        public void move(int x,int y,int width,int height) { map.move((float)x/width,(float)y/height); }
        public void scale(double amount) {
            map.setScale(Math.clamp(Math.round((scale()+Math.signum(amount)*.1)*10)/10f,.3f,5f));
        }
        public void save() { menu.save(); }
        public void reset() { map.reset(); }
        public void draw(GuiGraphicsExtractor graphics) { map.drawPreview(graphics); }
        public boolean hasPreview() { return true; }
    }
    private record GameplayTarget(int id) implements HudEditTarget {
        public String name() {
            return switch(id) {
                case 0 -> GameplayModule.F7_TIMER.label;
                case 1 -> GameplayModule.TREVOR_HELPER.label;
                default -> EnabledModulesHud.TITLE;
            };
        }
        public Bounds bounds(int width,int height) {
            if (id==2) return new Bounds(EnabledModulesHud.x(width),EnabledModulesHud.y(height),
                Math.max(30,EnabledModulesHud.width()),Math.max(12,EnabledModulesHud.height()));
            var font=Minecraft.getInstance().font;
            int w=(int)Math.ceil(font.width(GameplayFeatures.hudPreview(id))*scale());
            int h=(int)Math.ceil(font.lineHeight*scale());
            return new Bounds(GameplayFeatures.hudX(id,width,w),GameplayFeatures.hudY(id,height,h),w,h);
        }
        public boolean enabled() { return GameplayFeatures.hudEnabled(id); }
        public float scale() { return id==2 ? EnabledModulesHud.scale() : GameplayFeatures.hudScale(id); }
        public void move(int x,int y,int width,int height) {
            float fx=(float)x/width,fy=(float)y/height;
            switch(id) {
                case 0 -> { ConfigManager.f7HudX=fx; ConfigManager.f7HudY=fy; }
                case 1 -> { ConfigManager.trevorHudX=fx; ConfigManager.trevorHudY=fy; }
                default -> EnabledModulesHud.move(x, y, width, height);
            }
        }
        public void scale(double amount) {
            if (id==2) ConfigManager.enabledModulesScale=Math.clamp(Math.round((scale()+Math.signum(amount)*.1)*10)/10f,.2f,5f);
            else GameplayFeatures.scaleHud(id,amount);
        }
        public void reset() {
            if (id==2) {
                ConfigManager.enabledModulesX=.8f; ConfigManager.enabledModulesY=.05f; ConfigManager.enabledModulesScale=1;
                ConfigManager.enabledModulesAnchorWidth = ConfigManager.enabledModulesAnchorHeight = -1;
                return;
            }
            if (id==0) { ConfigManager.f7HudX=.02f; ConfigManager.f7HudY=.08f; }
            else { ConfigManager.trevorHudX=.02f; ConfigManager.trevorHudY=.26f; }
            int slot=id==0 ? 0 : 6;
            var scales=ConfigManager.gameplayHudScales;
            if (slot<scales.length) {
                scales=scales.clone();
                scales[slot]=0;
                ConfigManager.gameplayHudScales=scales;
            }
        }
        public void draw(GuiGraphicsExtractor graphics) {
            if (id==2) EnabledModulesHud.draw(graphics,true);
            else GameplayFeatures.drawHudPreview(graphics,id);
        }
        public boolean hasPreview() { return true; }
    }
}
