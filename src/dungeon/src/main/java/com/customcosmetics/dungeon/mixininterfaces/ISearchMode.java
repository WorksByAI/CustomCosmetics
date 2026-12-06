package com.customcosmetics.dungeon.mixininterfaces;

import net.minecraft.network.chat.Component;

public interface ISearchMode {
    boolean csbDungeon$isSearchActive();

    void csbDungeon$queueMessage(Component message);
}
