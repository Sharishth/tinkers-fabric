package slimeknights.tconstruct.world.block;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.NetherFungusBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import slimeknights.tconstruct.common.TinkerTags;

/** Blood or ichor slime fungus: placed on slimy soil, grows its fungus feature with bone meal on any slimy soil */
public class SlimeFungusBlock extends NetherFungusBlock {
  /**
   * Creates the fungus.
   * @param feature        Feature grown by bone meal (data, T-80)
   * @param requiredBlock  Block vanilla would require below; unused for bone meal here, see below
   * @param properties     Block properties
   */
  public SlimeFungusBlock(ResourceKey<Feature> feature, Block requiredBlock, Properties properties) {
    super(feature, requiredBlock, TinkerTags.Blocks.SLIMY_SOIL, properties);
  }

  @Override
  public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
    // upstream accepted any slimy soil below; 26.3 vanilla also checks the fungus can grow up into the world
    return level.getBlockState(pos.below()).is(TinkerTags.Blocks.SLIMY_SOIL) && level.isInsideBuildHeight(pos.above());
  }
}
