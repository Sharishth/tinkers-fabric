package slimeknights.tconstruct.world.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.MangrovePropaguleBlock;
import net.minecraft.world.level.block.state.BlockState;
import slimeknights.tconstruct.world.TinkerWorld;

/** Ender slime leaves: bone meal hangs a young ender slime propagule below them, like mangrove leaves */
public class SlimePropaguleLeavesBlock extends SlimeLeavesBlock implements BonemealableBlock {
  public SlimePropaguleLeavesBlock(Properties properties, FoliageType foliageType) {
    super(properties, foliageType);
  }

  @Override
  public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
    return level.getBlockState(pos.below()).isAir();
  }

  @Override
  public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
    return true;
  }

  @Override
  public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
    BlockState propagule = TinkerWorld.slimeSapling.get(FoliageType.ENDER).defaultBlockState()
      .setValue(MangrovePropaguleBlock.HANGING, Boolean.TRUE).setValue(MangrovePropaguleBlock.AGE, 0);
    level.setBlock(pos.below(), propagule, Block.UPDATE_CLIENTS);
  }
}
