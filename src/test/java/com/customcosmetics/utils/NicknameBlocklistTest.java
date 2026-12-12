// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.utils;

import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.config.PlayerBlocklist;
import com.customcosmetics.sync.PresenceSync;
import java.util.*;
import net.minecraft.network.chat.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;

class NicknameBlocklistTest {
    private static final UUID SELF=UUID.fromString("22345678-1234-4234-8234-123456789abc"),ALICE=UUID.fromString("12345678-1234-4234-8234-123456789abc"),BOB=UUID.fromString("32345678-1234-4234-8234-123456789abc");
    private List<PlayerBlocklist.Entry> saved;
    @BeforeEach void isolate(){saved=ConfigManager.nickTweaksBlockedPlayers;NickRenderUtils.invalidateLocalTargetsCache();}
    @AfterEach void restore(){ConfigManager.nickTweaksBlockedPlayers=saved;NickRenderUtils.invalidateLocalTargetsCache();}
    private static PresenceSync.RemoteNickname remote(UUID uuid,String account,String alias){
        return new PresenceSync.RemoteNickname(uuid,account,new PresenceSync.ChromaProfile(false,new int[0],1,1,.2,.8,0x12ABEF,0xFFCCAA,true,true,alias,"smooth",1));
    }
    @Test void accountNamesAreLocalCaseInsensitiveAndDoNotBlockAnAliasCollision(){
        ConfigManager.nickTweaksBlockedPlayers=List.of(new PlayerBlocklist.Entry(null,"ALICE"));
        var targets=NickRenderUtils.buildTargets(SELF,"Self",false,List.of(remote(ALICE,"Alice","PrettyName"),remote(BOB,"Bob","Alice")));
        assertEquals(List.of("Bob"),targets.stream().map(NickRenderUtils.Target::name).toList());
        assertEquals("Alice",NickRenderUtils.renderString("Alice",targets));
    }
    @Test void selectedIdentityStaysBlockedAfterAliasAndAccountChanges(){
        ConfigManager.nickTweaksBlockedPlayers=List.of(new PlayerBlocklist.Entry(ALICE,"Alice"));
        assertTrue(NickRenderUtils.buildTargets(SELF,"Self",false,List.of(remote(ALICE,"Renamed","暮冬"))).isEmpty());
        assertFalse(NickRenderUtils.buildTargets(SELF,"Self",false,List.of(remote(BOB,"Alice","DifferentPerson"))).isEmpty());
    }
    @Test void blockedNamesRetainTheirOriginalServerFormattingAndUnblockingRestoresReplacement(){
        var remotes=List.of(remote(ALICE,"Alice","暮冬"));ConfigManager.nickTweaksBlockedPlayers=List.of(new PlayerBlocklist.Entry(ALICE,"Alice"));
        var text=Component.literal("[MVP+] Alice: hello").withStyle(Style.EMPTY.withColor(0x55FFFF).withClickEvent(new ClickEvent.SuggestCommand("/msg Alice ")));
        var result=NickRenderUtils.renderFormattedText(text,NickRenderUtils.buildTargets(SELF,"Self",false,remotes));
        assertSame(text,result);ConfigManager.nickTweaksBlockedPlayers=List.of();NickRenderUtils.invalidateLocalTargetsCache();
        assertEquals("暮冬",NickRenderUtils.renderFormattedText(Component.literal("Alice"),NickRenderUtils.buildTargets(SELF,"Self",false,remotes)).getString());
    }
    @Test void negativeMatchCacheDoesNotExpandStyledGlyphsAndInvalidatesWithTargets(){
        var targets=NickRenderUtils.buildTargets(SELF,"Self",false,List.of(remote(ALICE,"Alice","Changed")));
        FormattedText plainOnly=new FormattedText(){
            public <T> Optional<T> visit(FormattedText.ContentConsumer<T> consumer){return consumer.accept("ordinary text");}
            public <T> Optional<T> visit(FormattedText.StyledContentConsumer<T> consumer,Style style){throw new AssertionError("Unmatched text expanded styled glyphs");}
        };
        for(int i=0;i<10;i++)assertSame(plainOnly,NickRenderUtils.renderFormattedText(plainOnly,targets));
        var text=Component.literal("Bob");assertSame(text,NickRenderUtils.renderFormattedText(text,targets));
        NickRenderUtils.invalidateLocalTargetsCache();
        assertEquals("Changed",NickRenderUtils.renderFormattedText(text,NickRenderUtils.buildTargets(SELF,"Self",false,List.of(remote(BOB,"Bob","Changed")))).getString());
    }
    @Test void failingStyledVisitorsFallBackWithoutKeepingPartialGlyphs(){
        FormattedText malformed=new FormattedText(){
            public <T> Optional<T> visit(FormattedText.ContentConsumer<T> consumer){return consumer.accept("Alice");}
            public <T> Optional<T> visit(FormattedText.StyledContentConsumer<T> consumer,Style style){consumer.accept(style,"Al");throw new IllegalStateException("third-party visitor");}
        };
        var targets=NickRenderUtils.buildTargets(SELF,"Self",false,List.of(remote(ALICE,"Alice","Changed")));
        assertEquals("Changed",NickRenderUtils.renderFormattedText(malformed,targets).getString());
    }
    @Test void matchingTextPreservesUnrelatedUnicodeAndClickStyles(){
        var style=Style.EMPTY.withColor(0x55AAFF).withClickEvent(new ClickEvent.SuggestCommand("/msg Alice "));
        var text=Component.literal("😀 ").append(Component.literal("Alice").withStyle(style)).append(" end");
        var result=NickRenderUtils.renderFormattedText(text,NickRenderUtils.buildTargets(SELF,"Self",false,List.of(remote(ALICE,"Alice","Changed"))));
        assertEquals("😀 Changed end",result.getString());
        assertTrue(result.<Boolean>visit((found,value)->value.contains("C")?Optional.of(style.getClickEvent().equals(found.getClickEvent())):Optional.empty(),Style.EMPTY).orElse(false));
    }
    @Test void remoteItalicCombinesWithBoldAndLeavesOtherTextAlone(){
        var italic = new PresenceSync.ChromaProfile(false,new int[0],0,1,.2,.8,0,0,true,true,false,
            "&dChanged","character",1,0,0,.16,2,List.of());
        var literal = Component.literal("[MVP+] Alice: hello");
        var target = new PresenceSync.RemoteNickname(ALICE,"Alice",italic);
        var result = NickRenderUtils.renderFormattedText(literal,NickRenderUtils.buildTargets(SELF,"Self",false,List.of(target)));
        assertEquals("[MVP+] Changed: hello", result.getString());
        result.visit((style, value) -> {
            boolean name = value.equals("Changed");
            assertEquals(name, style.isItalic());
            assertEquals(name, style.isBold());
            if (name) assertEquals(0xFF55FF, style.getColor().getValue());
            return Optional.empty();
        }, Style.EMPTY);
    }
    @Test void inlineFormattingSurvivesRemoteRenderingAndResetsAtColorBoundaries() {
        String alias = "&LK&kM&mN&nO&oP&aQ&rZ";
        var profile = new PresenceSync.ChromaProfile(false,new int[0],0,1,.2,.8,0,0,false,false,false,
            alias,"character",1,0,0,.16,2,List.of());
        var targets = NickRenderUtils.buildTargets(SELF,"Self",false,List.of(new PresenceSync.RemoteNickname(ALICE,"Alice",profile)));
        var original = Style.EMPTY.withClickEvent(new ClickEvent.SuggestCommand("/msg Alice "));
        var rendered = NickRenderUtils.renderFormattedText(Component.literal("Alice").withStyle(original), targets);
        assertEquals("KMNOPQZ", rendered.getString());
        rendered.visit((style, text) -> {
            for (int c : text.chars().toArray()) {
                assertEquals(c <= 'P', style.isBold());
                assertEquals(c >= 'M' && c <= 'P', style.isObfuscated());
                assertEquals(c >= 'N' && c <= 'P', style.isStrikethrough());
                assertEquals(c >= 'O' && c <= 'P', style.isUnderlined());
                assertEquals(c == 'P', style.isItalic());
                if (c == 'Q') assertEquals(0x55FF55, style.getColor().getValue());
                assertEquals(original.getClickEvent(), style.getClickEvent());
            }
            return Optional.empty();
        }, Style.EMPTY);
        String legacy = NickRenderUtils.renderString("Alice", targets);
        for (char code : "klmno".toCharArray()) assertTrue(legacy.contains("\u00a7" + code));
        assertEquals("A&q😀&", NickRenderUtils.visibleNickname("&LA&q😀&"));
        var preview = NickRenderUtils.previewSegments("&k😀&rZ", List.of(), 0x123456, 0xabcdef);
        assertEquals("😀Z", preview.getString());
        preview.visit((style, text) -> {
            if (!text.isEmpty()) assertEquals(text.equals("😀"), style.isObfuscated());
            return Optional.empty();
        }, Style.EMPTY);
    }
    @Test void normalizationRejectsFormattingInvalidNamesAndDuplicates(){
        var normalized=PlayerBlocklist.normalize(Arrays.asList(null,new PlayerBlocklist.Entry(null," Alice "),new PlayerBlocklist.Entry(null,"ALICE"),new PlayerBlocklist.Entry(null,"&aBad"),new PlayerBlocklist.Entry(null,"a name"),new PlayerBlocklist.Entry(ALICE,"Alice"),new PlayerBlocklist.Entry(ALICE,"Renamed")));
        assertEquals(List.of(new PlayerBlocklist.Entry(null,"Alice"),new PlayerBlocklist.Entry(ALICE,"Alice")),normalized);
        assertEquals(List.of(),PlayerBlocklist.normalize(null));
    }

