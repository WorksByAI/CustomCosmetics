// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientUiAccess;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.customcosmetics.features.gameplay.AddonSettings;
import com.customskyblock.addons.mining.NearbyMining;
import com.customcosmetics.features.gameplay.CheatingAddon;
import java.util.List;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping.Category;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class SkyBlockAddon implements CheatingAddon {
   private final NearbyMining nearbyMining = new NearbyMining();
   private static final Category CSB_ADDON_CATEGORY = Category.register(Identifier.fromNamespaceAndPath("csb_nearby_mining", "category"));

   public static KeyMapping openConfigKey;
   public static KeyMapping toggleChestKey;
   public static KeyMapping toggleChestEspKey;
   public static KeyMapping corpseEspKey;
   public static KeyMapping toggleNametagKey;
   public static KeyMapping toggleRadarKey;
   public static KeyMapping autoClickerKey;
   public static KeyMapping autoRightClickerKey;
   public static KeyMapping toggleHoldLeftKey;
   public static KeyMapping toggleNukerKey;
   public static KeyMapping toggleSoftNukerKey;
   public static KeyMapping dwarvenMinerKey;
   public static KeyMapping gemMinerKey;
   public static KeyMapping oreMinerKey;
   public static KeyMapping metalMinerKey;
   public static KeyMapping xrayKey;
   public static KeyMapping hudLayoutKey;
   public static KeyMapping meowKey;
   public static KeyMapping meowPoolKey;
   public static KeyMapping profitPauseKey;
   public static KeyMapping profitResetKey;

   private static KeyMapping registerKey(String id) {
      return KeyMappingHelper.registerKeyMapping(new KeyMapping(id, InputConstants.UNKNOWN.getValue(), CSB_ADDON_CATEGORY));
   }

   private static void probe(int radius) {
      Minecraft mc = Minecraft.getInstance();
      mc.execute(() -> {
         LocalPlayer p = mc.player;
         if (p != null) {
            for (String l : Probe.scan(mc, radius)) {
               p.sendSystemMessage(Component.literal(l));
            }
         }
      });
   }

   private static void structScan() {
      Minecraft mc = Minecraft.getInstance();
      mc.execute(() -> {
         LocalPlayer p = mc.player;
         if (p != null) {
            for (String l : StructureScan.scanNow(mc)) {
               p.sendSystemMessage(Component.literal(l));
            }
         }
      });
   }

   private static void structBarrier(int radius) {
      Minecraft mc = Minecraft.getInstance();
      mc.execute(() -> {
         LocalPlayer p = mc.player;
         if (p != null) {
            for (String l : StructureScan.barrierDump(mc, radius)) {
               p.sendSystemMessage(Component.literal(l));
            }
         }
      });
   }

   @Override public String name() { return "Gameplay Addon"; }
   @Override public List<AddonSettings.Category> categories() { return AddonConfigScreen.categories(nearbyMining); }
   @Override public void saveSettings() { AddonConfig.save(); }

   @Override public void init() {
      AddonConfig.load();
      nearbyMining.init();
      ChestEsp.register();
      CorpseEsp.register();
      PowderNuker.register();
      PlayerNametag.register();
      PlayerRadar.register();
      StatsHud.register();
      NotifyHud.register();
      ProfitTracker.register();
      PlotMenu.register();
      StructureScan.register();
      hudLayoutKey = registerKey("key.csb_nearby_mining.hud_layout");
      meowKey = registerKey("key.csb_nearby_mining.meow");
      meowPoolKey = registerKey("key.csb_nearby_mining.meow_pool");
      profitPauseKey = registerKey("key.csb_nearby_mining.profit_pause");
      profitResetKey = registerKey("key.csb_nearby_mining.profit_reset");
      toggleSoftNukerKey = registerKey("key.csb_nearby_mining.toggle_soft_nuker");
      dwarvenMinerKey = registerKey("key.csb_nearby_mining.dwarven_miner");
      gemMinerKey = registerKey("key.csb_nearby_mining.gem_miner");
      oreMinerKey = registerKey("key.csb_nearby_mining.ore_miner");
      metalMinerKey = registerKey("key.csb_nearby_mining.metal_miner");
      xrayKey = registerKey("key.csb_nearby_mining.xray");
      toggleNukerKey = registerKey("key.csb_nearby_mining.toggle_nuker");
      toggleChestEspKey = registerKey("key.csb_nearby_mining.toggle_chest_esp");
      corpseEspKey = registerKey("key.csb_nearby_mining.corpse_esp");
      toggleNametagKey = registerKey("key.csb_nearby_mining.toggle_nametag");
      toggleRadarKey = registerKey("key.csb_nearby_mining.toggle_radar");
      toggleHoldLeftKey = registerKey("key.csb_nearby_mining.toggle_hold_left");
      autoRightClickerKey = registerKey("key.csb_nearby_mining.auto_right_clicker");
      autoClickerKey = registerKey("key.csb_nearby_mining.auto_clicker");
      openConfigKey = registerKey("key.csb_nearby_mining.open_config");
      toggleChestKey = registerKey("key.csb_nearby_mining.toggle_chest");
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
         while (openConfigKey.consumeClick()) {
            if (ClientUiAccess.screen(client) == null) {
               ClientUiAccess.setScreen(client, AddonConfigScreen.create(null));
            }
         }

         while (hudLayoutKey.consumeClick()) {
            if (ClientUiAccess.screen(client) == null) {
               ClientUiAccess.setScreen(client, new HudLayoutScreen(null));
            }
         }

         while (toggleChestKey.consumeClick()) {
            AddonConfig.INSTANCE.powderOpenChest = !AddonConfig.INSTANCE.powderOpenChest;
            NotifyHud.pulse(Lang.s("自动开箱", "Auto chest"));
         }

         while (toggleChestEspKey.consumeClick()) {
            AddonConfig.INSTANCE.chestEsp = !AddonConfig.INSTANCE.chestEsp;
            NotifyHud.pulse(Lang.s("箱子透视", "Chest ESP"));
         }

         while (corpseEspKey.consumeClick()) {
            AddonConfig.INSTANCE.corpseEsp = !AddonConfig.INSTANCE.corpseEsp;
            NotifyHud.pulse(Lang.s("尸体透视", "Corpse ESP"));
         }

         while (toggleNametagKey.consumeClick()) {
            AddonConfig.INSTANCE.playerNametag = !AddonConfig.INSTANCE.playerNametag;
            NotifyHud.pulse(Lang.s("玩家名牌", "Player Nametag"));
         }

         while (toggleRadarKey.consumeClick()) {
            AddonConfig.INSTANCE.playerRadar = !AddonConfig.INSTANCE.playerRadar;
            NotifyHud.pulse(Lang.s("玩家雷达", "Player Radar"));
         }

         while (profitPauseKey.consumeClick()) {
            ProfitTracker.toggle();
            NotifyHud.pulse(Lang.s("零件计时 ", "Profit timer ") + (ProfitTracker.isRunning() ? Lang.s("继续", "resumed") : Lang.s("暂停", "paused")));
         }

         while (profitResetKey.consumeClick()) {
            ProfitTracker.reset();
            NotifyHud.pulse(Lang.s("零件计时 重置", "Profit timer reset"));
         }
      });
      ClientTickEvents.END_CLIENT_TICK.register(PowderNuker::onTick);
      ClientTickEvents.END_CLIENT_TICK.register(ChestEsp::onTick);
      ClientTickEvents.END_CLIENT_TICK.register(CorpseEsp::onTick);
      ClientTickEvents.END_CLIENT_TICK.register(AutoReel::onTick);
      ClientTickEvents.END_CLIENT_TICK.register(AutoFish::onTick);
      ClientTickEvents.END_CLIENT_TICK.register(Xray::onTick);
      ClientTickEvents.END_CLIENT_TICK.register(Region::onTick);
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> BazaarPrices.onTick());
      ClientTickEvents.END_CLIENT_TICK.register(ProfitTracker::onTick);
      ClientTickEvents.END_CLIENT_TICK.register(StructureScan::onTick);
      ClientTickEvents.END_CLIENT_TICK.register(AutoClicker::onTick);
      ClientTickEvents.END_CLIENT_TICK.register(AutoRightClicker::onTick);
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
         while (toggleHoldLeftKey.consumeClick()) {
            HoldLeftClick.toggle();
         }
      });
      ClientTickEvents.END_CLIENT_TICK.register(HoldLeftClick::onTick);
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
         while (toggleNukerKey.consumeClick()) {
            AddonConfig.INSTANCE.powderNuker = !AddonConfig.INSTANCE.powderNuker;
            NotifyHud.pulse(Lang.s("粉末 Nuker", "Powder Nuker"));
         }
      });
      ClientTickEvents.END_CLIENT_TICK.register(SoftBlockNuker::onTick);
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
         while (toggleSoftNukerKey.consumeClick()) {
            AddonConfig.INSTANCE.softBlockNuker = !AddonConfig.INSTANCE.softBlockNuker;
            NotifyHud.pulse(Lang.s("软方块 Nuker", "Soft Block Nuker"));
         }
      });
      ClientTickEvents.START_CLIENT_TICK.register(CrystalMiner::onPreTick);
      ClientTickEvents.END_CLIENT_TICK.register(CrystalMiner::onTick);
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
         while (dwarvenMinerKey.consumeClick()) {
            AddonConfig.INSTANCE.dwarvenMiner = !AddonConfig.INSTANCE.dwarvenMiner;
            NotifyHud.pulse(Lang.s("矮人矿工", "Dwarven Miner"));
         }

         while (gemMinerKey.consumeClick()) {
            AddonConfig.INSTANCE.gemMiner = !AddonConfig.INSTANCE.gemMiner;
            NotifyHud.pulse(Lang.s("宝石矿工", "Gem Miner"));
         }

         while (oreMinerKey.consumeClick()) {
            AddonConfig.INSTANCE.oreMiner = !AddonConfig.INSTANCE.oreMiner;
            NotifyHud.pulse(Lang.s("矿块矿工", "Ore Miner"));
         }

         while (metalMinerKey.consumeClick()) {
            AddonConfig.INSTANCE.metalMiner = !AddonConfig.INSTANCE.metalMiner;
            NotifyHud.pulse(Lang.s("冰洞矿工", "Metal Miner"));
         }

         while (xrayKey.consumeClick()) {
            AddonConfig.INSTANCE.xray = !AddonConfig.INSTANCE.xray;
            NotifyHud.pulse(Lang.s("Xray 透视", "Xray"));
         }
      });
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
         while (meowKey.consumeClick()) {
            AddonConfig.INSTANCE.meowEnabled = !AddonConfig.INSTANCE.meowEnabled;
            RandomMeow.resetTimer();
            NotifyHud.pulse(Lang.s("随机猫叫", "Random Meow"));
         }
      });
      ClientTickEvents.END_CLIENT_TICK.register(RandomMeow::onTick);
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
         while (meowPoolKey.consumeClick()) {
            if (ClientUiAccess.screen(client) == null) {
               ClientUiAccess.setScreen(client, new MeowPoolScreen(null));
            }
         }
      });
   }

   @Override
   @SuppressWarnings({"rawtypes", "unchecked"})
   public LiteralArgumentBuilder<FabricClientCommandSource> command() {
      return                (LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(
                                             "addons"
                                          )
                                          .executes(context -> {
                                             Minecraft.getInstance().execute(() -> ClientUiAccess.setScreen(Minecraft.getInstance(), AddonConfigScreen.create(null)));
                                             return 1;
                                          }))
                                       .then(ClientCommands.literal("hud").executes(context -> {
                                          Minecraft.getInstance().execute(() -> {
                                             Minecraft client = Minecraft.getInstance();
                                             ClientUiAccess.setScreen(client, new HudLayoutScreen(ClientUiAccess.screen(client)));
                                          });
                                          return 1;
                                       })))
                                    .then(
                                       ClientCommands.literal("status")
                                          .executes(
                                             context -> {
                                                Minecraft.getInstance()
                                                   .execute(
                                                      () -> {
                                                         LocalPlayer p = Minecraft.getInstance().player;
                                                         if (p != null) {
                                                            p.sendSystemMessage(
                                                               Component.literal(
                                                                  "§8[csb] §7挖矿闸门：§f"
                                                                     + (PowderNuker.blocked() ? "§c被拦" : "§a放行")
                                                                     + " §8· §7在挖矿：§f"
                                                                     + (PowderNuker.miningActive() ? "§a是" : "§c否")
                                                                     + " §8(§f"
                                                                     + PowderNuker.recentNukeCount()
                                                                     + Lang.s("§8 包/6 秒", "§8 pkt/6s")
                                                                     + ")§8· §7箱：§f"
                                                                     + (AddonConfig.INSTANCE.chestRequireMining ? "§7只在挖矿时开" : "§a任何时候都开")
                                                               )
                                                            );
                                                            p.sendSystemMessage(Component.literal("§8[csb] §b水晶 §8· " + CrystalMiner.tuningReport()));
                                                            p.sendSystemMessage(
                                                               Component.literal(
                                                                  "§8[csb] §7矿工闸门：§f"
                                                                     + (CrystalMiner.blocked() ? "§c被拦 §8(§f手持物不符§8)" : "§a放行")
                                                                     + " §8· §7开关：§f"
                                                                     + (AddonConfig.INSTANCE.crystalRequireTool ? "§a开" : "§c关")
                                                               )
                                                            );
                                                            p.sendSystemMessage(
                                                               Component.literal(
                                                                  "§8[csb] §bXray §8· "
                                                                     + Xray.statusLine()
                                                                     + " §8| §7自动收杆(lasso)：§f"
                                                                     + (AddonConfig.INSTANCE.autoReel ? "§a开" : "§c关")
                                                                     + " §8| §7自动钓鱼：§f"
                                                                     + (AddonConfig.INSTANCE.autoFish ? "§a开" : "§c关")
                                                               )
                                                            );
                                                            Region.send(p);
                                                            p.sendSystemMessage(Component.literal("§8[csb] §d结构 §8· " + StructureScan.statusLine()));
                                                         }
                                                      }
                                                   );
                                                return 1;
                                             }
                                          )
                                    ))
                                 .then(ClientCommands.literal("area").executes(context -> {
                                    Minecraft.getInstance().execute(() -> {
                                       LocalPlayer p = Minecraft.getInstance().player;
                                       if (p != null) {
                                          for (String line : Region.diagnose(Minecraft.getInstance())) {
                                             p.sendSystemMessage(Component.literal(line));
                                          }
                                       }
                                    });
                                    return 1;
                                 })))
                              .then(
                                 ((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(
                                                      "struct"
                                                   )
                                                   .executes(context -> {
                                                      Minecraft.getInstance().execute(() -> {
                                                         LocalPlayer p = Minecraft.getInstance().player;
                                                         if (p != null) {
                                                            for (String line : StructureScan.diagnose(Minecraft.getInstance())) {
                                                               p.sendSystemMessage(Component.literal(line));
                                                            }
                                                         }
                                                      });
                                                      return 1;
                                                   }))
                                                .then(ClientCommands.literal("clear").executes(c -> {
                                                   StructureScan.clear();
                                                   return 1;
                                                })))
                                             .then(
                                                ClientCommands.literal("here")
                                                   .then(ClientCommands.argument("name", StringArgumentType.greedyString()).executes(c -> {
                                                      String name = StringArgumentType.getString(c, "name");
                                                      Minecraft.getInstance().execute(() -> {
                                                         StructureScan.markHere(Minecraft.getInstance(), name);
                                                         LocalPlayer p = Minecraft.getInstance().player;
                                                         if (p != null) {
                                                            p.sendSystemMessage(Component.literal("§8[csb] §d结构 §7已手动标记 §f" + name));
                                                         }
                                                      });
                                                      return 1;
                                                   }))
                                             ))
                                          .then(ClientCommands.literal("scan").executes(c -> {
                                             structScan();
                                             return 1;
                                          })))
                                       .then(ClientCommands.literal("rescan").executes(c -> {
                                          StructureScan.rescan();
                                          Minecraft.getInstance().execute(() -> {
                                             LocalPlayer p = Minecraft.getInstance().player;
                                             if (p != null) {
                                                p.sendSystemMessage(Component.literal("§8[csb] §d结构 §7扫描记忆已清空，接下来会重新扫一遍周围的区块。"));
                                             }
                                          });
                                          return 1;
                                       })))
                                    .then(((LiteralArgumentBuilder)ClientCommands.literal("barrier").executes(c -> {
                                       structBarrier(24);
                                       return 1;
                                    })).then(ClientCommands.argument("radius", IntegerArgumentType.integer(8, 64)).executes(c -> {
                                       structBarrier(IntegerArgumentType.getInteger(c, "radius"));
                                       return 1;
                                    })))
                              ))
                           .then(
                              ((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(
                                                   "profit"
                                                )
                                                .executes(context -> {
                                                   Minecraft.getInstance().execute(() -> {
                                                      LocalPlayer p = Minecraft.getInstance().player;
                                                      if (p != null) {
                                                         for (String l : ProfitTracker.diagnose()) {
                                                            p.sendSystemMessage(Component.literal(l));
                                                         }
                                                      }
                                                   });
                                                   return 1;
                                                }))
                                             .then(ClientCommands.literal("start").executes(c -> {
                                                ProfitTracker.start();
                                                return 1;
                                             })))
                                          .then(ClientCommands.literal("pause").executes(c -> {
                                             ProfitTracker.pause();
                                             return 1;
                                          })))
                                       .then(ClientCommands.literal("reset").executes(c -> {
                                          ProfitTracker.reset();
                                          return 1;
                                       })))
                                    .then(ClientCommands.literal("chat").executes(context -> {
                                       Minecraft.getInstance().execute(() -> {
                                          LocalPlayer p = Minecraft.getInstance().player;
                                          if (p != null) {
                                             for (String l : ProfitTracker.chatDump()) {
                                                p.sendSystemMessage(Component.literal(l));
                                             }
                                          }
                                       });
                                       return 1;
                                    })))
                                 .then(ClientCommands.literal("price").executes(context -> {
                                    BazaarPrices.forceRefresh();
                                    Minecraft.getInstance().execute(() -> {
                                       LocalPlayer p = Minecraft.getInstance().player;
                                       if (p != null) {
                                          p.sendSystemMessage(Component.literal("§8[csb] §7已请求 bazaar 价格，几秒后 §f/csb addons profit §7查看"));
                                       }
                                    });
                                    return 1;
                                 }))
                           ))
                        .then(((LiteralArgumentBuilder)ClientCommands.literal("plot").executes(context -> {
                           Minecraft.getInstance().execute(() -> {
                              LocalPlayer p = Minecraft.getInstance().player;
                              if (p != null) {
                                 for (String line : PlotMenu.diagnose(Minecraft.getInstance())) {
                                    p.sendSystemMessage(Component.literal(line));
                                 }
                              }
                           });
                           return 1;
                        })).then(ClientCommands.literal("tab").executes(c -> {
                           Minecraft.getInstance().execute(() -> {
                              LocalPlayer p = Minecraft.getInstance().player;
                              if (p != null) {
                                 for (String line : PlotMenu.tabReport()) {
                                    p.sendSystemMessage(Component.literal(line));
                                 }
                              }
                           });
                           return 1;
                        }))))
                     .then(((LiteralArgumentBuilder)ClientCommands.literal("probe").executes(context -> {
                        probe(16);
                        return 1;
                     })).then(ClientCommands.argument("radius", IntegerArgumentType.integer(4, 32)).executes(context -> {
                        probe(IntegerArgumentType.getInteger(context, "radius"));
                        return 1;
                     }))))
                  .then(
                     ClientCommands.literal("dump")
                        .executes(
                           context -> {
                              Minecraft.getInstance()
                                 .execute(
                                    () -> {
                                       Minecraft mc = Minecraft.getInstance();
                                       LocalPlayer p = mc.player;
                                       if (p != null && mc.level != null) {
                                          Vec3 eye = p.getEyePosition();
                                          Vec3 to = eye.add(p.getViewVector(1.0F).scale(8.0));
                                          BlockHitResult hit = mc.level.clip(new ClipContext(eye, to, Block.OUTLINE, Fluid.NONE, p));
                                          if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) {
                                             p.sendSystemMessage(Component.literal("§8[csb] §7准星没对着方块"));
                                          } else {
                                             BlockState st = mc.level.getBlockState(hit.getBlockPos());
                                             Identifier id = BuiltInRegistries.BLOCK.getKey(st.getBlock());
                                             p.sendSystemMessage(
                                                Component.literal(
                                                   "§8[csb] §f"
                                                      + id
                                                      + " §8· §7"
                                                      + st.getBlock().getName().getString()
                                                      + " §8· §b"
                                                      + CrystalMiner.describe(st)
                                                      + " §8@ §f"
                                                      + hit.getBlockPos().toShortString()
                                                )
                                             );
                                          }
                                       }
                                    }
                                 );
                              return 1;
                           }
                        )
                  );
   }
}
