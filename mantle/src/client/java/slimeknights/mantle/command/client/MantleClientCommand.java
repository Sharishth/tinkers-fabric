package slimeknights.mantle.command.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.FileToIdConverter;

import java.util.function.Consumer;

/**
 * Root command for all client commands in mantle.
 * WHY a root of its own: Fabric runs a client command first and only passes an unknown command on to the server,
 * so a client "/mantle" would answer "/mantle tags ..." with an error instead of reaching the server's command.
 */
public class MantleClientCommand {
  /** Name of the root client command */
  public static final String ROOT = "mantle_client";

  private MantleClientCommand() {}

  /** Registers all Mantle client command related content; call once from the client entrypoint */
  public static void init() {
    // TODO(T-73): book and clear_book_cache commands, book suggestions

    // source command suggestions
    ClientSourcesCommand.registerMinecraft("atlases", ClientSourcesCommand.suggestFolder(FileToIdConverter.json("atlases")));
    ClientSourcesCommand.registerMinecraft("blockstates", (context, builder)
      -> SharedSuggestionProvider.suggestResource(BuiltInRegistries.BLOCK.keySet(), builder));
    ClientSourcesCommand.register("item_models", "models/item", ".json", (context, builder)
      -> SharedSuggestionProvider.suggestResource(BuiltInRegistries.ITEM.keySet(), builder));
    // 26.x item model definitions, which pick the model an item renders with
    ClientSourcesCommand.registerMinecraft("items", (context, builder)
      -> SharedSuggestionProvider.suggestResource(BuiltInRegistries.ITEM.keySet(), builder));

    // add command listener
    ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> registerCommand(dispatcher));
  }

  /** Registers a sub command for the root Mantle client command */
  private static void register(LiteralArgumentBuilder<FabricClientCommandSource> root, String name, Consumer<LiteralArgumentBuilder<FabricClientCommandSource>> consumer) {
    LiteralArgumentBuilder<FabricClientCommandSource> subCommand = ClientCommands.literal(name);
    consumer.accept(subCommand);
    root.then(subCommand);
  }

  /** Builds the Mantle client command into the dispatcher */
  private static void registerCommand(CommandDispatcher<FabricClientCommandSource> dispatcher) {
    LiteralArgumentBuilder<FabricClientCommandSource> builder = ClientCommands.literal(ROOT);
    register(builder, "sources", b -> register(b, "assets", ClientSourcesCommand::register));
    dispatcher.register(builder);
  }
}
