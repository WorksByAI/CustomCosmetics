// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import com.customcosmetics.compatibility.ClientInput;
import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.config.ConfigManager;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** The wardrobe and its position editor share a local view, never a player rotation. */
abstract class WardrobePreviewScreen extends ThemedScreen {
    private final Screen parent;
    private WardrobeCamera camera;
    private int left, top, viewWidth, viewHeight;
    private boolean turning;

    protected WardrobePreviewScreen(Screen parent, String title) {
        super(Component.literal(title));
        this.parent = parent;
        camera = parent instanceof WardrobePreviewScreen wardrobe ? wardrobe.camera : WardrobeCamera.DEFAULT;
    }

    protected final void previewBounds(int x, int y, int width, int height) {
        left = x;
        top = y;
        viewWidth = width;
        viewHeight = height;
        turning = false;
    }

    protected final void drawPreview(GuiGraphicsExtractor graphics, boolean showBack) {
        int split = showBack ? viewWidth / 2 : viewWidth;
        CapePreview.drawAccessories(graphics, left, top, split, viewHeight, true, camera);
        if (showBack) {
            CapePreview.drawAccessories(graphics, left + split, top, viewWidth - split, viewHeight, false, camera);
        }
    }

    private boolean insidePreview(double x, double y) {
        return x >= left && x < left + viewWidth && y >= top && y < top + viewHeight;
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (event.button() != ClientInput.MOUSE_LEFT || !insidePreview(event.x(), event.y())) {
            return super.mouseClicked(event, twice);
        }
        CosmeticsScreen.childInteraction();
        setFocused(null);
        turning = true;
        if (twice) camera = WardrobeCamera.DEFAULT;
        return true;
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        // The initial press owns the gesture, even when it crosses a slider or leaves the panel.
        if (!turning || event.button() != ClientInput.MOUSE_LEFT) return super.mouseDragged(event, dx, dy);
        CosmeticsScreen.childInteraction();
        camera = camera.drag(dx, dy);
        return true;
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (!turning || event.button() != ClientInput.MOUSE_LEFT) return super.mouseReleased(event);
        turning = false;
        return true;
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (!insidePreview(x, y) || vertical == 0) return super.mouseScrolled(x, y, horizontal, vertical);
        CosmeticsScreen.childInteraction();
        camera = camera.zoom(vertical);
        return true;
    }

    @Override public void onClose() {
        if (parent instanceof WardrobePreviewScreen wardrobe) wardrobe.camera = camera;
        ConfigManager.requestSave();
        ClientUiAccess.setScreen(minecraft, parent);
    }

    @Override public boolean isPauseScreen() { return false; }
}
