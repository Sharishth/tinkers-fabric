package slimeknights.tconstruct.world.worldgen.trees;

import net.minecraft.resources.ResourceKey;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.levelgen.feature.Feature;
import slimeknights.tconstruct.TConstruct;
import slimeknights.tconstruct.world.TinkerStructures;
import slimeknights.tconstruct.world.block.FoliageType;

/**
 * Tree growers for slime saplings.
 * WHY growers, not a subclass: 26.x TreeGrower is a final class built from feature keys; upstream subclassed AbstractTreeGrower.
 * Blood and ichor grow from fungus blocks with their own feature, so they have no tree grower.
 */
public final class SlimeTree {
  /** Ender trees are tall 85% of the time, as upstream's random.nextFloat() < 0.85 */
  private static final int ENDER_TALL_WEIGHT = 85;
  private static final int ENDER_SHORT_WEIGHT = 15;

  public static final TreeGrower EARTH = grower("earth_slime", WeightedList.of(TinkerStructures.earthSlimeTree), TinkerStructures.earthSlimeTree);
  public static final TreeGrower SKY = grower("sky_slime", WeightedList.of(TinkerStructures.skySlimeTree), TinkerStructures.skySlimeTree);
  public static final TreeGrower ENDER = grower("ender_slime", WeightedList.<ResourceKey<Feature>>builder()
    .add(TinkerStructures.enderSlimeTreeTall, ENDER_TALL_WEIGHT)
    .add(TinkerStructures.enderSlimeTree, ENDER_SHORT_WEIGHT)
    .build(), TinkerStructures.enderSlimeTree);

  private SlimeTree() {}

  /**
   * Creates a grower with only normal trees (no mega or flower variants, as upstream).
   * @param name      Grower name, namespaced so it cannot clash with vanilla growers
   * @param trees     Trees to pick from
   * @param shortest  Shortest of those trees; vanilla uses it for the minimum space check
   */
  private static TreeGrower grower(String name, WeightedList<ResourceKey<Feature>> trees, ResourceKey<Feature> shortest) {
    return new TreeGrower(TConstruct.resourceString(name), WeightedList.of(), trees, WeightedList.of(), shortest);
  }

  /**
   * Gets the grower for a sapling foliage type.
   * @throws IllegalArgumentException  for blood and ichor, which grow from fungus blocks
   */
  public static TreeGrower forFoliage(FoliageType foliageType) {
    return switch (foliageType) {
      case EARTH -> EARTH;
      case SKY -> SKY;
      case ENDER -> ENDER;
      case BLOOD, ICHOR -> throw new IllegalArgumentException(foliageType + " grows from a fungus block, not a sapling");
    };
  }
}
