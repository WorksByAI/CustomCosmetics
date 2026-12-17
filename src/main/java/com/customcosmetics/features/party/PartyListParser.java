// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.party;
import java.util.*;
import java.util.regex.Pattern;

/** Only complete server /p list replies are committed; normal chat cannot add members. */
public final class PartyListParser{
    private static final Pattern HEADER=Pattern.compile("^Party Members \\((\\d{1,4})\\)$");
    private static final Pattern LINE=Pattern.compile("^Party (?:Leader|Moderators|Members):\\s*(.*)$");
    private static final Pattern FORMAT=Pattern.compile("§[0-9a-fk-orA-FK-OR]");
    private static final Pattern RANK=Pattern.compile("\\[[^]]*]");
    private static final Pattern DELIMITER=Pattern.compile("[^A-Za-z0-9_]+");
    private static final Pattern DISBAND=Pattern.compile("^(?:\\[[^]]+] )?[A-Za-z0-9_]{3,16} has disbanded the party[.!]$");
    private static final Pattern ROSTER_CHANGE=Pattern.compile("^(?:\\[[^]]+] )?[A-Za-z0-9_]{3,16} (?:(?:has )?(?:joined|left)|was removed from|has been removed from) the party[.!]$");
    private final Set<String> draft=new HashSet<>();private int expected;private long deadline;
    public Optional<PartyRoster> accept(String raw,long now){
        if (raw.isEmpty()) return Optional.empty();
        if (raw.indexOf('\r') < 0 && raw.indexOf('\n') < 0) return acceptLine(raw, now);
        Optional<PartyRoster> completed=Optional.empty();
        for (var lines = raw.lines().iterator(); lines.hasNext();) {
            var result=acceptLine(lines.next(),now);if(result.isPresent())completed=result;
        }
        return completed;
    }
    private Optional<PartyRoster> acceptLine(String raw,long now){
        if(now>deadline){expected=0;draft.clear();}
        String text=plain(raw);var header=HEADER.matcher(text);
        if(header.matches()){expected=Integer.parseInt(header.group(1));draft.clear();deadline=now+5000;if(expected<1||expected>1000)expected=0;return Optional.empty();}
        if(expected==0)return Optional.empty();var line=LINE.matcher(text);if(!line.matches())return Optional.empty();
        for (String word : DELIMITER.split(RANK.matcher(line.group(1)).replaceAll("")))
            if (word.length() >= 3 && word.length() <= 16) draft.add(word.toLowerCase(Locale.ROOT));
        if(draft.size()!=expected)return Optional.empty();var result=new PartyRoster(Set.of(),draft,"/p list");expected=0;draft.clear();return Optional.of(result);
    }
    private static String plain(String raw) {
        return (raw.indexOf('§') < 0 ? raw : FORMAT.matcher(raw).replaceAll("")).trim();
    }
    public void reset(){draft.clear();expected=0;deadline=0;}
    public static boolean leftOrJoined(String raw){
        String text=plain(raw);
        return text.equals("You left the party.")||text.startsWith("You are not currently in a party")||text.startsWith("You are not in a party")||
            text.startsWith("The party was disbanded")||text.startsWith("Your party has been disbanded")||DISBAND.matcher(text).matches()||
            text.startsWith("You have been kicked from the party")||text.startsWith("You have been removed from the party")||
            text.startsWith("You have joined ")&&text.endsWith(" party!");
    }
    public static boolean changed(String raw){
        String text=plain(raw);
        return text.equals("You left the party.")||text.startsWith("You are not currently in a party")||text.startsWith("You are not in a party")||
            ROSTER_CHANGE.matcher(text).matches()||
            text.startsWith("The party was disbanded")||text.startsWith("Your party has been disbanded")||text.startsWith("You have been kicked from the party")||text.startsWith("You have been removed from the party")||DISBAND.matcher(text).matches()||
            text.startsWith("You have removed ")&&text.contains(" from your party")||
            text.startsWith("You have joined ")&&text.endsWith(" party!");
    }
}
