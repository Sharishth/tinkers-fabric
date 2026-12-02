package slimeknights.tconstruct.world;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.feature.Feature;
import slimeknights.tconstruct.common.TinkerModule;

/**
 * Contains any logic relevant to structure generation, including trees and islands.
 * The tree keys exist now because saplings name them; the features themselves are world gen data (T-80).
 */
public final class TinkerStructures extends TinkerModule {
  /*
   * Trees, grown by saplings and placed by islands
   */
  public static final ResourceKey<Feature> earthSlimeTree = key(Registries.FEATURE, "earth_slime_tree");
  public static final ResourceKey<Feature> skySlimeTree = key(Registries.FEATURE, "sky_slime_tree");
  public static final ResourceKey<Feature> enderSlimeTree = key(Registries.FEATURE, "ender_slime_tree");
  public static final ResourceKey<Feature> enderSlimeTreeTall = key(Registries.FEATURE, "ender_slime_tree_tall");
  public static final ResourceKey<Feature> bloodSlimeFungus = key(Registries.FEATURE, "blood_slime_fungus");
  public static final ResourceKey<Feature> ichorSlimeFungus = key(Registries.FEATURE, "ichor_slime_fungus");

  // TODO(T-80): tree, fungus and island features and their data; structures; slime island placement
}
