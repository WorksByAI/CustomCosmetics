// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class RecentModulesTest {
    @Test void openingTheSameModuleMovesItToTheFrontWithoutDuplicatingIt() {
        assertEquals(List.of("FONTS", "NICK", "CAPE"), RecentModules.prepend(List.of("NICK","FONTS","CAPE"),"FONTS"));
    }
    @Test void historyIsBoundedAndNeverMutatesAnEarlierSnapshot() {
        var old = List.of("NICK","FONTS","CAPE","HUD_LAYOUT","RANK");
        assertEquals(List.of("ZOOM","NICK","FONTS","CAPE","HUD_LAYOUT"), RecentModules.prepend(old,"ZOOM"));
        assertEquals("RANK",old.getLast());
    }
    @Test void bothLanguagesNameTheHomeAndHistoryControls() {
        assertEquals("首页", UiText.zh("Home"));
        assertEquals("最近使用", UiText.zh("Recently Used"));
        assertEquals("清空记录", UiText.zh("Clear History"));
        assertEquals("欢迎回到空岛", UiText.zh("Welcome back"));
    }
}
