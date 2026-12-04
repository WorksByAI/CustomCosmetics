package com.customcosmetics.mixin;

import com.customcosmetics.features.motionblur.IntegratedClientPorts;
import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Register the upstream hooks for the running Minecraft version only. */
public final class IntegratedClientMixinPlugin implements IMixinConfigPlugin {
    private boolean active;

    @Override public void onLoad(String mixinPackage) {
        var loader = FabricLoader.getInstance();
        var game = loader.getModContainer("minecraft").orElseThrow().getMetadata().getVersion().getFriendlyString();
        String version = mixinPackage.substring(mixinPackage.lastIndexOf(".v") + 2, mixinPackage.lastIndexOf(".mixin"));
        active = game.startsWith("26." + version.charAt(2)) && !loader.isModLoaded("naturalmotionblur")
            && !loader.isModLoaded("vulkanmod") && !IntegratedClientPorts.baityProvidesMotionBlur();
    }

    @Override public boolean shouldApplyMixin(String target, String mixin) { return active; }

    @Override public String getRefMapperConfig() { return null; }
    @Override public List<String> getMixins() { return null; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public void preApply(String name, ClassNode target, String mixin, IMixinInfo info) {}
    @Override public void postApply(String name, ClassNode target, String mixin, IMixinInfo info) {}
}
