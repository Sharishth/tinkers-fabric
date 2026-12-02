package slimeknights.tconstruct.world.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityTypes;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** Piglin brute and zombified piglin head: piglin head shape and ear animation */
public class PiglinHeadBlock extends SkullBlock {
  protected static final VoxelShape PIGLIN_SHAPE = Block.box(3, 0, 3, 13, 8, 13);

  public PiglinHeadBlock(Type type, Properties properties) {
    super(type, properties);
  }

  @Override
  protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
    return PIGLIN_SHAPE;
  }

  @Override
  public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
    return animationTicker(level, type);
  }

  /**
   * Ticks the ear animation on the client.
   * WHY: vanilla only animates its own piglin and dragon head blocks
   */
  static <T extends BlockEntity> @Nullable BlockEntityTicker<T> animationTicker(Level level, BlockEntityType<T> type) {
    if (level.isClientSide()) {
      return createTickerHelper(type, BlockEntityTypes.SKULL, SkullBlockEntity::animation);
    }
    return null;
  }
}
