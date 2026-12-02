package slimeknights.tconstruct.world.block;

import lombok.Getter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.sounds.AmbientLeavesBlockSoundPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import slimeknights.tconstruct.common.TinkerTags;

/**
 * Slime tree leaves: like vanilla leaves, but only slimy logs keep them alive and only slime leaves pass the distance on.
 * Waterlogging stays vanilla 26.x behaviour.
 */
public class SlimeLeavesBlock extends LeavesBlock {
  /** Distance at which leaves decay, as vanilla */
  private static final int MAX_DISTANCE = 7;

  @Getter
  private final FoliageType foliageType;

  public SlimeLeavesBlock(Properties properties, FoliageType foliageType) {
    super(AmbientLeavesBlockSoundPlayer.noAmbientSound(), properties);
    this.foliageType = foliageType;
  }

  @Override
  protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
    if (state.getValue(WATERLOGGED)) {
      ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
    }
    int distance = getDistance(neighborState) + 1;
    if (distance != 1 || state.getValue(DISTANCE) != distance) {
      ticks.scheduleTick(pos, this, 1);
    }
    return state;
  }

  @Override
  protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
    level.setBlock(pos, updateDistance(state, level, pos), Block.UPDATE_ALL);
  }

  @Override
  public BlockState getStateForPlacement(BlockPlaceContext context) {
    // vanilla sets persistent and waterlogged; only the distance rule differs
    return updateDistance(super.getStateForPlacement(context), context.getLevel(), context.getClickedPos());
  }

  /** Sets the distance to the nearest slimy log through slime leaves */
  private static BlockState updateDistance(BlockState state, LevelAccessor level, BlockPos pos) {
    int distance = MAX_DISTANCE;
    BlockPos.MutableBlockPos neighbor = new BlockPos.MutableBlockPos();
    for (Direction direction : Direction.values()) {
      neighbor.setWithOffset(pos, direction);
      distance = Math.min(distance, getDistance(level.getBlockState(neighbor)) + 1);
      if (distance == 1) {
        break;
      }
    }
    return state.setValue(DISTANCE, distance);
  }

  /** Gets the distance a neighbour reports: 0 for slimy logs, its own distance for slime leaves, else the maximum */
  private static int getDistance(BlockState neighbor) {
    if (neighbor.is(TinkerTags.Blocks.SLIMY_LOGS)) {
      return 0;
    }
    return neighbor.getBlock() instanceof SlimeLeavesBlock ? neighbor.getValue(DISTANCE) : MAX_DISTANCE;
  }
}
