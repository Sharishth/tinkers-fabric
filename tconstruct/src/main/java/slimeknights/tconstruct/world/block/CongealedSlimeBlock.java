package slimeknights.tconstruct.world.block;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Congealed slime: entities bounce off its top and sides and take no fall damage.
 * WHY no fall bounce code: 26.x bounces entities from the block's bounce restitution property (1.0, set at
 * registration), which gives living entities full speed and items 0.8, as upstream's own code did.
 * Mobs treat it like honey through Fabric's LandPathTypeRegistry (TinkerWorld.commonSetup).
 */
public class CongealedSlimeBlock extends Block {
  /** Slightly inset, so entities touch it from the side and are pushed back by {@link #entityInside} */
  private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 15, 15);
  /** Speed kept by a sideways bounce, slightly below 1 so bounces do not go on forever */
  private static final double SIDE_BOUNCE_KEEP = 0.95;
  /** Sideways bounces only happen within the block's height, not from the top or two blocks up */
  private static final double SIDE_BOUNCE_MAX_Y = 0.9365;
  private static final double SIDE_BOUNCE_MIN_Y = -0.0625;
  /** Distance from the center past which the entity is already bounced back, avoiding double bounces */
  private static final double SIDE_BOUNCE_HALF = 0.495;
  /** Minimum speed that plays the step sound */
  private static final double SOUND_SPEED = 0.1;

  public CongealedSlimeBlock(Properties properties) {
    super(properties);
  }

  @Override
  protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
    return SHAPE;
  }

  @Override
  protected boolean isPathfindable(BlockState state, PathComputationType type) {
    return false;
  }

  @Override
  public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double fallDistance) {
    // no fall damage on congealed slime, even when sneaking
    entity.causeFallDamage(fallDistance, 0.0F, level.damageSources().fall());
  }

  @Override
  protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean intersects) {
    if (level.isClientSide() || entity.isSuppressingBounce()) {
      return;
    }
    Vec3 entityPosition = entity.position();
    Vec3 direction = entityPosition.subtract(pos.getX() + 0.5f, pos.getY(), pos.getZ() + 0.5f);
    if (direction.y() >= SIDE_BOUNCE_MAX_Y || direction.y() < SIDE_BOUNCE_MIN_Y) {
      return;
    }
    // bounce at the current speed, along whichever horizontal axis the entity is further out on
    double velocity = entityPosition.subtract(entity.xo, entity.yo, entity.zo).length() * SIDE_BOUNCE_KEEP;
    Vec3 motion = entity.getDeltaMovement();
    double absX = Math.abs(direction.x());
    double absZ = Math.abs(direction.z());
    boolean alongX = absX > absZ;
    // but not past the halfway point in the block, to avoid bouncing twice
    if ((alongX ? absZ : absX) >= SIDE_BOUNCE_HALF) {
      return;
    }
    if (alongX) {
      entity.setDeltaMovement(new Vec3(velocity * Math.signum(direction.x()), motion.y(), motion.z()));
    } else {
      entity.setDeltaMovement(new Vec3(motion.x(), motion.y(), velocity * Math.signum(direction.z())));
    }
    // WHY syncVelocity: 26.3 name of upstream's hurtMarked, which makes the server send the new motion
    entity.syncVelocity = true;
    if (velocity > SOUND_SPEED) {
      level.playSound(null, pos, state.getSoundType().getStepSound(), SoundSource.BLOCKS, 1.0f, 1.0f);
    }
  }
}
