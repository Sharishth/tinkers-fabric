package slimeknights.tconstruct.world.block;

import net.minecraft.world.level.block.SlimeBlock;
import net.minecraft.world.level.block.state.BlockState;
import slimeknights.mantle.block.IStickyBlock;

import java.util.function.BiPredicate;

/**
 * Slime block whose piston stickiness depends on its neighbour.
 * Bouncing comes from the block's bounce restitution property, like vanilla slime in 26.x.
 */
public class StickySlimeBlock extends SlimeBlock implements IStickyBlock {
  /** Decides, from this block's state and the neighbour's, whether they stick */
  private final BiPredicate<BlockState, BlockState> stickyPredicate;

  public StickySlimeBlock(Properties properties, BiPredicate<BlockState, BlockState> stickyPredicate) {
    super(properties);
    this.stickyPredicate = stickyPredicate;
  }

  @Override
  public boolean isStickyBlock(BlockState state) {
    return true;
  }

  @Override
  public boolean canStickTo(BlockState state, BlockState other) {
    return stickyPredicate.test(state, other);
  }
}
