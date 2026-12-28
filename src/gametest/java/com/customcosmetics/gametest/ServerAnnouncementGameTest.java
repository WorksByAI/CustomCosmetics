// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gametest;

import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.gui.UiLocale;
import com.customcosmetics.sync.ServerAnnouncements;
import com.customcosmetics.sync.ServerNoticeInbox;
import java.lang.reflect.Method;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;

final class ServerAnnouncementGameTest {
    static void check(ClientGameTestContext context){
        var language=new java.util.concurrent.atomic.AtomicReference<String>();
        context.runOnClient(c->{
            language.set(ConfigManager.uiLanguage);ConfigManager.uiLanguage="zh_cn";UiLocale.refresh();
            try{
                Method show=ServerAnnouncements.class.getDeclaredMethod("display",ServerNoticeInbox.Notice.class);show.setAccessible(true);
                var chat=ClientUiAccess.chat(c);var messages=chat.getClass().getDeclaredField("allMessages");messages.setAccessible(true);
                show.invoke(null,new ServerNoticeInbox.Notice("plain-fixture","chat","Hi"));
                assertText(latest(messages, chat), "Hi", null);
                show.invoke(null,new ServerNoticeInbox.Notice("chat-fixture","chat","&aHi &l粗体§r /plain"));
                var formatted = latest(messages, chat);
                if (!formatted.getString().equals("Hi 粗体 /plain")) throw new AssertionError("Chat text was altered");
                assertText(formatted.getSiblings().get(0), "Hi ", TextColor.fromLegacyFormat(ChatFormatting.GREEN).getValue());
                var bold = formatted.getSiblings().get(1);
                assertText(bold, "粗体", TextColor.fromLegacyFormat(ChatFormatting.GREEN).getValue());
                if (!bold.getStyle().isBold()) throw new AssertionError("Chat style was lost");
                assertText(formatted.getSiblings().get(2), " /plain", null);
                ConfigManager.uiLanguage="en_us";UiLocale.refresh();
                show.invoke(null,new ServerNoticeInbox.Notice("title-fixture","title","§6CustomSkyBlock\n&#55FFFFAnnouncement test"));
                var hud=c.gui.getClass().getField("hud").get(c.gui);var title=hud.getClass().getDeclaredField("title");title.setAccessible(true);var subtitle=hud.getClass().getDeclaredField("subtitle");subtitle.setAccessible(true);
                var heading = (Component) title.get(hud);
                var secondLine = (Component) subtitle.get(hud);
                if (!heading.getString().equals("CustomSkyBlock") || !secondLine.getString().equals("Announcement test")) {
                    throw new AssertionError("Title or subtitle text was altered");
                }
                assertText(heading.getSiblings().getFirst(), "CustomSkyBlock", TextColor.fromLegacyFormat(ChatFormatting.GOLD).getValue());
                assertText(secondLine.getSiblings().getFirst(), "Announcement test", 0x55FFFF);
            }catch(ReflectiveOperationException error){throw new AssertionError(error);}
        });
        context.waitTicks(12);context.takeScreenshot("server-announcement-chat-and-title");
        context.runOnClient(c->{
            try{var hud=c.gui.getClass().getField("hud").get(c.gui);hud.getClass().getMethod("clearTitles").invoke(hud);}catch(ReflectiveOperationException error){throw new AssertionError(error);}
            ConfigManager.uiLanguage=language.get();UiLocale.refresh();ClientUiAccess.chat(c).clearMessages(true);
            System.out.println("SERVER_ANNOUNCEMENT_CHAT_AND_TITLE_NATIVE_OK");
        });
    }

    private static Component latest(java.lang.reflect.Field messages, Object chat) throws ReflectiveOperationException {
        Object latest = ((java.util.List<?>) messages.get(chat)).getFirst();
        return (Component) latest.getClass().getMethod("content").invoke(latest);
    }

    private static void assertText(Component text, String expected, Integer color) {
        var actualColor = text.getStyle().getColor();
        if (!text.getString().equals(expected) || !java.util.Objects.equals(color, actualColor == null ? null : actualColor.getValue())) {
            throw new AssertionError("Unexpected announcement text or color: " + text);
        }
    }
}
