package com.customcosmetics.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import com.customcosmetics.compatibility.ClientInput;

import java.awt.Color;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.IntConsumer;

/** Native controls with small shared coverage sprites; no dependency on another mod. */
public final class PinkUi {
    // Legacy public names retained for every existing dialog; palette changes update all of them.
    public static int PANEL=0xFF1A1E23,SIDEBAR=0xFF14181C,CARD=0xFF22272D,BORDER=0xFF333A42;
    public static int PINK=0xFFFFA8CA,PINK_DARK=0x24FFA8CA,TEXT=0xFFE8ECF0,MUTED=0xFFA2ACB6,DIM=0xFF798592,INK=0xFF101619,HOVER=0xFF303840;
    private static final net.minecraft.resources.Identifier[] FILLS=shapeIds("fill_"),RINGS=shapeIds("ring_");
    private static net.minecraft.resources.Identifier[] shapeIds(String kind){var ids=new net.minecraft.resources.Identifier[17];for(int r=1;r<ids.length;r++)ids[r]=net.minecraft.resources.Identifier.fromNamespaceAndPath("customcosmetics","rounded/"+kind+r);return ids;}
    private PinkUi(){}
    public static void rounded(GuiGraphicsExtractor g,int x,int y,int w,int h,int radius,int color){
        if(w<=0||h<=0||(color>>>24)==0)return;
        int r=Math.clamp(radius,0,Math.min(16,Math.min(w,h)/2));
        if(r==0)g.fill(x,y,x+w,y+h,color);
        else com.customcosmetics.compatibility.GuiSprites.draw(g,FILLS[r],x,y,w,h,color);
    }
    public static void outline(GuiGraphicsExtractor g,int x,int y,int w,int h,int radius,int border,int fill){
        if(w<=0||h<=0)return;
        if (border == fill && (fill >>> 24) == 255) {
            rounded(g, x, y, w, h, radius, fill);
            return;
        }
        int r=Math.clamp(radius,0,Math.min(16,Math.min(w,h)/2));
        rounded(g,x+1,y+1,w-2,h-2,Math.max(0,r-1),fill);
        if((border>>>24)==0)return;
        if(r>0)com.customcosmetics.compatibility.GuiSprites.draw(g,RINGS[r],x,y,w,h,border);
        else{g.fill(x,y,x+w,y+1,border);g.fill(x,y+h-1,x+w,y+h,border);g.fill(x,y+1,x+1,y+h-1,border);g.fill(x+w-1,y+1,x+w,y+h-1,border);}
    }
    /** Rounded masks are pre-baked and submitted as a bounded native nine-slice sprite. */
    public static void smoothOutline(GuiGraphicsExtractor g,int x,int y,int w,int h,int r,int border,int fill){outline(g,x,y,w,h,r,border,fill);}
    static int alpha(int color,int opacity){return Math.clamp(opacity,0,255)<<24|(color&0xFFFFFF);}

    public static int mix(int from, int to, double t) {
        t = Math.clamp(t, 0, 1);
        int r = (int) (((from >> 16) & 255) * (1 - t) + ((to >> 16) & 255) * t);
        int green = (int) (((from >> 8) & 255) * (1 - t) + ((to >> 8) & 255) * t);
        int b = (int) ((from & 255) * (1 - t) + (to & 255) * t);
        return 0xFF000000 | r << 16 | green << 8 | b;
    }

    public static void gradient(GuiGraphicsExtractor g, int x, int y, int w, int h, int start, int end) {
        if (w <= 0 || h <= 0) return;
        start |= 0xFF000000; end |= 0xFF000000;
        if (w == 1 || start == end) { g.fill(x, y, x + w, y + h, start); return; }
        // Rotate Minecraft's top-to-bottom gradient into the rectangle's left-to-right axis.
        var pose = g.pose();
        pose.pushMatrix();
        try {
            pose.translate(x, y + h).rotate((float) (-Math.PI / 2));
            g.fillGradient(0, 0, h, w, start, end);
        } finally { pose.popMatrix(); }
    }

    public static void uiText(GuiGraphicsExtractor g,Font font,String source,int x,int y,int color,int maxWidth){text(g,font,UiText.tr(source),x,y,color,maxWidth);}

