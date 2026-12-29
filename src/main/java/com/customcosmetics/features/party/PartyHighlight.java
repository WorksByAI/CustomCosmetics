// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.party;
import com.customcosmetics.compatibility.PartyRenderPipeline;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.avatar.AvatarBillboards;
import com.customcosmetics.sync.PartyClient;
import com.customcosmetics.sync.PartySync;
import com.customcosmetics.sync.RemoteAccess;
import com.customcosmetics.utils.NickRenderUtils;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.*;
import java.util.*;

public final class PartyHighlight{
    private static final double STANDING_PLAYER_HEIGHT = 1.8;
    public record Target(UUID uuid,String name,AABB box,boolean loaded,boolean party){
        public Target(UUID uuid,String name,AABB box,boolean loaded){this(uuid,name,box,loaded,true);}
    }
    private static final Map<UUID,PartyPositionTrack> TRACKS=new HashMap<>();private static Object level;
    private record SimpleLabel(String name,long meters,Component text) {}
    private static final LinkedHashMap<UUID,SimpleLabel> LABELS=new LinkedHashMap<>(16,.75f,true);
    private PartyHighlight(){}
    public static void init(){LevelRenderEvents.COLLECT_SUBMITS.register(PartyHighlight::render);}
    public static List<Target> targets(Minecraft client){
        if(!com.customcosmetics.config.FeatureModules.enabled(com.customcosmetics.config.FeatureModules.Feature.SHARING)){if(level!=null){level=null;TRACKS.clear();LABELS.clear();}return List.of();}
        if(level!=client.level){level=client.level;TRACKS.clear();LABELS.clear();}
        boolean partyPositions=PartyFeatures.sharingPositions(),shared=PositionSharing.receiving(client);
        // Chams use loaded entity rendering directly; they need no marker candidates.
        boolean partyMarkers=ConfigManager.partyEspEnabled||ConfigManager.partyTracersEnabled;
        if(!partyMarkers&&!(shared&&(ConfigManager.locationEspEnabled||ConfigManager.locationTracersEnabled))){TRACKS.clear();return List.of();}
        if((!partyPositions&&!shared)||!RemoteAccess.online()||client.level==null||client.player==null){TRACKS.clear();return List.of();}
        var roster=PartyFeatures.roster();
        boolean nearby=partyPositions&&partyMarkers&&!roster.empty();
        var remote=shared||ConfigManager.partyFarMarkers||ConfigManager.partyTracersEnabled?PartySync.teammates():Map.<UUID,PartyClient.Teammate>of();
        if(!nearby&&remote.isEmpty()){TRACKS.clear();return List.of();}
        var targets=new LinkedHashMap<UUID,Target>();
        float partial=client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        var origin=client.player.getPosition(partial);var active=new HashSet<UUID>();
        long now=System.currentTimeMillis(),renderTime=System.nanoTime()/1_000_000;
        if(nearby)for(var player:client.level.players())if(player!=client.player&&roster.contains(player.getUUID(),player.getGameProfile().name())){
            var pos=player.getPosition(partial);targets.put(player.getUUID(),new Target(player.getUUID(),player.getGameProfile().name(),player.getBoundingBox().move(pos.subtract(player.position())),true));
        }
        for(var entry:remote.values()){
            var source=SharingVisuals.source(partyPositions&&roster.contains(entry.uuid(),entry.name()),shared);
            boolean party=source==SharingVisuals.Source.PARTY;
            if(entry.expiresAt()<=now||entry.uuid().equals(client.player.getUUID())||source==SharingVisuals.Source.NONE||targets.containsKey(entry.uuid()))continue;
            if(!SharingVisuals.esp(party)&&!PartyTracer.enabled(party))continue;
            var loaded=client.level.getPlayerByUUID(entry.uuid());
            if(loaded!=null){var pos=loaded.getPosition(partial);targets.put(entry.uuid(),new Target(entry.uuid(),entry.name(),loaded.getBoundingBox().move(pos.subtract(loaded.position())),true,party));continue;}
            if(!SharingVisuals.farMarkers(party)&&!PartyTracer.enabled(party))continue;
            var raw=entry.position();
            if(!PartyDisplayRange.visible(SharingVisuals.maxDistance(party),origin.distanceToSqr(raw.x(),raw.y(),raw.z())))continue;
            active.add(entry.uuid());var p=TRACKS.computeIfAbsent(entry.uuid(),ignored->new PartyPositionTrack()).render(entry,renderTime);
            targets.put(entry.uuid(),new Target(entry.uuid(),entry.name(),new AABB(p.x()-p.width()/2,p.y(),p.z()-p.width()/2,p.x()+p.width()/2,p.y()+p.height(),p.z()+p.width()/2),false,party));
        }
        TRACKS.keySet().retainAll(active);
        targets.values().removeIf(target->{if(!target.loaded())return false;var box=target.box();double x=(box.minX+box.maxX)/2,y=box.minY,z=(box.minZ+box.maxZ)/2;
            return !PartyDisplayRange.visible(SharingVisuals.maxDistance(target.party()),origin.distanceToSqr(x,y,z));});
        return List.copyOf(targets.values());
    }
    private static void render(LevelRenderContext context){
        var client = Minecraft.getInstance();
        var camera = context.levelState().cameraRenderState;
        var queue = context.submitNodeCollector();
        try {
            var targets = targets(client);
            if (targets.isEmpty()) return;
            var origin = client.player.getPosition(client.getDeltaTracker().getGameTimeDeltaPartialTick(false));
            for (var target : targets) submit(target, camera, queue, client.font, origin);
        } finally {
            AvatarBillboards.finish(camera, queue);
        }
    }
    public static void submit(Target target,CameraRenderState camera,SubmitNodeCollector queue,Font font){
        var client=Minecraft.getInstance();
        var origin=client.player==null?camera.pos:client.player.getPosition(client.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        submit(target,camera,queue,font,origin);
    }
    private static void submit(Target target,CameraRenderState camera,SubmitNodeCollector queue,Font font,Vec3 origin){
        var box=target.box().move(-camera.pos.x,-camera.pos.y,-camera.pos.z);double distance=target.box().getCenter().distanceTo(camera.pos);
        if(PartyTracer.enabled(target.party())){
            PartyTracer.submit(queue,camera,box.getCenter(),Math.max(8,Math.min(128,camera.depthFar*.5)),PartyTracer.color(target.party()));
        }
        if(!SharingVisuals.esp(target.party()))return;
        int color=SharingVisuals.color(target.party())&0xFFFFFF;String mode=SharingVisuals.style(target.party());
        if(target.loaded()&&!mode.equals("none")){
            var pose=new PoseStack();int fill=(Math.clamp((int)Math.round(SharingVisuals.opacity(target.party())*255),1,220)<<24)|color;
            double thickness=Math.min(.12,.008*SharingVisuals.lineWidth(target.party())*Math.max(1,distance/24));
            queue.submitCustomGeometry(pose,PartyRenderPipeline.type(),(matrix,vertices)->{
                if(!mode.equals("outline"))PartyGeometry.box(vertices,matrix.pose(),box.minX,box.minY,box.minZ,box.maxX,box.maxY,box.maxZ,fill);
                if(!mode.equals("fill"))PartyGeometry.outline(vertices,matrix.pose(),box.minX,box.minY,box.minZ,box.maxX,box.maxY,box.maxZ,thickness,0xFF000000|color);
            });
        }
        double nameDistanceSquared=origin.distanceToSqr((target.box().minX+target.box().maxX)/2,target.box().minY,(target.box().minZ+target.box().maxZ)/2);
        if(PartyDisplayRange.nametagVisible(SharingVisuals.hideNamesWithin(target.party()),nameDistanceSquared)&&
            (!target.loaded()&&SharingVisuals.farMarkers(target.party())||target.loaded()&&SharingVisuals.names(target.party()))){
            // Anchor shared labels above standing height even when a crouch snapshot shrinks the box.
            var bounds = target.box();
            double labelY = bounds.minY + Math.max(bounds.getYsize(), STANDING_PLAYER_HEIGHT) + .3;
            Vec3 rel = new Vec3((bounds.minX + bounds.maxX) / 2, labelY, (bounds.minZ + bounds.maxZ) / 2).subtract(camera.pos);
            double range=Math.max(8,Math.min(128,camera.depthFar*.5));double length=rel.length();if(length>range)rel=rel.scale(range/length);
            var pose=new PoseStack();pose.translate(rel.x,rel.y,rel.z);pose.mulPose(new org.joml.Matrix4f().rotation(camera.orientation));
            float scale=PartyNametagScale.scale(SharingVisuals.nametagMode(target.party()),SharingVisuals.nametagSize(target.party()),length,Math.min(length,range));pose.scale(scale,-scale,scale);
            boolean vanilla="vanilla".equals(SharingVisuals.nametagStyle(target.party()));
            var label=vanilla?SharingNametag.label(Minecraft.getInstance(),target.uuid(),target.name()):simpleLabel(target,Math.round(distance));
            float textLeft = -font.width(label) / 2f;
            AvatarBillboards.shared(target.uuid(), target.party(), pose, queue, textLeft);
            boolean shadow = SharingVisuals.nametagShadow(target.party());
            var glyphs = label.getVisualOrderText();
            queue.submitText(pose, textLeft, 0, shadow ? glyphs : NickRenderUtils.withoutShadow(glyphs),
                shadow, Font.DisplayMode.SEE_THROUGH, 0xF000F0, vanilla ? 0xFFFFFFFF : 0xFF000000 | color,
                SharingVisuals.nametagBackground(target.party()), 0);
        }
    }
    private static Component simpleLabel(Target target,long meters){
        var cached=LABELS.get(target.uuid());
        if(cached!=null&&cached.meters()==meters&&cached.name().equals(target.name()))return cached.text();
        var text=Component.literal(target.name()+" · "+meters+"m");
        LABELS.put(target.uuid(),new SimpleLabel(target.name(),meters,text));
        if(LABELS.size()>512)LABELS.remove(LABELS.keySet().iterator().next());
        return text;
    }
}
