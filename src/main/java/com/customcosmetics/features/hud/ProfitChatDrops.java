// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.hud;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.StringDecomposer;

import java.util.Set;
import java.util.regex.Pattern;

final class ProfitChatDrops {
    private static final String NUMBER="[1-9][0-9,]{0,8}";
    private static final Pattern RARE=Pattern.compile(
        "^((?:[A-Z0-9]+ ){0,4}RARE|INSANE|RNG(?:ESUS)?|PRAY TO RNGESUS|PET) DROP!\\s+(.+)$");
    private static final Pattern HUNTING=Pattern.compile(
        "^You caught (?:an? |x?("+NUMBER+") )(.{1,140} Shards?)!(?: \\(x[0-9]+\\))?$");
    private static final Pattern LUCK=Pattern.compile(" \\((?:\\+[0-9][^()]*|Cocoaleech)\\)$");
    private static final Pattern COUNT_PREFIX=Pattern.compile("^\\+?("+NUMBER+")x?\\s+(.+)$");
    private static final Pattern COUNT_SUFFIX=Pattern.compile("^(.+?)\\s+[x×]("+NUMBER+")$");
    private static final Pattern BOOK=Pattern.compile("^Enchanted Book \\((.+) ([IVX]+)\\)$");
    private static final Pattern NAME=Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{N} .,'’():+\\-]{0,159}");
    record Drop(String id,long quantity) {}

    private ProfitChatDrops() {}

    static Drop read(Component message,String raw) {
        if (raw.length()>512 || (!raw.contains("DROP!") && !raw.contains("You caught"))) return null;
        String line=ProfitCatalog.LEGACY.matcher(raw).replaceAll("").replaceAll("\\R\\s*"," ").strip();
        var hunt=HUNTING.matcher(line);
        if (hunt.matches()) return drop(hunt.group(2),hunt.group(1),null);
        var rare=RARE.matcher(line);
        if (!rare.matches()) return null;
        String text=LUCK.matcher(rare.group(2)).replaceFirst("").strip();
        if (text.contains(" just found ") || text.contains(" has obtained ")) return null;
        if (text.startsWith("(") && text.endsWith(")")) text=text.substring(1,text.length()-1).strip();
        if (text.startsWith("You dug out ")) text=text.substring("You dug out ".length()).replaceFirst("^(?:an? )","");
        else if (text.startsWith("You ")) return null;
        if (text.endsWith("!")) text=text.substring(0,text.length()-1);
        var prefix=COUNT_PREFIX.matcher(text);
        var suffix=COUNT_SUFFIX.matcher(text);
        String amount=null;
        if (prefix.matches()) {
            amount=prefix.group(1);
            text=prefix.group(2);
        } else if (suffix.matches()) {
            amount=suffix.group(2);
            text=suffix.group(1);
        }
        String tier="PET".equals(rare.group(1)) ? petTier(message) : null;
        return drop(text,amount,tier);
    }

    private static Drop drop(String name,String amount,String petTier) {
        name=name.strip();
        if (!NAME.matcher(name).matches() || name.equals("Enchanted Book") || name.equalsIgnoreCase("Coins")) return null;
        long quantity=amount==null ? 1 : Long.parseLong(amount.replace(",",""));
        var book=BOOK.matcher(name);
        if (book.matches()) {
            int level=ProfitDungeonRewards.enchantmentLevel(book.group(2));
            if (level<=0) return null;
            String id="ENCHANTMENT_"+ProfitCatalog.identifier(book.group(1))+"_"+level;
            if (ProfitCatalog.item(id)==null && ProfitCatalog.item(id.replace("ENCHANTMENT_","ENCHANTMENT_ULTIMATE_"))!=null)
                id=id.replace("ENCHANTMENT_","ENCHANTMENT_ULTIMATE_");
            ProfitCatalog.observe(id,name,Set.of(ProfitCatalog.Category.OTHER));
            return new Drop(id,quantity);
        }
        return new Drop(ProfitCatalog.rareItem(name,petTier),quantity);
    }

    private static String petTier(Component message) {
        StringBuilder visible=new StringBuilder();
        int[] color={-1};
        StringDecomposer.iterateFormatted(message,Style.EMPTY,(index,style,codePoint)->{
            if (!Character.isWhitespace(codePoint) && visible.toString().strip().equals("PET DROP!")) {
                if (style.getColor()!=null) color[0]=style.getColor().getValue();
                return false;
            }
            visible.appendCodePoint(codePoint);
            return visible.length()<32;
        });
        return switch (color[0]) {
            case 0xFFFFFF -> "COMMON";
            case 0x55FF55 -> "UNCOMMON";
            case 0x5555FF -> "RARE";
            case 0xAA00AA -> "EPIC";
            case 0xFFAA00 -> "LEGENDARY";
            case 0xFF55FF -> "MYTHIC";
            default -> null;
        };
    }
}
