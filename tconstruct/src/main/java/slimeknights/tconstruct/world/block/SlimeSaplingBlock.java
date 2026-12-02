package slimeknights.tconstruct.world.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockState;

/** Slime tree sapling; only grows on slime dirt and slime grass */
public class SlimeSaplingBlock extends SaplingBlock {
  public SlimeSaplingBlock(TreeGrower tree, Properties properties) {
    super(tree, properties);
  }

  @Override
  protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
    return SlimeGrassBlock.isSlimySoil(state);
  }

  @Override
  protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
    return false;
  }
}
