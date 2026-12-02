package slimeknights.mantle.command.argument;

import com.google.gson.JsonObject;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.SharedSuggestionProvider.ElementSuggestionType;
import net.minecraft.commands.synchronization.ArgumentTypeInfo;
import net.minecraft.core.Registry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagEntry;
import net.minecraft.tags.TagKey;
import org.jspecify.annotations.Nullable;
import slimeknights.mantle.command.argument.ResourceOrTagKeyArgument.Result;

import java.util.Arrays;
import java.util.Collection;
import java.util.concurrent.CompletableFuture;

/** Argument that can be either a tag or a value. Like {@link net.minecraft.commands.arguments.ResourceOrTagKeyArgument} but without a required registry. */
public record ResourceOrTagKeyArgument<T>(@Nullable ResourceKey<? extends Registry<T>> registry) implements ArgumentType<Result> {
  private static final Collection<String> EXAMPLES = Arrays.asList("foo", "foo:bar", "012", "#skeletons", "#minecraft:skeletons");
  /** Network marker for an argument without a registry */
  private static final String NO_REGISTRY = "";

  /** Creates an argument */
  public static ResourceOrTagKeyArgument<?> key() {
    return new ResourceOrTagKeyArgument<>(null);
  }

  /** Creates an argument */
  public static <T> ResourceOrTagKeyArgument<T> registry(ResourceKey<? extends Registry<T>> registry) {
    return new ResourceOrTagKeyArgument<>(registry);
  }

  /** Gets the result */
  public static Result get(CommandContext<?> context, String key) {
    return context.getArgument(key, Result.class);
  }

  @Override
  public Result parse(StringReader reader) throws CommandSyntaxException {
    // tag
    if (reader.canRead() && reader.peek() == '#') {
      int pos = reader.getCursor();
      try {
        reader.skip();
        return new Result(Identifier.read(reader), true);
      } catch (CommandSyntaxException ex) {
        reader.setCursor(pos);
        throw ex;
      }
    }
    return new Result(Identifier.read(reader), false);
  }

  @Override
  public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
    if (registry != null && context.getSource() instanceof SharedSuggestionProvider suggestions) {
      return suggestions.suggestRegistryElements(registry, ElementSuggestionType.ALL, builder, context, value -> true);
    }
    return Suggestions.empty();
  }

  @Override
  public Collection<String> getExamples() {
    return EXAMPLES;
  }

  /** Result for this argument type */
  public record Result(Identifier location, boolean isTag) {
    /**
     * Creates a resource key from the result.
     * WHY a ResourceKey: upstream documented a resource key but returned a TagKey, so callers got a tag for a value.
     */
    public <T> ResourceKey<T> resource(ResourceKey<? extends Registry<T>> registry) {
      if (isTag) {
        throw new IllegalStateException("Cannot create a resource key for a tag result");
      }
      return ResourceKey.create(registry, location);
    }

    /** Creates a tag key from the result */
    public <T> TagKey<T> tag(ResourceKey<? extends Registry<T>> registry) {
      if (isTag) {
        return TagKey.create(registry, location);
      }
      throw new IllegalStateException("Cannot create a tag for a value result");
    }

    /** Creates a tag entry from this result */
    public TagEntry tagEntry() {
      if (isTag) {
        return TagEntry.tag(location);
      }
      return TagEntry.element(location);
    }

    /** Gets a string representation of this result */
    @Override
    public String toString() {
      if (isTag) {
        return '#' + location.toString();
      }
      return location.toString();
    }
  }

  /** Describes the argument to clients and to the command tree JSON dump */
  public static class Info<T> implements ArgumentTypeInfo<ResourceOrTagKeyArgument<T>, ResourceOrTagKeyArgument.Info<T>.Template> {
    @Override
    public void serializeToJson(Template template, JsonObject json) {
      if (template.registry != null) {
        json.addProperty("registry", template.registry.identifier().toString());
      }
    }

    @Override
    public void serializeToNetwork(Template template, FriendlyByteBuf buffer) {
      if (template.registry != null) {
        buffer.writeIdentifier(template.registry.identifier());
      } else {
        buffer.writeUtf(NO_REGISTRY);
      }
    }

    @Override
    public Template deserializeFromNetwork(FriendlyByteBuf buffer) {
      String str = buffer.readUtf(Short.MAX_VALUE);
      if (str.isEmpty()) {
        return new Template(null);
      }
      return new Template(ResourceKey.createRegistryKey(Identifier.parse(str)));
    }

    @Override
    public Template unpack(ResourceOrTagKeyArgument<T> argument) {
      return new Template(argument.registry);
    }

    /** Argument settings sent to clients */
    public class Template implements ArgumentTypeInfo.Template<ResourceOrTagKeyArgument<T>> {
      @Nullable
      private final ResourceKey<? extends Registry<T>> registry;

      public Template(@Nullable ResourceKey<? extends Registry<T>> registry) {
        this.registry = registry;
      }

      @Override
      public ResourceOrTagKeyArgument<T> instantiate(CommandBuildContext commandBuildContext) {
        return new ResourceOrTagKeyArgument<>(registry);
      }

      @Override
      public ArgumentTypeInfo<ResourceOrTagKeyArgument<T>, ?> type() {
        return Info.this;
      }
    }
  }
}
