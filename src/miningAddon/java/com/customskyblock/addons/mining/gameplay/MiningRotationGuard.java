// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.utils.MessageUtils;
import com.customskyblock.addons.mining.MiningCamera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;

/** Stops addon mining when the server abruptly changes the local player's view. */
public final class MiningRotationGuard {
    private static final float LIMIT_DEGREES = 45.0F;

    private MiningRotationGuard() {}

    public static boolean armed(Minecraft client, LocalPlayer player) {
        if (player == null || client.level == null || !player.isAlive()) return false;
        var config = AddonConfig.INSTANCE;
        return CrystalMiner.active() || config.softBlockNuker
            || config.powderNuker && !PowderRecovery.blocksMining() && !PowderDrillFuel.blocksWork();
    }

    public static void afterServerRotation(Minecraft client, LocalPlayer player, float yaw, float pitch) {
        if (client.player != player || !exceedsLimit(yaw, pitch, player.getYRot(), player.getXRot())) return;

        var config = AddonConfig.INSTANCE;
        config.powderNuker = false;
        config.softBlockNuker = false;
        config.crystalMiner = false;
        config.dwarvenMiner = false;
        config.gemMiner = false;
        config.oreMiner = false;
        config.metalMiner = false;
        SkyBlockAddon.clearQueuedMiningToggles();

        PowderNuker.stop(client);
        SoftBlockNuker.reset();
        CrystalMiner.reset();
        MiningCamera.clear();
        if (player.input instanceof PowderAutoWalk.ViewYaw walk) walk.csb_gameplay$manualLook();

        // Reacquiring a cursor released by the addon can refresh Minecraft's key states.
        var attack = client.options.keyAttack;
        boolean held = attack.isDown();
        PowderMouse.tick(client, false);
        if (held != attack.isDown()) attack.setDown(held);

        AddonConfig.save();
        MessageUtils.sendEnglishMessage("Mining disabled after a forced camera turn.");
    }

    static boolean exceedsLimit(float yaw, float pitch, float newYaw, float newPitch) {
        return Math.abs(Mth.wrapDegrees(newYaw - yaw)) > LIMIT_DEGREES
            || Math.abs(newPitch - pitch) > LIMIT_DEGREES;
    }
}
