package com.customcosmetics.mixin;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import java.util.List;
import java.util.Set;

public final class CosmeticsMixinPlugin implements IMixinConfigPlugin {
    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String target, String mixin) {
        if (mixin.contains(".ChromaShutdown263Mixin$")) {
            // These exact builds allocate global uniforms but never release them before device teardown.
            if (!installed("minecraft", "26.3")) return false;
            boolean skyHanni = installed("skyhanni", "9.9.0");
            boolean devonian = installed("devonian", "1.39.9");
            if (mixin.endsWith("$SkyHanni")) return skyHanni;
            if (mixin.endsWith("$Devonian")) return devonian;
            return skyHanni || devonian;
        }
        if (mixin.endsWith("IqAddonsSpawnerGlowMixin"))
            return FabricLoader.getInstance().getModContainer("iqaddons").isPresent()
                && FabricLoader.getInstance().getModContainer("minecraft").orElseThrow()
                    .getMetadata().getVersion().getFriendlyString().startsWith("26.3");
        if (mixin.endsWith("WindowIconStartup263Mixin") || mixin.endsWith("FirstPersonSwing263Mixin")) return FabricLoader.getInstance().getModContainer("minecraft")
            .orElseThrow().getMetadata().getVersion().getFriendlyString().startsWith("26.3");
        if (mixin.contains("LegacyNametagOrder263Mixin$") || mixin.contains("NametagAntialiasing263Mixin$"))
            return FabricLoader.getInstance().getModContainer("minecraft")
            .orElseThrow().getMetadata().getVersion().getFriendlyString().startsWith("26.3");
        if (mixin.endsWith("MouseFocus263Mixin") || mixin.endsWith("MouseFocusLegacyMixin")) {
            var version = FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().getMetadata().getVersion();
            return mixin.endsWith("MouseFocus263Mixin") == version.getFriendlyString().startsWith("26.3");
        }
        if (mixin.contains("RenderOptimiserMixin$")) {
            var loader = FabricLoader.getInstance();
            if (loader.isModLoaded("athen")) return false;
            String game = loader.getModContainer("minecraft").orElseThrow().getMetadata().getVersion().getFriendlyString();
            if (mixin.endsWith("$Arm")) return target.endsWith(game.startsWith("26.3") ? ".FirstPersonHandsAndItemsRenderer" : ".ItemInHandRenderer");
        }
        if (mixin.contains(".HitColor")) {
            var loader = FabricLoader.getInstance();
            if (loader.isModLoaded("contts-hitcolorx")) return false;
            String game = loader.getModContainer("minecraft").orElseThrow().getMetadata().getVersion().getFriendlyString();
            if (mixin.endsWith("FirstPersonLegacy")) return !game.startsWith("26.3");
            if (mixin.endsWith("FirstPersonModern") || mixin.endsWith("HitColorPipelines263Mixin"))
                return game.startsWith("26.3");
            if (mixin.endsWith("HitColorPipelines262Mixin")) return game.startsWith("26.2");
        }
        if(mixin.contains(".Sky")){
            var loader=FabricLoader.getInstance();
            if(loader.isModLoaded("skyboxify"))return false;
            String version=loader.getModContainer("minecraft").orElseThrow().getMetadata().getVersion().getFriendlyString();
            if(mixin.contains("SkyPass26_"))return version.startsWith("26."+mixin.charAt(mixin.indexOf("SkyPass26_")+10));
        }
        if(mixin.contains("BorderlessWindowMixin$")) {
            var loader=FabricLoader.getInstance();
            return !loader.isModLoaded("cwb") && mixin.endsWith("Modern") == loader.getModContainer("minecraft").orElseThrow().getMetadata().getVersion().getFriendlyString().startsWith("26.3");
        }
        if(mixin.endsWith("FastIpPingMixin"))return !FabricLoader.getInstance().isModLoaded("fastipping");
        // Gameplay and tooltips read item data even when the standalone Pack Disabler is loaded.
        if (mixin.contains(".HypixelPackDisablerMixin$") && !mixin.endsWith("$ItemData"))
            return !FabricLoader.getInstance().isModLoaded("packdisabler");
        if (mixin.contains(".DevonianReloadMixin$")) {
            var loader = FabricLoader.getInstance();
            return loader.isModLoaded("devonian");
        }
        if(mixin.contains(".InventoryBlurMixin"))return !FabricLoader.getInstance().isModLoaded("eg_inventory_blur");
        if(mixin.contains(".LongSignTextMixin$"))return !FabricLoader.getInstance().isModLoaded("unlimitedsigntext");
        if(mixin.contains("HudLayoutMixin$")&&(mixin.endsWith("Modern")||mixin.endsWith("Legacy"))) {
            var version=FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().getMetadata().getVersion().getFriendlyString();
            if(mixin.endsWith("$BlitLegacy"))return version.startsWith("26.2");
            return mixin.endsWith("Modern")==version.startsWith("26.3");
        }
        if(mixin.contains("ArmorSubmissionMixin$")){
            boolean modern=FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().getMetadata().getVersion().getFriendlyString().startsWith("26.3");
            return mixin.endsWith("Bind")||mixin.endsWith(modern?"Modern":"Legacy");
        }
        if(mixin.endsWith("UiTooltipMixin$Legacy")||mixin.endsWith("UiTooltipMixin$Modern"))return mixin.endsWith("Modern")==FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().getMetadata().getVersion().getFriendlyString().startsWith("26.3");
        if (mixin.contains("LocalFontSampling") || mixin.contains("RoundedGuiSampling")) {
            if (mixin.endsWith("$ChromaUniforms") && !FabricLoader.getInstance().isModLoaded("skyhanni")) return false;
            if (mixin.endsWith("$ChromaGlyphState") && FabricLoader.getInstance().getModContainer("skyhanni")
                    .filter(mod -> mod.getMetadata().getVersion().getFriendlyString().equals("9.9.0")).isEmpty()) return false;
            var version = FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().getMetadata().getVersion().getFriendlyString();
            return mixin.contains("263Mixin") == version.startsWith("26.3");
        }
        if (mixin.endsWith("CreaturePlayerEffectsMixin")) return FabricLoader.getInstance().getModContainer("minecraft").orElseThrow()
            .getMetadata().getVersion().getFriendlyString().startsWith("26.3");
        if(mixin.contains("MapEditorMixin$Sodium"))return FabricLoader.getInstance().isModLoaded("sodium");
        if(mixin.endsWith("ChamsMixin$Targets"))return !FabricLoader.getInstance().getModContainer("minecraft").orElseThrow().getMetadata().getVersion().getFriendlyString().startsWith("26.3");
        if(mixin.contains("ModernUiNicknameMixin$"))return FabricLoader.getInstance().isModLoaded("modernui");
        if (mixin.contains("ItemModelVisibilityMixin$") && !mixin.endsWith("State")) {
            boolean modern = FabricLoader.getInstance().getModContainer("minecraft").orElseThrow()
                .getMetadata().getVersion().getFriendlyString().startsWith("26.3");
            return mixin.endsWith("Modern") == modern;
        }
        if (mixin.contains("SwingAnimationMixin$")) {
            boolean modern = FabricLoader.getInstance().getModContainer("minecraft").orElseThrow()
                .getMetadata().getVersion().getFriendlyString().startsWith("26.3");
            return mixin.endsWith("Modern") == modern;
        }
        if (mixin.endsWith("SwordBlockingMixin$ModernEquipment")) return FabricLoader.getInstance().getModContainer("minecraft").orElseThrow()
            .getMetadata().getVersion().getFriendlyString().startsWith("26.3");
        if (mixin.contains("SwordBlockingMixin$FirstPerson")) {
            boolean modern = FabricLoader.getInstance().getModContainer("minecraft").orElseThrow()
                .getMetadata().getVersion().getFriendlyString().startsWith("26.3");
            return mixin.endsWith("FirstPersonModern") == modern;
        }
        return !mixin.contains("ModMenuNickTweaksMixin") || FabricLoader.getInstance().isModLoaded("modmenu");
    }
    private static boolean installed(String id, String version) {
        return FabricLoader.getInstance().getModContainer(id)
            .filter(mod -> version.equals(mod.getMetadata().getVersion().getFriendlyString())).isPresent();
    }

    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
