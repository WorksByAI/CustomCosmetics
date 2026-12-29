// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import com.customcosmetics.compatibility.ClientInput;
import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.compatibility.NativeFileDialogs;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.config.ConfigManager.AvatarPosition;
import com.customcosmetics.features.avatar.AvatarImages;
import com.customcosmetics.features.avatar.AvatarTextures;
import com.customcosmetics.features.window.WindowAppearance;
import com.customcosmetics.sync.*;
import com.mojang.blaze3d.platform.NativeImage;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import static com.customcosmetics.gui.PinkUi.*;

/** The square is the exact upload area. Moving it changes UVs, never the GPU texture. */
public final class AvatarScreen extends ThemedScreen {
    private static final String DISCLOSURE = "Only the crop is uploaded. Public once approved.";
    private record Preview(BufferedImage image, NativeImage pixels) {}
    private final Screen parent;
    private BufferedImage source;
    private AvatarImages.Crop crop, dragStart, submittedCrop;
    private double dragX, dragY;
    private Identifier preview;
    private int x, y, w, h, left, top, side, controls, span, hintY;
    private Action choose, reset, rotate, plus, minus, submit, remove, refresh;
    private record DisplayLabel(String text, int x, int y, int width) {}
    private final java.util.List<DisplayLabel> labels = new java.util.ArrayList<>(4);
    private String notice = "", status = "Not submitted";
    private boolean busy, removable, confirm, checked, refreshing;
    private long generation, statusRequest;

    public AvatarScreen(Screen parent) {
        super(Component.literal("Avatar"));
        this.parent = parent;
    }

    @Override protected void init() {
        dragStart = null;
        w = Math.min(536, width - 16);
        h = Math.min(356, height - 16);
        x = (width - w) / 2;
        y = (height - h) / 2;
        top = y + 40;
        left = x + 14;
        side = Math.min((w - 40) * 43 / 100, h - 147);
        controls = left + side + 12;
        span = x + w - 14 - controls;
        // In a 320 x 240 GUI keep four button rows and omit the duplicate photo hint.
        boolean compact = side < 110;
        int bh = compact ? (side - 9) / 4 : Math.clamp((side - 24) / 4, 18, 24);
        int step = (side - bh) / (compact ? 3 : 4);
        hintY = compact ? -1 : top + (side - 9) / 2;

        refresh = addRenderableWidget(new Action(x+w-75,y+9,62,21,"Refresh",false,() -> refresh(true)));
        choose = addRenderableWidget(new Action(controls,top,span,bh,"Choose Avatar Photo",false,this::choose));
        tooltip(choose,"PNG or JPEG · Max 3 MiB");
        int small = Math.min(28, span / 7), half = (span - small * 2 - 12) / 2;
        minus = addRenderableWidget(new Action(controls,top+step,small,bh,"−",false,() -> zoom(1.25, .5, .5)));
        plus = addRenderableWidget(new Action(controls+small+4,top+step,small,bh,"+",false,() -> zoom(.8, .5, .5)));
        reset = addRenderableWidget(new Action(controls+small*2+8,top+step,half,bh,"Reset",false,
                () -> crop = AvatarImages.Crop.centered(source)));
        rotate = addRenderableWidget(new Action(controls+span-half,top+step,half,bh,"Rotate",false,() -> load(null)));
        tooltip(reset,"Reset Crop");
        tooltip(rotate,"Rotate 90° clockwise");
        submit = addRenderableWidget(new Action(controls,top+side-bh-step,span,bh,"Submit for Review",true,this::submit));
        tooltip(submit, DISCLOSURE);
        remove = addRenderableWidget(new Action(controls,top+side-bh,span,bh,"Remove Avatar",false,this::removeAvatar));
        tooltip(remove,"Remove the approved avatar and any pending submission.");
        confirm(confirm);
        labels.clear();
        displayControls(y + h - 76);
        int cell = (w - 28 - 64 - 18) / 3, row = y + h - 37;
        toggle(left, row, cell, "Nametags", () -> ConfigManager.avatarNametag,
                () -> ConfigManager.avatarNametag = !ConfigManager.avatarNametag);
        toggle(left+cell+6, row, cell, "Location Sharing", () -> ConfigManager.avatarLocation,
                () -> ConfigManager.avatarLocation = !ConfigManager.avatarLocation);
        toggle(left+(cell+6)*2, row, cell, "Party Sharing", () -> ConfigManager.avatarParty,
                () -> ConfigManager.avatarParty = !ConfigManager.avatarParty);
        addRenderableWidget(new Action(x+w-78,row,64,24,"Done",false,this::onClose));
        if (!checked) {
            checked = true;
            removable = AvatarSync.approved(minecraft.getUser().getProfileId());
            if (removable) status = "Approved";
            refresh(false);
        }
    }

