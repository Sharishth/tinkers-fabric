package slimeknights.tconstruct.gametest.world;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.WallSkullBlock;
import slimeknights.tconstruct.world.TinkerHeadType;
import slimeknights.tconstruct.world.TinkerWorld;

/**
 * Checks Tinkers heads render on a real client: every head has a model, and placed heads draw without crashing.
 * WHY a client test: 26.3 only knows vanilla skull types; Mantle's SkullModels mixin supplies the rest (D-28).
 */
public class HeadsClientGameTest implements FabricClientGameTest {
  /** Ticks to let the placed heads reach the client and draw a few frames */
  private static final int RENDER_TICKS = 20;

  @Override
  public void runTest(ClientGameTestContext context) {
    // vanilla would return no model for a Tinkers skull type; the mixin must answer for every head
    for (TinkerHeadType type : TinkerHeadType.values()) {
      boolean hasModel = context.computeOnClient(client -> SkullBlockRenderer.createModel(client.getEntityModels(), type) != null);
      require(hasModel, "no skull model for " + type);
    }

    try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
      singleplayer.getConnection().waitForChunksRender();
      singleplayer.getServer().runOnServer(server -> placeHeads(server.overworld(), server.getPlayerList().getPlayers().getFirst()));
      context.waitTicks(RENDER_TICKS);
      context.takeScreenshot("tconstruct-heads");
      // worn heads go through vanilla's head layer, which uses the same skull models and skins (screenshots for a person)
      for (TinkerHeadType worn : new TinkerHeadType[] {TinkerHeadType.BLAZE, TinkerHeadType.ENDERMAN}) {
        singleplayer.getServer().runOnServer(server -> server.getPlayerList().getPlayers().getFirst()
          .setItemSlot(EquipmentSlot.HEAD, new ItemStack(TinkerWorld.headItems.get(worn))));
        context.runOnClient(client -> client.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(RENDER_TICKS);
        context.takeScreenshot("tconstruct-worn-" + worn.getSerializedName());
      }
      context.runOnClient(client -> client.options.setCameraType(CameraType.FIRST_PERSON));
    }
  }

  /** Places every standing head in a row in front of the player, plus one wall head of each kind on a stone wall behind them */
  private static void placeHeads(ServerLevel level, ServerPlayer player) {
    // face south (+Z), looking slightly down at the row
    player.connection.teleport(player.getX(), player.getY(), player.getZ(), 0, 20);
    BlockPos origin = player.blockPosition().south(3);
    TinkerHeadType[] types = TinkerHeadType.values();
    for (int i = 0; i < types.length; i++) {
      BlockPos pos = origin.east(i - types.length / 2);
      level.setBlockAndUpdate(pos, TinkerWorld.heads.get(types[i]).defaultBlockState());
      BlockPos wallPos = pos.south().above();
      level.setBlockAndUpdate(wallPos.south(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
      level.setBlockAndUpdate(wallPos, TinkerWorld.wallHeads.get(types[i]).defaultBlockState().setValue(WallSkullBlock.FACING, Direction.NORTH));
    }
  }

  /** Fails the test with a message when the condition is false */
  private static void require(boolean condition, String message) {
    if (!condition) {
      throw new AssertionError(message);
    }
  }
}
