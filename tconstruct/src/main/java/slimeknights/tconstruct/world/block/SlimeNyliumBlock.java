package slimeknights.tconstruct.world.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LightEngine;
import slimeknights.tconstruct.common.TinkerTags;

/** Slime fungus ground (ichor and blood foliage): reverts to dirt in the light, grows fungus plants with bone meal */
public class SlimeNyliumBlock extends Block implements BonemealableBlock {
  /** Light dampening at or above this kills the nylium, as vanilla's maximum light level */
  private static final int MAX_LIGHT = 15;

  private final FoliageType foliageType;

  public SlimeNyliumBlock(Properties properties, FoliageType foliageType) {
    super(properties);
    this.foliageType = foliageType;
  }

  @Override
  protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
    if (!isDarkEnough(state, level, pos)) {
      level.setBlockAndUpdate(pos, SlimeGrassBlock.getDirtState(state));
    }
  }

  /**
   * Checks if the block above lets enough light through for the nylium to live.
   * WHY not SlimeGrassBlock's rule: upstream nylium checked only light, so it survives under water where grass dies.
   */
  private static boolean isDarkEnough(BlockState state, LevelReader level, BlockPos pos) {
    BlockPos above = pos.above();
    BlockState aboveState = level.getBlockState(above);
    return LightEngine.getLightDampeningInto(state, aboveState, Direction.UP, aboveState.getLightDampening()) < MAX_LIGHT;
  }

  @Override
  public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
    return level.getBlockState(pos.above()).isAir();
  }

  @Override
  public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
    return true;
  }

  @Override
  public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
    SlimeGrassBlock.growGrass(level, random, pos, TinkerTags.Blocks.SLIMY_NYLIUM, foliageType, true, true);
  }
}
