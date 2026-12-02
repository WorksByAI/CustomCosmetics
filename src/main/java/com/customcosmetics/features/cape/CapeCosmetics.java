// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.cape;

import com.customcosmetics.config.*;
import com.customcosmetics.sync.RemoteAccess;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;
import java.util.*;
import java.nio.file.*;
import java.io.*;

public final class CapeCosmetics {
    private static LocalCapeStore local;
    private static final LinkedHashMap<String,Identifier> textures=new LinkedHashMap<>(16,.75f,true);
    private static volatile Map<UUID,String> approved=Map.of();
    private static java.util.Set<UUID> managed=java.util.Set.of();
    private static int previewDepth;
    private static long textureRetry;
    private static final com.customcosmetics.features.skins.PlayerSkinCache skinCache=new com.customcosmetics.features.skins.PlayerSkinCache();
    private CapeCosmetics(){}
    public static void init(){textureRetry=0;try{local=new LocalCapeStore(CosmeticsConfigDir.getCosmeticsConfigDir());}catch(Exception e){notice("Could not load local cape: "+e.getMessage());}}
    public static void tick(){if(!com.customcosmetics.config.FeatureModules.enabled(com.customcosmetics.config.FeatureModules.Feature.CAPE))return;if(local!=null&&local.hash()!=null&&!loaded(local.hash())&&System.currentTimeMillis()>=textureRetry){textureRetry=System.currentTimeMillis()+5000;try{texture(local.copy());}catch(IOException ignored){}}}
    public static byte[] localPng(){return local==null?null:local.copy();}
    public static boolean hasLocal(){return local!=null&&local.hash()!=null;}
    public static synchronized Identifier preview(){
        var client=Minecraft.getInstance();UUID self=client.player==null?client.getUser().getProfileId():client.player.getUUID();
        return textures.get(CapeVisibility.previewHash(self,RemoteAccess.online(),hasLocal()?local.hash():null,approved));
    }
    public static void saveLocal(byte[] png)throws IOException{local.save(png);texture(local.copy());}
    public static void clearLocal()throws IOException{local.clear();}
    public static void approved(Map<UUID,String> state){approved(state,java.util.Set.of());}
    public static void approved(Map<UUID,String> state,java.util.Set<UUID> managedIds){approved=Map.copyOf(state);managed=java.util.Set.copyOf(managedIds);}
    public static void clearRemote(){approved=Map.of();managed=java.util.Set.of();}
    public static synchronized boolean loaded(String hash){return textures.containsKey(hash);}
    public static synchronized Identifier texture(byte[] png)throws IOException{
        String hash=CapeImages.hash(png);Identifier existing=textures.get(hash);if(existing!=null)return existing;
        var id=Identifier.fromNamespaceAndPath("customcosmetics","cape/"+hash);
        var pixels=NativeImage.read(png);var texture=new DynamicTexture(()->"CustomSkyBlock cape",pixels);
        Minecraft.getInstance().getTextureManager().register(id,texture);textures.put(hash,id);
        while(textures.size()>64){var iterator=textures.entrySet().iterator();var first=iterator.next();iterator.remove();Minecraft.getInstance().getTextureManager().release(first.getValue());}
        return id;
    }
    public static synchronized PlayerSkin skin(UUID uuid,PlayerSkin original){
        if(!(ConfigManager.capeEnabled && com.customcosmetics.config.FeatureModules.enabled(com.customcosmetics.config.FeatureModules.Feature.CAPE)))return original;
        var client=Minecraft.getInstance();UUID self=client.player==null?null:client.player.getUUID();
        if(!Objects.equals(uuid,self)&&com.customcosmetics.sync.PlayerBlocks.blocked(com.customcosmetics.sync.PlayerBlocks.Kind.CAPE,uuid,com.customcosmetics.sync.PresenceSync.cachedPlayerName(uuid)))return original;
        String hash=CapeVisibility.hash(uuid,self,RemoteAccess.online(),true,previewDepth>0 || ConfigManager.showLocalCape && (!RemoteAccess.online() || !managed.contains(uuid)),
            local==null?null:local.hash(),approved);
        Identifier id=hash==null?null:textures.get(hash);
        if(id==null)return original;
        return skinCache.cape(uuid,original,id);
    }
    public static void beginPreview(){previewDepth++;}public static void endPreview(){previewDepth=Math.max(0,previewDepth-1);}
    public static void notice(String text){var client=Minecraft.getInstance();client.execute(()->{if(client.player!=null)com.customcosmetics.compatibility.ClientUiAccess.chat(client).addClientSystemMessage(com.customcosmetics.utils.MessageUtils.createMessageWithPrefix(net.minecraft.network.chat.Component.literal(text)));});}
    public static void reviewNotice(int count,String base){
        var client=Minecraft.getInstance();client.execute(()->{
            if(!RemoteAccess.online()||client.player==null)return;
            var link=net.minecraft.network.chat.Component.literal("[Review]").withStyle(style->style.withUnderlined(true).withClickEvent(new net.minecraft.network.chat.ClickEvent.OpenUrl(java.net.URI.create(base+"/admin"))));
            com.customcosmetics.compatibility.ClientUiAccess.chat(client).addClientSystemMessage(com.customcosmetics.utils.MessageUtils.createMessageWithPrefix(net.minecraft.network.chat.Component.literal(count+" cape submission(s) await review. ").append(link)));
        });
    }
    public static synchronized void close(){for(var id:textures.values())Minecraft.getInstance().getTextureManager().release(id);textures.clear();approved=Map.of();skinCache.clear();}
}
