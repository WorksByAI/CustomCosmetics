package com.customcosmetics.sync;
import com.customcosmetics.config.ConfigManager;
import com.google.gson.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PeerAppearanceSnapshotTest {
    @Test void remoteEquipmentOnlyReferencesItemsSharedByThatPeer() {
        var item = "12345678-1234-4234-8234-123456789abc";
        var features = JsonParser.parseString("""
            {"nickTweaks":{"itemAppearances":{"%1$s":{"model":"minecraft:diamond_sword"}},
              "itemEquipment":{"world":"%2$s","slots":{
                "mainhand":{"uuid":"%1$s","item":"minecraft:iron_sword","skyblockId":"HYPERION"},
                "offhand":{"uuid":"11111111-1111-4111-8111-111111111111","item":"minecraft:stick"}
              }}}}
            """.formatted(item, "a".repeat(64))).getAsJsonObject();
        var peer = PresenceSync.decodePeerAppearance(UUID.randomUUID(), "Alice", features);
        var equipment = peer.user().equipment();
        assertEquals("a".repeat(64), equipment.world());
        assertEquals(Set.of(net.minecraft.world.entity.EquipmentSlot.MAINHAND), equipment.slots().keySet());
        var held = equipment.slots().get(net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        assertEquals(item, held.uuid());
        assertEquals("HYPERION", held.skyblockId());
        var nickOnly = PresenceSync.decodePeerAppearance(UUID.randomUUID(), "Bob", new JsonObject());
        assertEquals(Set.of(nickOnly.uuid()), PresenceSync.httpAppearanceExclusions(Map.of(
            nickOnly.uuid(), nickOnly, peer.uuid(), peer)));
    }

    private static java.lang.reflect.Field field(String name)throws Exception{var field=PresenceSync.class.getDeclaredField(name);field.setAccessible(true);return field;}
    @Test void directOverlaySurvivesHttpRefreshKeepsAuthorityAndRestoresRelayOnLoss()throws Exception{
        var saved=new HashMap<java.lang.reflect.Field,Object>();for(String name:List.of("remoteSnapshot","relaySnapshot","peerSnapshots","snapshotRefreshPending")){var field=field(name);saved.put(field,field.get(null));}
        boolean offline=ConfigManager.offlineMode;ConfigManager.offlineMode=false;
        try{
            PresenceSync.peerAppearances(Map.of());var id=UUID.randomUUID();
            var nick=new JsonObject();nick.addProperty("enabled",true);nick.addProperty("nickChanger","Relay");var features=new JsonObject();features.add("nickTweaks",nick);
            var user=new JsonObject();user.addProperty("name","Alice");user.add("features",features);var users=new JsonObject();users.add(id.toString(),user);
            var override=new JsonObject();override.addProperty("name","Alice");override.addProperty("prefix","[ADMIN]");var overrides=new JsonObject();overrides.add(id.toString(),override);
            var root=new JsonObject();root.addProperty("authVersion",2);root.add("users",users);root.add("rankOverrides",overrides);
            var decode=PresenceSync.class.getDeclaredMethod("decodePayload",JsonObject.class);decode.setAccessible(true);
            var publish=PresenceSync.class.getDeclaredMethod("publishSnapshot",decode.getReturnType());publish.setAccessible(true);publish.invoke(null,decode.invoke(null,root));
            var peerFeatures=features.deepCopy();peerFeatures.getAsJsonObject("nickTweaks").addProperty("nickChanger","Direct");
            peerFeatures.getAsJsonObject("nickTweaks").addProperty("italicEnabled",true);
            var peer=PresenceSync.decodePeerAppearance(id,"Alice",peerFeatures);var direct=Map.of(id,peer);PresenceSync.peerAppearances(direct);
            assertEquals("Direct",PresenceSync.getChromaProfileByName("Alice").nickChanger());
            assertTrue(PresenceSync.getChromaProfileByName("Alice").italicSelf());
            assertTrue(peer.user().italicEnabled());
            var identity=field("remoteSnapshot").get(null);PresenceSync.peerAppearances(direct);assertSame(identity,field("remoteSnapshot").get(null));
            user.addProperty("managed", true);
            publish.invoke(null,decode.invoke(null,root));
            assertTrue(PresenceSync.managedAppearance(id));
            assertEquals("Relay", PresenceSync.getChromaProfileByName("Alice").nickChanger());
            PresenceSync.peerAppearances(Map.of());
            PresenceSync.peerAppearances(direct);
            assertEquals("Relay", PresenceSync.getChromaProfileByName("Alice").nickChanger());
            user.remove("managed");
            publish.invoke(null,decode.invoke(null,root));
            assertEquals("Direct", PresenceSync.getChromaProfileByName("Alice").nickChanger());
            root.add("users",new JsonObject());root.addProperty("appearanceVersion",1);var omitted=new JsonArray();omitted.add(id.toString());root.add("peerExcluded",omitted);override.addProperty("prefix","[MOD]");
            publish.invoke(null,decode.invoke(null,root));
            assertEquals("Direct",PresenceSync.getChromaProfileByName("Alice").nickChanger());
            assertTrue(PresenceSync.getChromaProfileByName("Alice").italicSelf());
            assertTrue(PresenceSync.remoteRanks().stream().anyMatch(rank->rank.administrator()&&rank.prefix().equals("[MOD]")));
            var effective=PresenceSync.remoteRanks().stream().filter(rank->rank.uuid().equals(id)).reduce((first,last)->last).orElseThrow();assertTrue(effective.administrator());assertEquals("[MOD]",effective.prefix());
            override.addProperty("prefix","&c[&6V&eI&bP&9]");
            override.addProperty("animatedPrefix","&z[VIP]");
            publish.invoke(null,decode.invoke(null,root));
            assertTrue(PresenceSync.remoteRanks().stream().anyMatch(rank->rank.administrator()&&rank.prefix().equals("§z[VIP]")));
            override.remove("animatedPrefix");
            override.addProperty("prefix","&7");
            publish.invoke(null,decode.invoke(null,root));
            assertTrue(PresenceSync.remoteRanks().stream().anyMatch(rank->rank.administrator()&&rank.prefix().equals("§7")));
            override.addProperty("prefix","");
            publish.invoke(null,decode.invoke(null,root));
            assertTrue(PresenceSync.remoteRanks().stream().anyMatch(rank->rank.administrator()&&rank.prefix().isEmpty()));
            for(var invalid:List.of(JsonNull.INSTANCE,new JsonPrimitive(123),new JsonPrimitive("x".repeat(129)))){
                override.add("prefix",invalid);
                publish.invoke(null,decode.invoke(null,root));
                assertFalse(PresenceSync.remoteRanks().stream().anyMatch(PresenceSync.RemoteRank::administrator));
            }
            PresenceSync.peerAppearances(Map.of());assertEquals("Relay",PresenceSync.getChromaProfileByName("Alice").nickChanger());assertEquals(true,field("snapshotRefreshPending").get(null));
            assertFalse(PresenceSync.getChromaProfileByName("Alice").italicSelf(), "Legacy relay snapshots default to regular text");
        }finally{for(var entry:saved.entrySet())entry.getKey().set(null,entry.getValue());ConfigManager.offlineMode=offline;}
    }
}
