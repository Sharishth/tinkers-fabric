package slimeknights.mantle.command.argument;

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
import net.minecraft.core.RegistryAccess.RegistryEntry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import org.jetbrains.annotations.ApiStatus.Internal;

import slimeknights.mantle.util.TranslationHelper;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

import static slimeknights.mantle.Mantle.getResource;

/**
 * Argument type that supports any vanilla registry plus custom tag sources. Due to the lack of context, not a true argument type but rather helpers.
 * @see slimeknights.mantle.command.RegistryArgument
 */
public class TagSourceArgument {
  /* Name is invalid */
  private static final DynamicCommandExceptionType NOT_FOUND = new DynamicCommandExceptionType(name -> TranslationHelper.translatable("command.mantle.tag_source.not_found", name));
  /** Map of non-registry tag sources */
  private static final Map<ResourceKey<? extends Registry<?>>,TagSource<?>> CUSTOM_TAG_SOURCES = new HashMap<>();
  /** Name of the tag source argument in every command using these helpers */
  private static final String SOURCE_ARGUMENT = "type";

  // suggestion providers, set by registerSuggestions during Mantle's initializer
  /** Suggestion provider for a tag source */
  public static SuggestionProvider<CommandSourceStack> SOURCE = (context, builder) -> builder.buildFuture();
  /** Suggestion provider for all valid tags in a tag source */
  public static SuggestionProvider<CommandSourceStack> TAG = SOURCE;
  /** Suggestion provider for all values in a registry */
  public static SuggestionProvider<CommandSourceStack> VALUE = SOURCE;
  /** Suggestion provider for all tags or values in a registry */
  public static SuggestionProvider<CommandSourceStack> ENTRY = SOURCE;

  private TagSourceArgument() {}

  /**
   * Creates and registers all suggestion providers.
   * Named providers are synced by id, so a client with Mantle computes these suggestions itself.
   */
  @Internal
  public static void registerSuggestions() {
    SOURCE = SuggestionProviders.register(getResource("tag_source"), (context, builder) ->
      SharedSuggestionProvider.suggestResource(allKeys(context).map(ResourceKey::identifier), builder));
    TAG = SuggestionProviders.register(getResource("tag_source_tag"), (context, builder) -> {
      TagSource<?> result = get(context);
      return SharedSuggestionProvider.suggestResource(result.tagKeys().map(TagKey::location), builder);
    });
    VALUE = SuggestionProviders.register(getResource("tag_source_value"), (context, builder) -> {
      TagSource<?> result = get(context);
      return SharedSuggestionProvider.suggestResource(result.valueKeys(), builder);
    });
    ENTRY = SuggestionProviders.register(getResource("tag_source_entry"), (context, builder) -> {
      TagSource<?> result = get(context);
      // entries
      SharedSuggestionProvider.suggestResource(result.valueKeys(), builder);
      // tags
      SharedSuggestionProvider.suggestResource(result.tagKeys().map(TagKey::location), builder, "#");
      return builder.buildFuture();
    });
  }

  /** Registers a non-registry tag source */
  @SuppressWarnings("unused")  // API, Tinkers adds material and modifier tag sources
  public static <T> TagSource<T> registerCustom(TagSource<T> source) {
    TagSource<?> existing = CUSTOM_TAG_SOURCES.putIfAbsent(source.key(), source);
    if (existing != null) {
      throw new IllegalArgumentException("Duplicate custom tag source: " + source.key());
    }
    return source;
  }


  /* Argument creation */

  /** Creates an argument instance */
  public static ArgumentType<Identifier> source() {
    return IdentifierArgument.id();
  }

  /** Creates an argument builder with the given name */
  public static RequiredArgumentBuilder<CommandSourceStack,Identifier> argument() {
    return Commands.argument(SOURCE_ARGUMENT, source()).suggests(SOURCE);
  }

  /** Creates a tag argument builder with the given name */
  public static RequiredArgumentBuilder<CommandSourceStack,Identifier> tagArgument(String key) {
    return Commands.argument(key, IdentifierArgument.id()).suggests(TAG);
  }

  /** Creates a value argument builder with the given name */
  public static RequiredArgumentBuilder<CommandSourceStack,Identifier> valueArgument(String key) {
    return Commands.argument(key, IdentifierArgument.id()).suggests(VALUE);
  }

  /** Creates an entry (tag or value) argument builder with the given name */
  public static RequiredArgumentBuilder<CommandSourceStack,ResourceOrTagKeyArgument.Result> entryArgument(String key) {
    return Commands.argument(key, ResourceOrTagKeyArgument.key()).suggests(ENTRY);
  }

  /** Gets a stream of all tag sources */
  public static Stream<TagSource<?>> allSources(CommandContext<? extends SharedSuggestionProvider> context) {
    return Stream.concat(
      context.getSource().registryAccess().registries().<TagSource<?>>map(entry -> new RegistryTagSource<>(entry.value())),
      CUSTOM_TAG_SOURCES.values().stream()
    );
  }

  /** Gets a stream of all tag source keys */
  public static Stream<ResourceKey<? extends Registry<?>>> allKeys(CommandContext<? extends SharedSuggestionProvider> context) {
    return Stream.concat(
      context.getSource().registryAccess().registries().map(RegistryEntry::key),
      CUSTOM_TAG_SOURCES.keySet().stream()
    );
  }


  /* Argument fetching */

  /** Gets the result of this argument */
  public static TagSource<?> get(CommandContext<? extends SharedSuggestionProvider> context) throws CommandSyntaxException {
    Identifier id = context.getArgument(SOURCE_ARGUMENT, Identifier.class);
    ResourceKey<? extends Registry<?>> key = ResourceKey.createRegistryKey(id);
    // try a custom source first, saves a lookup to the registry
    TagSource<?> custom = CUSTOM_TAG_SOURCES.get(key);
    if (custom != null) {
      return custom;
    }
    Registry<?> registry = context.getSource().registryAccess().lookup(key).orElseThrow(() -> NOT_FOUND.create(id));
    return new RegistryTagSource<>(registry);
  }
}
