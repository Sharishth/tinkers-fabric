package slimeknights.mantle.command;

import com.google.gson.JsonObject;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.datafixers.util.Either;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.commands.arguments.ResourceArgument;
import net.minecraft.commands.arguments.ResourceOrTagKeyArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import org.jspecify.annotations.Nullable;
import slimeknights.mantle.Mantle;
import slimeknights.mantle.data.loadable.Loadable;
import slimeknights.mantle.data.loadable.Loadables;
import slimeknights.mantle.data.loadable.array.ArrayLoadable;
import slimeknights.mantle.data.loadable.field.ContextKey;
import slimeknights.mantle.data.predicate.IJsonPredicate;
import slimeknights.mantle.data.predicate.item.ItemPredicate;
import slimeknights.mantle.util.JsonHelper;
import slimeknights.mantle.util.typed.TypedMap;
import slimeknights.mantle.util.typed.TypedMapBuilder;
import slimeknights.mantle.util.TranslationHelper;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Command to disable recipes based on various presets or by ID.
 * Disabled files carry Fabric's always-false load condition; the advancements unlocking those recipes are disabled too.
 * @see RemoveDataCommand
 */
public class RemoveRecipesCommand {
  // success
  /** Translation key for successfully removing recipes */
  private static final String KEY_SUCCESS = Mantle.makeDescriptionId("command", "remove_recipes");

  // failure
  /** Error on invalid item or tag ID */
  private static final DynamicCommandExceptionType ITEM_NOT_FOUND = new DynamicCommandExceptionType(id -> Mantle.makeComponent("command", "item.not_found", id));
  /** Error on invalid preset */
  private static final DynamicCommandExceptionType PRESET_NOT_FOUND = new DynamicCommandExceptionType(id -> Mantle.makeComponent("command", "remove_recipes.preset_not_found", id));

  // presets
  /** Loadable for saving a list of recipe types */
  public static final Loadable<List<RecipeType<?>>> RECIPE_TYPES = Loadables.RECIPE_TYPE.list(ArrayLoadable.COMPACT);
  /** Folder containing all preset JSONs */
  public static final FileToIdConverter PRESETS = FileToIdConverter.json("mantle/remove_recipes");
  /** Data pack folder of recipes, {@code recipe} in 26.x */
  private static final String RECIPE_FOLDER = Registries.elementsDirPath(Registries.RECIPE);
  /** Data pack folder of advancements, {@code advancement} in 26.x */
  private static final String ADVANCEMENT_FOLDER = Registries.elementsDirPath(Registries.ADVANCEMENT);

  /** Suggestion builder for recipe IDs */
  private static final SuggestionProvider<CommandSourceStack> SUGGESTS_RECIPES = (context, builder)
    -> SharedSuggestionProvider.suggestResource(context.getSource().getServer().getRecipeManager().getRecipes().stream().map(recipe -> recipe.id().identifier()), builder);
  /** Suggests presets for the command */
  private static final SuggestionProvider<CommandSourceStack> SUGGEST_PRESETS = SourcesCommand.suggestFolder(PRESETS);

  /**
   * Registers this sub command with the root command
   *
   * @param subCommand Command builder
   * @param context    Context to fetch the recipe type argument
   */
  public static void register(LiteralArgumentBuilder<CommandSourceStack> subCommand, CommandBuildContext context) {
    subCommand
      .then(Commands.literal("preset")
        .then(Commands.argument("preset", IdentifierArgument.id()).suggests(SUGGEST_PRESETS)
          .executes(RemoveRecipesCommand::runPreset)))
      .then(Commands.literal("result")
        .then(Commands.argument("recipe_type", ResourceArgument.resource(context, Registries.RECIPE_TYPE))
          .then(Commands.argument("result", ResourceOrTagKeyArgument.resourceOrTagKey(Registries.ITEM))
            .executes(RemoveRecipesCommand::runByResult)
            .then(Commands.argument("input", ResourceOrTagKeyArgument.resourceOrTagKey(Registries.ITEM))
              .executes(RemoveRecipesCommand::runResultInput)))))
      .then(Commands.literal("input")
        .then(Commands.argument("recipe_type", ResourceArgument.resource(context, Registries.RECIPE_TYPE))
          .then(Commands.argument("input", ResourceOrTagKeyArgument.resourceOrTagKey(Registries.ITEM))
            .executes(RemoveRecipesCommand::runByInput))))
      .then(Commands.literal("id")
        .then(Commands.argument("recipe", IdentifierArgument.id()).suggests(SUGGESTS_RECIPES)
          .executes(RemoveRecipesCommand::byId)));
  }

