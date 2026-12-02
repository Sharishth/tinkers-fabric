package slimeknights.mantle.command.tags;

import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.Dynamic2CommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.tags.TagEntry;
import net.minecraft.tags.TagFile;
import slimeknights.mantle.Mantle;
import slimeknights.mantle.command.DumpTagCommand;
import slimeknights.mantle.command.GeneratePackHelper;
import slimeknights.mantle.command.MantleCommand;
import slimeknights.mantle.command.argument.ResourceOrTagKeyArgument;
import slimeknights.mantle.command.argument.TagSource;
import slimeknights.mantle.command.argument.TagSourceArgument;
import slimeknights.mantle.util.JsonHelper;
import slimeknights.mantle.util.TranslationHelper;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/**
 * Command to add or remove an entry from a tag.
 * Removals are written as Fabric's {@code fabric:remove} list, which Fabric applies when tags load.
 */
public class ModifyTagCommand {
  private static final Dynamic2CommandExceptionType ERROR_READING_TAG = new Dynamic2CommandExceptionType((type, name) -> TranslationHelper.translatable("command.mantle.modify_tag.read_error", type, name));
  private static final Dynamic2CommandExceptionType ERROR_WRITING_TAG = new Dynamic2CommandExceptionType((type, name) -> TranslationHelper.translatable("command.mantle.modify_tag.write_error", type, name));

  /**
   * Registers this sub command with the root command
   * @param root  Command builder
   */
  public static void register(LiteralArgumentBuilder<CommandSourceStack> root) {
    root
      .then(Action.ADD.build())
      .then(Action.REMOVE.build())
      .then(Commands.literal("clear").requires(source -> MantleCommand.requiresDebugInfoOrOp(source, MantleCommand.PERMISSION_GAME_COMMANDS))
        .then(TagSourceArgument.argument().then(TagSourceArgument.tagArgument("tag")
          .executes(context -> clear(context, TagSourceArgument.get(context))))));
  }

  /** Way the command changes the tag */
  public enum Action {
    ADD,
    REMOVE;

    /** Builds a command for this action */
    private ArgumentBuilder<CommandSourceStack, ?> build() {
      return Commands.literal(name().toLowerCase(Locale.ROOT)).requires(source -> MantleCommand.requiresDebugInfoOrOp(source, MantleCommand.PERMISSION_GAME_COMMANDS))
        .then(TagSourceArgument.argument()
          .then(TagSourceArgument.tagArgument("tag")
            .then(TagSourceArgument.entryArgument("entry")
              .executes(context -> modify(context, TagSourceArgument.get(context), this)))));
    }
  }

  /**
   * Contents of a tag file in the generated pack.
   * @param add      Entries the file adds
   * @param remove   Entries the file removes
   * @param replace  True if the file replaces lower packs
   */
  public record TagContents(List<TagEntry> add, List<TagEntry> remove, boolean replace) {
    /** Creates contents with mutable lists, as the command edits them */
    public static TagContents mutable(List<TagEntry> add, List<TagEntry> remove, boolean replace) {
      return new TagContents(new ArrayList<>(add), new ArrayList<>(remove), replace);
    }

    /**
     * Applies an action to the given entry
     * @return  Number of list changes made, 0 if the file already did what was asked
     */
    public int apply(Action action, TagEntry entry) {
      // an added entry must not be removed, and a removed entry must not be added
      List<TagEntry> target = action == Action.ADD ? add : remove;
      List<TagEntry> opposite = action == Action.ADD ? remove : add;
      int changed = 0;
      if (removeEntry(opposite, entry)) {
        changed += 1;
      }
      if (addEntry(target, entry)) {
        changed += 1;
      }
      return changed;
    }
  }

  /** Reads the tag file at the path, or empty contents if the generated pack has none */
  private static TagContents readTag(Identifier regName, Identifier tag, Path tagPath) throws CommandSyntaxException {
    // load in existing tag from the path, not using resource managers as we are just modifying locally
    if (!Files.exists(tagPath)) {
      return TagContents.mutable(List.of(), List.of(), false);
    }
    try (BufferedReader reader = Files.newBufferedReader(tagPath)) {
      TagFile tagfile = JsonHelper.parse(TagFile.CODEC, reader);
      return TagContents.mutable(tagfile.entries(), tagfile.remove(), tagfile.replace());
    } catch (Exception e) {
      Mantle.logger.error("Failed to load {} tag {} from {}", regName, tag, tagPath, e);
      throw ERROR_READING_TAG.create(regName, tag);
    }
  }