    public static void text(GuiGraphicsExtractor g, Font font, String text, int x, int y, int color, int maxWidth) {
        if (maxWidth <= 0) return;
        String result = font.width(text) > maxWidth ? font.plainSubstrByWidth(text, Math.max(0, maxWidth - font.width("…"))) + "…" : text;
        g.text(font, result, x, y, color, false);
    }

    public static class Action extends AbstractWidget {
        private final Runnable action;
        private final boolean primary;
        private BooleanSupplier selected = () -> false;
        private boolean leftAligned,rawLabel,filled,keepEnabledAppearance,textLink,flat;private String displayOverride;
        private int cachedLanguage=-1;
        private Component cachedLabel;
        private int cachedWidth = -1, cachedLabelWidth;
        private Component cachedMessage;
        protected final UiMotion hover=new UiMotion(0,UiMotion.Curve.SPRING),press=new UiMotion(0,UiMotion.Curve.SPRING);
        private final UiMotion selection=new UiMotion(0),sheen=new UiMotion(1,UiMotion.Curve.GLIDE);
        private boolean wasHot;

        public Action(int x, int y, int w, int h, String text, boolean primary, Runnable action) {
            super(x, y, w, h, Component.literal(text));
            UiTheme.refresh();
            this.action = action;
            this.primary = primary;
        }

        public Action selected(BooleanSupplier selected) { this.selected = selected; return this; }
        public Action leftAligned() { leftAligned = true; return this; }
        public Action filled() { filled = true; return this; }
        Action flat() { flat = true; return this; }
        Action textLink() { textLink = true; return flat(); }
        Action keepEnabledAppearance() { keepEnabledAppearance = true; return this; }
        public Action displayAs(String text){displayOverride=text;cachedMessage=null;return this;}
        public Action rawLabel(){rawLabel=true;cachedMessage=null;return this;}

        @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float dt) {
            boolean hot = isMouseOver(mx,my) && active;
            boolean enabledAppearance = active || keepEnabledAppearance;
            boolean chosen = selected.getAsBoolean();
            boolean animate=com.customcosmetics.config.ConfigManager.uiAnimationsEnabled;
            boolean mouseHot=hot;
            if(mouseHot&&!wasHot&&animate)sheen.snap(0);
            wasHot=mouseHot;
            float warmth=hover.value(hot?1:0,animate),picked=selection.value(chosen?1:0,animate),pressed=press.value(0,animate);
            float sweep=sheen.value(1,animate);
            float visual=animate&&active?warmth:0,compression=animate&&active?pressed:0;
            int base=primary?PINK:leftAligned&&!filled?SIDEBAR:CARD;
            int bg=mix(base,primary?mix(PINK,TEXT,.15):HOVER,warmth*.8+pressed*.2);
            if(!primary&&picked>0)bg=mix(bg,mix(CARD,PINK,.17),picked);
            int border=primary?PINK:isFocused()?PINK:leftAligned?bg:BORDER;
            if(hot||visual>.01f)border=mix(border,PINK,Math.max(0,warmth)*.65);
            if (!primary && enabledAppearance && com.customcosmetics.config.ConfigManager.uiGlassTheme) {
                int opacity = Math.round((filled ? 96 : leftAligned ? 0 : 116) + warmth * 80 + picked * 96);
                bg = alpha(bg, opacity);
                if (!isFocused()) border = alpha(leftAligned && !chosen ? TEXT : border,
                    leftAligned && !filled ? Math.round(warmth * 42 + picked * 72) : hot ? 112 : 32);
            }
            int x=getX(),y=getY();
            if (!flat) {
                int inset=Math.clamp(Math.round(2-2*Math.clamp(visual,0,1)+compression),0,3);
                int bx=x+inset,by=y+1,bw=width-inset*2,bh=height-2;
                int radius = filled ? 6 : 4;
                if (animate && active) UiMotionTrail.resize(g,bx,by,bw,bh,radius,border,hover.travel()*2-press.travel(),0);
                smoothOutline(g,bx,by,bw,bh,radius,border,enabledAppearance?bg:SIDEBAR);
                if(animate&&active&&sweep<1){
                    int band=Math.min(48,Math.max(18,bw/4));
                    int center=bx-band+Math.round((bw+band*2)*sweep);
                    int tail=Math.clamp(Math.round((bw+band*2)*sheen.travel()),0,5);
                    for(int stripe=0;stripe<6;stripe++){
                        int left=Math.max(bx+3,center-band/2-tail+stripe*(band+tail)/6);
                        int right=Math.min(bx+bw-3,center-band/2-tail+(stripe+1)*(band+tail)/6);
                        if(right>left)g.fill(left,by+3,right,by+bh-3,alpha(TEXT,5+(stripe<3?stripe:5-stripe)*5));
                    }
                }
                if(visual>.01f){
                    int highlight=Math.min(bw-10,Math.max(12,bw/3));
                    int center=Math.clamp(mx,bx+5+highlight/2,bx+bw-5-highlight/2);
                    g.fill(center-highlight/2,by,center+(highlight+1)/2,by+1,alpha(PINK,Math.round(150*Math.clamp(visual,0,1))));
                }
            }
            Font font = UiFonts.get(Minecraft.getInstance().font);
            if (cachedMessage != getMessage() || cachedWidth != width || cachedLanguage!=UiText.revision()) {
                cachedMessage = getMessage(); cachedWidth = width;cachedLanguage=UiText.revision();
                String original = displayOverride!=null?displayOverride:UiText.display(getMessage().getString(),rawLabel);
                int available = Math.max(0, width - (leftAligned ? 22 : 12));
                String label = font.width(original) <= available ? original
                    : font.plainSubstrByWidth(original, Math.max(0, available - font.width("…"))) + "…";
                cachedLabel = Component.literal(label);
                cachedLabelWidth = font.width(label);
            }
            if(picked>.01f&&leftAligned)rounded(g,x+5,y+6,2,Math.max(1,Math.round((height-12)*picked)),1,PINK);
            int textX = x + (leftAligned ? 11 : (width - cachedLabelWidth) / 2);
            int textY = y + (height - 9) / 2;
            if (textLink && (hot || isFocused())) {
                g.fill(textX, textY + 10, textX + cachedLabelWidth, textY + 11, PINK);
            }
            g.text(font, cachedLabel, textX, textY, !enabledAppearance ? DIM : primary ? INK : TEXT, false);
        }

