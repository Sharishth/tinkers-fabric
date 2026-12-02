package slimeknights.mantle.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import slimeknights.mantle.Mantle;
import slimeknights.mantle.util.TranslationHelper;

import java.util.ArrayList;
import java.util.List;

/** Command to list all sources for a file in a datapack */
public class SourcesCommand {
  /** Error on invalid item or tag ID */
  public static final DynamicCommandExceptionType NOT_FOUND = new DynamicCommandExceptionType(id -> Mantle.makeComponent("command", "sources.not_found", id));
  /** Shown for a pack without a name */
  private static final String UNNAMED_PACK = "<unnamed>";
  /** List of subcommands to add */
  private static final List<SourceFolder<CommandSourceStack>> FOLDERS = new ArrayList<>();

  /** Registers this command with the builder */
  public static void register(LiteralArgumentBuilder<CommandSourceStack> subCommand) {
    subCommand.requires(Commands.hasPermission(MantleCommand.PERMISSION_EDIT_SPAWN));
    subCommand.then(Commands.literal("path")
      .then(Commands.argument("path", IdentifierArgument.id())
        .executes(context -> run(context, context.getSource().getServer().getResourceManager(), IdentifierArgument.getId(context, "path")))));
    for (SourceFolder<CommandSourceStack> source : FOLDERS) {
      subCommand.then(Commands.literal(source.argument)
        .then(Commands.argument("id", IdentifierArgument.id()).suggests(source.suggestionProvider)
          .executes(context -> run(context, context.getSource().getServer().getResourceManager(), source.path(IdentifierArgument.getId(context, "id"))))));
    }
  }

  /** Runs for the given folder and extension */
  public static int run(CommandContext<CommandSourceStack> context, ResourceManager manager, String folder, Identifier id, String extension) throws CommandSyntaxException {
    return run(context, manager, filePath(folder, id, extension));
  }

  /** Runs for the given ID and resource manager */
  public static int run(CommandContext<CommandSourceStack> context, ResourceManager manager, Identifier path) throws CommandSyntaxException {
    List<String> packs = findSources(manager, path);
    context.getSource().sendSuccess(() -> sourcesMessage(path, packs), true);
    return packs.size();
  }

  /**
   * Lists the packs holding a file, lowest priority first
   * @param manager  Resource manager to search
   * @param path     File path including folder and extension
   * @return  Pack ids, never empty
   * @throws CommandSyntaxException  If no pack holds the file
   */
  public static List<String> findSources(ResourceManager manager, Identifier path) throws CommandSyntaxException {
    List<String> packs = manager.getResourceStack(path).stream().map(Resource::sourcePackId).toList();
    if (packs.isEmpty()) {
      throw NOT_FOUND.create(path);
    }
    return packs;
  }

  /** Builds the message listing each pack holding the file */
  public static Component sourcesMessage(Identifier path, List<String> packs) {
    MutableComponent component = TranslationHelper.translatable("command.mantle.sources.success", path);
    for (String pack : packs) {
      component.append(Component.literal("\n* " + (pack.isEmpty() ? UNNAMED_PACK : pack)));
    }
    return component;
  }

  /** Gets the file path for an id in a folder */
  public static Identifier filePath(String folder, Identifier id, String extension) {
    return id.withPath(folder + '/' + id.getPath() + extension);
  }


  /* Registering interesting folders */

  /** Creates a suggestion provider that suggests any value in a data pack folder */
  public static SuggestionProvider<CommandSourceStack> suggestFolder(FileToIdConverter converter) {
    return (context, builder) -> SharedSuggestionProvider.suggestResource(
      converter.listMatchingResources(context.getSource().getServer().getResourceManager()).keySet().stream().map(converter::fileToId), builder);
  }

  /**
   * Helper to allow adding custom folders to the sources command
   * @param <S>  Command source type: the server's, or the client's for asset folders
   */
  public record SourceFolder<S>(String argument, String folder, String extension, SuggestionProvider<S> suggestionProvider) {
    /** Gets the file path for an id in this folder */
    public Identifier path(Identifier id) {
      return filePath(folder, id, extension);
    }
  }

  /** Suggests value for the given folder */
  public static void register(String argument, String folder, String extension, SuggestionProvider<CommandSourceStack> suggestionProvider) {
    FOLDERS.add(new SourceFolder<>(argument, folder, extension, suggestionProvider));
  }

  /** Suggests values using the passed suggestion provider */
  public static void register(String folder, SuggestionProvider<CommandSourceStack> suggestionProvider) {
    register(folder, folder, ".json", suggestionProvider);
  }
}
