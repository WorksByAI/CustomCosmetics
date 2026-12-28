// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.sync;

import com.customcosmetics.features.blocking.BlockHand;
import com.customcosmetics.features.party.PartyRoster;
import com.customcosmetics.features.party.PositionAudience;
import com.google.gson.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

/** Shared counters and world scope for primary UDP and home WSS; never touches game networking. */
public final class RealtimeClient implements WebSocket.Listener,RemoteAccess.Channel {
    interface DatagramFactory {DatagramSocket open()throws SocketException;}
    public record View(String world,Set<UUID> players,PartyRoster roster,int environment,boolean esp,boolean p2p,PositionAudience audience,Set<UUID> appearancePlayers){
        public View(String world,Set<UUID> players,PartyRoster roster,int environment,boolean esp,boolean p2p,PositionAudience audience){this(world,players,roster,environment,esp,p2p,audience,Set.of());}
        public View(String world,Set<UUID> players,PartyRoster roster,int environment,boolean esp,boolean p2p){this(world,players,roster,environment,esp,p2p,PositionAudience.PARTY);}
        public View(String world,Set<UUID> players,PartyRoster roster,int environment,boolean esp){this(world,players,roster,environment,esp,false);}
    }
    private record Block(BlockHand hand,String itemId,Boolean attack){
        Block {
            if(hand==BlockHand.NONE){itemId="";attack=null;}
        }
    }
    private record Stamp(long epoch,long sequence){}
    private final ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor(r->{var t=new Thread(r,"CustomSkyBlock-Realtime");t.setDaemon(true);return t;});
    private final HttpClient http=WebSocketPresenceClient.createHttpClient();
    private final RealtimeRoute route=new RealtimeRoute();private final boolean forceWss;
    private final boolean notificationsOnly;
    private final ExecutorService udpSetup = Executors.newSingleThreadExecutor(Thread.ofVirtual().name("csb-udp-setup").factory());
    private final String serviceBase;
    private final UUID self;private final PartyPeerClient peers;private long epoch;private InetSocketAddress relayAddress;private JsonObject localCandidate;
    private final DatagramFactory datagrams;private final int requestedUdpPort;
    private String udpFailure="";
    private final Map<String,JsonObject> pendingStates=new LinkedHashMap<>();private long nextRelayPosition;
    private final java.util.concurrent.atomic.AtomicBoolean homeChanged=new java.util.concurrent.atomic.AtomicBoolean();
    boolean takeHomeChange(){ return homeChanged.getAndSet(false); }
    private volatile boolean closed,ready,udpSelected;private volatile View desired=new View("",Set.of(),PartyRoster.EMPTY,0,false);
    private volatile Block block=new Block(BlockHand.NONE,"",null);private volatile PartyClient.Position position;
    private volatile Map<UUID,BlockingTransport.Pose> blocks=Map.of();private volatile Map<UUID,PartyClient.Teammate> teammates=Map.of();
    private volatile Map<UUID,PresenceSync.PeerAppearance> appearanceSnapshot=Map.of();
    private volatile java.util.function.Supplier<JsonObject> appearanceSource;private java.util.function.Supplier<JsonObject> encodedSource;private String encodedAppearance;
    private volatile Set<UUID> directSnapshot=Set.of();private volatile String statusSnapshot="Connecting";
    private long nextStatusSnapshot;
    private final Map<String,Stamp> seen=new HashMap<>();private final StringBuilder fragments=new StringBuilder();
    private final RealtimeConnections connections=new RealtimeConnections();
    private final String clientId=UUID.randomUUID().toString();private String token;
    private WebSocket socket;private CompletableFuture<WebSocket> connecting,sending;private DatagramSocket udp;private UdpPacket cipher;
    private String grantId="",peerCookie="";private long[] outgoing={0,0,0},incoming={0,0,0};
    private View sent;private Block sentBlock;private long scope,acknowledged,rosterSequence,blockSequence,positionSequence;
    private long expires,started=clock(),nextView,nextBlock,nextPosition,nextProbe,lastWs=clock(),nextUdpProbe;private boolean lastRoute;private int stopCopies;
    private int udpPositionInterval=200,wssPositionInterval=500;
    private long udpProbesSent,udpReplies;private long lastUdpReply=-1;
    private String closeReason="Client disconnected";
    public RealtimeClient(String base,PresenceAuthClient.Session session,boolean forceWss){
        this(base,session,forceWss,com.customcosmetics.config.ConfigManager.getSyncP2pPort());
    }
    RealtimeClient(String base,PresenceAuthClient.Session session,boolean forceWss,int port){
        this(base,session,forceWss,()->new DatagramSocket(port),port,false);
    }
    RealtimeClient(String base,PresenceAuthClient.Session session,boolean forceWss,DatagramFactory datagrams){
        this(base,session,forceWss,datagrams,0,false);
    }
    static RealtimeClient homeNotifications(String base, PresenceAuthClient.Session session) {
        return new RealtimeClient(base, session, true, DatagramSocket::new, com.customcosmetics.config.ConfigManager.getSyncP2pPort(), true);
    }
    private RealtimeClient(String base,PresenceAuthClient.Session session,boolean forceWss,DatagramFactory datagrams,int requestedUdpPort,boolean notificationsOnly){
        this(base,session,forceWss,datagrams,requestedUdpPort,notificationsOnly,AvatarSync.exchange());
    }
    RealtimeClient(String base,PresenceAuthClient.Session session,boolean forceWss,DatagramFactory datagrams,
                   int requestedUdpPort,boolean notificationsOnly,AvatarPeer.Source avatars){
        this.notificationsOnly = notificationsOnly;
        if(requestedUdpPort<0||requestedUdpPort>65535)throw new IllegalArgumentException("Invalid local UDP port");
        if(session==null||!session.baseUrl().equals(base))throw new IllegalArgumentException("Realtime requires an authenticated service session");
        serviceBase = base;
        this.forceWss=forceWss;this.datagrams=datagrams;this.requestedUdpPort=requestedUdpPort;token=session.token();self=session.uuid();
        peers=new PartyPeerClient((bytes,address)->{if(udp==null)throw new java.io.IOException("UDP unavailable");udp.send(new DatagramPacket(bytes,bytes.length,address));},m->acceptRecord(m,0,RealtimeConnections.Path.P2P));
        peers.skins(com.customcosmetics.features.skins.LocalSkins.exchange());
        peers.avatars(avatars);
        try {
            worker.scheduleWithFixedDelay(() -> {
                try { pump(); }
                catch (Exception failure) { fail("Realtime worker failed (" + failure.getClass().getSimpleName() + ")"); }
            }, 0, notificationsOnly ? 1000 : 10, TimeUnit.MILLISECONDS);
            connecting = http.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(8))
                .subprotocols("customcosmetics.realtime.v1").buildAsync(endpoint(base), this);
            connecting.whenComplete((ws, error) -> {
                if (error != null) fail("WSS connection failed (" + error.getClass().getSimpleName() + ")");
                else if (closed) ws.abort();
            });
        } catch (RuntimeException failure) {
            close();
            throw failure;
        }
    }
    static URI endpoint(String base){String uri=WebSocketPresenceClient.endpoint(base).toString();return URI.create(uri.substring(0,uri.length()-"/actions/ws".length())+"/realtime/ws");}
    private static long clock(){return System.nanoTime()/1000000;}
    /** Called by the client tick. Ordinary movement only publishes volatile channel values. */
    public void update(View view,BlockHand hand,String itemId,PartyClient.Position position){
        update(view,hand,itemId,null,position);
    }
    public void update(View view,BlockHand hand,String itemId,Boolean attack,PartyClient.Position position){
        if(view.equals(desired)) { block(hand,itemId,attack);this.position=position;return; }
        updateView(view,hand,itemId,attack,position);
    }
    private synchronized void updateView(View view,BlockHand hand,String itemId,Boolean attack,PartyClient.Position position){
        if(!sameScope(view,desired)){blocks=Map.of();teammates=Map.of();directSnapshot=Set.of();appearanceSnapshot=Map.of();peers.close();connections.clear();}
        else if(!view.players().equals(desired.players())){var kept=new HashMap<>(blocks);kept.keySet().retainAll(view.players());blocks=Map.copyOf(kept);connections.retainBlocking(view.players());}
        if(!view.appearancePlayers().equals(desired.appearancePlayers())){
            peers.restrictAppearancePlayers(view.appearancePlayers());
            var kept=new HashMap<>(appearanceSnapshot);kept.keySet().retainAll(view.appearancePlayers());appearanceSnapshot=Map.copyOf(kept);
        }
        desired=view;block=new Block(hand,itemId,attack);this.position=position;
        if(sent==null||!sameScope(view,sent)){statusSnapshot="Connecting";nextStatusSnapshot=0;}
    }
    static boolean sameScope(View a,View b){return a.world().equals(b.world())&&a.roster().equals(b.roster())&&a.environment()==b.environment()&&a.esp()==b.esp()&&a.p2p()==b.p2p()&&a.audience().equals(b.audience());}
    static int positionInterval(boolean udp,int recommendation){return Math.clamp(recommendation,udp?200:500,1000);}
    static int sampleInterval(boolean direct,boolean udp,int recommendation){return direct?200:positionInterval(udp,recommendation);}
    public void block(BlockHand hand,String itemId){
        block(hand,itemId,null);
    }
    public void block(BlockHand hand,String itemId,Boolean attack){
        if(hand==BlockHand.NONE) {itemId="";attack=null;}
        var previous=block;
        if(previous.hand()!=hand||!previous.itemId().equals(itemId)||!Objects.equals(previous.attack(),attack))
            block=new Block(hand,itemId,attack);
    }
    public boolean closed(){return closed;}
    public synchronized boolean ready(){return ready && !closed && (notificationsOnly || sent!=null && sameScope(desired,sent) && acknowledged==scope);}
    public String status(){return statusSnapshot;}
    synchronized boolean usingUdpRelay(){return udpSelected;}
    public Set<UUID> directPeers(){return directSnapshot;}
    public Map<UUID,PresenceSync.PeerAppearance> appearances(){return appearanceSnapshot;}
    public void appearance(java.util.function.Supplier<JsonObject> source){appearanceSource=source;}
    public int requestedUdpPort(){return requestedUdpPort;}
    public synchronized List<String> diagnostics(){
        long now=clock();var lines=new ArrayList<String>();
        lines.add("Realtime: "+(closed?closeReason:ready()?"Connected":"Connecting; waiting for authentication or view acknowledgement"));
        if (notificationsOnly) {
            lines.add("Home appearance notifications over WSS; RTT=" + PartyPeerClient.ms(route.wssMs()));
            return List.copyOf(lines);
        }
        lines.add("Relay: "+(udpSelected?"UDP":"TCP/WSS")+"; UDP RTT="+PartyPeerClient.ms(route.udpMs())+"; WSS RTT="+PartyPeerClient.ms(route.wssMs()));
        lines.add("UDP socket="+(udp!=null&&!udp.isClosed()?"open":"unavailable")+"; probes sent/replies="+udpProbesSent+"/"+udpReplies+"; last reply="+PartyPeerClient.age(now,lastUdpReply)+"; return-path cookie="+(!peerCookie.isEmpty()?"received (server verification not yet confirmed)":"not received"));
        lines.add("Local UDP port="+(udp!=null&&!udp.isClosed()?udp.getLocalPort():"unbound")+"; configured="+(requestedUdpPort==0?"automatic":requestedUdpPort));
        if(!udpFailure.isEmpty())lines.add(udpFailure+"; using WSS fallback.");
        lines.add("World="+(desired.world().isEmpty()?"unknown":desired.world().substring(0,Math.min(12,desired.world().length())))+"; environment="+desired.environment()+"; view acknowledged="+ready());
        lines.add("Position audience="+desired.audience().mode()+"; selected recipients="+(desired.audience().members().size()+desired.audience().names().size())+"; receive shared positions="+desired.audience().receive());
        if(forceWss)lines.add("P2P: Disabled by forced WSS transport.");
        else if(!desired.p2p())lines.add("P2P: Disabled by local setting or missing party position sharing.");
        else if(desired.world().isEmpty())lines.add("P2P: Waiting for a verified Hypixel instance.");
        lines.add("Fresh positions received: "+teammates.size());
        lines.addAll(peers.diagnostics(now,udpSelected?route.udpMs():route.wssMs()));
        return List.copyOf(lines);
    }
    private synchronized void fail(String reason){if(!closed){closeReason=reason;close();}}
    public Map<UUID,BlockingTransport.Pose> blocks(){return blocks;}
    public Map<UUID,PartyClient.Teammate> teammates(){return teammates;}
    private void send(JsonObject m){sending=socket.sendText(m.toString(),true);}
    private void datagram(int flow,JsonObject m)throws Exception{if(udp!=null){byte[] data=cipher.encode(flow,++outgoing[flow],m.toString().getBytes(StandardCharsets.UTF_8));udp.send(new DatagramPacket(data,data.length,relayAddress));}}
    private void direct(JsonObject m){var ids=new JsonArray();peers.direct().stream().sorted().forEach(id->ids.add(id.toString()));m.add("direct",ids);var blocks=new JsonArray();peers.directBlocking().forEach(id->blocks.add(id.toString()));m.add("directBlocking",blocks);}
    private void state(String channel,long sequence,JsonObject value)throws Exception{
        var m=new JsonObject();m.addProperty("type","state");m.addProperty("channel",channel);m.addProperty("sequence",sequence);m.addProperty("scope",scope);m.addProperty("world",sent.world());m.add("value",value);
        long now=clock();m.addProperty("sampleTime",now);peers.publish(m,now);
        if(channel.equals("position")){if(now<nextRelayPosition)return;nextRelayPosition=now+positionInterval(udpSelected,udpSelected?udpPositionInterval:wssPositionInterval);}
        if(udpSelected)datagram(1,m);else pendingStates.put(channel,m);
    }
    private void ping(long now, boolean fallback) {
        var message = new JsonObject();
        message.addProperty("type", "ping");
        message.addProperty("ping", now);
        message.addProperty("fallback", fallback);
        if (!notificationsOnly) direct(message);
        send(message);
        nextProbe = now + 1000;
    }
    private synchronized void pump()throws Exception{
        try {
        if(closed||socket==null)return;
        long now=clock();blocks=unexpiredBlocks(blocks,now);teammates=unexpiredPositions(teammates,System.currentTimeMillis());
        if(!ready){if(now-started>10000)fail("WSS authentication timed out");return;}
        if(System.currentTimeMillis()>=expires){fail("Realtime authentication lease expired");return;}
        if(now-lastWs>10000){fail("WSS control replies timed out");return;}
        if (notificationsOnly) {
            if (sending != null && sending.isCompletedExceptionally()) close();
            else if (now >= nextProbe && (sending == null || sending.isDone())) ping(now, false);
            return;
        }
        boolean selected=!forceWss&&udp!=null&&(desired.players().isEmpty()?route.select(now):route.reachable(now));udpSelected=selected;
        if(selected!=lastRoute){lastRoute=selected;pendingStates.clear();sentBlock=null;nextBlock=nextPosition=nextRelayPosition=nextProbe=nextUdpProbe=0;}
        if(ready())peers.context(new PartyPeerClient.Context(self,epoch,scope,desired.world(),desired.roster(),desired.p2p()&&!forceWss&&udp!=null,desired.audience(),desired.esp(),desired.appearancePlayers(),desired.players()));
        var source=appearanceSource;
        if(source!=encodedSource&&peers.size()>0){
            encodedSource=source;
            try{
            if(source==null){encodedAppearance=null;peers.appearance(null);}else{
                var document=source.get();String signature=document.toString();
                if(!signature.equals(encodedAppearance)){peers.appearance(AppearanceTransfer.encode(document));encodedAppearance=signature;}
            }
            }catch(RuntimeException|LinkageError|AssertionError error){peers.appearance(null);com.customcosmetics.client.ModErrors.report(com.customcosmetics.client.ModErrors.Key.APPEARANCE,error);}
        }
        peers.tick(now,selected?route.udpMs():route.wssMs());
        if(peers.changed())nextPosition=nextRelayPosition=nextUdpProbe=nextProbe=0;
        if(udp!=null&&now>=nextUdpProbe){nextUdpProbe=now+1000;var m=new JsonObject();m.addProperty("type","probe");m.addProperty("ping",now);m.addProperty("active",selected);
            m.addProperty("p2p",ready()&&desired.p2p()&&!forceWss);m.addProperty("cookie",peerCookie);m.addProperty("relayRttMs",selected?route.udpMs():route.wssMs());if(localCandidate!=null)m.add("local",localCandidate);direct(m);datagram(2,m);udpProbesSent++;}
        boolean canSend=sending==null||sending.isDone();
        if(sending!=null&&sending.isCompletedExceptionally()){close();return;}
        if(!sameScope(desired,sent==null?new View("",Set.of(),PartyRoster.EMPTY,0,false):sent)&&!canSend)return;
        if(canSend&&(!desired.equals(sent)||now>=nextView)){
            if(sent==null||!sameScope(desired,sent)){scope++;seen.clear();pendingStates.clear();nextRelayPosition=0;}
            sent=desired;nextView=now+10000;var m=new JsonObject();m.addProperty("type","view");m.addProperty("scope",scope);m.addProperty("world",sent.world());m.addProperty("rosterSequence",++rosterSequence);
            m.addProperty("p2p",sent.p2p()&&!forceWss);
            m.addProperty("appearanceVersion",sent.appearancePlayers().isEmpty()?0:1);
            m.addProperty("blockingVersion",1);
            m.addProperty("itemSharingPolicy",1);
            var appearancePlayers=new JsonArray();sent.appearancePlayers().stream().sorted().limit(2048).forEach(id->appearancePlayers.add(id.toString()));m.add("appearancePlayers",appearancePlayers);
            var players=new JsonArray();sent.players().stream().sorted().limit(2048).forEach(id->players.add(id.toString()));m.add("players",players);
            var roster=new JsonObject();var members=new JsonArray();sent.roster().members().stream().sorted().forEach(id->members.add(id.toString()));roster.add("members",members);
            var names=new JsonArray();sent.roster().names().stream().sorted().forEach(names::add);roster.add("names",names);roster.addProperty("environment",sent.environment());roster.addProperty("esp",sent.esp());roster.add("sharing",sent.audience().json());m.add("roster",roster);
            send(m);canSend=false;
        }
        if(canSend&&now>=nextProbe){ping(now,!selected);canSend=false;}
        if(acknowledged!=scope)return;
        var value=block;
        if(!value.equals(sentBlock)||now>=nextBlock&&(value.hand()!=BlockHand.NONE||stopCopies>0)){
            if(!value.equals(sentBlock))stopCopies=value.hand()==BlockHand.NONE&&(selected||peers.size()>0)?3:0;
            var m=new JsonObject();m.addProperty("hand",value.hand().wire);m.addProperty("itemId",value.itemId());
            if(value.attack()!=null)m.addProperty("attack",value.attack());
            state("blocking",++blockSequence,m);sentBlock=value;nextBlock=now+100;if(stopCopies>0)stopCopies--;
        }
        var pos=position;if(sent.audience().publishes(sent.roster(),sent.esp())&&!sent.world().isEmpty()&&pos!=null&&now>=nextPosition&&PartyClient.validPosition(pos)){
            nextPosition=now+sampleInterval(peers.sendingDirect(),selected,selected?udpPositionInterval:wssPositionInterval);var m=new JsonObject();m.addProperty("x",pos.x());m.addProperty("y",pos.y());m.addProperty("z",pos.z());m.addProperty("width",pos.width());m.addProperty("height",pos.height());state("position",++positionSequence,m);
        }
        if(canSend&&!selected&&!pendingStates.isEmpty()){String channel=pendingStates.containsKey("blocking")?"blocking":"position";send(pendingStates.remove(channel));}
        } finally { publishReadState(); }
    }
    private void publishReadState(){
        if (closed) return;
        if (notificationsOnly) {
            statusSnapshot = ready ? "Connected" : "Connecting";
            return;
        }
        directSnapshot=closed?Set.of():peers.connected();
        appearanceSnapshot=closed?Map.of():peers.appearances();
        if(!ready()){statusSnapshot="Connecting";nextStatusSnapshot=0;return;}
        long now=clock();
        if(now>=nextStatusSnapshot){nextStatusSnapshot=now+50;statusSnapshot=connections.status(true,directSnapshot,now);}
    }
    static Map<UUID,BlockingTransport.Pose> unexpiredBlocks(Map<UUID,BlockingTransport.Pose> source,long now){
        for(var value:source.values())if(value.expiresAt()<=now){
            var result=new HashMap<>(source);result.values().removeIf(p->p.expiresAt()<=now);return Map.copyOf(result);
        }
        return source;
    }
    static Map<UUID,PartyClient.Teammate> unexpiredPositions(Map<UUID,PartyClient.Teammate> source,long now){
        for(var value:source.values())if(value.expiresAt()<=now){
            var result=new HashMap<>(source);result.values().removeIf(p->p.expiresAt()<=now);return Map.copyOf(result);
        }
        return source;
    }
    @Override public void onOpen(WebSocket ws){synchronized(this){socket=ws;if(closed){ws.abort();return;}var m=new JsonObject();m.addProperty("type","hello");m.addProperty("client",clientId);m.addProperty("token",token);m.addProperty("announcements",1);m.addProperty("appearanceUpdates",1);m.addProperty("removalNotices",1);send(m);token=null;}ws.request(1);}
    @Override public CompletionStage<?> onText(WebSocket ws,CharSequence part,boolean last){
        if(closed)return null;if(fragments.length()+part.length()>262144){close();return null;}fragments.append(part);
        if(last){String message=fragments.toString();fragments.setLength(0);try{worker.execute(()->{try{receive(JsonParser.parseString(message).getAsJsonObject(),false);}catch(Exception invalid){close();}});}catch(RejectedExecutionException ignored){}}
        ws.request(1);return null;
    }
    private synchronized void receive(JsonObject m,boolean datagram)throws Exception{
        if(closed)return;String type=m.get("type").getAsString();long now=clock();if(!datagram)lastWs=now;
        if(type.equals("hello")&&!datagram){if(ready||m.get("version").getAsInt()!=1)throw new IllegalArgumentException();expires=m.get("expiresAt").getAsLong();epoch=m.get("epoch").getAsLong();com.customcosmetics.features.items.SharedItemAppearances.readLimit(m);homeChanged.set(true);ready=true;return;}
        if(!ready)return;
        if(type.equals("appearance-changed")&&!datagram){homeChanged.set(true);return;}
        if(type.equals("announcement")&&!datagram){ServerAnnouncements.accept(m);return;}
        if (type.equals("player-removed") && !datagram) {
            ModModeration.acceptRemoval(m, serviceBase);
            return;
        }
        if(type.equals("view")&&!datagram){acknowledged=m.get("scope").getAsLong();nextUdpProbe=0;return;}
        if(type.equals("pong")&&!datagram){route.wss(now-m.get("ping").getAsLong());if(m.has("positionIntervalMs"))wssPositionInterval=positionInterval(false,m.get("positionIntervalMs").getAsInt());com.customcosmetics.features.items.SharedItemAppearances.readLimit(m);return;}
        if(type.equals("probe")&&datagram){udpReplies++;lastUdpReply=now;route.udp(now,now-m.get("ping").getAsLong(),m.get("healthy").getAsBoolean());if(m.has("positionIntervalMs"))udpPositionInterval=positionInterval(true,m.get("positionIntervalMs").getAsInt());
            if(m.has("cookie")){String cookie=m.get("cookie").getAsString();if(cookie.matches("[a-f0-9]{32}")&&!cookie.equals(peerCookie)){peerCookie=cookie;nextUdpProbe=0;}}
            peers.permit(m.getAsJsonArray("peerIds"),now);return;}
        if(type.equals("peer-list")&&datagram){if(ready()&&m.get("scope").getAsLong()==scope)peers.permit(m.getAsJsonArray("ids"),now);return;}
        if(type.equals("peer")&&datagram){try{peers.offer(m,now);}catch(Exception invalid){/* Keep relaying if a direct offer is unusable. */}return;}
        if(type.equals("udp")&&!datagram){if(!forceWss)install(m.getAsJsonObject("grant"));return;}
        if(type.equals("record"))acceptRecord(m,Math.max(0,(datagram?route.udpMs():route.wssMs())/2),datagram?RealtimeConnections.Path.UDP:RealtimeConnections.Path.TCP);
    }
    private void acceptRecord(JsonObject m,double latency,RealtimeConnections.Path path)throws Exception{
        long now=clock();if(!ready()||m.get("scope").getAsLong()!=scope||!m.get("world").getAsString().equals(desired.world()))return;
        UUID id=UUID.fromString(m.get("uuid").getAsString());String channel=m.get("channel").getAsString(),name=m.get("name").getAsString();
        if(!name.matches("[A-Za-z0-9_]{3,16}")||!(channel.equals("blocking")&&desired.players().contains(id)||channel.equals("position")&&desired.audience().accepts(id,name,desired.roster(),desired.esp())))return;
        var stamp=new Stamp(m.get("epoch").getAsLong(),m.get("sequence").getAsLong());String key=channel+id;var previous=seen.get(key);
        if(stamp.epoch()<1||stamp.sequence()<1||previous!=null&&(stamp.epoch()<previous.epoch()||stamp.epoch()==previous.epoch()&&stamp.sequence()<=previous.sequence()))return;
        long maximum=channel.equals("blocking")?1250:3000;
        long remaining=Math.min(maximum,m.get("expiresAt").getAsLong()-m.get("serverTime").getAsLong()-(long)latency);
        var value=m.getAsJsonObject("value");
        if(channel.equals("blocking")){
            var result=new HashMap<>(blocks);BlockHand hand=BlockHand.fromWire(value.get("hand").getAsString());String item=value.get("itemId").getAsString();
            if(hand==BlockHand.NONE||remaining<=0){result.remove(id);connections.remove(id,channel);}
            else if(item.matches("(minecraft:[a-z0-9_./-]{1,128}|skyblock:[A-Z0-9_]{1,128})")){
                var attack=value.get("attack");
                Boolean attacking=attack instanceof JsonPrimitive flag&&flag.isBoolean()?flag.getAsBoolean():null;
                result.put(id,new BlockingTransport.Pose(hand,now+remaining,item,attacking));connections.received(id,channel,path,now+remaining);
            }
            else return;
            blocks=Map.copyOf(result);
        }else{
            var result=new HashMap<>(teammates);var pos=new PartyClient.Position(value.get("x").getAsDouble(),value.get("y").getAsDouble(),value.get("z").getAsDouble(),value.get("width").getAsDouble(),value.get("height").getAsDouble());
            if(!PartyClient.validPosition(pos))return;if(remaining<=0){result.remove(id);connections.remove(id,channel);}else{
                result.put(id,new PartyClient.Teammate(id,name,pos,System.currentTimeMillis()+remaining,
                    m.has("sampleTime")?m.get("sampleTime").getAsLong():m.get("expiresAt").getAsLong()-3000,now,stamp.epoch(),m.has("actorScope")?m.get("actorScope").getAsLong():1));
                connections.received(id,channel,path,now+remaining);
            }teammates=Map.copyOf(result);
        }
        seen.put(key,stamp);if(seen.size()>4096)close();
    }
    private void install(JsonObject grant)throws Exception{
        String id=grant.get("id").getAsString();if(id.equals(grantId))return;
        if(grant.get("version").getAsInt()!=3||!id.matches("[a-f0-9]{32}")||!grant.get("key").getAsString().matches("[a-f0-9]{64}"))throw new IllegalArgumentException("Invalid realtime grant");
        String host=SyncEndpoint.normalizeHost(grant.get("host").getAsString());int port=grant.get("port").getAsInt();if(host==null||host.isBlank()||port<1||port>65535)throw new IllegalArgumentException("Invalid realtime address");
        byte[] key = HexFormat.of().parseHex(grant.get("key").getAsString());
        grantId = id;
        peers.close();
        peerCookie = "";
        if (udp != null) udp.close();
        udp = null;
        route.resetUdp();
        udpSetup.execute(() -> openUdp(id, key, host, port));
    }

    // DNS and binding can block. Publish the socket only while its grant still owns this connection.
    private void openUdp(String id, byte[] key, String host, int port) {
        DatagramSocket candidate = null;
        try {
            synchronized (this) { if (closed || !id.equals(grantId)) return; }
            var relay = new InetSocketAddress(InetAddress.getByName(host), port);
            candidate = datagrams.open();
            candidate.connect(relay);
            candidate.setSoTimeout(1000);
            var local = new JsonObject();
            local.addProperty("host", candidate.getLocalAddress().getHostAddress());
            local.addProperty("port", candidate.getLocalPort());
            candidate.disconnect();
            synchronized (this) {
                if (closed || !id.equals(grantId)) return;
                localCandidate = local;
                relayAddress = relay;
                cipher = new UdpPacket(HexFormat.of().parseHex(id), key, true, 3);
                outgoing = new long[3];
                incoming = new long[3];
                nextUdpProbe = 0;
                udpFailure = "";
                var source = candidate;
                udp = source;
                Thread.ofPlatform().daemon().name("CustomSkyBlock-Realtime-UDP").start(() -> readUdp(source));
                candidate = null;
            }
        } catch (java.io.IOException | java.security.GeneralSecurityException | RuntimeException failure) {
            synchronized (this) {
                if (!closed && id.equals(grantId)) udpFailure = "UDP setup failed"
                    + (requestedUdpPort == 0 ? "" : " for local port " + requestedUdpPort)
                    + " (" + failure.getClass().getSimpleName() + ")";
            }
        } finally {
            if (candidate != null) candidate.close();
        }
    }
    private void readUdp(DatagramSocket source){
        byte[] data = new byte[1201];
        var packet = new DatagramPacket(data, data.length);
        while(!closed&&!source.isClosed()){
            try{packet.setLength(data.length);source.receive(packet);if(packet.getLength()>1200)continue;
                synchronized(this){if(source!=udp)return;byte[] bytes=Arrays.copyOf(data,packet.getLength());var address=(InetSocketAddress)packet.getSocketAddress();
                    if(peers.receive(bytes,address,clock()))continue;if(!address.equals(relayAddress))continue;
                    var decoded=cipher.decode(bytes);if(decoded.flow()==2&&decoded.sequence()<=incoming[2])continue;incoming[decoded.flow()]=Math.max(incoming[decoded.flow()],decoded.sequence());receive(JsonParser.parseString(new String(decoded.body(),StandardCharsets.UTF_8)).getAsJsonObject(),true);}
            }catch(SocketTimeoutException|PortUnreachableException unavailable){}catch(SocketException stopped){return;}catch(Exception malformed){/* Ignore unauthenticated or malformed datagrams. */}
        }
    }
    @Override public CompletionStage<?> onPing(WebSocket ws,java.nio.ByteBuffer data){ws.request(1);return ws.sendPong(data);}
    @Override public CompletionStage<?> onPong(WebSocket ws,java.nio.ByteBuffer data){ws.request(1);return null;}
    @Override public CompletionStage<?> onClose(WebSocket ws,int code,String reason){fail("WSS closed (code "+code+")");return null;}
    @Override public void onError(WebSocket ws,Throwable error){fail("WSS error ("+error.getClass().getSimpleName()+")");}
    @Override public synchronized void close(){if(closed)return;closed=true;ready=false;token=null;peers.close();pendingStates.clear();blocks=Map.of();teammates=Map.of();directSnapshot=Set.of();appearanceSnapshot=Map.of();statusSnapshot=closeReason;udpSetup.shutdownNow();if(udp!=null)udp.close();if(socket!=null)socket.abort();if(connecting!=null)connecting.cancel(true);worker.shutdownNow();http.shutdownNow();RemoteAccess.release(this);}
}
