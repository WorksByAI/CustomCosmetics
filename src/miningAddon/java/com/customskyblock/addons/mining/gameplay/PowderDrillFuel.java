// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientUiAccess;
import java.util.Locale;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class PowderDrillFuel {
    private static final int DRILL_INPUT = 3 * 9 + 2;
    private static final int FUEL_INPUT = 3 * 9 + 6;
    private static final int PREVIEW_SLOT = 13;
    private static final int APPLY_SLOT = 22;
    private static final int CLICK_DELAY = 4;
    private static final int SWAP_SETTLE_TICKS = 12;
    private static final int RESPONSE_TIMEOUT = 160;
    private static final Pattern FUEL_LORE = Pattern.compile(
        "^(?:drill )?fuel:\\s*([0-9][0-9,]*(?:\\.[0-9]+)?)[kmb]?\\s*[^0-9a-z/]*?/", Pattern.CASE_INSENSITIVE);

    private enum Step {
        MENU, CHECK_DRILL_SWAP, INSERT_DRILL, PICK_UP_FUEL, INSERT_FUEL, RETURN_REMAINDER, APPLY, CLOSE, FIND_DRILL, SELECT
    }

    private static LocalPlayer owner;
    private static Step step;
    private static ChestMenu anvil;
    private static DrillKey drill;
    private static DrillKey notifiedEmpty;
    private static int fuelWhenNotified;
    private static DrillKey failed;
    private static DrillKey missingFuel;
    private static boolean selectedEmpty;
    private static int hotbarSlot;
    private static int fuelInventorySlot;
    private static int readyAt;
    private static int expiresAt;

    private PowderDrillFuel() {}

    static boolean blocksWork() {
        return step != null || selectedEmpty;
    }

    public static boolean keepsRunningOnFocusLoss(Minecraft client) {
        return step != null && owner == client.player && enabled(client, AddonConfig.INSTANCE);
    }

    static void observeMessage(Minecraft client, Component message) {
        if (!enabled(client, AddonConfig.INSTANCE) || PowderRecovery.blocksMining()) {
            return;
        }
        String line = plain(message);
        if (line.startsWith("Your ") && line.endsWith(" is empty! Refuel it by talking to a Drill Mechanic!")) {
            ItemStack held = client.player.getInventory().getSelectedItem();
            DrillKey key = DrillKey.from(held);
            if (key != null && line.startsWith("Your " + plain(held.getHoverName()) + " is empty!")) {
                notifiedEmpty = key;
                fuelWhenNotified = fuel(held);
            }
        }
    }

    static void tick(Minecraft client, AddonConfig cfg) {
        if (owner != client.player) {
            reset();
            owner = client.player;
        }
        if (!enabled(client, cfg)) {
            reset();
            return;
        }
        LocalPlayer player = client.player;
        if (step != null) {
            advance(client, player);
            return;
        }
        Inventory inventory = player.getInventory();
        ItemStack held = inventory.getSelectedItem();
        DrillKey key = DrillKey.from(held);
        int fuel = key == null ? -1 : fuel(held);
        if (key != null && key.equals(notifiedEmpty) && fuel > 0 && fuel != fuelWhenNotified) {
            notifiedEmpty = null;
        }
        selectedEmpty = key != null && (fuel == 0 || key.equals(notifiedEmpty));
        if (!selectedEmpty) {
            if (key != null && key.equals(failed) && fuel > 0) {
                failed = null;
            }
            missingFuel = null;
            return;
        }
        if (key.equals(failed) || player.isInLava() || PowderRecovery.blocksMining() || client.gameMode == null
            || ClientUiAccess.screen(client) != null || client.gui.overlay() != null || client.isPaused()) {
            return;
        }
        if (findFuel(inventory) < 0) {
            if (!key.equals(missingFuel)) {
                missingFuel = key;
                tell(player, "钻头没油。请在背包放入 Oil Barrel 或 Volta。",
                    "The drill is empty. Put an Oil Barrel or Volta in your inventory.");
            }
            return;
        }
        missingFuel = null;
        hotbarSlot = inventory.getSelectedSlot();
        drill = key;
        moveTo(player, Step.MENU);
        player.connection.sendCommand("call jotraeline");
    }

    private static void advance(Minecraft client, LocalPlayer player) {
        if (player.tickCount >= expiresAt || client.gameMode == null) {
            fail(player);
            return;
        }
        if (player.tickCount < readyAt) {
            return;
        }
        Inventory inventory = player.getInventory();
        var screen = ClientUiAccess.screen(client);
        if (step == Step.MENU) {
            if (screen instanceof AbstractContainerScreen<?> container
                && plain(screen.getTitle()).equalsIgnoreCase("Drill Anvil")
                && container.getMenu() instanceof ChestMenu menu && menu.getRowCount() == 6
                && player.containerMenu == menu && menu.getSlot(APPLY_SLOT).getItem().is(Items.HOPPER)
                && menu.getCarried().isEmpty() && emptyInput(menu, FUEL_INPUT)) {
                int slot = menuSlot(menu, inventory, hotbarSlot);
                if (drill.matches(menu.getSlot(DRILL_INPUT).getItem())) {
                    anvil = menu;
                    moveTo(player, Step.PICK_UP_FUEL);
                } else if (slot >= 0 && drill.matches(menu.getSlot(slot).getItem()) && emptyInput(menu, DRILL_INPUT)) {
                    anvil = menu;
                    click(client, menu, DRILL_INPUT, hotbarSlot, ContainerInput.SWAP, Step.CHECK_DRILL_SWAP);
                    readyAt = player.tickCount + SWAP_SETTLE_TICKS;
                }
            }
            return;
        }
        if (step == Step.FIND_DRILL || step == Step.SELECT) {
            if (screen != null || player.containerMenu != player.inventoryMenu || !player.inventoryMenu.getCarried().isEmpty()) {
                return;
            }
            int slot = findReturnedDrill(inventory);
            if (slot < 0 || fuel(inventory.getItem(slot)) == 0) {
                return;
            }
            if (slot < 9 && (step != Step.SELECT || slot == hotbarSlot)) {
                inventory.setSelectedSlot(slot);
                notifiedEmpty = null;
                clearAttempt();
                tell(player, "补油完成，已切回钻头。", "Drill refueled and selected.");
            } else if (step == Step.FIND_DRILL) {
                int menuSlot = menuSlot(player.inventoryMenu, inventory, slot);
                if (menuSlot >= 0) {
                    click(client, player.inventoryMenu, menuSlot, hotbarSlot, ContainerInput.SWAP, Step.SELECT);
                }
            }
            return;
        }
        if (!(screen instanceof AbstractContainerScreen<?> container) || container.getMenu() != anvil
            || player.containerMenu != anvil) {
            fail(player);
            return;
        }
        ItemStack carried = anvil.getCarried();
        ItemStack inputDrill = anvil.getSlot(DRILL_INPUT).getItem();
        ItemStack inputFuel = anvil.getSlot(FUEL_INPUT).getItem();
        switch (step) {
            case CHECK_DRILL_SWAP -> {
                if (drill.matches(inputDrill) && carried.isEmpty()) {
                    moveTo(player, Step.PICK_UP_FUEL);
                } else if (inputDrill.isEmpty() && carried.isEmpty()) {
                    int slot = menuSlot(anvil, inventory, findReturnedDrill(inventory));
                    if (slot >= 0) {
                        click(client, anvil, slot, 0, ContainerInput.PICKUP, Step.INSERT_DRILL);
                    } else {
                        stopIfPreviewOnly(player);
                    }
                }
            }
            case INSERT_DRILL -> {
                if (drill.matches(carried) && inputDrill.isEmpty()) {
                    click(client, anvil, DRILL_INPUT, 0, ContainerInput.PICKUP, Step.PICK_UP_FUEL);
                } else if (drill.matches(inputDrill) && carried.isEmpty()) {
                    moveTo(player, Step.PICK_UP_FUEL);
                } else if (inputDrill.isEmpty() && carried.isEmpty() && findReturnedDrill(inventory) < 0) {
                    stopIfPreviewOnly(player);
                }
            }
            case PICK_UP_FUEL -> {
                if (drill.matches(inputDrill) && carried.isEmpty() && inputFuel.isEmpty()) {
                    fuelInventorySlot = findFuel(inventory);
                    int slot = menuSlot(anvil, inventory, fuelInventorySlot);
                    if (slot >= 0) {
                        click(client, anvil, slot, 0, ContainerInput.PICKUP, Step.INSERT_FUEL);
                    }
                }
            }
            case INSERT_FUEL -> {
                if (drill.matches(inputDrill) && isFuel(carried) && inputFuel.isEmpty()) {
                    click(client, anvil, FUEL_INPUT, 1, ContainerInput.PICKUP, Step.RETURN_REMAINDER);
                }
            }
            case RETURN_REMAINDER -> {
                if (drill.matches(inputDrill) && isFuel(inputFuel) && inputFuel.getCount() == 1) {
                    if (carried.isEmpty()) {
                        moveTo(player, Step.APPLY);
                    } else if (isFuel(carried) && inventory.getItem(fuelInventorySlot).isEmpty()) {
                        click(client, anvil, menuSlot(anvil, inventory, fuelInventorySlot), 0,
                            ContainerInput.PICKUP, Step.APPLY);
                    }
                }
            }
            case APPLY -> {
                if (drill.matches(inputDrill) && isFuel(inputFuel) && inputFuel.getCount() == 1
                    && carried.isEmpty() && isRefuelButton(anvil.getSlot(APPLY_SLOT).getItem())) {
                    click(client, anvil, APPLY_SLOT, 0, ContainerInput.PICKUP, Step.CLOSE);
                }
            }
            case CLOSE -> {
                if (carried.isEmpty() && !isFuel(inputFuel)) {
                    player.closeContainer();
                    moveTo(player, Step.FIND_DRILL);
                }
            }
            default -> { }
        }
    }

    private static boolean enabled(Minecraft client, AddonConfig cfg) {
        return cfg != null && cfg.powderNuker && cfg.powderAutoRefuel && client.player != null
            && client.player.isAlive() && !client.player.isSpectator()
            && Region.isCrystalHollows(client.level);
    }

    private static void click(Minecraft client, AbstractContainerMenu menu, int slot, int button,
                              ContainerInput input, Step next) {
        if (slot >= 0) {
            client.gameMode.handleContainerInput(menu.containerId, slot, button, input, client.player);
            moveTo(client.player, next);
        }
    }

    private static void moveTo(LocalPlayer player, Step next) {
        step = next;
        readyAt = player.tickCount + CLICK_DELAY;
        expiresAt = player.tickCount + RESPONSE_TIMEOUT;
    }

    private static int menuSlot(AbstractContainerMenu menu, Inventory inventory, int index) {
        for (var slot : menu.slots) {
            if (slot.container == inventory && slot.getContainerSlot() == index) {
                return slot.index;
            }
        }
        return -1;
    }

    private static boolean emptyInput(ChestMenu menu, int slot) {
        return menu.getSlot(slot).getItem().isEmpty();
    }

    private static void stopIfPreviewOnly(LocalPlayer player) {
        if (drill.matches(anvil.getSlot(PREVIEW_SLOT).getItem())) {
            failed = drill;
            clearAttempt();
            tell(player, "钻头只出现在预览格，左侧输入格还是空的。请检查钻头后手动补油。",
                "The drill is in the preview while the left input is empty. Check the drill and refuel manually.");
        }
    }

    private static int findFuel(Inventory inventory) {
        for (int slot = 0; slot < 36; slot++) {
            if (isFuel(inventory.getItem(slot))) {
                return slot;
            }
        }
        return -1;
    }

    private static boolean isFuel(ItemStack stack) {
        CompoundTag attributes = attributes(stack);
        if (attributes == null) {
            return false;
        }
        String id = attributes.getStringOr("id", "");
        return id.equals("OIL_BARREL") || id.equals("VOLTA");
    }

    private static boolean isRefuelButton(ItemStack stack) {
        var lore = stack.get(DataComponents.LORE);
        return stack.is(Items.HOPPER) && lore != null && lore.lines().stream()
            .anyMatch(line -> plain(line).toLowerCase(Locale.ROOT).contains("click to refuel"));
    }

    private static int fuel(ItemStack stack) {
        CompoundTag attributes = attributes(stack);
        int value = attributes == null ? -1 : attributes.getInt("drill_fuel").orElse(-1);
        if (value >= 0) {
            return value;
        }
        var lore = stack.get(DataComponents.LORE);
        if (lore != null) {
            for (Component line : lore.lines()) {
                var match = FUEL_LORE.matcher(plain(line));
                if (match.find()) {
                    return match.group(1).chars().anyMatch(c -> c >= '1' && c <= '9') ? 1 : 0;
                }
            }
        }
        return -1;
    }

    private static int findReturnedDrill(Inventory inventory) {
        int found = -1;
        for (int slot = 0; slot < 36; slot++) {
            if (drill.matches(inventory.getItem(slot))) {
                if (found >= 0) {
                    return -1;
                }
                found = slot;
            }
        }
        return found;
    }

    private static CompoundTag attributes(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return null;
        }
        var tag = data.copyTag();
        return tag.getCompound("ExtraAttributes").orElse(tag);
    }

    private static String plain(Component text) {
        return ChatFormatting.stripFormatting(text.getString()).strip();
    }

    private static void fail(LocalPlayer player) {
        failed = drill;
        clearAttempt();
        tell(player, "自动补油中断。请检查钻头和油料，重新开启自动补油可重试。",
            "Auto refuel stopped. Check the drill and fuel, then toggle Auto Refuel to retry.");
    }

    private static void tell(LocalPlayer player, String chinese, String english) {
        player.sendSystemMessage(Component.literal("[Mudong] " + Lang.s(chinese, english)));
    }

    private static void clearAttempt() {
        step = null;
        anvil = null;
        drill = null;
    }

    private static void reset() {
        clearAttempt();
        selectedEmpty = false;
        notifiedEmpty = null;
        failed = null;
        missingFuel = null;
    }

    private record DrillKey(String id, String uuid, String name) {
        static DrillKey from(ItemStack stack) {
            CompoundTag tag = attributes(stack);
            if (tag == null) {
                return null;
            }
            String id = tag.getStringOr("id", "");
            if (!id.contains("DRILL") && tag.getInt("drill_fuel").isEmpty()) {
                return null;
            }
            String uuid = tag.getStringOr("uuid", "");
            return new DrillKey(id, uuid, uuid.isEmpty() ? plain(stack.getHoverName()) : "");
        }

        boolean matches(ItemStack stack) {
            return equals(from(stack));
        }
    }
}
