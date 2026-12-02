package slimeknights.mantle.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceKeyArgument;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import slimeknights.mantle.Mantle;
import slimeknights.mantle.util.JsonHelper;
import slimeknights.mantle.util.TranslationHelper;

import java.nio.file.Path;

/**
 * Helpers to remove various non-recipe data.
 * Not ported: upstream's biome_modifier branch, as Forge biome modifiers are data only Forge loads; Fabric changes
 * biomes from code (BiomeModifications), so there is no file a data pack could disable.
 * @see RemoveRecipesCommand
 */
public class RemoveDataCommand {
  /* Name is invalid */
  private static final DynamicCommandExceptionType INVALID_REGISTRY = new DynamicCommandExceptionType(name -> Mantle.makeComponent("command", "key.wrong_registry", name, Registries.STRUCTURE_SET.identifier()));
  // success
  /** Translation key for successfully removing structure sets */
  private static final String STRUCTURE_SET_SUCCESS = Mantle.makeDescriptionId("command", "remove_data.structure.success");
  /**
   * Nanoseconds per second, for the timing in the success message.
   * WHY seconds: the message says seconds; upstream divided by a million and showed milliseconds.
   */
  static final float NANOS_PER_SECOND = 1_000_000_000f;

  /**
   * Registers this sub command with the root command
   * @param subCommand Command builder
   */
  public static void register(LiteralArgumentBuilder<CommandSourceStack> subCommand) {
    subCommand
      .then(Commands.literal("structure_set")
        .then(Commands.argument("id", ResourceKeyArgument.key(Registries.STRUCTURE_SET))
          .executes(RemoveDataCommand::removeStructureSet)));
  }

  /** Empties the given structure set */
  private static int removeStructureSet(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
    long startTime = System.nanoTime();
    // WHY vanilla's getRegistryKey: it checks the key belongs to the registry, replacing upstream's own cast helper
    ResourceKey<StructureSet> id = ResourceKeyArgument.getRegistryKey(context, "id", Registries.STRUCTURE_SET, INVALID_REGISTRY);

    // start by fetching the existing structure set JSON
    Identifier setLocation = JsonHelper.wrap(id.identifier(), Registries.elementsDirPath(Registries.STRUCTURE_SET) + '/', ".json");

    // determine the path for the resulting datapack, refusing ids that would leave it
    Path pack = GeneratePackHelper.getDatapackPath(context.getSource().getServer());
    Path path = GeneratePackHelper.resolveInside(pack, PackType.SERVER_DATA.getDirectory() + '/' + setLocation.getNamespace() + '/' + setLocation.getPath());
    GeneratePackHelper.saveMcmeta(pack);

    // save the final JSON
    if (!GeneratePackHelper.saveConditionRemove(path)) {
      throw GeneratePackHelper.FAILED_SAVE.create(id.identifier());
    }

    // send success
    float time = (System.nanoTime() - startTime) / NANOS_PER_SECOND;
    context.getSource().sendSuccess(() -> TranslationHelper.translatable(STRUCTURE_SET_SUCCESS, id.identifier(), time, GeneratePackHelper.getOutputComponent(pack)), true);
    return 1;
  }
}
