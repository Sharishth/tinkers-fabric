package slimeknights.mantle.command.client;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import slimeknights.mantle.command.SourcesCommand;
import slimeknights.mantle.command.SourcesCommand.SourceFolder;

import java.util.ArrayList;
import java.util.List;

/** Command to list all sources for a file in a resource pack */
public class ClientSourcesCommand {
  /** List of subcommands to add */
  private static final List<SourceFolder<FabricClientCommandSource>> FOLDERS = new ArrayList<>();

  private ClientSourcesCommand() {}

  /** Registers this command with the builder */
  public static void register(LiteralArgumentBuilder<FabricClientCommandSource> subCommand) {
    subCommand.then(ClientCommands.literal("path")
      .then(ClientCommands.argument("path", IdentifierArgument.id())
        .executes(context -> run(context, context.getArgument("path", Identifier.class)))));
    for (SourceFolder<FabricClientCommandSource> source : FOLDERS) {
      subCommand.then(ClientCommands.literal(source.argument())
        .then(ClientCommands.argument("id", IdentifierArgument.id()).suggests(source.suggestionProvider())
          .executes(context -> run(context, source.path(context.getArgument("id", Identifier.class))))));
    }
  }

  /** Lists the resource packs holding the file at the given path */
  private static int run(CommandContext<FabricClientCommandSource> context, Identifier path) throws CommandSyntaxException {
    FabricClientCommandSource source = context.getSource();
    List<String> packs = SourcesCommand.findSources(source.getClient().getResourceManager(), path);
    source.sendFeedback(SourcesCommand.sourcesMessage(path, packs));
    return packs.size();
  }


  /* Registering interesting folders */

  /** Creates a suggestion provider that suggests any file id in a resource pack folder */
  public static SuggestionProvider<FabricClientCommandSource> suggestFolder(FileToIdConverter converter) {
    return (context, builder) -> SharedSuggestionProvider.suggestResource(
      converter.listMatchingResources(context.getSource().getClient().getResourceManager()).keySet().stream().map(converter::fileToId), builder);
  }

  /** Suggests values for the given folder */
  public static void register(String argument, String folder, String extension, SuggestionProvider<FabricClientCommandSource> suggestionProvider) {
    FOLDERS.add(new SourceFolder<>(argument, folder, extension, suggestionProvider));
  }

  /** Suggests values for a folder of JSON files, using the folder as the argument name */
  public static void registerMinecraft(String folder, SuggestionProvider<FabricClientCommandSource> suggestionProvider) {
    register(folder, folder, ".json", suggestionProvider);
  }
}
