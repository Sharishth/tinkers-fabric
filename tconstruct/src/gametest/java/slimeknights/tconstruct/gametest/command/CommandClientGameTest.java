package slimeknights.tconstruct.gametest.command;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Objects;

/**
 * Runs Mantle's client command in a real client, and a server command typed by that client.
 * Covers what server GameTests cannot: the client entrypoint registering /mantle_client, the client resource manager,
 * and Fabric passing /mantle on to the server while a client command root exists.
 */
public class CommandClientGameTest implements FabricClientGameTest {
  /** Food level the server command sets; the default is 20 */
  private static final int TEST_HUNGER = 3;

  @Override
  public void runTest(ClientGameTestContext context) {
    // commands allowed, so the host has the permission /mantle hunger needs
    try (TestSingleplayerContext singleplayer = context.worldBuilder().adjustSettings(settings -> settings.setAllowCommands(true)).create()) {
      singleplayer.getConnection().waitForChunksRender();
      checkClientSources(context);
      checkServerCommandFromClient(context, singleplayer.getServer());
    }
  }

  /** Runs a client command as the local player and returns its result */
  private static int runClientCommand(ClientGameTestContext context, String command) throws CommandSyntaxException {
    return context.computeOnClient(client -> {
      ClientPacketListener connection = Objects.requireNonNull(client.getConnection(), "client is in a world");
      // WHY through Object: Fabric adds FabricClientCommandSource to the suggestion provider with a mixin, at runtime only
      FabricClientCommandSource source = (FabricClientCommandSource) (Object) connection.getSuggestionsProvider();
      return ClientCommands.getActiveDispatcher().execute(command, source);
    });
  }

  /** The client command lists the resource packs holding an asset */
  private static void checkClientSources(ClientGameTestContext context) {
    try {
      require(runClientCommand(context, "mantle_client sources assets path minecraft:lang/en_us.json") >= 1, "vanilla holds en_us.json");
      require(runClientCommand(context, "mantle_client sources assets blockstates minecraft:stone") >= 1, "vanilla holds the stone blockstate");
      require(runClientCommand(context, "mantle_client sources assets items minecraft:stick") >= 1, "vanilla holds the stick item model definition");
    } catch (CommandSyntaxException e) {
      throw new AssertionError("client command failed: " + e.getMessage(), e);
    }
    boolean missingFails;
    try {
      runClientCommand(context, "mantle_client sources assets path tconstruct:missing.json");
      missingFails = false;
    } catch (CommandSyntaxException e) {
      missingFails = true;
    }
    require(missingFails, "a missing asset fails");
  }

  /** A /mantle command typed on the client reaches the server's command, not the client root */
  private static void checkServerCommandFromClient(ClientGameTestContext context, TestServerContext server) {
    context.runOnClient(client -> Objects.requireNonNull(client.getConnection()).sendCommand("mantle hunger set @s " + TEST_HUNGER));
    server.waitFor(s -> onlyPlayer(s).getFoodData().getFoodLevel() == TEST_HUNGER);
  }

  /** Gets the single player */
  private static ServerPlayer onlyPlayer(MinecraftServer server) {
    return server.getPlayerList().getPlayers().getFirst();
  }

  /** Fails the test with a message when the condition is false */
  private static void require(boolean condition, String message) {
    if (!condition) {
      throw new AssertionError(message);
    }
  }
}
