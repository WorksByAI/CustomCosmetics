// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.nickname;

import java.util.*;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.StringDecomposer;

/** Immutable account index and bounded match-plan cache; never changes a server component or chat packet. */
public final class RankText {
    public enum Context { EXISTING, CHAT, TAB_LOBBY, TAB_SKYBLOCK }
    public record Target(String name,String prefix) {}
    private record Glyph(int cp,Style style) {}
    private record Prefix(List<Glyph> glyphs,String text,Style nameStyle,boolean skyblockTab,BitSet rainbow) {}
    private static final List<TextColor> PALETTE=List.of(ChatFormatting.RED,ChatFormatting.GOLD,ChatFormatting.YELLOW,
        ChatFormatting.GREEN,ChatFormatting.AQUA,ChatFormatting.BLUE,ChatFormatting.LIGHT_PURPLE)
        .stream().map(TextColor::fromLegacyFormat).toList();
    private static final int STEP_MS=500;
    private boolean animated;
    boolean animated(){return animated;}
    static int legacyStep(long millis){return Math.floorMod(millis,PALETTE.size()*STEP_MS)/STEP_MS;}
    private record Edit(int from,int to,Prefix prefix,int nameLength) {}
    private final Map<String,Prefix> targets=new HashMap<>();
    private static final Map<net.minecraft.network.chat.TextColor,String> LEGACY_COLORS=legacyColors();
    private static final char[] HEX="0123456789abcdef".toCharArray();
    private static final Pattern ACCOUNTS=Pattern.compile("(?<![A-Za-z0-9_])[A-Za-z0-9_]{1,16}(?![A-Za-z0-9_])");
    private final List<Map<String,List<Edit>>> plans=Arrays.stream(Context.values()).<Map<String,List<Edit>>>map(context->new LinkedHashMap<>(16,.75f,true){
        @Override protected boolean removeEldestEntry(Map.Entry<String,List<Edit>> eldest){return size()>512;}
    }).toList();
    private static final Pattern RANK=Pattern.compile("\\[(?:VIP\\+?|MVP\\+{0,2}|YOUTUBE|ዞ|ADMIN|GM|MOD|HELPER|OWNER|PIG\\+{0,3})]",Pattern.CASE_INSENSITIVE);
    public RankText(List<Target> values){
        var prefixes=new HashMap<String,Prefix>();
        for(var target:values)if(target.name()!=null&&ACCOUNTS.matcher(target.name()).matches())
            targets.put(target.name().toLowerCase(Locale.ROOT),prefixes.computeIfAbsent(target.prefix(),prefix->{
                String legacy=prefix.replace("§z","§r");
                var glyphs=glyphs(sink->StringDecomposer.iterateFormatted(legacy,Style.EMPTY,sink));var plain=new StringBuilder();
                var normalized=new ArrayList<Glyph>(glyphs.size());
                int first=0,last=glyphs.size();
                while(first<last&&space(glyphs.get(first).cp()))first++;
                while(last>first&&space(glyphs.get(last-1).cp()))last--;
                for(var glyph:glyphs.subList(first,last)){plain.appendCodePoint(glyph.cp());normalized.add(new Glyph(glyph.cp(),glyph.style().withBold(glyph.style().isBold())));}
                String visible=plain.toString();
                // A formatting-only override styles the account, never the chat message after it.
                Style nameStyle=null;
                if(visible.isEmpty()&&!prefix.isEmpty()&&!prefix.contains("§z")){
                    var probe=glyphs(sink->StringDecomposer.iterateFormatted(prefix+"x",Style.EMPTY,sink));
                    nameStyle=probe.getLast().style();
                }
                BitSet rainbow=rainbowLetters(prefix,first,last);
                animated|=!rainbow.isEmpty();
                return new Prefix(List.copyOf(normalized),visible,nameStyle,Set.of("[YOUTUBE]","[ዞ]","[ADMIN]","[GM]","[MOD]","[HELPER]").contains(visible.toUpperCase(Locale.ROOT)),rainbow);
            }));
    }
    // Index code points, not UTF-16 units. Decorations such as bold keep the active color.
    private static BitSet rainbowLetters(String prefix,int first,int last){
        var letters=new BitSet();
        if(!prefix.contains("§z"))return letters;
        boolean enabled=false;
        int index=0;
        for(int pos=0;pos<prefix.length()&&index<last;){
            int cp=prefix.codePointAt(pos);
            pos+=Character.charCount(cp);
            if(cp=='§'&&pos<prefix.length()){
                char code=prefix.charAt(pos++);
                if(code=='z')enabled=true;
                else if("0123456789abcdefr".indexOf(code)>=0)enabled=false;
            }else{
                if(enabled&&index>=first)letters.set(index-first);
                index++;
            }
        }
        return letters;
    }
    public boolean active(){return !targets.isEmpty();}
    public static FormattedCharSequence sequence(FormattedText text){
        return sink->text.visit((style,part)->StringDecomposer.iterateFormatted(part,style,sink)?Optional.<Boolean>empty():Optional.of(false),Style.EMPTY).orElse(true);
    }
    public static Component component(FormattedCharSequence sequence){
        var result=Component.empty();var run=new StringBuilder();Style[] current={Style.EMPTY};
        sequence.accept((i,s,c)->{
            if(!s.equals(current[0])){if(!run.isEmpty()){result.append(Component.literal(run.toString()).setStyle(current[0]));run.setLength(0);}current[0]=s;}
            run.appendCodePoint(c);return true;
        });
        if(!run.isEmpty())result.append(Component.literal(run.toString()).setStyle(current[0]));return result;
    }
    public FormattedCharSequence apply(FormattedCharSequence input){
        return apply(input,Context.EXISTING);
    }
    public FormattedCharSequence apply(FormattedCharSequence input,Context context){
        return apply(input,context,animated?AnimationClock.millis():0);
    }
    FormattedCharSequence apply(FormattedCharSequence input,Context context,long millis){
        return apply(input,context,millis,false);
    }
    private FormattedCharSequence apply(FormattedCharSequence input,Context context,long millis,boolean legacy){
        if(!active())return input;
        var plain=new StringBuilder();input.accept((i,s,c)->{plain.appendCodePoint(c);return true;});
        var edits=plan(plain.toString(),context);if(edits.isEmpty())return input;
        var source=glyphs(input);
        var output=new ArrayList<Glyph>(source.size()+32);int cursor=0;boolean changed=false;
        for(var edit:edits){
            if(edit.from()<cursor)continue;
            output.addAll(source.subList(cursor,edit.from()));
            // Preserve click/hover/insertion on the name and surrounding message. Prefix colors are independent.
            Style base=source.get(edit.to()).style();
            var prefix=edit.prefix();
            var letters=prefix.glyphs();
            int count=prefix.rainbow().cardinality(),position=0;
            for(int i=0;i<letters.size();i++){
                var glyph=letters.get(i);
                Style style=glyph.style().applyTo(base);
                if(prefix.rainbow().get(i))style=flow(style,position++,count,millis,legacy);
                output.add(new Glyph(glyph.cp(),style));
            }
            if(!letters.isEmpty())output.add(new Glyph(' ',base.withBold(false).withItalic(false).withUnderlined(false).withStrikethrough(false).withObfuscated(false)));
            cursor=edit.to();
            if(prefix.nameStyle()!=null){
                for(int i=0;i<edit.nameLength();i++){
                    var glyph=source.get(cursor++);
                    output.add(new Glyph(glyph.cp(),prefix.nameStyle().applyTo(glyph.style())));
                }
            }
            changed=true;
        }
        if(!changed)return input;
        output.addAll(source.subList(cursor,source.size()));
        return sink->{int index=0;for(var glyph:output)if(!sink.accept(index++,glyph.style(),glyph.cp()))return false;return true;};
    }
    private static Style flow(Style style,int index,int count,long millis,boolean legacy){
        int period=PALETTE.size()*STEP_MS;
        int phase=Math.floorMod(index*period/count-millis,period);
        int current=phase/STEP_MS;
        var a=PALETTE.get(current);
        int offset=phase%STEP_MS;
        if(legacy||offset==0)return style.withColor(a);
        var b=PALETTE.get((current+1)%PALETTE.size());
        return style.withColor(net.minecraft.util.ARGB.srgbLerp(offset/(float)STEP_MS,a.getValue(),b.getValue())&0xFFFFFF);
    }
    private synchronized List<Edit> plan(String plain,Context context){
        var cache=plans.get(context.ordinal());var cached=cache.get(plain);if(cached!=null)return cached;
        var edits=new ArrayList<Edit>();var matcher=ACCOUNTS.matcher(plain);
        while(matcher.find()){
            var prefix=targets.get(matcher.group().toLowerCase(Locale.ROOT));if(prefix==null)continue;
            int start=matcher.start(),end=start;
            if(plain.lastIndexOf('[',start)>plain.lastIndexOf(']',start))continue;
            while(end>0&&space(plain.charAt(end-1)))end--;
            int from=start;
            String visiblePrefix=prefix.text();int existing=end-visiblePrefix.length();
            if(!visiblePrefix.isEmpty()&&existing>=0&&plain.regionMatches(existing,visiblePrefix,0,visiblePrefix.length()))from=existing;
            if(end>0&&plain.charAt(end-1)==']'){
                int opening=plain.lastIndexOf('[',end-1);
                if(opening>=0&&(RANK.matcher(plain.substring(opening,end)).matches()||plain.substring(opening,end).contentEquals(visiblePrefix)))from=opening;
            }
            if(from==start){
                if(visiblePrefix.isEmpty()){
                    boolean label=context==Context.TAB_LOBBY||context==Context.TAB_SKYBLOCK
                        ||(context==Context.CHAT&&mayInsert(context,prefix,plain,matcher.end()))
                        ||(start==0&&matcher.end()==plain.length());
                    if(prefix.nameStyle()==null||!label)continue;
                }else if(!mayInsert(context,prefix,plain,matcher.end()))continue;
            }
            // Plans use codepoint indices, including supplementary characters before an account name.
            edits.add(new Edit(plain.codePointCount(0,from),plain.codePointCount(0,start),prefix,matcher.end()-start));
        }
        var result=List.copyOf(edits);if(plain.length()<=8192)cache.put(plain,result);return result;
    }
    private static boolean mayInsert(Context context,Prefix prefix,String plain,int nameEnd){
        return switch(context){
            case EXISTING -> false;
            case TAB_LOBBY -> true;
            case TAB_SKYBLOCK -> prefix.skyblockTab();
            // Only a sender label can acquire a rank; ordinary mentions stay untouched.
            case CHAT -> nameEnd<plain.length()&&plain.charAt(nameEnd)==':'&&plain.indexOf(':')==nameEnd;
        };
    }
    private static boolean space(int codepoint){return Character.isWhitespace(codepoint)||Character.isSpaceChar(codepoint);}
    public String apply(String text){
        return apply(text,Context.EXISTING);
    }
    public String apply(String text,Context context){
        if(!active()||text==null||text.isEmpty())return text;
        FormattedCharSequence source=sink->StringDecomposer.iterateFormatted(text,Style.EMPTY,sink);
        // Vanilla string parsing supports legacy colors only. Rotate those without emitting RGB escape text.
        var result=apply(source,context,animated?legacyStep(AnimationClock.millis())*STEP_MS:0,true);
        if(result==source)return text;
        return legacy(result);
    }
    public static String legacy(FormattedCharSequence result){
        var output=new StringBuilder();Style[] previous={Style.EMPTY};
        result.accept((index,style,cp)->{
            if(!style.equals(previous[0])){
                output.append('\u00a7').append('r');
                if(style.getColor()!=null){int rgb=style.getColor().getValue();
                    String legacy=LEGACY_COLORS.get(style.getColor());
                    if(legacy!=null)output.append(legacy);else{output.append("\u00a7x");for(int shift=20;shift>=0;shift-=4)output.append('\u00a7').append(HEX[(rgb>>shift)&15]);}}
                if(style.isBold())output.append("\u00a7l");if(style.isItalic())output.append("\u00a7o");
                if(style.isUnderlined())output.append("\u00a7n");if(style.isStrikethrough())output.append("\u00a7m");if(style.isObfuscated())output.append("\u00a7k");previous[0]=style;
            }
            output.appendCodePoint(cp);return true;
        });return output.toString();
    }
    private static List<Glyph> glyphs(FormattedCharSequence sequence){
        var out=new ArrayList<Glyph>();sequence.accept((i,s,c)->{out.add(new Glyph(c,s));return true;});return out;
    }
    private static Map<net.minecraft.network.chat.TextColor,String> legacyColors(){
        var colors=new HashMap<net.minecraft.network.chat.TextColor,String>();
        for(var format:net.minecraft.ChatFormatting.values()){
            var color=net.minecraft.network.chat.TextColor.fromLegacyFormat(format);if(color!=null)colors.put(color,format.toString());
        }
        return Map.copyOf(colors);
    }
}