  /** Gets the item predicate from a resource or tag argument */
  private static Predicate<Item> getPredicate(CommandContext<CommandSourceStack> context, String name) throws CommandSyntaxException {
    Either<ResourceKey<Item>, TagKey<Item>> items = ResourceOrTagKeyArgument.getResourceOrTagKey(context, name, Registries.ITEM, ITEM_NOT_FOUND).unwrap();
    return items.map(
      key -> item -> BuiltInRegistries.ITEM.wrapAsHolder(item).is(key),
      tag -> item -> BuiltInRegistries.ITEM.wrapAsHolder(item).is(tag));
  }

  /** Gets the recipe type argument */
  private static List<RecipeType<?>> getRecipeType(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
    return List.of(ResourceArgument.getResource(context, "recipe_type", Registries.RECIPE_TYPE).value());
  }

  /** Runs the command for provided arguments */
  private static int runByResult(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
    long startTime = System.nanoTime();
    return run(context, getRecipeType(context), getPredicate(context, "result"), null, startTime);
  }

  /** Runs the command for provided arguments */
  private static int runByInput(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
    long startTime = System.nanoTime();
    return run(context, getRecipeType(context), null, getPredicate(context, "input"), startTime);
  }

  /** Runs the command for provided arguments */
  private static int runResultInput(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
    long startTime = System.nanoTime();
    return run(context, getRecipeType(context), getPredicate(context, "result"), getPredicate(context, "input"), startTime);
  }

  /** Runs the command using a JSON preset */
  private static int runPreset(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
    long startTime = System.nanoTime();
    Identifier preset = IdentifierArgument.getId(context, "preset");

    // load in the preset JSON
    Identifier presetLocation = PRESETS.idToFile(preset);
    MinecraftServer server = context.getSource().getServer();
    Optional<Resource> resource = server.getResourceManager().getResource(presetLocation);
    if (resource.isEmpty()) {
      Mantle.logger.error("Failed to locate preset {} from {}", preset, presetLocation);
      throw PRESET_NOT_FOUND.create(preset);
    }
    JsonObject json = JsonHelper.getJson(resource.get(), presetLocation);
    if (json != null) {
      try {
        // parse the preset; item tags and recipe types may need the world's registries
        TypedMap parseContext = TypedMapBuilder.builder().put(ContextKey.REGISTRIES, server.registryAccess()).build();
        IJsonPredicate<Item> remove = ItemPredicate.LOADER.getOrDefault(json, "result", parseContext);
        IJsonPredicate<Item> input = ItemPredicate.LOADER.getOrDefault(json, "input", parseContext);
        List<RecipeType<?>> recipeTypes = RECIPE_TYPES.getIfPresent(json, "recipe_type", parseContext);

        // run command, mapping any to null to allow quick evaluation
        return run(context, recipeTypes, remove == ItemPredicate.ANY ? null : remove::matches, input == ItemPredicate.ANY ? null : input::matches, startTime);
      } catch (RuntimeException e) {
        Mantle.logger.error("Failed to parse preset {} from {} in pack '{}'", preset, presetLocation, resource.get().sourcePackId(), e);
      }
    }
    throw PRESET_NOT_FOUND.create(preset);
  }

  /** Finds all advancements relevant to the given list of recipes and places their IDs in {@code advancements}. */
  private static void findAdvancements(MinecraftServer server, List<Identifier> recipes, List<Identifier> advancements) {
    Set<Identifier> isRelevant = new HashSet<>(recipes);
    for (AdvancementHolder advancement : server.getAdvancements().getAllAdvancements()) {
      for (ResourceKey<Recipe<?>> reward : advancement.value().rewards().recipes()) {
        if (isRelevant.contains(reward.identifier())) {
          advancements.add(advancement.id());
          break;
        }
      }
    }
  }

  /** Gets the file for an id in a data folder, refusing ids that would leave the pack */
  private static Path filePath(Path data, String folder, Identifier id) throws CommandSyntaxException {
    return GeneratePackHelper.resolveInside(data, id.getNamespace() + '/' + folder + '/' + id.getPath() + ".json");
  }

  /** Saves the JSON at the given ID */
  private static boolean saveJson(Path data, String folder, Identifier id, JsonObject json) {
    try {
      return GeneratePackHelper.saveJson(json, filePath(data, folder, id));
    } catch (CommandSyntaxException e) {
      Mantle.logger.error("Not saving {} {}: {}", folder, id, e.getMessage());
      return false;
    }
  }

