// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.items;

import com.customcosmetics.features.blocking.SwordItems;
import com.customcosmetics.utils.MessageUtils;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.world.item.Items;

public final class SkullCommands {
    private SkullCommands() {}

    public static LiteralArgumentBuilder<FabricClientCommandSource> command() {
        var setTexture = ClientCommands.literal("texture")
            .then(ClientCommands.argument("value", StringArgumentType.greedyString())
                .executes(ctx -> update(ctx.getSource(), StringArgumentType.getString(ctx, "value"))));
        var global = ClientCommands.literal("global")
            .then(ClientCommands.literal("set").then(setTexture))
            .then(ClientCommands.literal("remove").executes(ctx -> update(ctx.getSource(), "")));
        return ClientCommands.literal("skull").then(global);
    }

    private static int update(FabricClientCommandSource source, String texture) {
        var stack = source.getPlayer().getMainHandItem();
        String id = SwordItems.skyblockId(stack).orElse("");
        if (!stack.is(Items.PLAYER_HEAD) || id.isBlank()) {
            MessageUtils.sendMessage("Hold a SkyBlock head with an item ID.");
            return 0;
        }
        var store = ItemCosmetics.store();
        if (store == null) return 0;
        try {
            store.setHeadTextureById(id, texture);
        } catch (IllegalArgumentException | IllegalStateException error) {
            MessageUtils.sendMessage(error.getMessage());
            return 0;
        }
        ItemCosmetics.save();
        MessageUtils.sendMessage(texture.isBlank() ? "Removed the item-ID texture for " + id + "."
            : "Updated the head texture for all copies of " + id + ".");
        return 1;
    }
}
