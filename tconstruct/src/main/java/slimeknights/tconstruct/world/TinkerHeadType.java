package slimeknights.tconstruct.world;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypeIds;
import net.minecraft.world.level.block.SkullBlock;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/** Mob heads added by Tinkers, each tied to the mob that drops it */
public enum TinkerHeadType implements SkullBlock.Type {
  BLAZE(EntityTypeIds.BLAZE),
  ENDERMAN(EntityTypeIds.ENDERMAN),
  STRAY(EntityTypeIds.STRAY),
  // zombies
  HUSK(EntityTypeIds.HUSK),
  DROWNED(EntityTypeIds.DROWNED),
  // spider
  SPIDER(EntityTypeIds.SPIDER),
  CAVE_SPIDER(EntityTypeIds.CAVE_SPIDER),
  // piglin
  PIGLIN_BRUTE(EntityTypeIds.PIGLIN_BRUTE),
  ZOMBIFIED_PIGLIN(EntityTypeIds.ZOMBIFIED_PIGLIN);

  /** Id of the mob, also used by the head item's lowered mob visibility */
  private final ResourceKey<EntityType<?>> typeKey;

  TinkerHeadType(ResourceKey<EntityType<?>> typeKey) {
    this.typeKey = typeKey;
    // WHY: 26.x skull types are saved and read by name through this map, like vanilla's own types
    SkullBlock.Type previous = SkullBlock.Type.TYPES.putIfAbsent(getSerializedName(), this);
    if (previous != null) {
      throw new IllegalStateException("Skull type name " + getSerializedName() + " is already used by " + previous);
    }
  }

  /** Gets the id of the associated mob */
  public ResourceKey<EntityType<?>> getTypeKey() {
    return typeKey;
  }

  /** Gets the associated entity type */
  public EntityType<?> getType() {
    return BuiltInRegistries.ENTITY_TYPE.getValueOrThrow(typeKey);
  }

  @Override
  public String getSerializedName() {
    return this.name().toLowerCase(Locale.ROOT);
  }

  /** If true, this is a piglin head, so it uses the ears model */
  public boolean isPiglin() {
    return this == PIGLIN_BRUTE || this == ZOMBIFIED_PIGLIN;
  }

  /**
   * Gets the head type for the given entity type
   * @param type  Entity type
   * @return  Head type, or null if the mob has no Tinkers head
   */
  public static @Nullable TinkerHeadType fromEntityType(EntityType<?> type) {
    for (TinkerHeadType headType : values()) {
      if (headType.getType() == type) {
        return headType;
      }
    }
    return null;
  }
}
