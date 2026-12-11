// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.features.party;

import com.customcosmetics.compatibility.PartyRenderPipeline;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import java.util.List;

/** Camera-facing ribbon with perspective-correct width, using the existing through-wall pipeline. */
public final class PartyTracer {
    private PartyTracer(){}
    public static boolean enabled(boolean party){return party?com.customcosmetics.config.ConfigManager.partyTracersEnabled:com.customcosmetics.config.ConfigManager.locationTracersEnabled;}
    public static int color(boolean party){return 0xFF000000|(party?com.customcosmetics.config.ConfigManager.partyTracerColor:com.customcosmetics.config.ConfigManager.locationTracerColor)&0xFFFFFF;}
    public static void submit(SubmitNodeCollector queue, CameraRenderState camera, Vec3 target, double range, int color) {
        var forward = new Vector3f(0, 0, -1).rotate(camera.orientation);
        var right = new Vector3f(1, 0, 0).rotate(camera.orientation);
        var line = ribbon(new Vec3(forward.x, forward.y, forward.z), new Vec3(right.x, right.y, right.z), target, range);
        if (line.isEmpty()) return;
        queue.submitCustomGeometry(new PoseStack(), PartyRenderPipeline.type(), (matrix, vertices) -> {
            for (var point : line)
                vertices.addVertex(matrix.pose(), (float)point.x, (float)point.y, (float)point.z).setColor(color);
        });
    }
    public static List<Vec3> ribbon(Vec3 forward,Vec3 right,Vec3 target,double range){
        return ribbon(forward,right,target,range,1);
    }
    public static List<Vec3> ribbon(Vec3 forward,Vec3 right,Vec3 target,double range,double width){
        double length=target.length();
        if(!Double.isFinite(length)||length<.01)return List.of();
        Vec3 start=forward.scale(.5),end=target.scale(Math.min(1,range/length));
        Vec3 side=end.subtract(start).cross(end.add(start));
        if(side.lengthSqr()<1e-12)side=right;
        side=side.normalize();
        Vec3 near=side.scale(.00065*width),far=side.scale(.0013*end.length()*width);
        return List.of(start.add(near),start.subtract(near),end.subtract(far),end.add(far));
    }
}
