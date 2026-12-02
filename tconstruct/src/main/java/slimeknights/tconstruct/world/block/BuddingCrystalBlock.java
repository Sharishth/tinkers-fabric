package slimeknights.tconstruct.world.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BuddingAmethystBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import org.jspecify.annotations.Nullable;
import slimeknights.tconstruct.common.registration.GeodeItemObject;
import slimeknights.tconstruct.common.registration.GeodeItemObject.BudSize;

/**
 * Budding slime crystal: grows buds on its sides like budding amethyst.
 * Breaks when pushed by a piston through its properties (26.x has no push reaction override).
 */
public class BuddingCrystalBlock extends CrystalBlock {
  private static final Direction[] DIRECTIONS = Direction.values();
  /** One in this many random ticks grows a bud, as vanilla budding amethyst */
  private static final int GROW_CHANCE = 5;

  private final GeodeItemObject geode;

  public BuddingCrystalBlock(GeodeItemObject geode, SoundEvent chimeSound, Properties props) {
    super(chimeSound, props);
    this.geode = geode;
  }

  @Override
  protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
    if (random.nextInt(GROW_CHANCE) != 0) {
      return;
    }
    Direction direction = DIRECTIONS[random.nextInt(DIRECTIONS.length)];
    BlockPos target = pos.relative(direction);
    BlockState targetState = level.getBlockState(target);
    Block grown = nextBud(targetState);
    if (grown != null) {
      BlockState budState = grown.defaultBlockState()
        .setValue(AmethystClusterBlock.FACING, direction)
        .setValue(AmethystClusterBlock.WATERLOGGED, targetState.getFluidState().getType() == Fluids.WATER);
      level.setBlockAndUpdate(target, budState);
    }
  }

  /** Gets the bud that replaces the target: a small bud in open space, else the next size; null if nothing grows */
  private @Nullable Block nextBud(BlockState target) {
    if (BuddingAmethystBlock.canClusterGrowAtState(target)) {
      return geode.getBud(BudSize.SMALL);
    }
    for (BudSize size : BudSize.SIZES) {
      if (target.is(geode.getBud(size))) {
        return geode.getBud(size.getNext());
      }
    }
    return null;
  }
}