    private void displayControls(int row) {
        // Keep the size slider usable even at 320 GUI pixels.
        int positionWidth = Math.max(182, w * 58 / 100);
        int sizeWidth = w - 28 - positionWidth - 6;
        String title = "Avatar Size · All players on your screen";
        var uiFont = UiFonts.get(font);
        if (uiFont.width(UiText.tr(title)) + uiFont.width("200%") + 6 > sizeWidth) title = "Avatar Size";
        var size = addRenderableWidget(new Slider(left, row, sizeWidth, title,
                ConfigManager.avatarSizePercent, 50, 200, 5, value -> {
                    ConfigManager.avatarSizePercent = (int) value;
                    ConfigManager.requestSave();
                }).showValue(value -> (int) value + "%"));
        size.setTooltip(Tooltip.create(UiText.guiComponent("Only changes your view. The uploaded photo stays the same.")));
        size.setTooltipDelay(java.time.Duration.ofMillis(400));
        int start = left + sizeWidth + 6, first = positionWidth * 30 / 100;
        int second = (positionWidth - first) / 2;
        labels.add(new DisplayLabel(UiText.tr("Avatar Position"), start, row, positionWidth));
        position(start, row + 11, first, "Above Head", "Above", AvatarPosition.ABOVE);
        position(start + first, row + 11, second, "Left of Nametag", "Left", AvatarPosition.LEFT);
        position(start + first + second, row + 11, positionWidth - first - second, "Right of Nametag", "Right", AvatarPosition.RIGHT);
    }

    private void position(int x, int y, int width, String label, String compact, AvatarPosition value) {
        var option = addRenderableWidget(new Action(x, y, width, 20, label, false, () -> {
            if (ConfigManager.avatarPosition == value) return;
            ConfigManager.avatarPosition = value;
            ConfigManager.requestSave();
        }).leftAligned().filled().selected(() -> ConfigManager.avatarPosition == value));
        if (UiFonts.get(font).width(UiText.tr(label)) > width - 22) option.displayAs(UiText.tr(compact));
        tooltip(option, "Changes avatar placement for all players on your screen only.");
    }

    private void toggle(int x, int y, int width, String label, BooleanSupplier selected, Runnable change) {
        boolean stacked = width < 130;
        int available = stacked ? width : width - 40;
        String text = UiText.tr(label);
        if (font.width(text) > available) text = UiText.tr(label.replace(" Sharing", ""));
        int offset = Math.max(0, (available - font.width(text)) / 2);
        labels.add(new DisplayLabel(text, x + offset, y + (stacked ? -3 : 8), available));
        int inset = stacked ? (width - 34) / 2 : offset;
        addRenderableWidget(new Toggle(x + inset, y + (stacked ? 10 : 3), label, selected, () -> {
            change.run();
            ConfigManager.requestSave();
        }).rowWidth(width - inset * 2));
    }

    private static void tooltip(Action button, String label) {
        button.setTooltip(Tooltip.create(UiText.guiComponent(label)));
        button.setTooltipDelay(java.time.Duration.ofMillis(400));
    }

