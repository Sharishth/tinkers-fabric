package slimeknights.mantle.command.argument;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Tags coming from a registry.
 * 26.x registries are holder lookups: tags are read through {@code get(TagKey)} and {@code listTagIds()}.
 */
public record RegistryTagSource<T>(Registry<T> registry) implements TagSource<T> {
  @Override
  public ResourceKey<? extends Registry<T>> key() {
    return registry.key();
  }

  @Override
  public String folder() {
    return Registries.tagsDirPath(key());
  }

  /* Tags */

  @Override
  public boolean hasTag(TagKey<T> tag) {
    return registry.get(tag).isPresent();
  }

  @Override
  public Stream<TagKey<T>> tagKeys() {
    return registry.listTagIds();
  }


  /* Tag entries */

  @Nullable
  @Override
  public List<T> valuesInTag(TagKey<T> tag) {
    Optional<HolderSet.Named<T>> holders = registry.get(tag);
    return holders.map(set -> set.stream().filter(Holder::isBound).map(Holder::value).toList()).orElse(null);
  }

  @Nullable
  @Override
  public List<Identifier> keysInTag(TagKey<T> tag) {
    Optional<HolderSet.Named<T>> holders = registry.get(tag);
    return holders.map(set -> set.stream()
      .flatMap(holder -> holder.unwrapKey().stream())
      .map(ResourceKey::identifier)
      .toList()).orElse(null);
  }


  /* Entries */

  @Nullable
  @Override
  public T getValue(Identifier key) {
    // prevent defaulting registries from returning their default
    if (registry.containsKey(key)) {
      return registry.getValue(key);
    }
    return null;
  }

  @Override
  public Stream<TagKey<T>> tagsFor(T value) {
    return registry.wrapAsHolder(value).tags();
  }

  @Override
  public Stream<Identifier> valueKeys() {
    return registry.keySet().stream();
  }
}
