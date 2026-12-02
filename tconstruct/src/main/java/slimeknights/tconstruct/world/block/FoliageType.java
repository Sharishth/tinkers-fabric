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

/** Variants of slimy foliage, for grass and leaves notably. */
@Getter
public enum FoliageType implements StringRepresentable {
  EARTH(0x8CD782, ToolMaterial.STONE,   MapColor.GRASS, false),
  SKY  (0x00F4DA, ToolMaterial.GOLD,    MapColor.DIAMOND, false),
  ICHOR(0xd09800, ToolMaterial.IRON,    MapColor.COLOR_ORANGE, true),
  ENDER(0xa92dff, ToolMaterial.DIAMOND, MapColor.COLOR_PURPLE, false),
  BLOOD(0xb80000, ToolMaterial.WOOD,    MapColor.COLOR_RED, true);

  /** Foliage types fully implemented in game */
  public static final FoliageType[] VISIBLE = {EARTH, SKY, BLOOD, ENDER};
  /** Foliage types using overworld style (grass, wood) */
  public static final FoliageType[] OVERWORLD = {EARTH, SKY};
  /** Foliage types using nether style (nylium, fungus) */
  public static final FoliageType[] NETHER = {ICHOR, BLOOD};

  /** Block color for this slime type */
  private final int color;
  /** Tier needed to harvest grass of this type; only read by datagen, see {@link DirtType#getHarvestTier()} */
  private final ToolMaterial harvestTier;
  /** Color for this block on maps */
  private final MapColor mapColor;
  /** If true, this block type has fungus foliage instead of grass */
  private final boolean nether;
  /** Name used in ids and JSON */
  private final String serializedName = this.name().toLowerCase(Locale.ROOT);

  /* Tags */
  /** Tag for grass blocks with this foliage type */
  private final TagKey<Block> grassBlockTag;

  FoliageType(int color, ToolMaterial harvestTier, MapColor mapColor, boolean nether) {
    this.color = color;
    this.harvestTier = harvestTier;
    this.mapColor = mapColor;
    this.nether = nether;
    // tags
    grassBlockTag = TagKey.create(Registries.BLOCK, TConstruct.getResource((nether ? "slimy_nylium/" : "slimy_grass/") + this.getSerializedName()));
  }

  // WHY lazy: see SlimeType
  @Getter(lombok.AccessLevel.NONE)
  private @Nullable SlimeType slimeType;

  /** Gets the slime type for this foliage type, null for blood */
  public @Nullable SlimeType asSlime() {
    if (slimeType == null && this != BLOOD) {
      slimeType = SlimeType.values()[this.ordinal()];
    }
    return slimeType;
  }
}
