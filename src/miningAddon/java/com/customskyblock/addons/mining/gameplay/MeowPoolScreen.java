// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientInput;
import com.customcosmetics.compatibility.ClientUiAccess;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

public class MeowPoolScreen extends Screen {
   private static final int ROW_H = 18;
   private static final int TOP = 46;
   private static final int BOTTOM = 64;
   private static final int PAD_X = 24;
   private final Screen parent;
   private final List<String> pool = new ArrayList<>();
   private EditBox input;
   private int editing = -1;
   private int scroll = 0;
   private final List<Renderable> paints = new ArrayList<>();

   public MeowPoolScreen(Screen parent) {
      super(Component.literal(Lang.s("随机猫叫 · 消息池", "Random Meow - Message pool")));
      this.parent = parent;
      AddonConfig cfg = AddonConfig.INSTANCE;
      if (cfg.meowPool != null) {
         for (String s : cfg.meowPool) {
            if (s != null && !s.isBlank()) {
               this.pool.add(s);
            }
         }
      }
   }

   private int listTop() {
      return 46;
   }

   private int listBottom() {
      return this.height - 64;
   }

   private int maxRows() {
      return Math.max(1, (this.listBottom() - this.listTop()) / 18);
   }

   private int maxScroll() {
      return Math.max(0, this.pool.size() - this.maxRows());
   }

   protected void init() {
      this.paints.clear();
      int y = this.height - 52;
      int btnW = 70;
      int inputW = Math.max(80, this.width - 48 - btnW * 2 - 12);
      String keep = this.input == null ? "" : this.input.getValue();
      this.input = new EditBox(this.font, 24, y, inputW, 20, Component.literal(Lang.s("输入要发的内容…", "Type a message...")));
      this.input.setMaxLength(200);
      this.input.setValue(keep);
      this.paints.add((Renderable)this.addRenderableWidget(this.input));
      this.paints
         .add(
            (Renderable)this.addRenderableWidget(
               Button.builder(Component.literal(Lang.s("保存", "Save")), b -> this.commitInput()).bounds(24 + inputW + 6, y, btnW, 20).build()
            )
         );
      this.paints.add((Renderable)this.addRenderableWidget(Button.builder(Component.literal(Lang.s("取消", "Cancel")), b -> {
         this.input.setValue("");
         this.editing = -1;
      }).bounds(24 + inputW + 6 + btnW + 6, y, btnW, 20).build()));
      this.setInitialFocus(this.input);
   }

   private void commitInput() {
      String v = this.input.getValue().trim();
      if (!v.isEmpty()) {
         if (this.editing >= 0 && this.editing < this.pool.size()) {
            this.pool.set(this.editing, v);
         } else {
            this.pool.add(v);
         }

         boolean created = this.editing < 0;
         this.editing = -1;
         this.input.setValue("");
         if (created) {
            this.scroll = this.maxScroll();
         }
      }
   }

   private void remove(int index) {
      if (index >= 0 && index < this.pool.size()) {
         this.pool.remove(index);
         if (this.editing == index) {
            this.editing = -1;
            this.input.setValue("");
         } else if (this.editing > index) {
            this.editing--;
         }

         this.scroll = Math.min(this.scroll, this.maxScroll());
      }
   }

   private int rowAt(double my) {
      if (!(my < this.listTop()) && !(my >= this.listBottom())) {
         int r = (int)((my - this.listTop()) / 18.0);
         if (r >= 0 && r < this.maxRows()) {
            int i = this.scroll + r;
            return i >= 0 && i < this.pool.size() ? i : -1;
         } else {
            return -1;
         }
      } else {
         return -1;
      }
   }

