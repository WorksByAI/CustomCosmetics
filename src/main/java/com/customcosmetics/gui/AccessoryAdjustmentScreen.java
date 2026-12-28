// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gui;
import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.accessories.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import java.util.function.*;
import static com.customcosmetics.gui.PinkUi.*;
public final class AccessoryAdjustmentScreen extends WardrobePreviewScreen {
    private final String slot;
    private int x, y, w, h;

    public AccessoryAdjustmentScreen(Screen parent, String slot) {
        super(parent, "Accessory Position");
        this.slot = slot;
    }

    @Override protected void init(){
        w=Math.min(620,width-16);h=Math.min(380,height-16);x=(width-w)/2;y=(height-h)/2;
        int preview = Math.clamp(h - 172, 32, 160);
        previewBounds(x + 12, y + 37, w - 24, preview);
        var offset=ConfigManager.accessories.part(slot).offset();int cell=(w-36)/2,top=y+48+preview;
        axis(x+12,top,cell,"X · Right",offset.x(),v->update(o->o.x(v)));
        axis(x+24+cell,top,cell,"Y · Up",offset.y(),v->update(o->o.y(v)));
        axis(x+12,top+48,cell,"Z · Back",offset.z(),v->update(o->o.z(v)));
        addRenderableWidget(new PinkUi.Action(x+24+cell,top+52,cell,28,"Reset Position",false,()->{update(o->AccessoryOffset.ZERO);rebuildWidgets();}));
        addRenderableWidget(new PinkUi.Action(x+12,y+h-31,w-24,22,"Done",false,this::onClose));
    }
    private void axis(int x,int y,int width,String title,double value,DoubleConsumer setter){
        var number=new PinkUi.Field(font,x+width-57,y,57,title+" value",22);number.setValue(String.format(java.util.Locale.ROOT,"%.2f",value*16));number.setMaxLength(7);
        var slider=addRenderableWidget(new PinkUi.Slider(x,y,width-64,title+" (pixels)",value*16,-16,16,.25,v->{setter.accept(v/16);if(!number.isFocused())number.setValue(String.format(java.util.Locale.ROOT,"%.2f",v));}));
        number.setResponder(v->{try{double n=Double.parseDouble(v);boolean valid=Double.isFinite(n)&&n>=-16&&n<=16;number.invalid(!valid);if(valid)slider.setActual(n);}catch(NumberFormatException error){number.invalid(true);}});addRenderableWidget(number);
    }
    private void update(UnaryOperator<AccessoryOffset> change){var part=ConfigManager.accessories.part(slot);ConfigManager.accessories=ConfigManager.accessories.with(slot,part.offset(change.apply(part.offset())));ConfigManager.requestSave();CosmeticsScreen.childInteraction();}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float dt){
        ClickGuiChrome.drawPanel(g,x,y,w,h,10);
        g.nextStratum();
        String title = UiText.slotLabel(slot, AccessoryCatalog.slot(slot).label()) + " · " + UiText.tr("Position");
        text(g, font, title, x + 12, y + 14, PINK, w - 24);
        String hint = UiText.tr("Drag to rotate · Scroll to zoom · Double-click to reset view");
        int space = w - 40 - font.width(title);
        if (font.width(hint) > space) hint = UiText.tr("Drag to rotate · Scroll to zoom");
        int hintWidth = font.width(hint);
        if (hintWidth <= space) text(g, font, hint, x + w - 12 - hintWidth, y + 14, MUTED, hintWidth);
        drawPreview(g, true);
        uiText(g,font,"16 pixels = 1 block · Shared with your outfit.",x+12,y+h-48,MUTED,w-24);super.extractRenderState(g,mx,my,dt);
    }
}