    @Test void remoteAffixesKeepRankAndClickActionWithoutDuplicating() {
        var profile = new PresenceSync.ChromaProfile(false, new int[0], 0, 1, .2, .8, 0, 0,
            false, false, false, "", "character", 1, 0, 0, .16, 2, List.of(),
            new com.customcosmetics.features.nickname.NicknameAffixes(" ☘ ", "✦", 0x33EE99, 0xFF66AA));
        var targets = NickRenderUtils.buildTargets(SELF, "Self", false,
            List.of(new PresenceSync.RemoteNickname(ALICE, "Alice", profile)));
        var action = new ClickEvent.SuggestCommand("/msg Alice ");
        var text = Component.literal("[404] ").append(Component.literal("Alice").withStyle(Style.EMPTY.withClickEvent(action)));
        var result = NickRenderUtils.renderFormattedText(text, targets);
        assertEquals("[404] ☘ Alice ✦", result.getString());
        assertEquals(result.getString(), NickRenderUtils.renderFormattedText(result, targets).getString());
        result.visit((style, value) -> {
            if (value.contains("☘")) {
                assertEquals(action, style.getClickEvent());
                assertEquals(0x33EE99, style.getColor().getValue());
            }
            if (value.contains("✦")) {
                assertEquals(action, style.getClickEvent());
                assertEquals(0xFF66AA, style.getColor().getValue());
            }
            return Optional.empty();
        }, Style.EMPTY);
    }
}
