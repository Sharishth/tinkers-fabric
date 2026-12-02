package slimeknights.mantle.command;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.commands.synchronization.SuggestionProviders;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import org.jetbrains.annotations.ApiStatus.Internal;
import slimeknights.mantle.util.TranslationHelper;

import static slimeknights.mantle.Mantle.getResource;

/**
 * Argument type that supports any vanilla registry. Due to the lack of context, not a true argument type but rather helpers.
 * @see slimeknights.mantle.command.argument.TagSourceArgument
 */
public class RegistryArgument {
  /* Name is invalid */
  private static final DynamicCommandExceptionType NOT_FOUND = new DynamicCommandExceptionType(name -> TranslationHelper.translatable("command.mantle.registry.not_found", name));
  /** Name of the registry argument in every command using these helpers */
  private static final String REGISTRY_ARGUMENT = "type";

  // suggestion providers, set by registerSuggestions during Mantle's initializer
  /** Suggestion provider for a registry */
  public static SuggestionProvider<CommandSourceStack> REGISTRY = (context, builder) -> builder.buildFuture();
  /** Suggestion provider for all valid tags in a registry */
  public static SuggestionProvider<CommandSourceStack> TAG = REGISTRY;
  /** Suggestion provider for all values in a registry */
  public static SuggestionProvider<CommandSourceStack> VALUE = REGISTRY;

  private RegistryArgument() {}

  /** Creates and registers all suggestion providers */
  @Internal
  static void registerSuggestions() {
    REGISTRY = SuggestionProviders.register(getResource("registry"), (context, builder) ->
      SharedSuggestionProvider.suggestResource(context.getSource().registryAccess().registries().map(entry -> entry.key().identifier()), builder));
    // WHY "valid_tags": upstream's synced name, kept so suggestions match between versions
    TAG = SuggestionProviders.register(getResource("valid_tags"), (context, builder) -> {
      Registry<?> result = get(context);
      return SharedSuggestionProvider.suggestResource(result.listTagIds().map(TagKey::location), builder);
    });
    VALUE = SuggestionProviders.register(getResource("registry_values"), (context, builder) -> {
      Registry<?> result = get(context);
      return SharedSuggestionProvider.suggestResource(result.keySet(), builder);
    });
  }

  /** Creates an argument instance */
  public static ArgumentType<Identifier> registry() {
    return IdentifierArgument.id();
  }

  /** Creates an argument builder with the given name */
  public static RequiredArgumentBuilder<CommandSourceStack,Identifier> argument() {
    return Commands.argument(REGISTRY_ARGUMENT, registry()).suggests(REGISTRY);
  }

  /** Gets the registry named by the given argument */
  public static Registry<?> getResult(CommandContext<? extends SharedSuggestionProvider> context, String name) throws CommandSyntaxException {
    Identifier id = context.getArgument(name, Identifier.class);
    ResourceKey<? extends Registry<?>> key = ResourceKey.createRegistryKey(id);
    return context.getSource().registryAccess().lookup(key).orElseThrow(() -> NOT_FOUND.create(id));
  }

  /** Gets the result of this argument */
  public static Registry<?> get(CommandContext<? extends SharedSuggestionProvider> context) throws CommandSyntaxException {
    return getResult(context, REGISTRY_ARGUMENT);
  }
}
