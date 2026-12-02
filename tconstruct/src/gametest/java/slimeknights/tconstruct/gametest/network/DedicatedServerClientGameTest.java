package slimeknights.tconstruct.gametest.network;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Predicate;

/**
 * A real client joins a real dedicated server, so every packet is encoded: the command tree with Mantle's argument
 * type, command messages (A-008), copy-to-clipboard paths (A-005), and soulbound items across death and respawn.
 * Skipped without the Minecraft EULA: the dedicated server only starts with it (scripts set it from TF_ACCEPT_EULA=1).
 */
public class DedicatedServerClientGameTest implements FabricClientGameTest {
  private static final Logger LOGGER = LogManager.getLogger("DedicatedServerClientGameTest");
  /** Game messages the client received, oldest first */
  private static final List<Component> RECEIVED = new CopyOnWriteArrayList<>();

  @Override
  public void runTest(ClientGameTestContext context) {
    if (!eulaAccepted()) {
      LOGGER.warn("Skipped: the Minecraft EULA is not accepted for client game tests (set TF_ACCEPT_EULA=1 if you accept it)");
      return;
    }
    ClientReceiveMessageEvents.GAME.register((message, overlay) -> RECEIVED.add(message));
    try (TestDedicatedServerContext server = context.worldBuilder().createServer();
         TestDedicatedServerConnection connection = server.connect()) {
      connection.waitForChunksRender();
      String name = server.computeOnServer(server1 -> onlyPlayer(server1).getName().getString());
      server.runCommand("op " + name);
      connection.waitForClientboundPackets();

      checkTagMessage(context);
      checkGeneratedPackMessage(context);
      checkSoulboundRespawn(context, server, name);
    }
  }

  /** Reads eula.txt from the run folder, where Loom writes it when the build accepts the EULA */
  private static boolean eulaAccepted() {
    try {
      return Files.readAllLines(Path.of("eula.txt")).stream().anyMatch(line -> line.trim().equals("eula=true"));
    } catch (IOException e) {
      return false;
    }
  }

  /** Sends a command as the client player */
  private static void sendCommand(ClientGameTestContext context, String command) {
    context.runOnClient(client -> Objects.requireNonNull(client.getConnection(), "client is connected").sendCommand(command));
  }

  /** Waits until the client received a game message matching the check */
  private static void waitForMessage(ClientGameTestContext context, Predicate<Component> check) {
    context.waitFor(client -> RECEIVED.stream().anyMatch(check));
  }

  /** A tag listing with id arguments reaches the remote client (A-008) */
  private static void checkTagMessage(ClientGameTestContext context) {
    RECEIVED.clear();
    sendCommand(context, "mantle tags view minecraft:item minecraft:logs");
    waitForMessage(context, message -> message.getString().contains("minecraft:oak_log"));
  }

  /** A generated pack message keeps its copy-to-clipboard paths over the network (A-005) */
  private static void checkGeneratedPackMessage(ClientGameTestContext context) {
    RECEIVED.clear();
    sendCommand(context, "mantle tags add minecraft:item mantle:soulbound minecraft:compass");
    waitForMessage(context, DedicatedServerClientGameTest::hasCopyClick);
  }

  /** Checks the component, its siblings and its translation arguments for a copy click event */
  private static boolean hasCopyClick(Component component) {
    if (component.getStyle().getClickEvent() instanceof ClickEvent.CopyToClipboard) {
      return true;
    }
    if (component.getSiblings().stream().anyMatch(DedicatedServerClientGameTest::hasCopyClick)) {
      return true;
    }
    if (component.getContents() instanceof TranslatableContents translatable) {
      for (Object arg : translatable.getArgs()) {
        if (arg instanceof Component argComponent && hasCopyClick(argComponent)) {
          return true;
        }
      }
    }
    return false;
  }

  /** The generated pack makes compasses soulbound; one survives a death and a respawn over the network */
  private static void checkSoulboundRespawn(ClientGameTestContext context, TestDedicatedServerContext server, String name) {
    server.runCommand("reload");
    server.waitFor(s -> s.getPackRepository().getSelectedIds().contains("file/SlimeKnightsGenerated"));
    server.runCommand("give " + name + " minecraft:compass");
    server.waitFor(s -> onlyPlayer(s).getInventory().contains(stack -> stack.is(Items.COMPASS)));
    server.runCommand("kill " + name);
    context.waitFor(client -> client.player != null && client.player.isDeadOrDying());
    context.runOnClient(client -> Objects.requireNonNull(client.player).respawn());
    server.waitFor(s -> {
      ServerPlayer player = onlyPlayer(s);
      return player.isAlive() && player.getInventory().contains(stack -> stack.is(Items.COMPASS));
    });
    context.waitFor(client -> client.player != null && client.player.getInventory().contains(stack -> stack.is(Items.COMPASS)));
  }

  /** Gets the single player */
  private static ServerPlayer onlyPlayer(MinecraftServer server) {
    return server.getPlayerList().getPlayers().getFirst();
  }
}
