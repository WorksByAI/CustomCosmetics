// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.accessories;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.customcosmetics.features.accessories.AccessoryGeometry.*;
class AccessoryPlacementTest {
    @Test void rotatedBoundsExactlyMatchTheOriginalCornerTransforms(){
        var random=new java.util.Random(1824);
        for(int sample=0;sample<500;sample++){
            float x=random.nextFloat()*6-3,y=random.nextFloat()*6-3,z=random.nextFloat()*6-3;
            var b=new Bounds(-random.nextFloat()*20,-random.nextFloat()*20,-random.nextFloat()*20,random.nextFloat()*20,random.nextFloat()*20,random.nextFloat()*20);
            float minX=Float.MAX_VALUE,minY=minX,minZ=minX,maxX=-minX,maxY=-minX,maxZ=-minX;
            for(float px:new float[]{b.minX(),b.maxX()})for(float py:new float[]{b.minY(),b.maxY()})for(float pz:new float[]{b.minZ(),b.maxZ()}){
                var p=new Point(px,py,pz).rotate(x,y,z);minX=Math.min(minX,p.x());minY=Math.min(minY,p.y());minZ=Math.min(minZ,p.z());maxX=Math.max(maxX,p.x());maxY=Math.max(maxY,p.y());maxZ=Math.max(maxZ,p.z());
            }
            assertEquals(new Bounds(minX,minY,minZ,maxX,maxY,maxZ),AccessoryPlacement.rotated(b,x,y,z));
        }
    }
    @Test void dragonLiftIsMirroredAndStopsAtZeroSpeed(){
        var b=new Bounds(0,-14,-1,24,4,3);
        for(int phase=0;phase<120;phase++){
            var left=AccessoryPlacement.wing(b,1,.6,phase,1,-1);
            var right=AccessoryPlacement.wing(b,1,.6,phase,1,1);
            assertEquals(-left.lift(),right.lift(),1e-9);
            assertEquals(0,AccessoryPlacement.wing(b,1,.6,phase,0,1).lift(),1e-9);
        }
        assertTrue(AccessoryPlacement.wing(b,1,.6,20,1,1).lift()>.13);
    }
    @Test void wingsSweepBehindThePlayerAtEveryFlapPhaseAndSize(){
        var b=new Bounds(-1,-16,-2,23,14,6);
        for(double size:new double[]{.5,1,2})for(int side:new int[]{-1,1})for(int phase=0;phase<300;phase++){
            var m=AccessoryPlacement.wing(b,size,.6,phase,3,side);
            assertTrue(m.yaw()*side<0,"Wrong yaw folds mirrored wings through the chest");
            for(float x:new float[]{b.minX(),b.maxX()})for(float z:new float[]{b.minZ(),b.maxZ()}){
                double rear=-Math.sin(m.yaw())*side*x*size/16+Math.cos(m.yaw())*z*size/16+m.z();
                assertTrue(rear>=.6+AccessoryPlacement.GAP-1e-6);
            }
        }
    }
    @Test void backItemsAndWingsStackOutsideTheCoat(){
        var coat=new Bounds(-4,0,-3,4,13,3);var pack=new Bounds(-4,0,2,4,10,7);
        var settings=AccessoriesSettings.NONE.with("outfit",AccessoriesSettings.NONE.part("outfit").enabled(true)).with("back",AccessoriesSettings.NONE.part("back").enabled(true).scale(2));
        double coatRear=AccessoryPlacement.rear(settings,.15,s->s.kind().equals("outfit")?coat:pack);
        double packOffset=AccessoryPlacement.backOffset(pack,2,coatRear);
        assertEquals(coatRear+AccessoryPlacement.GAP,packOffset+pack.minZ()*2/16,1e-6);
        assertEquals(packOffset+pack.maxZ()*2/16,AccessoryPlacement.wingRear(settings,.15,s->s.kind().equals("outfit")?coat:pack),1e-6);
    }
    @Test void aLargeTailDoesNotMoveTheWingHingesOffTheShoulderBlades() {
        var b = new Bounds(-1, -16, -2, 23, 14, 6);
        for (double size : new double[]{.5, 1, 2}) for (int side : new int[]{-1, 1}) {
            var m = AccessoryPlacement.wing(b, size, .6, 1.25, 2, side);
            assertEquals(.127 * side, m.x(), 1e-7);
            assertTrue(Math.abs(m.x()) < 4.0 / 16);
            assertEquals(10.0 / 16, AccessoryPlacement.pivot(10, size) + size * 10 / 16, 1e-7);
        }
    }
    @Test void sleevesFitTheAsymmetricWideAndSlimArmCentersWithoutGrowingInLength(){
        for(float[] arm:new float[][]{{-3,1},{-1,3},{-2,1},{-1,2}})for(double size:new double[]{.5,1,2}){
            var b=new Bounds(arm[0],-2,-2,arm[1],10,2);
            var fit=AccessoryPlacement.garment(b,size,0,4.8,12.8,4.8,4,true);
            assertEquals((arm[0]+arm[1])/32,fit.centerX(),1e-6);
            assertTrue(fit.x()*4.8>b.maxX()-b.minX()+.5);
            assertEquals(1,fit.y(),1e-6);
        }
    }
    @Test void headLayersPreserveSelectionsWhileFullMasksCoverHairAndGlasses(){
        var settings=AccessoriesSettings.NONE.with("head",AccessoriesSettings.NONE.part("head").enabled(true)).with("hair",AccessoriesSettings.NONE.part("hair").enabled(true));
        assertTrue(AccessoryPlacement.covered("hair",settings));assertTrue(AccessoryPlacement.covered("face",settings));assertFalse(AccessoryPlacement.covered("hat",settings));assertTrue(settings.part("hair").enabled());
    }
    @Test void earsStayOnTheBrimEvenWithOversizedHats() {
        var hat = new Bounds(-7, -11, -7, 7, 1, 7);
        var ear = new Bounds(-3, -7, -2, 3, 1, 2);
        for (double size : new double[]{.5, 1, 2}) {
            var settings = AccessoriesSettings.NONE.with("hat", AccessoriesSettings.NONE.part("hat")
                .style("witch").enabled(true).scale(size)).with("ears", AccessoriesSettings.EARS.enabled(true).scale(size));
            double x = AccessoryHeadLayout.earX(settings, s -> s.kind().equals("hat") ? hat : ear);
            assertTrue(x < hat.maxX() * size / 16);
            double base = AccessoryHeadLayout.earHeight(settings, false, s -> s.kind().equals("hat") ? hat : ear);
            double brim = AccessoryHeadLayout.hatHeight(settings, false, s -> hat);
            assertEquals(.46 * size / 16, base - brim - .85 * size / 16, .001);
        }
    }
}
