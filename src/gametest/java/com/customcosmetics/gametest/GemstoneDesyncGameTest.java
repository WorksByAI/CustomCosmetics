// SPDX-License-Identifier: AGPL-3.0-or-later
package com.customcosmetics.gametest;

import com.customcosmetics.config.ConfigManager;
import com.customcosmetics.features.gameplay.GameplayModule;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class GemstoneDesyncGameTest implements FabricClientGameTest {
 public void runTest(ClientGameTestContext context) {
  context.runOnClient(client -> {
   ConfigManager.offlineMode = true;
   ConfigManager.syncEnabled = false;
  });
  try (var world = context.worldBuilder().create()) {
   context.waitTicks(2);
   checkGemstoneDesync(context);
  } catch (ReflectiveOperationException error) {
   throw new AssertionError("Could not set the SkyBlock location for the gemstone test", error);
  }
 }

 private static void checkGemstoneDesync(ClientGameTestContext context) throws ReflectiveOperationException {
  context.runOnClient(client -> {
   var sessionField = Class.forName("com.customcosmetics.features.waypoint.WaypointWorld").getDeclaredField("SESSION");
   sessionField.setAccessible(true);
   var session = sessionField.get(null);
   var location = session.getClass().getDeclaredMethod("location", Object.class, String.class, String.class);
   var reset = session.getClass().getDeclaredMethod("reset", Object.class);
   location.setAccessible(true);
   reset.setAccessible(true);

   var level = client.level;
   var connection = client.getConnection();
   var panePos = client.player.blockPosition().above(4);
   var gemPos = panePos.east();
   var original = Blocks.STAINED_GLASS_PANE.pick(DyeColor.RED).defaultBlockState()
       .setValue(BlockStateProperties.EAST, true);
   var glass = Blocks.STAINED_GLASS.pick(DyeColor.RED).defaultBlockState();
   var air = Blocks.AIR.defaultBlockState();
   int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
   var savedModules = ConfigManager.gameplayModules;
   boolean savedConfirmed = ConfigManager.gameplayPanelConfirmed;
   try {
    ConfigManager.gameplayPanelConfirmed = true;
    ConfigManager.gameplayModules = java.util.Set.of(GameplayModule.NO_GEMSTONE_DESYNC.name());
    if (GameplayModule.NO_GEMSTONE_DESYNC.category != GameplayModule.Category.RENDER) {
     throw new AssertionError("No Gemstone Desync is outside Render");
    }
    location.invoke(session, connection, "SKYBLOCK", "hub");
    level.setServerVerifiedBlockState(panePos, original, flags);
    level.setServerVerifiedBlockState(gemPos, glass, flags);
    level.setServerVerifiedBlockState(gemPos, air, flags);
    if (level.getBlockState(panePos) != original) throw new AssertionError("Refreshed a pane outside the supported areas");

    location.invoke(session, connection, "SKYBLOCK", "crystal_hollows");
    level.setServerVerifiedBlockState(gemPos, glass, flags);
    level.setServerVerifiedBlockState(gemPos, air, flags);
    checkGemstonePane(level.getBlockState(panePos));

    level.setBlock(panePos, original, flags);
    level.setBlock(gemPos, glass, flags);
    level.setBlock(gemPos, air, Block.UPDATE_CLIENTS);
    checkGemstonePane(level.getBlockState(panePos));
    System.out.println("GEMSTONE_DESYNC_OK");
   } finally {
    reset.invoke(session, connection);
    ConfigManager.gameplayModules = savedModules;
    ConfigManager.gameplayPanelConfirmed = savedConfirmed;
    level.setBlock(panePos, air, flags);
   }
  });
 }

 private static void checkGemstonePane(net.minecraft.world.level.block.state.BlockState state) {
  if (!state.getValue(BlockStateProperties.NORTH) || !state.getValue(BlockStateProperties.EAST)
      || !state.getValue(BlockStateProperties.SOUTH) || !state.getValue(BlockStateProperties.WEST)) {
   throw new AssertionError("Breaking adjacent gemstone glass did not refresh the pane shape: " + state);
  }
 }
}