    private boolean current(long ticket) {
        return generation == ticket && ClientUiAccess.screen(minecraft) == this;
    }

    private void choose() {
        if (busy) return;
        CosmeticsScreen.childInteraction();
        busy = true;
        confirm(false);
        notice = "Choose a file in the system window...";
        long ticket = ++generation;
        var request = new NativeFileDialogs.Request(false, CapeFileScreen.defaultDirectory(),
                WindowAppearance.usesSdl(), minecraft.getWindow().handle(), "avatar");
        if (!NativeFileDialogs.open(request, minecraft::execute, result -> {
            if (!current(ticket)) return;
            busy = false;
            notice = result.error();
            if (result.unavailable()) {
                notice = "";
                ClientUiAccess.setScreen(minecraft, new CapeFileScreen(this, this::load));
            } else if (result.path() != null) load(result.path());
        })) {
            busy = false;
            notice = "A system file picker is already open.";
        }
    }

    private void load(Path file) {
        var previous = source;
        if (busy || file == null && previous == null) return;
        long ticket = ++generation;
        busy = true;
        confirm(false);
        notice = "Preparing preview...";
        CompletableFuture.supplyAsync(() -> {
            try {
                var image = file == null ? AvatarImages.rotate(previous) : AvatarImages.read(file);
                return new Preview(image, AvatarTextures.pixels(image));
            } catch (IOException e) { throw new CompletionException(e); }
        }).whenComplete((result, error) -> minecraft.execute(() -> {
            if (!current(ticket)) {
                if (result != null) result.pixels.close();
                return;
            }
            busy = false;
            if (error != null) {
                notice = AvatarApi.failure(error);
                if (notice.equals("Avatar request failed.")) notice = "Could not open image.";
                return;
            }
            try {
                preview = AvatarTextures.register("preview", result.pixels);
                source = result.image;
                submittedCrop = dragStart = null;
                crop = AvatarImages.Crop.centered(source);
                notice = "";
            } catch (RuntimeException failed) { notice = "Could not preview image."; }
        }));
    }

    private void refresh(boolean explicit) {
        if (refreshing || busy || !RemoteAccess.online()) return;
        confirm(false);
        refreshing = true;
        if (explicit) notice = "";
        long request = ++statusRequest;
        AvatarApi.status(explicit).whenComplete((result, error) -> minecraft.execute(() -> {
            if (request != statusRequest || ClientUiAccess.screen(minecraft) != this) return;
            refreshing = false;
            if (error != null) status = AvatarApi.failure(error);
            else if (result != null) {
                status = result.label();
                removable = result.removable();
            }
        }));
    }

    private void confirm(boolean value) {
        confirm = value;
        remove.setMessage(Component.literal(value ? "Confirm Removal" : "Remove Avatar"));
    }

    private void removeAvatar() {
        if (!confirm) {
            confirm(true);
            notice = "Remove the approved avatar and any pending submission.";
            return;
        }
        request(AvatarApi.remove(), true);
    }

    private void submit() {
        if (source != null && !crop.equals(submittedCrop) && !busy) request(AvatarApi.submit(source, crop), false);
    }

