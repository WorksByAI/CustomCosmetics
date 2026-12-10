// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.customcosmetics.config.ConfigManager;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Common chrome for every mod dialog; no global render or client-tick hook. */
public abstract class ThemedScreen extends Screen {
    protected net.minecraft.client.gui.Font font;
    private final UiTooltipPositioner tooltipPositioner=new UiTooltipPositioner(this);
    public final net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner beginTooltip(GuiGraphicsExtractor g,net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner original){return tooltipPositioner.begin(g,original);}
    public final void endTooltip(){tooltipPositioner.end();}
    protected ThemedScreen(Component title){this(title, true);}
    private ThemedScreen(Component title, boolean translate){super(translate ? localizeTitle(title) : title);font=UiFonts.get(super.font);UiTheme.refresh();}

    static abstract class English extends ThemedScreen {
        protected English(Component title) { super(title, false); }

        protected static String keyLabel(InputConstants.Key key) {
            if (key.equals(InputConstants.UNKNOWN)) return "Unassigned";
            var display = key.getDisplayName();
            if (display.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents text) {
                String label = EnglishKeys.NAMES.get(text.getKey());
                if (label != null) return String.format(java.util.Locale.ROOT, label, text.getArgs());
            }
            return display.getString();
        }

        private static class EnglishKeys {
            private static final java.util.Map<String, String> NAMES = load();

            private static java.util.Map<String, String> load() {
                var names = new java.util.HashMap<String, String>();
                try (var stream = net.minecraft.locale.Language.class.getResourceAsStream("/assets/minecraft/lang/en_us.json")) {
                    if (stream != null) net.minecraft.locale.Language.loadFromJson(stream, (key, name) -> {
                        if (key.startsWith("key.")) names.put(key, name);
                    });
                } catch (java.io.IOException ignored) {
                    return java.util.Map.of();
                }
                return java.util.Map.copyOf(names);
            }
        }

        @Override protected <T extends net.minecraft.client.gui.components.events.GuiEventListener
                & net.minecraft.client.gui.components.Renderable & net.minecraft.client.gui.narration.NarratableEntry>
                T addRenderableWidget(T widget) {
            return super.addRenderableWidget(english(widget));
        }

        @Override protected <T extends net.minecraft.client.gui.components.events.GuiEventListener
                & net.minecraft.client.gui.narration.NarratableEntry> T addWidget(T widget) {
            return super.addWidget(english(widget));
        }

        private static <T> T english(T widget) {
            if (widget instanceof PinkUi.Action action) action.rawLabel();
            if (widget instanceof PinkUi.Slider slider) slider.rawLabel();
            if (widget instanceof PinkUi.Field field) field.rawLabel();
            return widget;
        }
    }

    int widgetOffsetX() { return 0; }
    int widgetOffsetY() { return 0; }

    protected final void resetKeys(String... names) {
        var owned = java.util.Set.of(names);
        boolean changed = false;
        for (var mapping : minecraft.options.keyMappings) {
            if (owned.contains(mapping.getName()) && !mapping.isDefault()) {
                mapping.setKey(mapping.getDefaultKey());
                changed = true;
            }
        }
        if (changed) {
            net.minecraft.client.KeyMapping.resetMapping();
            minecraft.options.save();
        }
    }
    /** Content previews use the live game renderer, including resource packs and font-mod hooks. */
    protected final net.minecraft.client.gui.Font previewFont(){
        var active=minecraft.font;
        return active!=null?active:super.font;
    }
    public boolean keepsHudVisible() { return false; }
    private static Component localizeTitle(Component title){UiLocale.refresh();return UiText.component(title.getString());}
    @Override protected void extractBlurredBackground(GuiGraphicsExtractor graphics) {
        if (ConfigManager.uiBackgroundBlur) super.extractBlurredBackground(graphics);
    }
    @Override public void extractBackground(GuiGraphicsExtractor g,int mx,int my,float dt){
        if(minecraft.level==null)super.extractBackground(g,mx,my,dt);
        // The GUI blur also blurs the HUD already submitted beneath the screen.
        else if (!keepsHudVisible()) extractBlurredBackground(g);
        g.fill(0,0,width,height,ConfigManager.uiGlassTheme ? 0x420B101C : 0x65000000);
    }
}
