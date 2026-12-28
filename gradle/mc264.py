# SPDX-License-Identifier: AGPL-3.0-or-later
"""Generate 26.4 client sources from the shared and 26.3 implementations."""
from pathlib import Path as P
import re


def convert_gui_methods(s):
    def signature(m):
        method, g, x, y, dt = m.groups()
        return f'{method}(GuiGraphicsExtractor {g}) {{ int {x}={g}.mouseX(), {y}={g}.mouseY(); float {dt}={g}.deltaTracker().getGameTimeDeltaPartialTick(false);'
    methods = r'(extractRenderState|extractWidgetRenderState|extractBackground|extractContents)'
    s = re.sub(
        methods+r'\(GuiGraphicsExtractor\s+(\w+),\s*int\s+(\w+),\s*int\s+(\w+),\s*float\s+(\w+)\)\s*\{', signature, s)
    s = re.sub(r'\.'+methods+r'\((\w+),\s*[^,;]+,\s*[^,;]+,\s*\w+\)', r'.\1(\2)', s)
    return s


def convert(p, s):
    n = p.stem
    if '/v262/' in p.as_posix() or n in ('SkyRenderer26_2', 'HitColorPipelines262Mixin', 'LocalFontSamplingMixin', 'RoundedGuiSamplingMixin'):
        return
    for old, new in [
        ('com.mojang.renderpearl.api.pipeline.RenderPipeline', 'com.mojang.blaze3d.pipeline.RenderPipeline'),
        ('net.minecraft.client.renderer.RenderPipelines', 'net.minecraft.client.renderer.pipeline.RenderPipelines'),
        ('com.mojang.blaze3d.vulkan', 'com.mojang.renderpearl.backend.vulkan'),
        ('net.minecraft.server.packs.DownloadQueue', 'net.minecraft.client.resources.server.DownloadQueue'),
        ('net.minecraft.commands.SharedSuggestionProvider', 'net.minecraft.commands.suggestions.SuggestionContext'),
        ('SharedSuggestionProvider', 'SuggestionContext'),
        ('AbstractTexture', 'TextureResources'),
            ('Mth.clamp(', 'Math.clamp('), ('.getTextureView()',
                                            '.textureView()'), ('isHoveredOrFocused()', '(isHovered() || isFocused())'),
            ('startsWith("26.3")', 'startsWith("26.4")')]:
        s = s.replace(old, new).replace(old.replace('.', '/'), new.replace('.', '/'))
    if n == 'GuiSprites':
        s = s.replace('RenderPipelines.class.getField("GUI_TEXTURED")',
                      'net.minecraft.client.gui.GuiPipeline.class.getField("TEXTURED")')
    if n == 'CheatingConfigScreen':
        s = s.replace('addRenderableOnly((graphics, mx, my, delta) ->', 'decorations.add(graphics ->').replace('    @Override public boolean keepsHudVisible()', '''    private final java.util.List<net.minecraft.client.gui.components.Renderable> decorations = new java.util.ArrayList<>();
    @Override public boolean keepsHudVisible()''').replace('clearWidgets();', 'clearWidgets(); decorations.clear();').replace('super.extractRenderState(g,x,y,delta);', 'decorations.forEach(d -> d.extractRenderState(g)); super.extractRenderState(g,x,y,delta);')
    if '/gui/' in p.as_posix() or 'miningAddon' in p.parts:
        s = re.sub(r'card.toggle\(\).visible = card.settings\(\).visible = ([^;]+);',
                   r'{ card.toggle().setVisible(\1); card.settings().setVisible(\1); }', s)
        s = re.sub(r'\.visible\s*=(?!=)\s*([^;]+);', r'.setVisible(\1);', s)
        s = re.sub(r'\.visible\b(?!\()', '.isVisible()', s)

    s = convert_gui_methods(s)
    if n == 'NickRenderUtils':
        s = s.replace('plain = text.getString();', 'plain = text.getString(Integer.MAX_VALUE);')
    if n == 'TextReplacements':
        s = s.replace('visit(', 'visitUnbounded(')
    s = re.sub(r'(\.(?:<\w+>)?)visit\(\(', r'\1visitUnbounded((', s)
    if n in ('UiFonts', 'NicknameEmojiGlyphs'):
        s = s.replace('Predicate<Identifier> filter', 'ResourceManager.Selector filter')
    if n == 'Skyboxify':
        s = s.replace('sky.extractRenderState(sink);', 'sky.extractRenderState(sink, level, view, skyDelta);')
    if n == 'ResourceReloadOverlayMixin':
        s = s.replace('extractRenderStateWithTooltipAndSubtitles(graphics, mouseX, mouseY, delta)',
                      'extractRenderStateWithTooltipAndSubtitles(graphics)')
    if n in ('PartyChatSound', 'TrevorHelper'):
        s = s.replace('SoundEvent.createVariableRangeEvent(id)',
                      'net.minecraft.core.Holder.direct(SoundEvent.createVariableRangeEvent(id))')
    if n == 'SkyRenderer26_3':
        s = s.replace('import com.mojang.renderpearl.api.pipeline.*;',
                      'import com.mojang.renderpearl.api.pipeline.*;\nimport com.mojang.blaze3d.pipeline.RenderPipeline;').replace(',GpuFormat.RGBA8_UNORM,', ',')
    if n in ('NametagSampling263', 'LocalFontChroma263'):
        s = s.replace('com.mojang.renderpearl.api.vertex.VertexFormat',
                      'com.mojang.blaze3d.vertex.VertexFormat').replace(', original.getSortKey()', '')
    if n == 'NametagSampling263':
        s = re.sub(r'^.*OitPipelineSet.*\n', '', s[:s.index('    public static OitPipelineSet')],
                   flags=re.M)+s[s.index('    private static final class TextPipeline'):]
    if n == 'NametagAntialiasing263Mixin':
        s = s.replace('com.mojang.renderpearl.api.pipeline.ShaderSource',
                      'com.mojang.blaze3d.pipeline.ShaderSource')
        s = s[:s.index('            var pipeline = NametagSampling263.blend')] + """            boolean smooth = name.startsWith(CSB_NAMETAG);
            var textures = new ArrayList<>(original.textures());
            for (int i = 0; i < textures.size(); i++) {
                var binding = textures.get(i);
                if (!"Sampler0".equals(binding.name())) continue;
                boolean gray = binding.textureView().texture().getFormat() == GpuFormat.R8_UNORM;
                if (smooth) textures.set(i, new PreparedRenderType.Texture(binding.name(), binding.textureView(),
                    RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR)));
                if (!smooth && !gray) return original;
                return new PreparedRenderType(original.name(), stage -> {
                    var pipeline = original.pipelineProvider().apply(stage);
                    if (gray && pipeline != null && LocalFontChroma263.CHROMA.equals(pipeline.getShaders().get(ShaderType.FRAGMENT)))
                        return LocalFontChroma263.forGrayscaleAtlas(pipeline);
                    return smooth ? NametagSampling263.sharpen(pipeline) : pipeline;
                }, original.dynamicTransforms(), textures);
            }
            return original;
        }
    }
}
"""
    if n == 'LegacyNametagOrder263Mixin':
        s = s[:s.index('            var descriptor = RenderPassDescriptor')] + """            try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "CustomSkyBlock nametag foreground", net.minecraft.client.renderer.RenderPassLayouts.COLOR_DEPTH,
                target.getColorTextureView(), java.util.Optional.empty(), target.getDepthTextureView(), java.util.OptionalDouble.empty())) {
""" + s[s.index('                RenderSystem.bindDefaultUniforms(pass);'):]
    if n == 'MixinLevelRenderer':
        s = re.sub(r'(\.createRenderPass\(\s*\(\) -> "[^"]+",)',
                   r'\1 net.minecraft.client.renderer.RenderPassLayouts.COLOR_DEPTH,', s)
    if n == 'SpoutFrameSender':
        s = s.replace('texture, slot.buffer, 0L,', 'texture, slot.buffer, 0L, 0, 0, 0, width, height);\n            RenderSystem.queueFencedTask(').replace(
            '},\n                    0, 0, 0, width, height);', '});')
    if n in ('NickRenderUtils', 'PurseDisplay'):
        s = s.replace(', null, style);', ', style);')
    if n == 'SkyRenderer26_3':
        s = s.replace('this::pipeline)))', 'this::pipeline), pass.activeSubpass()))')
    if n == 'Skyboxify':
        s = s.replace('SkyRenderer26_"+Version.SUFFIX', 'SkyRenderer26_3"')
    s = s.replace('.motionblur.v263', '.motionblur.v264')
    s = s.replace('LevelRenderContext', 'LevelSubmitContext')
    if n in ('ProfitTracker', 'PerformanceHud', 'PaperDollHud', 'MapEditorUi'):
        s = re.sub(r'\((graphics|g),\s*(ticks?|delta)\)\s*->\s*\{', r'\1 -> { var \2 = \1.deltaTracker();', s)
    slot = 'net.minecraft.client.gui.components.inventory.SlotWidget'
    if n == 'GameplayMixin':
        s = s[:s.index('        @Override\n        @Invoker("getHoveredSlot")')]+f"""        @Invoker("getHoveredSlot")
        public abstract {slot} csbHovered();
        @Override public Slot customcosmetics$slotAt(double x, double y) {{
            var widget = csbHovered();
            return widget == null ? null : widget.slot();
        }}
    }}

    @Mixin({slot}.class)
    public static class ChronoTile {{
        @Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
        private void csb$chronoHint(net.minecraft.client.gui.GuiGraphicsExtractor graphics, CallbackInfo callback) {{
            if (!(Minecraft.getInstance().gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> screen)) return;
            var widget = ({slot}) (Object) this;
            var hint = com.customcosmetics.features.gameplay.AutoExperiments.chronoHint(screen, widget.slot());
            if (hint.isEmpty()) return;
            graphics.item(hint, widget.getX(), widget.getY());
            callback.cancel();
        }}
    }}

    @Mixin(net.minecraft.client.gui.screens.inventory.AbstractContainerScreen.class)
    public static class ContainerInputHooks {{
"""+s[s.index('        @Inject(method = "mouseClicked"'):]
    if n == 'TooltipTweaksMixin':
        s = s.replace('@Mixin(AbstractContainerScreen.class)', f'@Mixin({slot}.class)').replace('"extractSlot"', '"extractWidgetRenderState"').replace('graphics, Slot slot, int mouseX, int mouseY, CallbackInfo callback) {',
                                                                                                                                                       f'graphics, CallbackInfo callback) {{\n            var widget = ({slot}) (Object) this;').replace('slot.getItem(), slot.x, slot.y', 'widget.slot().getItem(), widget.getX(), widget.getY()')
    if n == 'HypixelPackDisablerMixin':
        s = s.replace('class InventoryKeys', 'abstract class InventoryKeys').replace('@Shadow protected Slot hoveredSlot;', f'@Shadow protected abstract {slot} getHoveredSlot();').replace(
            'if (hoveredSlot != null', 'var hoveredSlot = getHoveredSlot() == null ? null : getHoveredSlot().slot();\n            if (hoveredSlot != null')
    if n == 'HudLayoutMixin':
        s = s.replace('DeltaTracker tick,', '').replace('original.call(g,tick)', 'original.call(g)').replace(
            'Lcom/mojang/blaze3d/pipeline/RenderPipeline;', 'Lnet/minecraft/client/gui/GuiPipeline;')
    if n in ('GameplayMixin', 'ResourceReloadOverlayMixin', 'ProfitTrackerInventoryMixin'):
        s = re.sub(r'graphics, int mouseX,\s*int mouseY, float delta,\s*CallbackInfo', 'graphics, CallbackInfo', s).replace('extractDeferredElements(IIF)V',
                                                                                                                            'extractDeferredElements()V').replace('draw(graphics,mouseX,mouseY)', 'draw(graphics,graphics.mouseX(),graphics.mouseY())')
    if n == 'RankDisplayMixin':
        s = s.replace('Font;IIIL', 'Font;IL').replace('int tick,int x,int y,', 'int tick,').replace(
            'graphics,font,tick,x,y,mode', 'graphics,font,tick,mode')
    if n == 'NickTweaksMixin':
        s = re.sub(r'int mouseX,\s*int mouseY,\s*float partialTick,\s*CallbackInfo', 'CallbackInfo', s)
    if n == 'UiTooltipMixin':
        s = s.replace('Identifier;Z)V', 'Identifier;I)V').replace('boolean flag', 'int flag')
    if n == 'HudLayoutMixin':
        a = s.index('        @WrapMethod(method="extractTabList")')
        b = s.index('        @WrapMethod(method="extractScoreboardSidebar")')
        s = s[:a]+s[b:-2]+'\n    @Mixin(net.minecraft.client.gui.components.PlayerTabOverlay.class)\n    public static class TabList {\n'+s[a:b].replace(
            'extractTabList', 'extractRenderState')+'    }\n}\n'
    if n == 'RankDisplayMixin':
        s = s.replace('WrapOperation(method="extractRenderState"', 'WrapOperation(method="extractContents"')
    if n == 'LongSignTextMixin':
        s = s[:s.index('        @Group')]+"""        @org.spongepowered.asm.mixin.injection.ModifyArg(method = "init", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/AbstractSignEditScreen$SignLineEditBox;setMaxWidth(I)V"))
        private int csbWidth(int value) { return ConfigManager.longSignTextEnabled ? Integer.MAX_VALUE : value; }

        @org.spongepowered.asm.mixin.injection.ModifyArg(method = "init", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screens/inventory/AbstractSignEditScreen$SignLineEditBox;setMaxLength(I)V"))
        private int csbLength(int value) { return ConfigManager.longSignTextEnabled ? CCOS_MAX_LINE_LENGTH : value; }
    }

"""+s[s.index('    @Mixin(SignText.class)'):]
    if n == 'SwordBlockingMixin':
        s = s.replace('method = "swingArm"', 'method = "swingArmWithItem"')
    if n in ('ArmorSubmissionMixin', 'ArmorAppearanceMixin', 'HitColorLayersMixin'):
        s = s.replace('SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V', 'SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)I').replace(
            'int order,CallbackInfo ci', 'int order,org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Integer> ci')
    if n == 'MixinVulkanBackend':
        s = s.replace('createDevice(Lcom/mojang/renderpearl/api/device/GpuDebugOptions;',
                      'createDevice(Ljava/lang/String;ILcom/mojang/renderpearl/api/device/GpuDebugOptions;')
    if n == 'MixinGameRenderer':
        s = s.replace('GpuBufferSlice;Lorg/joml/Vector4f;ZZ)V', 'GpuBufferSlice;Z)V')
    if n == 'MixinLevelRenderer':
        s = s.replace('ChunkSectionsToRender chunkSectionsToRender,', 'ChunkSectionsToRender chunkSectionsToRender, ChunkSectionsToRender.ImprovedFogTextures fog,').replace('RenderPass renderPass) {', 'RenderPass renderPass, boolean flag) {').replace(
            'RenderPass closedTerrainPass,', 'RenderPass closedTerrainPass, boolean flag,').replace('chunkSectionsToRender, featureFrame, transparencyPass);', 'chunkSectionsToRender, fog, featureFrame, transparencyPass, flag);')
        s = re.sub('terrainFog, Vector4f fogColor,\\s*boolean shouldRenderSky,', 'terrainFog,', s)
    if n == 'LocalFontSampling263Mixin':
        s = s.replace('private RenderPipeline customcosmetics$gradient(RenderPipeline original) {', 'private net.minecraft.client.gui.GuiPipeline customcosmetics$gradient(net.minecraft.client.gui.GuiPipeline gui) {\\n            var original = gui.pipeline();'.replace('\\n', '\n')).replace(
            'return (RenderPipeline) LocalGradientPipelines.grayscale(renderable, original);', 'return net.minecraft.client.gui.GuiPipeline.of(() -> (RenderPipeline) LocalGradientPipelines.grayscale(renderable, original));').replace('return original;\n        }\n\n        // The GUI', 'return gui;\n        }\n\n        // The GUI')
    if n == 'CosmeticsMixinPlugin':
        s = s.replace('return version.startsWith("26."+mixin.charAt(mixin.indexOf("SkyPass26_")+10));',
                      'return mixin.contains("SkyPass26_3");')
    if n == 'RenderOptimiserMixin':
        s = s.replace('"renderPlayerArm"', '"submitPlayerArm"')
    if n == 'RoundedGuiSampling263Mixin':
        s = s.replace('texture/TextureResources;getSampler()', 'texture/TextureHandle;sampler()')
    if n == 'SkyPass26_3Mixin':
        s = s.replace('renderDarkDisc(Lcom/mojang/renderpearl/api/commands/RenderPass;)V', 'renderSkyOccluder(Lcom/mojang/renderpearl/api/commands/RenderPass;Lorg/joml/Vector4f;)V').replace(
            'ccos$darkDisc(SkyRenderer sky,RenderPass pass)', 'ccos$darkDisc(SkyRenderer sky,RenderPass pass,org.joml.Vector4f color)')
        s = s.replace('GpuBufferSlice;Lorg/joml/Vector4f;ZZ)V"), index=5', 'GpuBufferSlice;Z)V"), index=4')
    if n == 'PartyRenderPipeline':
        s = s[:s.index('        var field=')]+"""        var pipeline = com.mojang.blaze3d.pipeline.RenderPipeline.builder(RenderPipelines.GLOBALS_SNIPPET)
            .withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.PROJECTION)
            .withBindGroupLayout(net.minecraft.client.renderer.BindGroupLayouts.DYNAMIC_TRANSFORMS)
            .withVertexShader("core/position_color").withFragmentShader("core/position_color")
            .withLocation("customcosmetics/pipeline/party").withCull(false)
            .withColorTargetState(new com.mojang.renderpearl.api.pipeline.ColorTargetState(com.mojang.renderpearl.api.pipeline.BlendFunction.TRANSLUCENT))
            .withVertexBinding(0, com.mojang.blaze3d.vertex.DefaultVertexFormat.POSITION_COLOR)
            .withPrimitiveTopology(com.mojang.renderpearl.api.pipeline.PrimitiveTopology.QUADS).build();
        var setup = RenderSetup.nonOitBuilder(pipeline).sortOnUpload().createRenderSetup();
"""+s[s.index('        var create='):]
    if n == 'ChamsRenderAccess':
        s = s.replace('method(encoder,"createRenderPass",5)', 'method(encoder,"createRenderPass",6)').replace(
            '"CustomSkyBlock original appearance",call', '"CustomSkyBlock original appearance",net.minecraft.client.renderer.RenderPassLayouts.COLOR_DEPTH,call')
    if n == 'CheatingConfigScreen':
        s = s.replace('protected void init() {', 'protected void init() { decorations.clear();')
    return s


