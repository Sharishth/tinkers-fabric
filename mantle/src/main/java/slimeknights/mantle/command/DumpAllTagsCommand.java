package slimeknights.mantle.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import slimeknights.mantle.Mantle;
import slimeknights.mantle.command.DumpTagCommand.TagEntrySource;
import slimeknights.mantle.command.argument.TagSource;
import slimeknights.mantle.command.argument.TagSourceArgument;
import slimeknights.mantle.util.JsonHelper;
import slimeknights.mantle.util.TranslationHelper;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Dumps all tags to a folder */
public class DumpAllTagsCommand {
  /** Folder in the server directory receiving dumped data */
  private static final String TAG_DUMP_PATH = "mantle_data_dump";

  /**
   * Registers this sub command with the root command
   * @param subCommand  Command builder
   */
  public static void register(LiteralArgumentBuilder<CommandSourceStack> subCommand) {
    subCommand.requires(Commands.hasPermission(MantleCommand.PERMISSION_EDIT_SPAWN))
              .executes(DumpAllTagsCommand::runAll)
              .then(TagSourceArgument.argument().executes(DumpAllTagsCommand::runType));
  }

  /** Gets the folder receiving dumped data */
  protected static Path getOutputPath(CommandContext<CommandSourceStack> context) {
    return context.getSource().getServer().getFile(TAG_DUMP_PATH);
  }

  /** Dumps all tags to the game directory */
  private static int runAll(CommandContext<CommandSourceStack> context) {
    Path output = getOutputPath(context);
    int tagsDumped = TagSourceArgument.allSources(context).mapToInt(reg -> runForFolder(context, reg, output)).sum();
    // print the output path
    context.getSource().sendSuccess(() -> TranslationHelper.translatable("command.mantle.dump_all_tags.success", GeneratePackHelper.getOutputComponent(output)), true);
    return tagsDumped;
  }

  /** Dumps a single type of tags to the game directory */
  private static int runType(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
    Path output = getOutputPath(context);
    TagSource<?> registry = TagSourceArgument.get(context);
    int result = runForFolder(context, registry, output);
    // print result
    context.getSource().sendSuccess(() -> TranslationHelper.translatable("command.mantle.dump_all_tags.type_success", registry.key().identifier(), GeneratePackHelper.getOutputComponent(output)), true);
    return result;
  }

  /**
   * Dumps every tag of one source
   * @param context   Command context
   * @param registry  Tag source to dump
   * @param output    Dump folder
   * @return  Number of tags saved
   */
  private static int runForFolder(CommandContext<CommandSourceStack> context, TagSource<?> registry, Path output) {
    Map<Identifier,List<TagEntrySource>> foundTags = new HashMap<>();
    ResourceManager manager = context.getSource().getServer().getResourceManager();
    Identifier tagType = registry.key().identifier();

    // iterate all tags from the datapack
    String dataPackFolder = registry.folder();
    for (Map.Entry<Identifier,List<Resource>> entry : manager.listResourceStacks(dataPackFolder, fileName -> fileName.getPath().endsWith(".json")).entrySet()) {
      Identifier resourcePath = entry.getKey();
      Identifier tagId = JsonHelper.localize(resourcePath, dataPackFolder, ".json");
      DumpTagCommand.parseTag(entry.getValue(), foundTags.computeIfAbsent(resourcePath, id -> new ArrayList<>()), tagType, tagId, resourcePath);
    }

    // save all tags
    for (Map.Entry<Identifier, List<TagEntrySource>> entry : foundTags.entrySet()) {
      Identifier location = entry.getKey();
      try {
        DumpTagCommand.saveTag(entry.getValue(), GeneratePackHelper.resolveInside(output, location.getNamespace() + "/" + location.getPath()));
      } catch (CommandSyntaxException e) {
        Mantle.logger.error("Not dumping tag file {}: {}", location, e.getMessage());
      }
    }

    return foundTags.size();
  }
}
