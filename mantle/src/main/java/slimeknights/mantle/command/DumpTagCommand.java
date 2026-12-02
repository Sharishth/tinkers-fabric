package slimeknights.mantle.command;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagEntry;
import net.minecraft.tags.TagFile;
import slimeknights.mantle.Mantle;
import slimeknights.mantle.command.argument.TagSource;
import slimeknights.mantle.command.argument.TagSourceArgument;
import slimeknights.mantle.util.JsonHelper;
import slimeknights.mantle.util.TranslationHelper;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Command that dumps a tag into a JSON object */
public class DumpTagCommand {
  protected static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
  /**
   * JSON key Fabric reads for entries a pack removes from a tag.
   * WHY: vanilla 26.x tag files cannot remove entries; Fabric's tag API adds this key (Forge used "remove").
   */
  public static final String FABRIC_REMOVE = "fabric:remove";

  /**
   * Registers this sub command with the root command
   * @param subCommand  Command builder
   */
  public static void register(LiteralArgumentBuilder<CommandSourceStack> subCommand) {
    subCommand.requires(Commands.hasPermission(MantleCommand.PERMISSION_EDIT_SPAWN))
      .then(Action.LOG.build())
      .then(Action.SAVE.build())
      .then(Action.SOURCES.build());
  }

  private enum Action {
    SAVE, LOG, SOURCES;

    /** Builds the command for this action */
    public ArgumentBuilder<CommandSourceStack, ?> build() {
      return Commands.literal(name().toLowerCase(Locale.ROOT))
        .then(TagSourceArgument.argument().then(TagSourceArgument.tagArgument("name")
          .executes(context -> run(context, this))));
    }
  }

  /**
   * One tag entry and the pack it came from.
   * WHY not vanilla's TagLoader.EntryWithSource: 26.x dropped its remove flag, but Fabric packs can still remove entries.
   * @param entry   Tag entry
   * @param source  Id of the pack that added or removed the entry
   * @param remove  True if the pack removes the entry
   */
  public record TagEntrySource(TagEntry entry, String source, boolean remove) {}

  /**
   * Runs the dump-tag command
   *
   * @param context  Tag context
   * @return  Integer return
   * @throws CommandSyntaxException  If invalid values are passed
   */
  private static int run(CommandContext<CommandSourceStack> context, Action action) throws CommandSyntaxException {
    return runGeneric(context, TagSourceArgument.get(context), action);
  }

  /** Parses a tag from the resource list, applying each pack in order */
  public static void parseTag(List<Resource> resources, List<TagEntrySource> list, Identifier regName, Identifier tagName, Identifier path) {
    for (Resource resource : resources) {
      String packId = resource.sourcePackId();
      try (Reader reader = resource.openAsReader()) {
        TagFile tagfile = JsonHelper.parse(TagFile.CODEC, reader);
        if (tagfile.replace()) {
          list.clear();
        }
        tagfile.entries().forEach(tag -> list.add(new TagEntrySource(tag, packId, false)));
        tagfile.remove().forEach(tag -> list.add(new TagEntrySource(tag, packId, true)));
      } catch (RuntimeException | IOException ex) {
        // failed to parse
        Mantle.logger.error("Couldn't read {} tag list {} from {} in data pack {}", regName, tagName, path, packId, ex);
      }
    }
  }

  /**
   * Creates tag JSON with the given entries.
   * WHY by hand for removals: Fabric only exposes the removal list for reading, so it is written next to vanilla's fields.
   * @param values   Entries to add
   * @param replace  True if the tag replaces lower packs
   * @param remove   Entries to remove, written as {@value #FABRIC_REMOVE} when not empty
   * @return  Tag file JSON
   */
  public static JsonObject tagJson(List<TagEntry> values, boolean replace, List<TagEntry> remove) {
    JsonObject json = JsonHelper.serialize(TagFile.CODEC, new TagFile(values, replace)).getAsJsonObject();
    if (!remove.isEmpty()) {
      JsonArray removeJson = new JsonArray();
      for (TagEntry entry : remove) {
        removeJson.add(JsonHelper.serialize(TagEntry.CODEC, entry));
      }
      json.add(FABRIC_REMOVE, removeJson);
    }
    return json;
  }