   public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
      g.fill(0, 0, this.width, this.height, 1711276032);
      g.text(this.font, this.title, 24, 14, -12176, true);
      String hint = Lang.s(
         "点击一行载入编辑 · 右侧 × 删除 · 回车保存 · 滚轮滚动 · Esc 返回", "Click a line to edit it · × to delete · Enter to save · scroll wheel to scroll · Esc to go back"
      );
      g.text(this.font, hint, 24, 28, -6710887, true);
      this.scroll = clamp(this.scroll, 0, this.maxScroll());
      int y = this.listTop();
      if (this.pool.isEmpty()) {
         g.text(this.font, Lang.s("§7池子是空的，在下面输入一条再点保存", "§7Empty. Type a message below and hit Save."), 24, y + 4, -7829368, true);
      }

      int hoverRow = this.rowAt(mouseY);
      int rows = this.maxRows();

      for (int r = 0; r < rows; r++) {
         int i = this.scroll + r;
         if (i >= this.pool.size()) {
            break;
         }

         boolean sel = i == this.editing;
         boolean hot = i == hoverRow;
         int bg = sel ? 1627376725 : (hot ? 822083583 : (r % 2 == 0 ? 637534208 : 335544320));
         g.fill(18, y, this.width - 24 + 6, y + 18 - 2, bg);
         String text = this.fit(this.pool.get(i), this.width - 48 - 34);
         g.text(this.font, text, 24, y + 4, sel ? -8054 : -1, true);
         g.text(this.font, "×", this.width - 24 - 6, y + 4, hot ? -39322 : -6710887, true);
         y += 18;
      }

      if (this.pool.size() > rows) {
         String pos = this.scroll + 1 + "-" + Math.min(this.pool.size(), this.scroll + rows) + " / " + this.pool.size();
         g.text(this.font, pos, this.width - 24 - this.font.width(pos), this.listBottom() + 2, -8947849, true);
      }

      String foot = Lang.s("共 " + this.pool.size() + " 条 · 每次随机抽一条发到所选频道", this.pool.size() + " entries - one is picked at random each time");
      g.text(this.font, foot, 24, this.height - 30, -5592406, true);

      for (Renderable r : this.paints) {
         r.extractRenderState(g, mouseX, mouseY, partialTick);
      }
   }

   private String fit(String s, int maxW) {
      if (this.font.width(s) <= maxW) {
         return s;
      }

      StringBuilder sb = new StringBuilder();

      for (int i = 0; i < s.length(); i++) {
         char c = s.charAt(i);
         if (this.font.width(sb.toString() + c + "…") > maxW) {
            break;
         }

         sb.append(c);
      }

      return sb + "…";
   }

   public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
      if (super.mouseClicked(event, doubleClick)) {
         return true;
      } else if (event.button() != ClientInput.MOUSE_LEFT) {
         return false;
      } else {
         int i = this.rowAt(event.y());
         if (i < 0) {
            return false;
         } else if (event.x() >= this.width - 24 - 18) {
            this.remove(i);
            return true;
         } else {
            this.editing = i;
            this.input.setValue(this.pool.get(i));
            this.input.setFocused(true);
            this.setFocused(this.input);
            return true;
         }
      }
   }

   public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
      if (scrollY == 0.0) {
         return super.mouseScrolled(mx, my, scrollX, scrollY);
      }

      this.scroll = clamp(this.scroll - (int)Math.signum(scrollY), 0, this.maxScroll());
      return true;
   }

   public boolean keyPressed(KeyEvent event) {
      if (event.key() == ClientInput.ENTER || event.key() == ClientInput.NUMPAD_ENTER) {
         this.commitInput();
         return true;
      } else {
         return super.keyPressed(event);
      }
   }

   public void onClose() {
      AddonConfig cfg = AddonConfig.INSTANCE;
      cfg.meowPool = new ArrayList<>(this.pool);
      AddonConfig.save();
      ClientUiAccess.setScreen(Minecraft.getInstance(), this.parent);
   }

   public boolean isPauseScreen() {
      return false;
   }

   private static int clamp(int v, int lo, int hi) {
      return v < lo ? lo : Math.min(v, hi);
   }
}
