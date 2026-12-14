// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gametest;

import com.customcosmetics.config.ConfigManager;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.resources.ReloadInstance;

import java.util.concurrent.CompletableFuture;

public final class ResourceReloadOverlayGameTest implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext context) {
        context.runOnClient(ResourceReloadOverlayGameTest::verifyOverlay);
        System.out.println("CSB_RESOURCE_RELOAD_OVERLAY_OK");
    }

    private static void verifyOverlay(Minecraft client) {
        var oldScreen = client.gui.screen();
        var oldOverlay = client.gui.overlay();
        var screen = new UnderlyingScreen();
        var done = new CompletableFuture<Void>();
        var reload = new ReloadInstance() {
            @Override public CompletableFuture<?> done() { return done; }
            @Override public float getActualProgress() { return 0.5f; }
        };
        var completion = new CompletableFuture<Void>();
        try {
            client.gui.setScreen(screen);
            if (ConfigManager.resourceReloadHideOverlay || !ConfigManager.resourceReloadShowProgress) {
                throw new AssertionError("Unexpected resource reload defaults");
            }
            ConfigManager.resourceReloadHideOverlay = true;
            var overlay = new LoadingOverlay(client, reload, error -> {
                if (error.isPresent()) completion.completeExceptionally(error.get());
                else completion.complete(null);
            }, true);
            client.gui.setOverlay(overlay);
            if (render(client, overlay) != 2 || screen.frames != 1) {
                throw new AssertionError("Expected the visible screen and only the progress bar");
            }
            ConfigManager.resourceReloadShowProgress = false;
            if (render(client, overlay) != 0 || screen.frames != 2) {
                throw new AssertionError("Hiding progress still drew overlay elements");
            }
            var initial = new LoadingOverlay(client, reload, ignored -> {}, false);
            if (render(client, initial) == 0 || screen.frames != 2) {
                throw new AssertionError("The startup overlay was hidden");
            }
            done.complete(null);
            overlay.tick();
            if (!completion.isDone() || completion.isCompletedExceptionally()) {
                throw new AssertionError("Reload callback never completed");
            }
            render(client, overlay);
            if (client.gui.overlay() != null) throw new AssertionError("Completed reload still owns the overlay");
        } finally {
            ConfigManager.resetSettings("resourceReload*");
            client.gui.setOverlay(oldOverlay);
            client.gui.setScreen(oldScreen);
        }
    }

    private static int render(Minecraft client, LoadingOverlay overlay) {
        var state = new GuiRenderState();
        overlay.extractRenderState(new GuiGraphicsExtractor(client, state, 0, 0), 0, 0, 0);
        int[] count = {0};
        state.forEachElement(element -> count[0]++, GuiRenderState.TraverseRange.ALL);
        return count[0];
    }

    private static final class UnderlyingScreen extends Screen {
        private int frames;

        UnderlyingScreen() { super(Component.literal("Resource reload test")); }

        @Override public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {}

        @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            frames++;
        }
    }
}
