package slimeknights.tconstruct.world.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.MangrovePropaguleBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockState;
import slimeknights.tconstruct.common.TinkerTags;

/**
 * Ender slime sapling: a mangrove propagule that grows on slime soil and hangs from slime leaves.
 * WHY extend the vanilla propagule: upstream copied 1.20's mangrove logic; extending 26.3's class keeps its
 * growth, waterlogging and bone meal rules, so only the slime-specific checks are overridden here.
 */
public class SlimePropaguleBlock extends MangrovePropaguleBlock {
  public SlimePropaguleBlock(TreeGrower tree, Properties properties) {
    super(tree, properties);
  }

  @Override
  protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
    return SlimeGrassBlock.isSlimySoil(state);
  }

  @Override
  protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
    if (state.getValue(HANGING)) {
      return level.getBlockState(pos.above()).is(TinkerTags.Blocks.SLIMY_LEAVES);
    }
    return super.canSurvive(state, level, pos);
  }

  @Override
  protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
    return false;
  }
}