        /** Keep custom catalogue text pixel-aligned; feedback comes from color and inset changes. */
        protected boolean beginHoverTransform(GuiGraphicsExtractor g,int mx,int my){
            boolean animate=com.customcosmetics.config.ConfigManager.uiAnimationsEnabled;
            hover.value(isMouseOver(mx,my)&&active?1:0,animate);press.value(0,animate);
            return false;
        }

        private void activate(){press.snap(1);if(!com.customcosmetics.client.ModErrors.action(action))active=false;}
        @Override public void onClick(MouseButtonEvent event, boolean doubleClick) {activate();}
        @Override public boolean keyPressed(KeyEvent event) {
            if (active && (event.key() == ClientInput.ENTER || event.key() == ClientInput.SPACE || event.key() == ClientInput.NUMPAD_ENTER)) {
                playButtonClickSound(Minecraft.getInstance().getSoundManager());
                activate();
                return true;
            }
            return false;
        }
        @Override protected net.minecraft.network.chat.MutableComponent createNarrationMessage(){return wrapDefaultNarrationMessage(rawLabel?getMessage():UiText.component(getMessage().getString()));}
        @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
    }

    static final class Reset extends Action {
        static final int SIZE = 18;

        Reset(int x, int y, Runnable reset) {
            super(x, y, SIZE, SIZE, "Reset", false, reset);
            displayAs("");
            setTooltip(net.minecraft.client.gui.components.Tooltip.create(UiText.guiComponent("Reset")));
        }

        @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float dt) {
            super.extractWidgetRenderState(g, mx, my, dt);
            int x = getX() + 4, y = getY() + 4;
            int color = active ? TEXT : DIM;
            // Draw the reset arrow independently of the selected UI font.
            g.fill(x + 4, y, x + 7, y + 1, color);
            g.fill(x + 7, y + 1, x + 8, y + 2, color);
            g.fill(x + 8, y + 2, x + 9, y + 7, color);
            g.fill(x + 7, y + 7, x + 8, y + 8, color);
            g.fill(x + 4, y + 8, x + 7, y + 9, color);
            g.fill(x + 3, y + 7, x + 4, y + 8, color);
            g.fill(x + 2, y + 6, x + 3, y + 7, color);
            g.fill(x + 2, y + 1, x + 3, y + 5, color);
            g.fill(x + 3, y + 2, x + 4, y + 5, color);
            g.fill(x + 4, y + 3, x + 5, y + 5, color);
            g.fill(x + 5, y + 4, x + 6, y + 5, color);
        }
    }

    static final class Disclosure extends Action {
        private static final net.minecraft.resources.Identifier DOWN = net.minecraft.resources.Identifier.fromNamespaceAndPath("customcosmetics", "disclosure-down");
        private static final net.minecraft.resources.Identifier UP = net.minecraft.resources.Identifier.fromNamespaceAndPath("customcosmetics", "disclosure-up");
        private final boolean expanded;

        Disclosure(int x, int y, int size, String title, boolean expanded, Runnable action) {
            super(x, y, size, size, title, false, action);
            this.expanded = expanded;
        }

        @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float dt) {
            int color = isMouseOver(mx, my) || isFocused() ? mix(MUTED, TEXT, .65) : MUTED;
            com.customcosmetics.compatibility.GuiSprites.draw(g, expanded ? UP : DOWN,
                getX() + (width - 14) / 2, getY() + (height - 9) / 2, 14, 9, color);
        }
    }

    public static final class Toggle extends Action {
        private final BooleanSupplier enabled;
        private final UiMotion position;
        private final Component onMessage, offMessage;
        private Boolean lastEnabled;
        public Toggle rowWidth(int pixels){setWidth(Math.max(34,pixels));return this;}

        public Toggle(int x, int y, String name, BooleanSupplier enabled, Runnable change) {
            super(x, y, 34, 18, name, false, change);
            this.enabled = enabled;
            position = new UiMotion(enabled.getAsBoolean()?1:0);
            onMessage = Component.literal(name + ": On");
            offMessage = Component.literal(name + ": Off");
        }

        @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float dt) {
            boolean value = enabled.getAsBoolean();
            float at=position.value(value?1:0,com.customcosmetics.config.ConfigManager.uiAnimationsEnabled);
            if (lastEnabled == null || lastEnabled != value) {
                lastEnabled = value;
                setMessage(value ? onMessage : offMessage);
            }
            boolean animate=com.customcosmetics.config.ConfigManager.uiAnimationsEnabled;
            float over=hover.value(isMouseOver(mx,my)&&active?1:0,animate),push=press.value(0,animate);
            float visual=animate?over:0;
            int switchX=getX()+width-34;
            if(visual>.01f)outline(g,switchX-2,getY()-2,38,height+4,10,alpha(PINK,Math.round(50*visual)),0);
            outline(g,switchX,getY(),34,height,9,mix(BORDER,PINK,over),mix(HOVER,PINK,at));
            int stretch=animate?Math.round(3*4*at*(1-at)+Math.max(0,push)*2):0;
            UiMotionTrail.knob(g,switchX+3+at*16-stretch/2f,getY()+3+stretch/2,
                12+stretch,12-stretch,6,mix(TEXT,INK,Math.clamp((at-.5f)*3,0,1)),position.travel()*16);
        }
    }

    public record SliderInput(Slider slider, Field field) {}

    public static SliderInput sliderInput(Font font, int x, int y, int width, String label, double value,
                                          double min, double max, double step, DoubleFunction<String> format,
                                          DoubleConsumer setter) {
        return sliderInput(font, x, y, width, label, value, min, max, step, format, setter, ignored -> true);
    }

    static SliderInput sliderInput(Font font, int x, int y, int width, String label, double value, double min,
                                   double max, double step, DoubleFunction<String> format, DoubleConsumer setter,
                                   java.util.function.Predicate<String> validFormat) {
        int fieldWidth = Math.clamp(width / 4, 24, 60);
        var field = new Field(font, x + width - fieldWidth, y + 5, fieldWidth, label, 21);
        field.setMaxLength(20);
        var slider = new Slider(x, y, width - fieldWidth - 7, label, value, min, max, step, next -> {
            setter.accept(next);
            if (!field.isFocused()) {
                field.setValue(format.apply(next));
                field.invalid(false);
            }
        });
        field.setValue(format.apply(slider.actual()));
        field.setResponder(text -> {
            if (!field.isFocused()) return;
            try {
                double next = Double.parseDouble(text.replace(',', '.'));
                boolean valid = validFormat.test(text) && Double.isFinite(next) && next >= min && next <= max;
                field.invalid(!valid);
                if (valid) slider.setActual(next);
            } catch (NumberFormatException error) {
                field.invalid(true);
            }
        });
        return new SliderInput(slider, field);
    }

    public static final class Slider extends AbstractSliderButton {
        private final String label;
        private String displayLabel;
        private final double min, max, step;
        private final DoubleConsumer setter;
        private boolean hueBand;
        private int labelSpace;
        private DoubleFunction<String> valueFormatter;
        private String displayValue;
        private final UiMotion knob;
        private final UiMotion hover=new UiMotion(0,UiMotion.Curve.SPRING);

        public Slider(int x, int y, int w, String label, double value, double min, double max, double step, DoubleConsumer setter) {
            super(x, y, w, 30, Component.literal(label), Math.clamp((value - min) / (max - min), 0, 1));
            UiTheme.refresh();knob=new UiMotion((float)this.value);
            this.label = label;this.displayLabel=UiText.tr(label);
            this.min = min;
            this.max = max;
            this.step = step;
            this.setter = setter;
            updateMessage();
        }

        public double actual() { return Math.clamp(Math.round((min + value * (max - min)) / step) * step, min, max); }
        public Slider hueBand() { hueBand = true; return this; }
        public Slider labelSpace(int pixels) { labelSpace = pixels; return this; }
        void rawLabel() { displayLabel = label; }
        public Slider showValue(DoubleFunction<String> formatter) {
            valueFormatter = formatter;
            updateMessage();
            return this;
        }
        public void setActual(double actual) { setValue(Math.clamp((actual - min) / (max - min), 0, 1)); }
        @Override protected void updateMessage() {
            displayValue = valueFormatter == null ? null : valueFormatter.apply(actual());
            setMessage(Component.literal(label + ": " + (displayValue == null
                ? String.format(Locale.ROOT, "%.2f", actual()) : displayValue)));
        }
        @Override protected void applyValue() { setter.accept(actual()); }
        @Override public void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float dt) {
            Font font = UiFonts.get(Minecraft.getInstance().font);
            int labelWidth = width - labelSpace;
            if (displayValue != null) {
                int valueWidth = font.width(displayValue);
                g.text(font, displayValue, getX() + labelWidth - valueWidth, getY(), TEXT, false);
                labelWidth -= valueWidth + 6;
            }
            text(g, font, displayLabel, getX(), getY(), TEXT, labelWidth);
            int trackY = getY() + 21;
            if (hueBand) {
                for (int pixel = 0; pixel < width; pixel++) {
                    int color = net.minecraft.util.Mth.hsvToRgb((float) pixel / width, 1, 1);
                    g.fill(getX() + pixel, trackY, getX() + pixel + 1, trackY + 5, 0xFF000000 | color);
                }
            } else {
                rounded(g, getX(), trackY, width, 3, 1, BORDER);
            }
            float progress = knob.value((float)value,com.customcosmetics.config.ConfigManager.uiAnimationsEnabled)*(width-8);
            int progressPixel = Math.round(progress);
            if (!hueBand) rounded(g, getX(), trackY, progressPixel + 4, 3, 1, PINK);
            float over=hover.value(isMouseOver(mx,my)&&active?1:0,com.customcosmetics.config.ConfigManager.uiAnimationsEnabled);
            int grow=com.customcosmetics.config.ConfigManager.uiAnimationsEnabled?Math.round(over*2):0;
            if(grow>0)rounded(g,getX()+progressPixel-4,trackY-7,16,17,8,alpha(PINK,Math.round(28*over)));
            UiMotionTrail.knob(g,getX()+progress-grow/2f,trackY-3-grow/2,8+grow,9+grow,4,
                isHoveredOrFocused()?TEXT:PINK,knob.travel()*(width-8));
        }
    }

    public static final class Field extends EditBox {
        private boolean invalid;
        private boolean secret;
        private boolean rawLabel;
        private Component cleanHint;
        private boolean responderFailed;
        private final int paddingY, paddingX, boxHeight;
        private final UiMotion focus=new UiMotion(0);

        public Field(Font font, int x, int y, int width, String name) {
            this(font,x,y,width,name,30);
        }
        public Field(Font font, int x, int y, int width, String name, int height) {
            super(font, x + (height == 30 ? 9 : 6), y + (height - 12) / 2, width - (height == 30 ? 18 : 12), 12, Component.literal(name));
            UiTheme.refresh();
            paddingY = (height - 12) / 2; paddingX = height == 30 ? 9 : 6; boxHeight = height;
            setBordered(false);
            setTextShadow(false);
            setTextColor(TEXT);
        }

        void rawLabel() { rawLabel = true; }
        @Override protected net.minecraft.network.chat.MutableComponent createNarrationMessage(){return Component.literal(UiText.display(getMessage().getString(), rawLabel)).append(secret?"":" "+getValue());}

        public void invalid(boolean invalid) { this.invalid = invalid; setTextColor(invalid ? 0xFFFF7F9B : TEXT); }
        public int insetY() { return paddingY; }
        @Override public void setHint(Component hint){cleanHint=hint;super.setHint(Component.empty());}
        @Override public void setResponder(java.util.function.Consumer<String> responder){responderFailed=false;super.setResponder(responder==null?null:value->{if(!responderFailed&&!com.customcosmetics.client.ModErrors.action(responder,value)){responderFailed=true;active=false;}});}
        public Field secret(boolean value) { secret = value; return this; }

        @Override public void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float dt) {
            float focused=focus.value(isFocused()?1:0,com.customcosmetics.config.ConfigManager.uiAnimationsEnabled);
            boolean glass = com.customcosmetics.config.ConfigManager.uiGlassTheme;
            int edge = invalid ? 0xFFDA7771 : mix(BORDER, PINK, focused);
            if (glass && !invalid) edge = alpha(edge, Math.round(72 + 160 * focused));
            outline(g,getX()-paddingX,getY()-paddingY,width+paddingX*2,boxHeight,glass ? 7 : 4,
                edge,glass ? alpha(SIDEBAR,128) : SIDEBAR);
            if(focused>.01f){
                int boxX=getX()-paddingX,boxY=getY()-paddingY,total=width+paddingX*2;
                int span=Math.round((total-8)*focused),center=boxX+total/2;
                g.fill(center-span/2,boxY+boxHeight-1,center+(span+1)/2,boxY+boxHeight,alpha(PINK,Math.round(200*focused)));
            }
            if (!secret) {
                super.extractWidgetRenderState(g, mx, my, dt);
                // Vanilla's hint path always draws a shadow even when textShadow is false.
                if(getValue().isEmpty()&&!isFocused()&&cleanHint!=null){
                    g.enableScissor(getX(),getY()-1,getX()+width,getY()+height+2);
                    g.text(UiFonts.get(Minecraft.getInstance().font),cleanHint,getX(),getY(),MUTED,false);
                    g.disableScissor();
                }
            }
            else {
                Font font = UiFonts.get(Minecraft.getInstance().font);
                int visible = Math.max(1,width / Math.max(1,font.width("*"))), cursor = getCursorPosition();
                int start = Math.max(0,cursor - visible + 1);
                String masked = "*".repeat(Math.min(visible,Math.max(0,getValue().length() - start)));
                if (!getHighlighted().isEmpty()) g.fill(getX(),getY(),getX() + font.width(masked),getY() + 10,PINK_DARK);
                g.text(font,masked,getX(),getY(),invalid ? 0xFFFF7F9B : TEXT,false);
                if (isFocused() && System.currentTimeMillis() / 500 % 2 == 0) {
                    int caret = getX() + font.width("*".repeat(Math.max(0,cursor - start)));
                    g.fill(caret,getY() - 1,caret + 1,getY() + 10,TEXT);
                }
            }
        }
    }

    /** Hue/saturation plane and value strip, matching the original gradient editor's controls. */
    public static final class ColorPicker extends AbstractWidget {
        private float hue, saturation, brightness;
        private final IntConsumer setter;
        private boolean draggingValue;
        private int cachedMapWidth=-1;
        private int[] hueColumns=new int[0];

        public ColorPicker(int x, int y, int width, int height, int rgb, IntConsumer setter) {
            super(x, y, width, height, UiText.component("Color: hue, saturation and value"));
            this.setter = setter;
            setColor(rgb);
        }

        public void setColor(int rgb) {
            float[] hsv = Color.RGBtoHSB((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, null);
            hue = hsv[0]; saturation = hsv[1]; brightness = hsv[2];
        }

        public int rgb() {
            return Color.HSBtoRGB(hue, saturation, brightness) & 0xFFFFFF;
        }

        @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float dt) {
            int mapWidth = width - 24;
            // Hue columns depend only on geometry; cache conversions until the picker resizes.
            if(cachedMapWidth!=mapWidth){
                cachedMapWidth=mapWidth;hueColumns=new int[Math.max(0,(mapWidth+2)/3)];
                for(int i=0;i<hueColumns.length;i++)hueColumns[i]=Color.HSBtoRGB(i*3/(float)Math.max(1,mapWidth-1),1,1);
            }
            for (int x = 0; x < mapWidth; x += 3) {
                int color = hueColumns[x/3];
                g.fillGradient(getX() + x, getY(), getX() + Math.min(mapWidth, x + 3), getY() + height, color, 0xFFFFFFFF);
            }
            int selected = Color.HSBtoRGB(hue, saturation, 1);
            g.fillGradient(getX() + width - 14, getY(), getX() + width, getY() + height, selected, 0xFF000000);
            int cx = getX() + Math.round(hue * (mapWidth - 1));
            int cy = getY() + Math.round((1 - saturation) * (height - 1));
            outline(g, cx - 4, cy - 4, 9, 9, 4, TEXT, 0xFF18111B);
            rounded(g, cx - 2, cy - 2, 5, 5, 2, Color.HSBtoRGB(hue, saturation, brightness));
            int by = getY() + Math.round((1 - brightness) * (height - 1));
            outline(g, getX() + width - 17, by - 2, 20, 5, 2, TEXT, INK);
            if (isFocused()) {
                g.fill(getX() - 2, getY() - 2, getX() + width + 2, getY() - 1, PINK);
                g.fill(getX() - 2, getY() + height + 1, getX() + width + 2, getY() + height + 2, PINK);
            }
        }

        private void update(double mx, double my) {
            if (draggingValue) brightness = 1 - (float) Math.clamp((my - getY()) / (height - 1), 0, 1);
            else {
                hue = (float) Math.clamp((mx - getX()) / (width - 25), 0, 1);
                saturation = 1 - (float) Math.clamp((my - getY()) / (height - 1), 0, 1);
            }
            setter.accept(rgb());
        }
        @Override public void onClick(MouseButtonEvent event, boolean doubleClick) {
            draggingValue = event.x() >= getX() + width - 20;
            update(event.x(), event.y());
        }
        @Override protected void onDrag(MouseButtonEvent event, double dx, double dy) { update(event.x(), event.y()); }
        @Override public boolean keyPressed(KeyEvent event) {
            int key = event.key();
            if (key == ClientInput.LEFT) hue = Math.max(0, hue - 0.01f);
            else if (key == ClientInput.RIGHT) hue = Math.min(1, hue + 0.01f);
            else if (key == ClientInput.UP) saturation = Math.min(1, saturation + 0.01f);
            else if (key == ClientInput.DOWN) saturation = Math.max(0, saturation - 0.01f);
            else if (key == ClientInput.PAGE_UP) brightness = Math.min(1, brightness + 0.02f);
            else if (key == ClientInput.PAGE_DOWN) brightness = Math.max(0, brightness - 0.02f);
            else return false;
            setter.accept(rgb());
            return true;
        }
        @Override protected net.minecraft.network.chat.MutableComponent createNarrationMessage(){return wrapDefaultNarrationMessage(UiText.component(getMessage().getString()));}
        @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
    }
}
