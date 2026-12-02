package slimeknights.mantle.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.world.level.gamerules.GameRules;
import slimeknights.mantle.command.argument.TagSourceArgument;
import slimeknights.mantle.command.tags.ModifyTagCommand;

import java.util.function.Consumer;

/**
 * Root command for all commands in mantle.
 * Fabric's CommandRegistrationCallback replaces Forge's RegisterCommandsEvent.
 */
public class MantleCommand {
  /** Name of the root command */
  private static final String ROOT = "mantle";
  /** File extension of data pack JSON */
  private static final String JSON = ".json";

  // WHY PermissionCheck, not upstream's int levels: 26.3 replaced numeric levels with permission checks
  /** Permission (upstream level 1) that allows a user to build in spawn protected areas */
  public static final PermissionCheck PERMISSION_EDIT_SPAWN = Commands.LEVEL_MODERATORS;
  /** Permission (upstream level 2) that can run standard game commands, used by command blocks and functions */
  public static final PermissionCheck PERMISSION_GAME_COMMANDS = Commands.LEVEL_GAMEMASTERS;
  /** Permission (upstream level 3) for standard server operators */
  public static final PermissionCheck PERMISSION_PLAYER_COMMANDS = Commands.LEVEL_ADMINS;
  /** Permission (upstream level 4) for the server owner, server console, or the player in single player */
  public static final PermissionCheck PERMISSION_OWNER = Commands.LEVEL_OWNERS;

  private MantleCommand() {}

  /** Registers all Mantle command related content; call once from the common entrypoint */
  public static void init() {
    RegistryArgument.registerSuggestions();
    TagSourceArgument.registerSuggestions();

    // register interesting sources; the literals keep upstream's names, the folders follow 26.x
    SourcesCommand.register("loot_tables", Registries.elementsDirPath(Registries.LOOT_TABLE), JSON, (context, builder)
      -> SharedSuggestionProvider.suggestResource(context.getSource().getServer().reloadableRegistries().lookup()
        .lookupOrThrow(Registries.LOOT_TABLE).listElementIds().map(ResourceKey::identifier), builder));
    SourcesCommand.register("recipes", Registries.elementsDirPath(Registries.RECIPE), JSON, (context, builder)
      -> SharedSuggestionProvider.suggestResource(context.getSource().getServer().getRecipeManager().getRecipes().stream()
        .map(recipe -> recipe.id().identifier()), builder));

    // add command listener
    CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> registerCommand(dispatcher, context));
  }

  /** Registers a sub command for the root Mantle command */
  private static void register(LiteralArgumentBuilder<CommandSourceStack> root, String name, Consumer<LiteralArgumentBuilder<CommandSourceStack>> consumer) {
    LiteralArgumentBuilder<CommandSourceStack> subCommand = Commands.literal(name);
    consumer.accept(subCommand);
    root.then(subCommand);
  }

  /** Builds the Mantle command into the dispatcher */
  private static void registerCommand(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext context) {
    LiteralArgumentBuilder<CommandSourceStack> builder = Commands.literal(ROOT);

    // sub commands
    register(builder, "tags", b -> {
      register(b, "view", ViewTagCommand::register);
      register(b, "entries", DumpTagCommand::register);
      register(b, "dump", DumpAllTagsCommand::register);
      register(b, "for", TagsForCommand::register);
      // TODO(T-44): tags preference, needs TagPreference
      ModifyTagCommand.register(b);
    });
    // TODO(T-45): dump_loot_modifiers, if loot modifiers become data

    // TODO(T-31): harvest_tiers, needs a tier order

    register(builder, "remove", b -> {
      b.requires(Commands.hasPermission(PERMISSION_GAME_COMMANDS));
      register(b, "recipes", b2 -> RemoveRecipesCommand.register(b2, context));
      RemoveDataCommand.register(b);
    });
    // sources assets is a client command, see MantleClientCommand
    register(builder, "sources", b -> register(b, "data", SourcesCommand::register));
    register(builder, "hunger", HungerCommand::register);

    // register final command
    dispatcher.register(builder);
  }

  /* Helpers */

  /**
   * Returns true if the source either does not have reduced debug info or they have the proper level
   * Allows limiting a command that prints debug info to not work in reduced debug info
   * @param source             Command source
   * @param reducedDebugLevel  Permission needed when reduced debug info is on
   * @return  True if the command can be run
   */
  public static boolean requiresDebugInfoOrOp(CommandSourceStack source, PermissionCheck reducedDebugLevel) {
    if (reducedDebugLevel.check(source.permissions())) {
      return true;
    }
    // WHY the null check: 26.3 tests requirements against a compilation source without a level, when it builds the
    // command tree packet for a joining player and when it compiles functions; without a world only the permission counts
    ServerLevel level = source.getLevel();
    return level != null && !level.getGameRules().get(GameRules.REDUCED_DEBUG_INFO);
  }
}
