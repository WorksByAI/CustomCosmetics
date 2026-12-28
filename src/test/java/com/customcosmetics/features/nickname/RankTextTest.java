// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.nickname;

import com.google.gson.JsonParser;
import java.util.*;
import net.minecraft.network.chat.*;
import net.minecraft.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RankTextTest {
    private RankText renderer(String prefix){return new RankText(List.of(new RankText.Target("Alice",prefix)));}
    private FormattedCharSequence sequence(String text){return sink->StringDecomposer.iterateFormatted(text,Style.EMPTY,sink);}
    private String plain(FormattedCharSequence text){var s=new StringBuilder();text.accept((i,style,cp)->{s.appendCodePoint(cp);return true;});return s.toString();}
    @Test void rainbowAdvancesAcrossOnlyTheRankAndLoops(){
        var r=renderer(RankSettings.adminPrefix("&z[MVP++]"));
        var source=sequence("Party > [VIP] §bAlice§f: hi");
        var frames=new ArrayList<List<Integer>>();
        for(long t:new long[]{0,250,500,3500}){
            var line=r.apply(source,RankText.Context.CHAT,t);
            assertEquals("Party > [MVP++] Alice: hi",plain(line));
            var colors=new ArrayList<Integer>();
            line.accept((i,s,c)->{colors.add(s.getColor()==null?-1:s.getColor().getValue());return true;});
            frames.add(colors);
            assertEquals(0x55FFFF,colors.get(16));
            assertEquals(0xFFFFFF,colors.get(21));
        }
        assertEquals(frames.get(0),frames.get(3));
        assertNotEquals(frames.get(0).get(8),frames.get(1).get(8));
        assertNotEquals(frames.get(2).get(8),frames.get(1).get(8));
        assertEquals(frames.get(0).get(8),frames.get(2).get(9));
        assertFalse(renderer(RankSettings.adminPrefix("&b[MVP&c++&b]")).animated());
        assertEquals("[MVP++] Alice",plain(sequence(r.apply("[VIP] Alice"))));
    }
    @Test void rainbowSpansCanBeShortLongOrMixedWithVanillaColors(){
        assertFalse(renderer(RankSettings.adminPrefix("&c[&6M&eV&aP&b+&9+&d]")).animated());
        for(String label:List.of("A","[VIP]","[YOUTUBE]","[矿工🌟]","X".repeat(126))){
            var r=renderer(RankSettings.adminPrefix("&Z"+label));
            assertTrue(r.animated());
            var source=sequence("[MVP+] Alice");
            var first=r.apply(source,RankText.Context.EXISTING,0);
            var later=r.apply(source,RankText.Context.EXISTING,250);
            assertEquals(label+" Alice",plain(first));
            assertEquals(plain(first),plain(later));
            assertNotEquals(RankText.legacy(first),RankText.legacy(later));
            assertEquals(label+" Alice",plain(sequence(r.apply("[VIP] Alice"))));
        }
        var mixed=renderer(RankSettings.adminPrefix("&7[&z&l🌟王&c+&zA&r]"));
        for(long time:new long[]{0,250}){
            var line=mixed.apply(sequence("[VIP] Alice"),RankText.Context.EXISTING,time);
            assertEquals("[🌟王+A] Alice",plain(line));
            line.accept((i,s,c)->{
                if(i==0)assertEquals(0xAAAAAA,s.getColor().getValue());
                if(i==1||i==2)assertTrue(s.isBold());
                if(i==3)assertEquals(0xFF5555,s.getColor().getValue());
                if(i==4)assertNotNull(s.getColor());
                if(i>=5)assertNull(s.getColor());
                return true;
            });
        }
    }
    @Test void emptyOverrideRemovesOnlyAnExistingRankAndItsSeparator(){
        var hidden=renderer("");
        for(var context:RankText.Context.values()){
            assertEquals("[123] Alice: hello",hidden.apply("[123] [MVP++] Alice: hello",context));
            assertEquals("Alice",plain(hidden.apply(sequence("§c[VIP] §bAlice"),context)));
            for(var original:List.of("Alice: hi","Hi Alice","[123] Alice","[VIP] Bob"))
                assertEquals(original,hidden.apply(original,context));
        }
    }
    @Test void colorOnlyOverrideColorsJustTheName(){
        var gray=renderer(RankSettings.adminPrefix("&7"));
        for(String original:List.of("[MVP+] §bAlice§f: hello","§bAlice§f: hello")){
            var result=gray.apply(sequence(original),RankText.Context.CHAT);
            assertEquals("Alice: hello",plain(result));
            result.accept((i,s,c)->{
                assertEquals(i<5?0xAAAAAA:0xFFFFFF,s.getColor().getValue());
                return true;
            });
        }
        assertEquals("Hi Alice",gray.apply("Hi Alice",RankText.Context.CHAT));
        assertEquals("Alice",plain(sequence(gray.apply("[VIP] Alice"))));
    }
    @Test void selectedMvpPlusPlusColorsBothPlusesAndRoundTripsForEveryPreset(){
        for(var color:RankSettings.PlusColor.values()){
            var setting=new RankSettings(true,color.id(),"mvp_plus_plus");assertEquals(setting,RankSettings.parse(setting.json()));
            assertEquals("[MVP++]",setting.label());var r=renderer(setting.prefix());
            for(String original:List.of("[VIP] Alice","[MVP+] Alice","[MVP++] Alice","[YOUTUBE] Alice")){
                var text=r.apply(sequence(original));assertEquals("[MVP++] Alice",plain(text));int[] count={0};
                int expected=TextColor.fromLegacyFormat(net.minecraft.ChatFormatting.getByCode(color.code)).getValue();
                text.accept((i,s,c)->{if(c=='+'){count[0]++;assertEquals(expected,s.getColor().getValue());}if(c=='['||c==']')assertEquals(0xFFAA00,s.getColor().getValue());return true;});
                assertEquals(2,count[0]);assertEquals(plain(text),plain(r.apply(text)));
                String legacy=r.apply(original);assertEquals("[MVP++] Alice",plain(sequence(legacy)));assertEquals(legacy,r.apply(legacy));
            }
        }
        assertEquals("mvp_plus",RankSettings.parse(JsonParser.parseString("{\"enabled\":true,\"plusColor\":\"red\"}")).type());
        assertEquals("mvp_plus",new RankSettings(true,"red","admin").type());
        assertEquals("[YOUTUBE] Alice",plain(renderer("\u00a7c[\u00a7fYOUTUBE\u00a7c]").apply(sequence("[MVP++] Alice"))));
    }
    @Test void allExistingRanksAndUnrankedNamesBecomeOneMvpPrefix(){
        var renderer=renderer(new RankSettings(true,"dark_blue").prefix());
        for(String rank:List.of("[VIP] ","[VIP+] ","[MVP] ","[MVP+] ","[MVP++] ","[YOUTUBE] ","[ADMIN] ")){
            var result=renderer.apply(sequence("[100] "+rank+"Alice: hello"));
            assertEquals("[100] [MVP+] Alice: hello",plain(result));
            assertEquals(plain(result),plain(renderer.apply(result)));
            result.accept((i,style,cp)->{if(cp=='+')assertEquals(0x0000AA,style.getColor().getValue());return true;});
        }
    }
    @Test void boundariesUnicodeMultipleAccountsAndUnrelatedBadgesArePreserved(){
        var r=new RankText(List.of(new RankText.Target("Alice","\u00a7c[ADMIN]"),new RankText.Target("Bob","\u00a7c[\u00a7fYOUTUBE\u00a7c]")));
        assertEquals("😀 Party > [ADMIN] Alice: Bob Alice_2 Malice",plain(r.apply(sequence("😀 Party > [VIP] Alice: Bob Alice_2 Malice"))));
        assertEquals("[GUILD] Alice",plain(r.apply(sequence("[GUILD] Alice"))));
        assertSame(FormattedCharSequence.EMPTY,new RankText(List.of()).apply(FormattedCharSequence.EMPTY));
        var unchanged=sequence("No known account here");assertSame(unchanged,r.apply(unchanged));
    }
    @Test void customAdminLabelsAreIdempotentAndNamesInsideBadgesAreNotPlayers(){
        var r=renderer("\u00a7d[SKY ADMIN]");var text=r.apply(sequence("[MVP+] Alice"));
        assertEquals("[SKY ADMIN] Alice",plain(r.apply(text)));
        var bare=renderer("\u00a7dCUSTOM");assertEquals("CUSTOM Alice",plain(bare.apply(bare.apply(sequence("[VIP] Alice")))));
        var mvp=new RankText(List.of(new RankText.Target("MVP","\u00a7c[ADMIN]")));
        assertEquals("[MVP+] Other",plain(mvp.apply(sequence("[MVP+] Other"))));
        assertEquals("[ADMIN] MVP",plain(mvp.apply(sequence("[MVP+] MVP"))));
    }
    @Test void nameAndMessageStylesAndClickActionsSurviveWithoutLeakingPrefixColors(){
        var style=Style.EMPTY.withColor(0x123456).withBold(true).withInsertion("Alice");
        var source=Component.literal("[VIP] ").withStyle(Style.EMPTY.withColor(0x55FF55)).append(Component.literal("Alice").setStyle(style)).append(Component.literal(": hello").withStyle(Style.EMPTY.withColor(0xFFFFFF)));
        var result=renderer("\u00a7c[ADMIN]").apply(source.getVisualOrderText());
        var glyphs=new ArrayList<Style>();result.accept((i,s,c)->{glyphs.add(s);return true;});
        assertEquals("[ADMIN] Alice: hello",plain(result));assertEquals(style,glyphs.get(8));assertEquals(0xFFFFFF,glyphs.get(13).getColor().getValue());
        assertEquals(0xFF5555,glyphs.getFirst().getColor().getValue());assertFalse(glyphs.getFirst().isBold());
    }
    @Test void displayContextsKeepBareNamesAndMentionsButAllowChatLobbyAndStaffTab(){
        var r=renderer(new RankSettings(true,"red","mvp_plus_plus").prefix());
        var bare=sequence("Alice");
        assertSame(bare,r.apply(bare));
        assertSame(bare,r.apply(bare,RankText.Context.TAB_SKYBLOCK));
        assertEquals("[MVP++] Alice",plain(r.apply(bare,RankText.Context.TAB_LOBBY)));
        assertSame(bare,r.apply(bare)); // Same text cached under another display policy.
        assertEquals("[MVP++] Alice: hello Alice",plain(r.apply(sequence("Alice: hello Alice"),RankText.Context.CHAT)));
        assertEquals("Bob: ask Alice",plain(r.apply(sequence("Bob: ask Alice"),RankText.Context.CHAT)));
        for(String staff:List.of("[YOUTUBE]","[ዞ]","[ADMIN]")){
            var admin=renderer("§c"+staff);
            assertEquals(staff+" Alice",plain(admin.apply(bare,RankText.Context.TAB_SKYBLOCK)));
            assertSame(bare,admin.apply(bare)); // Staff still does not appear on bare world nametags.
            assertEquals("[MVP++] Alice",plain(r.apply(sequence(staff+" Alice"))));
        }
        assertEquals(RankText.Context.EXISTING,RankDisplayContext.current());
        try(var ignored=RankDisplayContext.enter(RankText.Context.CHAT)){
            try(var nested=RankDisplayContext.enter(RankText.Context.TAB_SKYBLOCK)){assertEquals(RankText.Context.TAB_SKYBLOCK,RankDisplayContext.current());}
            assertEquals(RankText.Context.CHAT,RankDisplayContext.current());
        }
        assertEquals(RankText.Context.EXISTING,RankDisplayContext.current());
    }
    @Test void mvpPlusPlusBodyStyleRoundTripsAndDoesNotChangeEitherPlus(){
        for(String body:List.of("gold","aqua"))for(var color:RankSettings.PlusColor.values()){
            var setting=new RankSettings(true,color.id(),"mvp_plus_plus",body);
            assertEquals(setting,RankSettings.parse(setting.json()));
            var result=renderer(setting.prefix()).apply(sequence("[VIP] Alice"));
            int[] pluses={0};result.accept((i,s,c)->{
                if(c=='+'){pluses[0]++;assertEquals(TextColor.fromLegacyFormat(net.minecraft.ChatFormatting.getByCode(color.code)),s.getColor());}
                if(c=='['||c==']')assertEquals(body.equals("aqua")?0x55FFFF:0xFFAA00,s.getColor().getValue());return true;
            });assertEquals(2,pluses[0]);
        }
        assertEquals("gold",new RankSettings(true,"red","mvp_plus_plus","admin").tagColor());
        assertEquals(new RankSettings(true,"red").prefix(),new RankSettings(true,"red","mvp_plus","gold").prefix());
    }
    @Test void rankAndNameUseExactlyOneRegularUnstyledSpace(){
        var r=renderer("§c[§fYOUTUBE§c] §r");
        for(String gap:List.of(""," ","   ","\t","\u00a0")){
            var result=r.apply(sequence("§l[VIP]"+gap+"Alice"));
            assertEquals("[YOUTUBE] Alice",plain(result));
            result.accept((i,s,c)->{if(c==' '){assertEquals(9,i);assertFalse(s.isBold());assertFalse(s.isUnderlined());assertFalse(s.isItalic());}return true;});
        }
    }
    @Test void officialPaletteAndUntrustedPayloadsStayRestricted(){
        assertEquals(14,RankSettings.PlusColor.values().length);
        for(var color:RankSettings.PlusColor.values())assertEquals(new RankSettings(true,color.id()),RankSettings.parse(new RankSettings(true,color.id()).json()));
        assertEquals("red",new RankSettings(true,"#ABCDEF").plusColor());
        assertEquals(RankSettings.OFF,RankSettings.parse(JsonParser.parseString("[]")));
        assertEquals("\u00a7c[ADMIN]",RankSettings.adminPrefix("&c[ADMIN]"));
        assertEquals("",RankSettings.adminPrefix("[ADMIN]\nAlice"));
        assertEquals("",RankSettings.adminPrefix("x".repeat(129)));
    }
    @Test void legacyStringsKeepThePlusColorAndOriginalNameAndDoNotGrowOnRepeatedPreparation(){
        var r=renderer(new RankSettings(true,"black").prefix());var text=r.apply("\u00a7a[VIP] Alice\u00a7f: hello");
        assertEquals("[MVP+] Alice: hello",plain(sequence(text)));assertEquals(text,r.apply(text));
        sequence(text).accept((i,s,c)->{if(c=='+')assertEquals(0,s.getColor().getValue());if(c=='A')assertEquals(0x55FF55,s.getColor().getValue());return true;});
    }
}
