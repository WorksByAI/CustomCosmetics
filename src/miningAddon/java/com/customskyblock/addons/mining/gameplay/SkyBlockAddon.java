// SPDX-License-Identifier: CC0-1.0
package com.customskyblock.addons.mining.gameplay;

import com.customcosmetics.compatibility.ClientUiAccess;
import com.customcosmetics.config.ConfigManager;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.customcosmetics.features.gameplay.AddonSettings;
import com.customcosmetics.features.gameplay.CheatingAddon;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import com.customcosmetics.features.shortcuts.CsbKeybinds;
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
   private static final Category CSB_ADDON_CATEGORY = Category.register(Identifier.fromNamespaceAndPath("csb_nearby_mining", "category"));

   public static KeyMapping openConfigKey;
   public static KeyMapping ungrabMouseKey;
   public static KeyMapping toggleChestKey;
   public static KeyMapping toggleChestEspKey;
   public static KeyMapping toggleRadarKey;
   public static KeyMapping toggleNukerKey;
   public static KeyMapping toggleSoftNukerKey;
   public static KeyMapping dwarvenMinerKey;
   public static KeyMapping gemMinerKey;
   public static KeyMapping oreMinerKey;
   public static KeyMapping metalMinerKey;
   public static KeyMapping xrayKey;
   public static KeyMapping autoFishKey;

   private static KeyMapping registerKey(String id) {
      return CsbKeybinds.register(id, InputConstants.UNKNOWN.getValue(), CSB_ADDON_CATEGORY);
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

   static final String DISPLAY_NAME = "Experimental Features";
   static final String GEMSTONE_POWDER_MACRO = "Gemstone Powder Macro";
   static final String BLOCK_MINER = "Block Miner";

   static final String MITHRIL_MINER = "Mithril Miner";
   static final String GEMSTONE_MINER = "Gemstone Miner";
   static final String ORE_MINER = "Ore Miner";
   static final String METAL_MINER = "Metal Miner";

   @Override public String name() { return DISPLAY_NAME; }

   static void clearQueuedMiningToggles() {
      for (var key : new KeyMapping[]{toggleNukerKey, toggleSoftNukerKey, dwarvenMinerKey, gemMinerKey, oreMinerKey, metalMinerKey}) {
         if (key != null) while (key.consumeClick()) { }
      }
   }
   @Override public List<AddonSettings.Category> categories() { return AddonConfigScreen.categories(); }
   @Override public void saveSettings() { AddonConfig.save(); }

   @Override public List<Hud> huds() {
      return List.of(new Hud(AddonHud.RADAR, AddonHud.RADAR::render));
   }

   private static void migrateHiddenMiningModules() {
      var hidden = new HashSet<>(ConfigManager.enabledModulesHidden);
      Map.of("Dwarven Miner", MITHRIL_MINER, "Mithril", MITHRIL_MINER,
             "Gem Miner", GEMSTONE_MINER, "Gemstone", GEMSTONE_MINER, "Ore", ORE_MINER, "Metal", METAL_MINER,
             "Powder Nuker", GEMSTONE_POWDER_MACRO, "Soft Block Nuker", BLOCK_MINER, "Block Nuker", BLOCK_MINER)
         .forEach((previous, current) -> {
            if (hidden.remove(previous)) hidden.add(current);
         });
      if (!hidden.equals(ConfigManager.enabledModulesHidden)) {
         ConfigManager.enabledModulesHidden = Set.copyOf(hidden);
         ConfigManager.requestSave();
      }
   }

   @Override public List<ModuleStatus> modules() {
      var cfg = AddonConfig.INSTANCE;
      var other = com.customcosmetics.features.gameplay.GameplayModule.Category.OTHER;
      var render = com.customcosmetics.features.gameplay.GameplayModule.Category.RENDER;
      return List.of(
         new ModuleStatus("Ungrab Mouse", other, () -> cfg.ungrabMouse),
         new ModuleStatus(GEMSTONE_POWDER_MACRO, other, () -> cfg.powderNuker),
         new ModuleStatus("Open Chests", other, cfg::openChestsActive),
         new ModuleStatus(BLOCK_MINER, other, () -> cfg.softBlockNuker),
         new ModuleStatus(MITHRIL_MINER, other, () -> cfg.dwarvenMiner),
         new ModuleStatus(GEMSTONE_MINER, other, () -> cfg.gemMiner),
         new ModuleStatus(ORE_MINER, other, () -> cfg.oreMiner),
         new ModuleStatus(METAL_MINER, other, () -> cfg.metalMiner),
         new ModuleStatus("Auto Fish", other, () -> cfg.autoFish),
         new ModuleStatus("Xray", render, () -> cfg.xray),
         new ModuleStatus("Chest ESP", render, () -> cfg.chestEsp),
         new ModuleStatus("Player Radar", render, () -> cfg.playerRadar));
   }

   @Override public void init() {
      AddonConfig.load();
      migrateHiddenMiningModules();
      ChestEsp.register();
      PowderNuker.register();
      MiningTargetOutline.register();
      toggleSoftNukerKey = registerKey("key.csb_nearby_mining.toggle_soft_nuker");
      dwarvenMinerKey = registerKey("key.csb_nearby_mining.dwarven_miner");
      gemMinerKey = registerKey("key.csb_nearby_mining.gem_miner");
      oreMinerKey = registerKey("key.csb_nearby_mining.ore_miner");
      metalMinerKey = registerKey("key.csb_nearby_mining.metal_miner");
      xrayKey = registerKey("key.csb_nearby_mining.xray");
      autoFishKey = registerKey("key.csb_nearby_mining.auto_fish");
      toggleNukerKey = registerKey("key.csb_nearby_mining.toggle_nuker");
      toggleChestEspKey = registerKey("key.csb_nearby_mining.toggle_chest_esp");
      toggleRadarKey = registerKey("key.csb_nearby_mining.toggle_radar");
      openConfigKey = registerKey("key.csb_nearby_mining.open_config");
      ungrabMouseKey = registerKey("key.csb_nearby_mining.toggle_ungrab_mouse");
      toggleChestKey = registerKey("key.csb_nearby_mining.toggle_chest");
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
         while (openConfigKey.consumeClick()) {
            if (ClientUiAccess.screen(client) == null) {
               ClientUiAccess.setScreen(client, AddonConfigScreen.create(null));
            }
         }

         while (toggleChestEspKey.consumeClick()) {
            AddonConfig.INSTANCE.chestEsp = !AddonConfig.INSTANCE.chestEsp;
         }



         while (toggleRadarKey.consumeClick()) {
            AddonConfig.INSTANCE.playerRadar = !AddonConfig.INSTANCE.playerRadar;
         }


      });
      ClientTickEvents.START_CLIENT_TICK.register(MiningLanding::update);
      ClientTickEvents.END_CLIENT_TICK.register(MiningLanding::update);
      ClientTickEvents.START_CLIENT_TICK.register(SkyBlockAddon::handleMiningKeys);
      ClientTickEvents.END_CLIENT_TICK.register(SkyBlockAddon::handleMiningKeys);
      ClientTickEvents.END_CLIENT_TICK.register(MiningAttack::beginTick);
      ClientTickEvents.END_CLIENT_TICK.register(MiningStats::tick);
      ClientTickEvents.END_CLIENT_TICK.register(PowderNuker::onTick);
      ClientTickEvents.END_CLIENT_TICK.register(ChestEsp::onTick);
      ClientTickEvents.END_CLIENT_TICK.register(client -> {
         while (autoFishKey.consumeClick()) {
            if (client.player == null || ClientUiAccess.screen(client) != null || ClientUiAccess.hasOverlay(client)) continue;
            AddonConfig.INSTANCE.autoFish = !AddonConfig.INSTANCE.autoFish;
            AddonConfig.save();
         }
         AutoFish.onTick(client);
      });
      ClientTickEvents.END_CLIENT_TICK.register(Xray::onTick);
      ClientTickEvents.END_CLIENT_TICK.register(Region::onTick);
      ClientTickEvents.END_CLIENT_TICK.register(SoftBlockNuker::onTick);
      ClientTickEvents.START_CLIENT_TICK.register(CrystalMiner::onPreTick);
      ClientTickEvents.END_CLIENT_TICK.register(CrystalMiner::onTick);
      ClientTickEvents.END_CLIENT_TICK.register(MiningAttack::finishTick);
      ClientTickEvents.END_CLIENT_TICK.register(client -> {
         while (ungrabMouseKey.consumeClick()) {
            if (client.player == null || ClientUiAccess.screen(client) != null || ClientUiAccess.hasOverlay(client)) continue;
            AddonConfig.INSTANCE.ungrabMouse = !AddonConfig.INSTANCE.ungrabMouse;
            AddonConfig.save();
         }
         AddonMouse.tick(client);
      });
      ClientTickEvents.END_CLIENT_TICK.register(client -> {
         while (xrayKey.consumeClick()) AddonConfig.INSTANCE.xray = !AddonConfig.INSTANCE.xray;
      });
   }

   private static void handleMiningKeys(Minecraft client) {
      var config = AddonConfig.INSTANCE;
      while (toggleNukerKey.consumeClick()) {
         config.powderNuker = !config.powderNuker;
         if (!config.powderNuker) PowderNuker.stop(client);
      }
      while (toggleChestKey.consumeClick()) {
         if (!config.powderNuker) continue;
         config.powderOpenChest = !config.powderOpenChest;
         if (!config.powderOpenChest) PowderChests.pause();
      }
      while (toggleSoftNukerKey.consumeClick()) {
         config.softBlockNuker = !config.softBlockNuker;
         if (!config.softBlockNuker) SoftBlockNuker.reset();
      }
      boolean stoppedMiner = false;
      while (dwarvenMinerKey.consumeClick()) {
         config.dwarvenMiner = !config.dwarvenMiner;
         stoppedMiner |= !config.dwarvenMiner;
      }
      while (gemMinerKey.consumeClick()) {
         config.gemMiner = !config.gemMiner;
         stoppedMiner |= !config.gemMiner;
      }
      while (oreMinerKey.consumeClick()) {
         config.oreMiner = !config.oreMiner;
         stoppedMiner |= !config.oreMiner;
      }
      while (metalMinerKey.consumeClick()) {
         config.metalMiner = !config.metalMiner;
         stoppedMiner |= !config.metalMiner;
      }
      if (stoppedMiner) CrystalMiner.reset();
   }

   @Override
   @SuppressWarnings({"rawtypes", "unchecked"})
   public LiteralArgumentBuilder<FabricClientCommandSource> command() {
      return                (LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)ClientCommands.literal(
                                             "addons"
                                          )
                                          .executes(context -> {
                                             Minecraft.getInstance().execute(() -> ClientUiAccess.setScreen(Minecraft.getInstance(), AddonConfigScreen.create(null)));
                                             return 1;
                                          }))
                                       .then(ClientCommands.literal("hud").executes(context -> {
                                          Minecraft.getInstance().execute(() -> {
                                             Minecraft client = Minecraft.getInstance();
                                             ClientUiAccess.setScreen(client, new com.customcosmetics.gui.HudLayoutEditor(ClientUiAccess.screen(client),true));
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
                                                                  "§8[csb] §7Mining status: §f"
                                                                     + (PowderNuker.blocked() ? "§cBlocked" : "§aReady")
                                                                     + " §8· §7Mining: §f"
                                                                     + (PowderNuker.miningActive() ? "§aYes" : "§cNo")
                                                                     + " §8(§f"
                                                                     + PowderNuker.recentNukeCount()
                                                                     + "§8 pkt/6s"
                                                                     + ")§8· §7Chests: §f"
                                                                     + (AddonConfig.INSTANCE.chestRequireMining ? "§7While mining" : "§aAlways")
                                                               )
                                                            );
                                                            p.sendSystemMessage(Component.literal("§8[csb] §bGemstone §8· " + CrystalMiner.tuningReport()));
                                                            p.sendSystemMessage(
                                                               Component.literal(
                                                                  "§8[csb] §7Miner status: §f"
                                                                     + (CrystalMiner.blocked() ? "§cBlocked §8(§fwrong held item§8)" : "§aReady")
                                                                     + " §8· §7Tools only: §f"
                                                                     + (AddonConfig.INSTANCE.crystalRequireTool ? "§aOn" : "§cOff")
                                                               )
                                                            );
                                                            p.sendSystemMessage(
                                                               Component.literal(
                                                                  "§8[csb] §bXray §8· "
                                                                     + Xray.statusLine()
                                                                     + " §8| §7Auto Fish: §f"
                                                                     + (AddonConfig.INSTANCE.autoFish ? "§aOn" : "§cOff")
                                                               )
                                                            );
                                                            Region.send(p);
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
                                             p.sendSystemMessage(Component.literal("§8[csb] §7No block under the crosshair."));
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
