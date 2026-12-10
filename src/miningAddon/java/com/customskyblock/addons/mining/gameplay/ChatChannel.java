// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import java.util.concurrent.ThreadLocalRandom;

public enum ChatChannel {
   PARTY("pc", "组队频道", "Party"),
   PUBLIC("ac", "公共频道", "Public"),
   RANDOM("", "每次随机", "Random each time");

   private final String root;
   private final String zh;
   private final String en;

   ChatChannel(String root, String zh, String en) {
      this.root = root;
      this.zh = zh;
      this.en = en;
   }

   public String root() {
      return this.root;
   }

   public String displayName() {
      return Lang.s(this.zh, this.en);
   }

   public String resolve() {
      if (this != RANDOM) {
         return this.root;
      } else {
         return ThreadLocalRandom.current().nextBoolean() ? PARTY.root : PUBLIC.root;
      }
   }

   @Override
   public String toString() {
      return this.displayName();
   }
}