  /** Saves the passed tag */
  private static void saveTag(Identifier regName, Identifier tag, Path path, TagContents contents) throws CommandSyntaxException {
    try {
      Files.createDirectories(path.getParent());
      try (BufferedWriter writer = Files.newBufferedWriter(path)) {
        writer.write(JsonHelper.DEFAULT_GSON.toJson(DumpTagCommand.tagJson(contents.add(), contents.replace(), contents.remove())));
      }
    } catch (IOException ex) {
      Mantle.logger.error("Couldn't save {} tag {} to {}", regName, tag, path, ex);
      throw ERROR_WRITING_TAG.create(regName, tag);
    }
  }

  /** Gets the path for the given tag, refusing ids that would leave the pack */
  public static Path getPath(Path pack, TagSource<?> registry, Identifier tag) throws CommandSyntaxException {
    return GeneratePackHelper.resolveInside(pack, PackType.SERVER_DATA.getDirectory() + '/' + tag.getNamespace() + '/' + registry.folder() + '/' + tag.getPath() + ".json");
  }

  /** Gets the clickable component for the given tag */
  private static Component tagComponent(Identifier tag, Path path) {
    return GeneratePackHelper.getPathComponent(Component.literal(tag.toString()), path.toString());
  }

  /** Runs the command */
  private static <T> int modify(CommandContext<CommandSourceStack> context, TagSource<T> registry, Action action) throws CommandSyntaxException {
    Identifier regName = registry.key().identifier();
    Identifier tag = context.getArgument("tag", Identifier.class);
    ResourceOrTagKeyArgument.Result entry = ResourceOrTagKeyArgument.get(context, "entry");

    // setup the pack, checking the tag path before writing anything
    CommandSourceStack source = context.getSource();
    Path pack = GeneratePackHelper.getDatapackPath(source.getServer());
    Path tagPath = getPath(pack, registry, tag);
    GeneratePackHelper.saveMcmeta(pack);

    // fetch existing tag, if it exists, then apply the change
    TagContents contents = readTag(regName, tag, tagPath);
    int changed = contents.apply(action, entry.tagEntry());

    // save the new tag
    if (changed > 0) {
      saveTag(regName, tag, tagPath, contents);
    }

    // success
    source.sendSuccess(() -> TranslationHelper.translatable(
      "command.mantle.modify_tag.success." + action.name().toLowerCase(Locale.ROOT),
      entry.toString(), regName, tagComponent(tag, tagPath), GeneratePackHelper.getOutputComponent(pack)), true);
    return changed;
  }

  /** Runs the command */
  private static <T> int clear(CommandContext<CommandSourceStack> context, TagSource<T> registry) throws CommandSyntaxException {
    Identifier regName = registry.key().identifier();
    Identifier tag = context.getArgument("tag", Identifier.class);

    // setup the pack, checking the tag path before writing anything
    CommandSourceStack source = context.getSource();
    Path pack = GeneratePackHelper.getDatapackPath(source.getServer());
    Path tagPath = getPath(pack, registry, tag);
    GeneratePackHelper.saveMcmeta(pack);

    // add an empty tag at the target
    saveTag(regName, tag, tagPath, new TagContents(List.of(), List.of(), true));

    // success
    source.sendSuccess(() -> TranslationHelper.translatable("command.mantle.modify_tag.success.clear", regName, tagComponent(tag, tagPath), GeneratePackHelper.getOutputComponent(pack)), true);
    return 0;
  }


  /* Tag helpers */

  /**
   * Checks if two entries are equal.
   * WHY by text: TagEntry has no equals; its JSON form holds the id, whether it is a tag and whether it is required.
   */
  private static boolean equals(TagEntry left, TagEntry right) {
    return left.toString().equals(right.toString());
  }

  /** Removes the entry from the list */
  private static boolean removeEntry(List<TagEntry> entries, TagEntry toRemove) {
    Iterator<TagEntry> iterator = entries.iterator();
    while (iterator.hasNext()) {
      if (equals(iterator.next(), toRemove)) {
        iterator.remove();
        return true;
      }
    }
    return false;
  }

  /** Adds the entry to the list, skipping if already present */
  private static boolean addEntry(List<TagEntry> entries, TagEntry toAdd) {
    for (TagEntry entry : entries) {
      if (equals(entry, toAdd)) {
        return false;
      }
    }
    entries.add(toAdd);
    return true;
  }
}
