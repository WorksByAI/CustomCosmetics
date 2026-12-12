/*
 * Contains code adapted from Baity: https://github.com/raueyhs/Baity
 * Copyright (C) 2025 raueyhs
 * Modifications Copyright (C) 2026 CustomCosmetics contributors
 * SPDX-License-Identifier: AGPL-3.0-or-later
 * Modified for CustomCosmetics; notices updated 2026-10-11. See LICENSE and NOTICE.
 */
package com.customcosmetics.mixin;

import com.customcosmetics.utils.NickRenderUtils;
import com.customcosmetics.features.text.TextReplacements;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Font;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.StringDecomposer;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

public class NickTweaksMixin {
    @Mixin(Minecraft.class)
    public static class Frame {
        @Inject(method="renderFrame",at=@At("HEAD"))
        private void customcosmetics$frame(CallbackInfo ci){NickRenderUtils.beginFrame();TextReplacements.beginFrame();if(com.customcosmetics.config.FeatureModules.enabled(com.customcosmetics.config.FeatureModules.Feature.NICK))com.customcosmetics.features.nickname.AnimationClock.frame((Minecraft)(Object)this);}
    }

    @Environment(EnvType.CLIENT)
    @Mixin(Font.class)
    public static class FontMixin {

        @ModifyVariable(
            method = "prepareText(Ljava/lang/String;FFIZI)Lnet/minecraft/client/gui/Font$PreparedText;",
            at = @At("HEAD"),
            argsOnly = true
        )
        private String customcosmetics$chromaPrepareString(String text) {
            return NickRenderUtils.requiresStyledNickname() || TextReplacements.usesStyledAlias(text) ? text : NickRenderUtils.handleString(TextReplacements.apply(text));
        }

        @Inject(method="prepareText(Ljava/lang/String;FFIZI)Lnet/minecraft/client/gui/Font$PreparedText;",at=@At("HEAD"),cancellable=true)
        private void customcosmetics$prepareStyledString(String text,float x,float y,int color,boolean shadow,int background,CallbackInfoReturnable<Font.PreparedText> result) {
            Font font=(Font)(Object)this;
            if (TextReplacements.usesStyledAlias(text)) {
                var sequence = TextReplacements.visualOrder(Language.getInstance(), FormattedText.of(text));
                result.setReturnValue(font.prepareText(sequence, x, y, color, shadow, false, background));
                return;
            }
            if (!NickRenderUtils.requiresStyledNickname()) return;
            String replacement=TextReplacements.apply(text);
            String shaped=font.isBidirectional()?font.bidirectionalShaping(replacement):replacement;
            FormattedCharSequence sequence=sink -> StringDecomposer.iterateFormatted(shaped,Style.EMPTY,sink);
            if (replacement != text) sequence = TextReplacements.resolved(sequence);
            result.setReturnValue(font.prepareText(sequence,x,y,color,shadow,false,background));
        }

        @ModifyVariable(
            method = "prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;",
            at = @At("HEAD"),
            argsOnly = true
        )
        private FormattedCharSequence customcosmetics$chromaPrepareSequence(FormattedCharSequence text) {
            return NickRenderUtils.measureGradient(NickRenderUtils.handleCharSequence(TextReplacements.apply(text)),(Font)(Object)this);
        }

        @ModifyVariable(method = "width(Ljava/lang/String;)I", at = @At("HEAD"), argsOnly = true)
        private String customcosmetics$chromaWidthString(String text) {
            return NickRenderUtils.requiresStyledNickname() || TextReplacements.usesStyledAlias(text) || com.customcosmetics.compatibility.ModernUiNicknameText.active((Font)(Object)this)
                ? text : NickRenderUtils.handleString(TextReplacements.apply(text));
        }

        @Inject(method = "width(Ljava/lang/String;)I", at = @At("HEAD"), cancellable = true)
        private void customcosmetics$styledAliasStringWidth(String text, CallbackInfoReturnable<Integer> result) {
            if (TextReplacements.usesStyledAlias(text)) {
                var sequence = TextReplacements.visualOrder(Language.getInstance(), FormattedText.of(text));
                result.setReturnValue(((Font) (Object) this).width(sequence));
            } else if (NickRenderUtils.requiresStyledNickname()
                    && !com.customcosmetics.compatibility.ModernUiNicknameText.active((Font) (Object) this)) {
                String replacement = TextReplacements.apply(text);
                FormattedCharSequence sequence = sink -> StringDecomposer.iterateFormatted(replacement, Style.EMPTY, sink);
                result.setReturnValue(((Font) (Object) this).width(replacement == text ? sequence : TextReplacements.resolved(sequence)));
            }
        }

        @Inject(method = "width(Lnet/minecraft/network/chat/FormattedText;)I", at = @At("HEAD"), cancellable = true)
        private void customcosmetics$chromaWidthFormattedText(FormattedText text, CallbackInfoReturnable<Integer> cir) {
            var replacement = TextReplacements.apply(text);
            if(replacement==text&&!NickRenderUtils.hasActiveTargets())return;
            FormattedCharSequence visualOrder = Language.getInstance().getVisualOrder(replacement);
            if (replacement != text) visualOrder = TextReplacements.resolved(visualOrder);
            cir.setReturnValue(((Font) (Object) this).width(visualOrder));
        }

        @ModifyVariable(method = "width(Lnet/minecraft/util/FormattedCharSequence;)I", at = @At("HEAD"), argsOnly = true)
        private FormattedCharSequence customcosmetics$chromaWidthSequence(FormattedCharSequence text) {
            var replacement = TextReplacements.apply(text);
            var nickname = NickRenderUtils.handleCharSequence(replacement);
            return replacement instanceof TextReplacements.Resolved ? TextReplacements.resolved(nickname) : nickname;
        }
    }

    @Mixin(Screen.class)
    public static class ScreenGuiTextScopeMixin {

        @Inject(method = "extractRenderState", at = @At("HEAD"))
        private void customcosmetics$beginGuiTextRenderScope(
            GuiGraphicsExtractor guiGraphics,
            int mouseX,
            int mouseY,
            float partialTick,
            CallbackInfo ci
        ) {
            Screen self = (Screen) (Object) this;
            if (NickRenderUtils.shouldEnterGuiTextSkipScope(self)) {
                NickRenderUtils.enterGuiTextRenderScope();
            }
        }

        @Inject(method = "extractRenderState", at = @At("RETURN"))
        private void customcosmetics$endGuiTextRenderScope(
            GuiGraphicsExtractor guiGraphics,
            int mouseX,
            int mouseY,
            float partialTick,
            CallbackInfo ci
        ) {
            customcosmetics$exitGuiTextRenderScopeIfNeeded();
        }

        private void customcosmetics$exitGuiTextRenderScopeIfNeeded() {
            Screen self = (Screen) (Object) this;
            if (NickRenderUtils.shouldEnterGuiTextSkipScope(self)) {
                NickRenderUtils.exitGuiTextRenderScope();
            }
        }
    }
}
