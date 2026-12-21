// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.SwingAccess;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import java.lang.ref.WeakReference;
import java.lang.reflect.Method;

final class AddonSwing {
    private record ModernSwing(Method animation, Method swing, Packet<?> punch) {}

    private static final ModernSwing MODERN = modernSwing();
    private static final Method LEGACY_LOCAL = legacyLocalSwing();
    private static WeakReference<LocalPlayer> lastPlayer = new WeakReference<>(null);
    private static int lastTick;

    private AddonSwing() {}

    static void local(LocalPlayer player) {
        if (LEGACY_LOCAL == null) {
            SwingAccess.swingMainHand(player);
            return;
        }
        try { LEGACY_LOCAL.invoke(player, InteractionHand.MAIN_HAND, false); }
        catch (ReflectiveOperationException error) { throw new IllegalStateException("Could not play swing", error); }
    }

    static boolean mining(LocalPlayer player) {
        if (lastPlayer.get() == player && lastTick == player.tickCount) return false;
        if (lastPlayer.get() != player) lastPlayer = new WeakReference<>(player);
        lastTick = player.tickCount;
        if (MODERN == null) {
            SwingAccess.swingMainHand(player);
            return true;
        }
        try {
            Object animation = MODERN.animation().invoke(player.getMainHandItem());
            MODERN.swing().invoke(player, InteractionHand.MAIN_HAND, animation, false);
            // On 26.3 the vanilla block-attack path sends this separately from the local swing.
            player.connection.send(MODERN.punch());
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Could not synchronize mining swing", error);
        }
        return true;
    }

    private static ModernSwing modernSwing() {
        Class<?> punch;
        try { punch = Class.forName("net.minecraft.network.protocol.game.ServerboundPunchPacket"); }
        catch (ClassNotFoundException olderGame) { return null; }
        try {
            Method animation = ItemStack.class.getMethod("getAttackAnimation");
            return new ModernSwing(animation, LocalPlayer.class.getMethod("swing", InteractionHand.class,
                animation.getReturnType(), boolean.class), (Packet<?>) punch.getField("INSTANCE").get(null));
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Unsupported mining swing protocol", error);
        }
    }

    private static Method legacyLocalSwing() {
        try { return LocalPlayer.class.getMethod("swing", InteractionHand.class, boolean.class); }
        catch (NoSuchMethodException unusedOnModernClient) { return null; }
    }
}