  /** Converts the given entry list to a string tag file */
  public static String tagToJson(List<TagEntrySource> entries) {
    // an entry both added and removed stays in both lists, as upstream wrote it
    JsonElement json = tagJson(
      entries.stream().filter(e -> !e.remove()).map(TagEntrySource::entry).toList(),
      true,
      entries.stream().filter(TagEntrySource::remove).map(TagEntrySource::entry).toList());
    return GSON.toJson(json);
  }

  /** Saves the tag to the given path */
  public static void saveTag(List<TagEntrySource> entries, Path path) {
    try {
      Files.createDirectories(path.getParent());
      try (BufferedWriter writer = Files.newBufferedWriter(path)) {
        writer.write(tagToJson(entries));
      }
    } catch (IOException ex) {
      Mantle.logger.error("Couldn't save tag to {}", path, ex);
    }
  }

  /** Describes each entry and the pack it came from, one per line */
  public static String describeSources(Identifier regName, Identifier name, List<TagEntrySource> entries) {
    StringBuilder builder = new StringBuilder();
    builder.append("Tag list dump of ").append(regName).append(" tag ").append(name).append(" with sources:");
    for (TagEntrySource entry : entries) {
      builder.append(entry.remove() ? "\n- '" : "\n+ '");
      builder.append(entry.entry()).append("' from '").append(entry.source()).append('\'');
    }
    return builder.toString();
  }

  /**
   * Runs the dump-tag command, with the generic for the registry so those don't get mad
   *
   * @param context   Tag context
   * @param registry  Registry
   * @return  Number of packs holding the tag
   * @throws CommandSyntaxException  If invalid values are passed
   */
  private static <T> int runGeneric(CommandContext<CommandSourceStack> context, TagSource<T> registry, Action action) throws CommandSyntaxException {
    Identifier regName = registry.key().identifier();
    Identifier name = context.getArgument("name", Identifier.class);
    ResourceManager manager = context.getSource().getServer().getResourceManager();

    Identifier path = Identifier.fromNamespaceAndPath(name.getNamespace(), registry.folder() + "/" + name.getPath() + ".json");

    // if the tag file does not exist, only error if the tag is unknown
    List<Resource> resources = manager.getResourceStack(path);
    // if the tag does not exist in the collection, probably an invalid tag name
    if (resources.isEmpty() && !registry.hasTag(name)) {
      throw ViewTagCommand.TAG_NOT_FOUND.create(regName, name);
    }

    // simply create a tag builder
    List<TagEntrySource> list = new ArrayList<>();
    parseTag(resources, list, regName, name, path);

    // builder done, ready to dump
    switch (action) {
      case SAVE -> {
        // save creates a file in the data dump location of the tag at the proper path
        Path output = GeneratePackHelper.resolveInside(DumpAllTagsCommand.getOutputPath(context), path.getNamespace() + "/" + path.getPath());
        saveTag(list, output);
        context.getSource().sendSuccess(() -> TranslationHelper.translatable("command.mantle.dump_tag.success_log", regName, name, GeneratePackHelper.getOutputComponent(output)), true);
      }
      case LOG -> {
        // log writes the merged JSON to the console
        Component message = TranslationHelper.translatable("command.mantle.dump_tag.success", regName, name);
        context.getSource().sendSuccess(() -> message, true);
        Mantle.logger.info("Tag dump of {} tag '{}':\n{}", regName, name, tagToJson(list));
      }
      case SOURCES -> {
        // sources prints a list of each entry and the source of the entry
        Component message = TranslationHelper.translatable("command.mantle.dump_tag.success", regName, name);
        context.getSource().sendSuccess(() -> message, true);
        Mantle.logger.info(describeSources(regName, name, list));
      }
    }
    return resources.size();
  }
}
