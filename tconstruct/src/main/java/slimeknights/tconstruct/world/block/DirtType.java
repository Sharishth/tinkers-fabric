package slimeknights.tconstruct.world.block;

import lombok.Getter;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.MapColor;
import org.jspecify.annotations.Nullable;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.shared.block.SlimeType;

import java.util.Locale;

/** Variants of slimy dirt */
@Getter
public enum DirtType implements StringRepresentable {
  EARTH  (ToolMaterial.STONE,   MapColor.GRASS),
  SKY    (ToolMaterial.GOLD,    MapColor.WARPED_STEM),
  ICHOR  (ToolMaterial.IRON,    MapColor.TERRACOTTA_LIGHT_BLUE),
  ENDER  (ToolMaterial.DIAMOND, MapColor.TERRACOTTA_ORANGE),
  VANILLA(ToolMaterial.WOOD,    MapColor.DIRT);

  /** Dirt types added by the mod */
  public static final DirtType[] TINKER = {EARTH, SKY, ICHOR, ENDER};

  /**
   * Tier needed to harvest dirt blocks of this type; only read by datagen for the "needs tool" block tags.
   * WHY ToolMaterial: 26.x has no Tiers; its tool materials name the same tiers (T-24 maps them to tags).
   */
  private final ToolMaterial harvestTier;
  /** Color for this block on maps */
  private final MapColor mapColor;
  /** Name used in ids and JSON */
  private final String serializedName = this.name().toLowerCase(Locale.ROOT);

  /* Tags */
  /** Tag for dirt blocks of this type, including blocks with grass on top */
  private final TagKey<Block> blockTag;

  DirtType(ToolMaterial harvestTier, MapColor mapColor) {
    this.harvestTier = harvestTier;
    this.mapColor = mapColor;
    this.blockTag = TagKey.create(Registries.BLOCK, TConstruct.getResource("slimy_soil/" + this.getSerializedName()));
  }

  // WHY lazy: see SlimeType
  @Getter(lombok.AccessLevel.NONE)
  private @Nullable SlimeType slimeType;

  /** Gets the slime type for this dirt type, null for vanilla dirt */
  public @Nullable SlimeType asSlime() {
    if (slimeType == null && this != VANILLA) {
      slimeType = SlimeType.values()[this.ordinal()];
    }
    return slimeType;
  }
}
