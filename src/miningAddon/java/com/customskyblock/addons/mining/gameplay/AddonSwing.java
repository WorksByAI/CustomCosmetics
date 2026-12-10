// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.SwingAccess;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;

import java.lang.reflect.Method;

final class AddonSwing {
    private static final Method LEGACY_LOCAL = legacyMethod();

    private AddonSwing() {}

    static void local(LocalPlayer player) {
        if (LEGACY_LOCAL == null) {
            SwingAccess.swingMainHand(player);
            return;
        }
        try { LEGACY_LOCAL.invoke(player,InteractionHand.MAIN_HAND,false); }
        catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Could not play mining swing",error);
        }
    }

    private static Method legacyMethod() {
        try { return LocalPlayer.class.getMethod("swing",InteractionHand.class,boolean.class); }
        catch (NoSuchMethodException unusedOnModernClient) { return null; }
    }
}
