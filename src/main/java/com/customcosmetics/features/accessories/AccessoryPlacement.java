// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.accessories;
import java.util.function.Function;
import static com.customcosmetics.features.accessories.AccessoryGeometry.*;

/** Cosmetic-space clearances in blocks. Never changes a player position or hitbox. */
public final class AccessoryPlacement {
    public static final double GAP = 1.0 / 128; // One eighth of a model pixel between surfaces.
    private AccessoryPlacement(){}
    public record Wing(double x,double z,double yaw,double lift){}
    public static boolean fitted(String slot){return switch(slot){case "head","hair","outfit","arms","feet","pants"->true;default->false;};}
    public static double size(String slot,AccessoriesSettings.Part part){return fitted(slot)?Math.max(1,part.scale()):part.scale();}
    public static boolean covered(String slot,AccessoriesSettings settings){return settings.part("head").enabled()&&(slot.equals("hair")||slot.equals("face"));}
    public record Fit(double x,double y,double z,double centerX,double centerY,double centerZ,double originY){}
    public static Fit garment(Bounds b,double size,double armor,double width,double height,double depth,double originY,boolean slim){
        double padding=.8+Math.max(0,size-1)*.6+armor*2;
        return new Fit(slim?(b.maxX()-b.minX()+padding)/width:Math.max(1,(b.maxX()-b.minX()+padding)/width),
            Math.max(1,(b.maxY()-b.minY()+.8)/height),Math.max(1,(b.maxZ()-b.minZ()+padding)/depth),
            (b.minX()+b.maxX())/32,(b.minY()+b.maxY())/32,(b.minZ()+b.maxZ())/32,originY/16);
    }
    public static Wing wing(Bounds b, double size, double rear, double phase, double speed, int side) {
        double flap = Math.sin(phase * speed);
        double angle = .39 + .205 * flap;
        double closest = (Math.sin(angle) * b.minX() + Math.cos(angle) * b.minZ()) * size / 16;
        return new Wing(side * .127, rear + GAP - closest, -side * angle, side * flap * .17);
    }

    public static double backOffset(Bounds b, double size, double rear) {
        return rear + GAP - b.minZ() * size / 16;
    }

    /** Scale around the item's attachment point rather than the actor's neck. */
    static double pivot(double y, double size) {
        return y * (1 - size) / 16;
    }

    static double outfitScale(AccessoriesSettings settings, double skinRear) {
        return Math.max(1, (skinRear * 32 + Math.max(0, settings.part("outfit").scale() - 1) * .6) / 5.2);
    }

    public static double rear(AccessoriesSettings settings, double skinRear, Function<AccessoryCatalog.Style, Bounds> geometry) {
        var outfit = settings.part("outfit");
        if (!outfit.enabled()) return skinRear;
        double z = geometry.apply(AccessoryCatalog.style("outfit", outfit.style())).maxZ();
        return Math.max(skinRear, z * outfitScale(settings, skinRear) / 16);
    }

    public static double wingRear(AccessoriesSettings settings, double skinRear, Function<AccessoryCatalog.Style, Bounds> geometry) {
        double rear = rear(settings, skinRear, geometry);
        var back = settings.part("back");
        if (!back.enabled()) return rear;
        var b = geometry.apply(AccessoryCatalog.style("back", back.style()));
        return backOffset(b, back.scale(), rear) + b.maxZ() * back.scale() / 16;
    }
    public static Bounds rotated(Bounds b,float x,float y,float z){
        float cx=(float)Math.cos(x),sx=(float)Math.sin(x),cy=(float)Math.cos(y),sy=(float)Math.sin(y),cz=(float)Math.cos(z),sz=(float)Math.sin(z);
        float minX=Float.MAX_VALUE,minY=minX,minZ=minX,maxX=-minX,maxY=-minX,maxZ=-minX;
        // Keep Point.rotate's operation order and float rounding, without per-corner arrays or records.
        for(int corner=0;corner<8;corner++){
            float px=(corner&4)==0?b.minX():b.maxX(),py=(corner&2)==0?b.minY():b.maxY(),pz=(corner&1)==0?b.minZ():b.maxZ();
            float a=py*cx-pz*sx,d=py*sx+pz*cx,c=px*cy+d*sy,rz=-px*sy+d*cy;
            float rx=c*cz-a*sz,ry=c*sz+a*cz;
            minX=Math.min(minX,rx);minY=Math.min(minY,ry);minZ=Math.min(minZ,rz);
            maxX=Math.max(maxX,rx);maxY=Math.max(maxY,ry);maxZ=Math.max(maxZ,rz);
        }
        return new Bounds(minX,minY,minZ,maxX,maxY,maxZ);
    }
}
