// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.sync;

import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.config.FeatureModules;
import com.customcosmetics.features.animations.PresenceWorld;
import com.customcosmetics.features.blocking.BlockHand;
import com.customcosmetics.features.party.*;
import net.minecraft.client.Minecraft;
import java.util.*;

/** One realtime channel for visual blocking and party markers. Appearance prefers authenticated direct peers; blocking retains its realtime cadence. */
public final class RealtimeSync {
    private static RealtimeClient live;private static String endpoint="";private static PresenceAuthClient.Session identity;
    private static long nextAppearance;
    private static SyncFailure lastAuthFailure;
    private static String lastConnectFailure="";
    private static long generation,nextAttempt;private static boolean authenticating;private static BlockHand hand=BlockHand.NONE;private static String item="";private static boolean attack;
    private RealtimeSync(){}
    private static final int APPEARANCE_MODULES=com.customcosmetics.config.FeatureModules.Feature.RANK.bit()|com.customcosmetics.config.FeatureModules.Feature.NICK.bit()|com.customcosmetics.config.FeatureModules.Feature.PLAYER_SIZE.bit()|com.customcosmetics.config.FeatureModules.Feature.SMOL.bit()|com.customcosmetics.config.FeatureModules.Feature.EQUIPMENT.bit()|com.customcosmetics.config.FeatureModules.Feature.CREATURE_MODEL.bit()|com.customcosmetics.config.FeatureModules.Feature.SKINS.bit()|com.customcosmetics.config.FeatureModules.Feature.ITEMS.bit()|com.customcosmetics.config.FeatureModules.Feature.AVATAR.bit();
    private static boolean appearanceEnabled(){
        return ConfigManager.syncEnabled&&com.customcosmetics.client.ModErrors.active(com.customcosmetics.client.ModErrors.Key.APPEARANCE)
            &&(ConfigManager.skyBlockLevelEnabled||(ConfigManager.disabledModules&APPEARANCE_MODULES)!=APPEARANCE_MODULES);
    }
    static boolean handlesBlocking() { return !"udp".equals(ConfigManager.syncBlockingTransport); }
    private static boolean sharesBlocking() {
        return handlesBlocking() && ConfigManager.syncEnabled && ConfigManager.swordBlockingSyncEnabled
            && ConfigManager.swordBlockingEnabled && FeatureModules.enabled(FeatureModules.Feature.ANIMATIONS);
    }
    public static boolean enabled(){return handlesBlocking()||PositionSharing.enabled()||appearanceEnabled();}
    public static void block(BlockHand value,String id,boolean attacking){
        boolean share=sharesBlocking();
        hand=share?value:BlockHand.NONE;item=share?id:"";attack=share&&attacking;if(live!=null)live.block(hand,item,attack);
    }
    public static BlockingTransport.Pose pose(UUID id){if(!RemoteAccess.online()||live==null)return null;var pose=live.blocks().get(id);return pose!=null&&pose.expiresAt()>System.nanoTime()/1000000?pose:null;}
    public static Map<UUID,PartyClient.Teammate> teammates(){return RemoteAccess.online()&&live!=null?live.teammates():Map.of();}
    public static String status(){return live==null?"Disconnected":live.status();}
    public static Set<UUID> directPeers(){return !RemoteAccess.online()||live==null||live.closed()?Set.of():live.directPeers();}
    public static String connectionStatus(){return live==null||live.closed()?PartySync.status():live.status();}
    public static List<String> diagnostics(){
        if(!RemoteAccess.online())return List.of("Realtime: Offline mode; remote connections are closed.");
        if(live!=null&&!live.closed())return live.diagnostics();
        if(!enabled())return List.of("Realtime: Manual legacy UDP transport does not support party P2P.");
        if(lastAuthFailure!=null)return List.of("Realtime: "+(authenticating?"Retrying authentication; last failure: ":"")+lastAuthFailure.diagnostic());
        if(!lastConnectFailure.isEmpty())return List.of("Realtime: "+lastConnectFailure);
        return List.of("Realtime: "+(authenticating?"Waiting for Minecraft authentication":identity==null?"No authenticated realtime session":"Waiting to connect; retry in "+Math.max(0,nextAttempt-System.currentTimeMillis())+"ms"));
    }
    public static void disconnect(){lastAuthFailure=null;lastConnectFailure="";PresenceSync.peerAppearances(Map.of());nextAppearance=0;if(live==null&&endpoint.isEmpty()&&identity==null&&!authenticating&&nextAttempt==0)return;generation++;if(live!=null)live.close();live=null;endpoint="";identity=null;nextAttempt=0;authenticating=false;}
    public static void onSettingsClosed(){if(live!=null&&live.requestedUdpPort()!=ConfigManager.getSyncP2pPort())disconnect();}
    public static void tick(Minecraft client){
        if(!RemoteAccess.online()||client.player==null||client.level==null||client.hasSingleplayerServer()){disconnect();return;}
        boolean blocking=sharesBlocking();
        boolean appearance=appearanceEnabled()&&PresenceWorld.isHypixel(client);
        var roster=PartyFeatures.roster();
        boolean party=PartyFeatures.sharingPositions()&&!roster.empty();
        var audience=PositionSharing.audience(client);
        boolean publishes=audience.publishes(roster,party),locations=audience.receive()||publishes;
        boolean relay = enabled() && (blocking || party || locations || appearance);
        boolean noticesOnly = !relay;
        String base=PresenceSync.serviceBaseUrl(),key=base+"|"+ConfigManager.syncBlockingTransport+"|"+noticesOnly;var auth=PresenceSync.actionSession();
        if(!key.equals(endpoint)||auth!=identity){disconnect();endpoint=key;identity=auth;}
        if(live!=null&&!live.closed()){
            if (live.takeHomeChange()) PresenceSync.homeChanged();
            if (noticesOnly) return;
            var interest=blocking||appearance?PresenceWorld.read(client):null;
            String world=interest==null?PresenceWorld.world(client):interest.world();
            Set<UUID> players=interest==null?Set.of():interest.players();
            var player=client.player;
            live.update(new RealtimeClient.View(world,blocking?players:Set.of(),roster,PresenceWorld.environment(client),party,blocking||party||locations||appearance,audience,appearance?players:Set.of()),
                blocking?hand:BlockHand.NONE,blocking?item:"",attack,publishes?new PartyClient.Position(player.getX(),player.getY(),player.getZ(),player.getBbWidth(),player.getBbHeight()):null);
            long now=System.nanoTime()/1_000_000;
            if(appearance&&now>=nextAppearance){nextAppearance=now+5000;live.appearance(PresenceSync.capturePeerAppearance());}
            else if(!appearance){nextAppearance=0;live.appearance(null);}
            PresenceSync.peerAppearances(appearance?live.appearances():Map.of());return;
        }
        if(System.currentTimeMillis()<nextAttempt||authenticating)return;nextAttempt=System.currentTimeMillis()+5000;
        long version=generation;
        if(auth==null){authenticating=true;PresenceSync.authenticatedSession().whenComplete((session,error)->client.execute(()->{if(version!=generation)return;authenticating=false;lastAuthFailure=error==null?null:SyncFailure.fromException(error,SyncFailure.Stage.SERVER_AUTH);if(error==null)nextAttempt=0;}));return;}
        if(live!=null&&live.closed())lastConnectFailure=live.status();
        try{live=RemoteAccess.channel(()->noticesOnly ? RealtimeClient.homeNotifications(base,auth) : new RealtimeClient(base,auth,"wss".equals(ConfigManager.syncBlockingTransport)));}
        catch(Exception unavailable){lastConnectFailure="Realtime setup: "+SyncFailure.fromException(unavailable,SyncFailure.Stage.OTHER).description();}
    }
}