    private void request(CompletableFuture<AvatarApi.Status> response, boolean removing) {
        long ticket = ++generation;
        statusRequest++;
        refreshing = false;
        busy = true;
        confirm(false);
        notice = removing ? "Removing avatar..." : "Submitting for review...";
        response.whenComplete((result, error) -> minecraft.execute(() -> {
            if (!current(ticket)) return;
            busy = false;
            if (error != null) { notice = AvatarApi.failure(error); return; }
            status = result.label();
            removable = result.removable();
            notice = removing ? "Avatar removed." : "Submitted for review.";
            if (removing) clearPreview();
            else submittedCrop = crop;
        }));
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        ClickGuiChrome.drawPanel(g,x,y,w,h,10);
        g.nextStratum();
        uiText(g,font,"Avatar",left,y+15,PINK,60);
        boolean online = RemoteAccess.online(), editing = source != null && preview != null;
        uiText(g,font,online ? status : "Offline",left+64,y+15,MUTED,w-161);
        outline(g,left-2,top-2,side+4,side+4,5,BORDER,ClickGuiChrome.previewTint());
        if (editing) {
            float iw = source.getWidth(), ih = source.getHeight();
            g.blit(preview,left,top,left+side,top+side,crop.x()/iw,(crop.x()+crop.side())/iw,
                    crop.y()/ih,(crop.y()+crop.side())/ih);
        } else {
            var approved = AvatarSync.texture(minecraft.getUser().getProfileId());
            if (approved != null) g.blit(approved,left,top,left+side,top+side,0,1,0,1);
            else {
                center(g,"PNG or JPEG",top+side/2-14);
                center(g,"Max 3 MiB",top+side/2+4);
            }
        }
        if (hintY >= 0) uiText(g,font,editing ? "Drag to move · Scroll to zoom" : "PNG or JPEG · Max 3 MiB",controls,hintY,DIM,span);
        String message = notice.isEmpty() ? DISCLOSURE : notice;
        uiText(g,font,message,left,y+h-94,notice.isEmpty() ? MUTED : TEXT,w-28);
        for (var label : labels) text(g,font,label.text,label.x,label.y,TEXT,label.width);
        choose.active = !busy && !NativeFileDialogs.busy();
        refresh.active = online && !busy && !refreshing;
        rotate.active = reset.active = editing && !busy;
        minus.active = editing && !busy && crop.side() < Math.min(source.getWidth(), source.getHeight());
        plus.active = editing && !busy && crop.side() > 16;
        submit.active = editing && !busy && online && !crop.equals(submittedCrop);
        remove.active = online && removable && !busy;
        super.extractRenderState(g,mx,my,delta);
    }

    private void center(GuiGraphicsExtractor g, String label, int y) {
        String text = UiText.tr(label);
        text(g,font,text,left+Math.max(0,(side-font.width(text))/2),y,MUTED,side);
    }

    private boolean inside(double x, double y) {
        return !busy && source != null && x >= left && y >= top && x < left+side && y < top+side;
    }

    private void zoom(double scale, double u, double v) {
        if (source != null) crop = crop.zoom(source, scale, u, v);
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean twice) {
        if (confirm && !remove.isMouseOver(event.x(), event.y())) { confirm(false); notice = ""; }
        if (event.button() != ClientInput.MOUSE_LEFT || !inside(event.x(), event.y())) return super.mouseClicked(event, twice);
        dragStart = crop;
        dragX = event.x();
        dragY = event.y();
        return true;
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragStart == null || busy || event.button() != ClientInput.MOUSE_LEFT)
            return super.mouseDragged(event, dx, dy);
        double scale = (double)dragStart.side() / side;
        crop = dragStart.move(source, (dragX-event.x())*scale, (dragY-event.y())*scale);
        return true;
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (dragStart == null || event.button() != ClientInput.MOUSE_LEFT) return super.mouseReleased(event);
        dragStart = null;
        return true;
    }

    @Override public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        if (!inside(mx, my)) return super.mouseScrolled(mx, my, horizontal, vertical);
        zoom(Math.pow(1.15, -vertical), (mx-left)/side, (my-top)/side);
        dragStart = null;
        return true;
    }

    private void clearPreview() {
        AvatarTextures.release(preview);
        preview = null;
        source = null;
        crop = dragStart = submittedCrop = null;
    }

    @Override public void removed() {
        generation++;
        statusRequest++;
        busy = refreshing = false;
        clearPreview();
        super.removed();
    }

    @Override public void onClose() {
        CosmeticsScreen.childInteraction();
        ClientUiAccess.setScreen(minecraft, parent);
    }

    @Override public boolean isPauseScreen() { return false; }
}