  /** Saves the JSON at each ID */
  private static int saveJsons(Path data, String folder, List<Identifier> ids, JsonObject json) {
    int successes = 0;
    for (Identifier id : ids) {
      if (saveJson(data, folder, id, json)) {
        successes += 1;
      }
    }
    return successes;
  }

  /** Checks if any result shown by the recipe matches */
  private static boolean resultMatches(Recipe<?> recipe, ContextMap displayContext, Predicate<Item> removeResult) {
    for (RecipeDisplay display : recipe.display()) {
      for (ItemStack stack : display.result().resolveForStacks(displayContext)) {
        if (removeResult.test(stack.getItem())) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * Checks if any ingredient of the recipe accepts a matching item.
   * WHY displays: 26.3 deprecates Ingredient.items(); the display lists the same items, custom ingredients included.
   */
  private static boolean inputMatches(Recipe<?> recipe, ContextMap displayContext, Predicate<Item> removeInput) {
    for (Ingredient ingredient : recipe.placementInfo().ingredients()) {
      for (ItemStack stack : ingredient.display().resolveForStacks(displayContext)) {
        if (removeInput.test(stack.getItem())) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * Finds recipes of the given types matching both predicates.
   * WHY displays: 26.x recipes no longer expose a result item; their displays list what they craft.
   */
  private static List<Identifier> findRecipes(MinecraftServer server, List<RecipeType<?>> recipeTypes, @Nullable Predicate<Item> removeResult, @Nullable Predicate<Item> removeInput) {
    ContextMap displayContext = SlotDisplayContext.fromLevel(server.overworld());
    List<Identifier> recipes = new ArrayList<>();
    for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
      Recipe<?> recipe = holder.value();
      if (!recipeTypes.contains(recipe.getType())) {
        continue;
      }
      // result must match or not be requested, and at least one ingredient must match the ingredient predicate
      if ((removeResult == null || resultMatches(recipe, displayContext, removeResult)) && (removeInput == null || inputMatches(recipe, displayContext, removeInput))) {
        recipes.add(holder.id().identifier());
      }
    }
    return recipes;
  }

  /** Runs the command */
  private static int run(CommandContext<CommandSourceStack> context, List<RecipeType<?>> recipeTypes, @Nullable Predicate<Item> removeResult, @Nullable Predicate<Item> removeInput, long startTime) {
    MinecraftServer server = context.getSource().getServer();
    List<Identifier> recipes = findRecipes(server, recipeTypes, removeResult, removeInput);
    return saveRemovals(context, recipes, startTime);
  }

  /** Removes a recipe by ID */
  private static int byId(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
    long startTime = System.nanoTime();
    Identifier id = IdentifierArgument.getId(context, "recipe");
    // the id is typed by the user, so report a bad path instead of only logging it
    filePath(data(GeneratePackHelper.getDatapackPath(context.getSource().getServer())), RECIPE_FOLDER, id);
    int saved = saveRemovals(context, List.of(id), startTime);
    if (saved == 0) {
      throw GeneratePackHelper.FAILED_SAVE.create(id);
    }
    return saved;
  }

  /** Gets the data folder of a pack */
  private static Path data(Path pack) {
    return pack.resolve(PackType.SERVER_DATA.getDirectory());
  }

  /**
   * Writes the removal files for the recipes and the advancements unlocking them
   * @return  Number of files written
   */
  private static int saveRemovals(CommandContext<CommandSourceStack> context, List<Identifier> recipes, long startTime) {
    MinecraftServer server = context.getSource().getServer();
    // find advancements that grant those recipes
    List<Identifier> advancements = new ArrayList<>();
    findAdvancements(server, recipes, advancements);

    // determine the path for the resulting datapack
    Path pack = GeneratePackHelper.getDatapackPath(server);
    GeneratePackHelper.saveMcmeta(pack);

    // save all the removals
    JsonObject json = GeneratePackHelper.disabledJson();
    Path data = data(pack);
    int recipeSuccesses = saveJsons(data, RECIPE_FOLDER, recipes, json);
    int advancementSuccesses = saveJsons(data, ADVANCEMENT_FOLDER, advancements, json);

    // send success
    float time = (System.nanoTime() - startTime) / RemoveDataCommand.NANOS_PER_SECOND;
    context.getSource().sendSuccess(() -> TranslationHelper.translatable(KEY_SUCCESS, recipeSuccesses, time, GeneratePackHelper.getOutputComponent(pack)), true);
    return recipeSuccesses + advancementSuccesses;
  }
}