def build():
    import sys
    out = P(sys.argv[1])
    if out.resolve() != P('build/generated/mc264').resolve():
        raise ValueError(out)
    for stale in out.rglob("*.java"):
        stale.unlink()
    # These classes have different resource ownership on 26.4. Keep their implementations in Java.
    modern = P('src/compat264/java')
    replacements = {p.relative_to(modern): p for p in modern.rglob('*.java')}
    for root in ('main', 'compat263', 'miningAddon', 'gametest', 'test'):
        for p in P(f'src/{root}/java').rglob('*.java'):
            relative = p.relative_to(f'src/{root}/java')
            s = p.read_text('utf8')
            if root in ('main', 'compat263') and relative in replacements:
                s = replacements.pop(relative).read_text('utf8')
            elif root == 'test':
                if p.stem in ('NicknameBlocklistTest', 'MessageUtilsTest', 'PartyConnectionNoticeTest',
                              'SyncDebugTest', 'UpdateCheckerTest'):
                    s = s.replace('visit(', 'visitUnbounded(')
                if p.stem == 'NicknameBlocklistTest':
                    s = s.replace('.getString()', '.getString(Integer.MAX_VALUE)')
            elif root == 'gametest':
                s = s.replace('.getTextureView()', '.textureView()')
                s = re.sub(r'\bKeyEvent\(\s*([^,;\n]+), 0, 0\)',
                           r'KeyEvent(\1, 0, 0, false)', s)
                if p.stem in ('LegitEditionGameTest', 'CustomSkyBlockGameTest', 'DamageSplashGameTest',
                              'PartyGameTest', 'NicknameGradientGameTest', 'AccessoriesGameTest',
                              'CheatingGuiGameTest'):
                    s = re.sub(r'\.visible\b(?!\()', '.isVisible()', s)
                if p.stem in ('NicknameGradientGameTest', 'ResourceReloadOverlayGameTest'):
                    s = convert_gui_methods(s)
                if p.stem == 'NicknameGradientGameTest':
                    s = s.replace('text.getString()', 'text.getString(Integer.MAX_VALUE)')
                if p.stem == 'ResourceReloadOverlayGameTest':
                    s = s.replace('new GuiGraphicsExtractor(client, state, 0, 0), 0, 0, 0)',
                                  'new GuiGraphicsExtractor(client, state, 0, 0))')
                s = re.sub(r'(handleFormattedText\(\w+\))\.getString\(\)', r'\1.getString(Integer.MAX_VALUE)', s)
                if p.stem == 'UiPerformanceGameTest':
                    s = s.replace('worldAtlas.getSampler()', 'worldAtlas.sampler()')
                    s = s.replace('glyph, null).pipeline()', 'glyph, null).pipeline().pipeline()')
                if p.stem == 'SharingVisualsGameTest':
                    s = s.replace('text.visit(', 'text.visitUnbounded(')
                if p.stem == 'SkinGameTest':
                    s = s.replace(', 440, client.level.getScoreboard(), null)', ')')
            else:
                s = convert(p, s)
            if s is not None:
                path = out/('main' if root == 'compat263' else root)/relative
                path.parent.mkdir(exist_ok=True, parents=True)
                path.write_text(s, encoding='utf8')
    if replacements:
        raise ValueError(f'26.4 overrides without matching client source: {list(replacements)}')


if __name__ == '__main__':
    build()
