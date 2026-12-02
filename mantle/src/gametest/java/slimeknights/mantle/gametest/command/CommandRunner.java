package slimeknights.mantle.gametest.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.netty.buffer.Unpooled;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionSet;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Runs commands on the test server through the real dispatcher and records the messages they send.
 * WHY its own CommandSource: GameTests have no chat to read, so feedback is captured where the command sends it.
 */
final class CommandRunner implements CommandSource {
  private final GameTestHelper helper;
  private final CommandDispatcher<CommandSourceStack> dispatcher;
  private final CommandSourceStack source;
  /** Every message sent to this source, oldest first */
  private final List<Component> messages = new ArrayList<>();

  private CommandRunner(GameTestHelper helper, CommandSourceStack base) {
    this.helper = helper;
    this.dispatcher = helper.getLevel().getServer().getCommands().getDispatcher();
    this.source = base.withSource(this).withLevel(helper.getLevel());
  }

  /** Runs as the server console, which has every permission */
  static CommandRunner console(GameTestHelper helper) {
    return new CommandRunner(helper, helper.getLevel().getServer().createCommandSourceStack());
  }

  /** Runs as the player, with the given permissions */
  static CommandRunner player(GameTestHelper helper, ServerPlayer player, PermissionSet permissions) {
    return new CommandRunner(helper, player.createCommandSourceStack().withPermission(permissions));
  }

  /** Runs a command that must succeed, returning its result */
  int run(String command) {
    messages.clear();
    try {
      return dispatcher.execute(command, source);
    } catch (CommandSyntaxException e) {
      throw new GameTestAssertException(Component.literal("/" + command + " failed: " + e.getMessage()), (int) helper.getTick());
    }
  }

  /** Checks that the command is refused or fails to parse; the error a player would see must also encode */
  boolean fails(String command) {
    messages.clear();
    try {
      dispatcher.execute(command, source);
      return false;
    } catch (CommandSyntaxException e) {
      assertEncodes(ComponentUtils.fromMessage(e.getRawMessage()));
      return true;
    }
  }

  /**
   * Encodes the message as the system chat packet a remote player would receive.
   * WHY: 26.3 only encodes translation arguments that are text, numbers, booleans or components; anything else
   * (an Identifier) makes the server skip the packet, so the player never sees the message.
   */
  private void assertEncodes(Component message) {
    RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
    try {
      ClientboundSystemChatPacket.STREAM_CODEC.encode(buffer, new ClientboundSystemChatPacket(message, false));
    } catch (RuntimeException e) {
      throw new GameTestAssertException(Component.literal("message cannot be sent to a player: " + e.getMessage()), (int) helper.getTick());
    } finally {
      buffer.release();
    }
  }

  /** Gets the last message sent by the command */
  Component lastMessage() {
    helper.assertFalse(messages.isEmpty(), "the command sent no message");
    return messages.getLast();
  }

  /** Gets the translation key of the last message */
  String lastKey() {
    return lastMessage().getContents() instanceof TranslatableContents translatable ? translatable.getKey() : "";
  }

  /** Gets the arguments of the last message, as text */
  List<String> lastArgs() {
    if (lastMessage().getContents() instanceof TranslatableContents translatable) {
      return Arrays.stream(translatable.getArgs()).map(arg -> arg instanceof Component component ? component.getString() : String.valueOf(arg)).toList();
    }
    return List.of();
  }

  /** Gets the text of the last message, including the lines appended after the translated header */
  String lastText() {
    return lastMessage().getString();
  }

  @Override
  public void sendSystemMessage(Component message) {
    assertEncodes(message);
    messages.add(message);
  }

  @Override
  public boolean acceptsSuccess() {
    return true;
  }

  @Override
  public boolean acceptsFailure() {
    return true;
  }

  @Override
  public boolean shouldInformAdmins() {
    return false;
  }
}
