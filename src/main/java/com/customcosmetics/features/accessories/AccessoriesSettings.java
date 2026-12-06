// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.accessories;

import com.google.gson.*;
import java.util.*;

/** Independent cosmetic parts, with no gameplay or collision changes. */
public record AccessoriesSettings(Part wings, Part halo, Part ears, Map<String,Part> extra) {
    public static final Part WINGS = new Part(false,1,0xFFF0F7,0xFFA8CA,1,"feather");
    public static final Part HALO = new Part(false,1,0xFFD979,0xFFF5CD,0,"ring");
    public static final Part EARS = new Part(false,1,0xF6D7EC,0xFFA8CA,0,"cat");
    public static final AccessoriesSettings NONE = new AccessoriesSettings(WINGS,HALO,EARS);
    public AccessoriesSettings(Part wings,Part halo,Part ears){this(wings,halo,ears,Map.of());}
    public AccessoriesSettings {
        wings=normalize("wings",wings);halo=normalize("halo",halo);ears=normalize("ears",ears);
        var known = new TreeMap<String, Part>();
        for (var slot : AccessoryCatalog.slots()) {
            String key = slot.id();
            if (!key.equals("wings") && !key.equals("halo") && !key.equals("ears"))
                known.put(key, normalize(key, extra == null ? null : extra.get(key)));
        }
        extra = Collections.unmodifiableMap(known);
    }
    private static Part normalize(String key, Part part) {
        var style = AccessoryCatalog.style(key, part == null ? null : part.style());
        if (part == null) return new Part(false, 1, style.color(), style.accent(), key.equals("wings") ? 1 : 0, style.id());
        String side = key.equals("pet") ? part.side() : "right";
        return style.id().equals(part.style()) && side.equals(part.side()) ? part
            : new Part(part.enabled(), part.scale(), part.color(), part.accent(), part.speed(), style.id(), side, part.offset());
    }
    public record Part(boolean enabled,double scale,int color,int accent,double speed,String style,String side,AccessoryOffset offset) {
        public Part(boolean enabled,double scale,int color,int accent,double speed,String style,String side){this(enabled,scale,color,accent,speed,style,side,AccessoryOffset.ZERO);}
        public Part(boolean enabled,double scale,int color,int accent,double speed){this(enabled,scale,color,accent,speed,null,"right");}
        public Part(boolean enabled,double scale,int color,int accent,double speed,String style){this(enabled,scale,color,accent,speed,style,"right");}
        public Part { scale=Double.isFinite(scale)?Math.clamp(scale,.5,2):1;speed=Double.isFinite(speed)?Math.clamp(speed,0,3):1;color&=0xFFFFFF;accent&=0xFFFFFF;side="left".equals(side)?"left":"right";offset=offset==null?AccessoryOffset.ZERO:offset; }
        public Part enabled(boolean value){return new Part(value,scale,color,accent,speed,style,side,offset);}
        public Part scale(double value){return new Part(enabled,value,color,accent,speed,style,side,offset);}
        public Part color(int value){return new Part(enabled,scale,value,accent,speed,style,side,offset);}
        public Part accent(int value){return new Part(enabled,scale,color,value,speed,style,side,offset);}
        public Part speed(double value){return new Part(enabled,scale,color,accent,value,style,side,offset);}
        public Part style(String value){return new Part(enabled,scale,color,accent,speed,value,side,offset);}
        public Part side(String value){return new Part(enabled,scale,color,accent,speed,style,value,offset);}
        public Part offset(AccessoryOffset value){return new Part(enabled,scale,color,accent,speed,style,side,value);}
        JsonObject json(){var j=new JsonObject();j.addProperty("enabled",enabled);j.addProperty("scale",scale);j.addProperty("color",hex(color));j.addProperty("accent",hex(accent));j.addProperty("speed",speed);j.addProperty("style",style);var o=new JsonObject();o.addProperty("x",offset.x());o.addProperty("y",offset.y());o.addProperty("z",offset.z());j.add("offset",o);return j;}
    }
    public Part part(String key){return switch(key){case "wings"->wings;case "halo"->halo;case "ears"->ears;default->{if(!AccessoryCatalog.known(key))throw new IllegalArgumentException(key);yield extra.get(key);}};}
    public AccessoriesSettings with(String key,Part part){return switch(key){case "wings"->new AccessoriesSettings(part,halo,ears,extra);case "halo"->new AccessoriesSettings(wings,part,ears,extra);case "ears"->new AccessoriesSettings(wings,halo,part,extra);default->{if(!AccessoryCatalog.known(key))throw new IllegalArgumentException(key);var copy=new TreeMap<>(extra);copy.put(key,part);yield new AccessoriesSettings(wings,halo,ears,copy);}};}
    public AccessoriesSettings active(){
        if (this == NONE) return this;
        boolean normalized = (wings.enabled || wings.equals(NONE.wings)) && (halo.enabled || halo.equals(NONE.halo)) && (ears.enabled || ears.equals(NONE.ears));
        if (normalized) {
            for (var entry : extra.entrySet()) if (!entry.getValue().enabled && !entry.getValue().equals(NONE.extra.get(entry.getKey()))) { normalized = false; break; }
            if (normalized) return this;
        }
        var w=wings.enabled?wings:NONE.wings;var h=halo.enabled?halo:NONE.halo;var e=ears.enabled?ears:NONE.ears;
        var copy=new TreeMap<String,Part>();extra.forEach((key,part)->copy.put(key,part.enabled?part:NONE.extra.get(key)));
        return w.equals(wings)&&h.equals(halo)&&e.equals(ears)&&copy.equals(extra)?this:new AccessoriesSettings(w,h,e,copy);
    }
    public boolean any(){if(this==NONE)return false;if(wings.enabled||halo.enabled||ears.enabled)return true;for(var part:extra.values())if(part.enabled)return true;return false;}
    public static AccessoriesSettings choose(UUID self,UUID target,boolean offline,AccessoriesSettings local,AccessoriesSettings remote){
        if(target==null)return NONE;if(target.equals(self))return local==null?NONE:local.active();return offline||remote==null?NONE:remote.active();
    }
    /** Renderers already skip disabled parts; do not rebuild disabled editor drafts every frame. */
    public static AccessoriesSettings chooseForRendering(UUID self,UUID target,boolean offline,AccessoriesSettings local,AccessoriesSettings remote){
        if(target==null)return NONE;if(target.equals(self))return local==null?NONE:local;return offline||remote==null?NONE:remote;
    }
    public JsonObject json(){var active=active();var j=new JsonObject();for(var slot:AccessoryCatalog.slots()){var part=active.part(slot.id());var value=part.json();if(slot.id().equals("pet"))value.addProperty("side",part.side());j.add(slot.id(),value);}return j;}
    public static AccessoriesSettings parse(JsonElement value){
        if (value == null || !value.isJsonObject()) return NONE;
        var object = value.getAsJsonObject();
        if (object.size() == 0) return NONE;
        Part wings = NONE.wings, halo = NONE.halo, ears = NONE.ears;
        Map<String, Part> extra = null;
        for (var slot : AccessoryCatalog.slots()) {
            String key = slot.id();
            var part = parse(object.get(key), NONE.part(key));
            if (!part.enabled()) continue;
            switch (key) {
                case "wings" -> wings = part;
                case "halo" -> halo = part;
                case "ears" -> ears = part;
                default -> {
                    if (extra == null) extra = new HashMap<>(NONE.extra);
                    extra.put(key, part);
                }
            }
        }
        return extra == null && !wings.enabled() && !halo.enabled() && !ears.enabled() ? NONE
            : new AccessoriesSettings(wings, halo, ears, extra == null ? NONE.extra : extra);
    }
    private static Part parse(JsonElement value,Part fallback){
        if(value==null||!value.isJsonObject())return fallback;var j=value.getAsJsonObject();var enabled=j.get("enabled");
        if(enabled==null||!enabled.isJsonPrimitive()||!enabled.getAsJsonPrimitive().isBoolean()||!enabled.getAsBoolean())return fallback;
        String style=null;try{var raw=j.getAsJsonPrimitive("style");if(raw!=null&&raw.isString())style=raw.getAsString();}catch(RuntimeException ignored){}
        String side="right";try{if(j.getAsJsonPrimitive("side").isString())side=j.get("side").getAsString();}catch(RuntimeException ignored){}
        var offset=j.has("offset")&&j.get("offset").isJsonObject()?j.getAsJsonObject("offset"):new JsonObject();
        return new Part(true,number(j,"scale",1),color(j,"color",fallback.color),color(j,"accent",fallback.accent),number(j,"speed",fallback.speed),style,side,new AccessoryOffset(number(offset,"x",0),number(offset,"y",0),number(offset,"z",0)));
    }
    private static double number(JsonObject j,String key,double fallback){try{var v=j.getAsJsonPrimitive(key);return v.isNumber()&&Double.isFinite(v.getAsDouble())?v.getAsDouble():fallback;}catch(RuntimeException invalid){return fallback;}}
    private static int color(JsonObject j,String key,int fallback){try{var v=j.getAsJsonPrimitive(key);return v.isString()&&v.getAsString().matches("#[0-9a-fA-F]{6}")?Integer.parseInt(v.getAsString().substring(1),16):fallback;}catch(RuntimeException invalid){return fallback;}}
    public static String hex(int value){return String.format(java.util.Locale.ROOT,"#%06X",value&0xFFFFFF);}
}
