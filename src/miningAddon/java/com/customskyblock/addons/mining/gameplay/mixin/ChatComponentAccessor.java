// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay.mixin;

import java.util.List;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ChatComponent.class)
public interface ChatComponentAccessor {
   @Accessor("allMessages")
   List<GuiMessage> csb_gameplay$allMessages();
}
