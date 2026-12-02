package slimeknights.tconstruct.world.block;

import lombok.Getter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import org.jspecify.annotations.Nullable;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.shared.block.SlimeType;

import java.util.Locale;

/**
 * Slime vines: hang from slime leaves and grow straight down in three stages instead of spreading sideways.
 */
public class SlimeVineBlock extends VineBlock {
  public static final EnumProperty<VineStage> STAGE = EnumProperty.create("stage", VineStage.class);
  /** One in this many random ticks adds a side to a top-only vine, per side */
  private static final int SIDE_CHANCE = 6;
  /** One in this many random ticks grows a vine with sides */
  private static final int GROW_CHANCE = 4;
  /** A stage lasts at most this many vines before it moves on */
  private static final int MAX_STAGE_LENGTH = 3;

  @Getter
  private final SlimeType foliage;

  public SlimeVineBlock(Properties properties, SlimeType foliage) {
    super(properties);
    this.registerDefaultState(this.defaultBlockState().setValue(STAGE, VineStage.START));
    this.foliage = foliage;
  }

  @Override
  protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
    super.createBlockStateDefinition(builder);
    builder.add(STAGE);
  }

  @Override
  protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
    // if its only the top piece, start growing down a side
    if (hasNoHorizontalSides(state)) {
      BlockState newState = state;
      boolean onLeaves = level.getBlockState(pos.above()).is(TinkerTags.Blocks.SLIMY_LEAVES);
      for (Direction side : Direction.Plane.HORIZONTAL) {
        // must be hanging from leaves or have a valid side
        if ((onLeaves || isAcceptableNeighbour(level, pos.relative(side), side)) && random.nextInt(SIDE_CHANCE) == 0) {
          newState = newState.setValue(getPropertyForFace(side), true);
        }
      }
      if (newState != state) {
        level.setBlock(pos, newState, Block.UPDATE_ALL);
      }
    } else if (random.nextInt(GROW_CHANCE) == 0) {
      grow(level, random, pos, state);
    }
  }

  /**
   * Grows the vine one block down, moving to the next stage now and then.
   * @param level   Level instance
   * @param random  Random instance
   * @param pos     Position of the vine
   * @param state   State of the vine
   */
  public void grow(LevelAccessor level, RandomSource random, BlockPos pos, BlockState state) {
    // no growing ends
    if (hasNoHorizontalSides(state) || state.getValue(STAGE) == VineStage.END) {
      return;
    }
    BlockPos below = pos.below();
    if (!level.isEmptyBlock(below)) {
      return;
    }
    BlockState grown = state;
    // free floating position? possibly move to next stage, forced after three vines of one stage
    if (freeFloating(level, pos, state)) {
      VineStage stage = state.getValue(STAGE);
      int length = 1;
      for (; length < MAX_STAGE_LENGTH; length++) {
        BlockState above = level.getBlockState(pos.above(length));
        if (!above.is(this) || above.getValue(STAGE) != stage) {
          break;
        }
      }
      if (length >= MAX_STAGE_LENGTH || random.nextInt(2) == 0) {
        grown = grown.cycle(STAGE);
      }
    }
    level.setBlock(below, grown.setValue(UP, false), Block.UPDATE_ALL);
  }

  @Override
  protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
    return hasSides(updateConnections(state, level, pos));
  }

  @Override
  protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
    if (direction == Direction.DOWN) {
      return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
    }
    BlockState updated = updateConnections(state, level, pos);
    return !hasSides(updated) ? Blocks.AIR.defaultBlockState() : updated;
  }

  @Override
  public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
    Level level = context.getLevel();
    BlockPos pos = context.getClickedPos();
    BlockState currState = level.getBlockState(pos);
    boolean isVine = currState.is(this);
    BlockState vineState = isVine ? currState : this.defaultBlockState();

    // try each direction, see if we can place on that side
    for (Direction direction : context.getNearestLookingDirections()) {
      if (direction != Direction.DOWN) {
        // if no existing vine on the side and its valid, place there
        BooleanProperty prop = getPropertyForFace(direction);
        if (!(isVine && currState.getValue(prop)) && this.hasAttachment(level, pos, direction)) {
          return vineState.setValue(prop, true);
        }
      }
    }
    // no sides worked? just say it was fine if there is a vine here
    return isVine ? vineState : null;
  }

  /*
   * Helpers
   */

  /** Checks if the given vines have at least one face */
  private static boolean hasSides(BlockState state) {
    for (BooleanProperty property : PROPERTY_BY_DIRECTION.values()) {
      if (state.getValue(property)) {
        return true;
      }
    }
    return false;
  }

  /** Checks if the given vine has no horizontal sides */
  private static boolean hasNoHorizontalSides(BlockState state) {
    for (Direction side : Direction.Plane.HORIZONTAL) {
      if (state.getValue(getPropertyForFace(side))) {
        return false;
      }
    }
    return true;
  }

  /** Checks if the vine is free floating: no side is attached to a block */
  private static boolean freeFloating(LevelAccessor level, BlockPos pos, BlockState state) {
    for (Direction side : Direction.Plane.HORIZONTAL) {
      if (state.getValue(getPropertyForFace(side)) && isAcceptableNeighbour(level, pos.relative(side), side)) {
        return false;
      }
    }
    return true;
  }

  /** Gets the connections that neighbours still support */
  private BlockState updateConnections(BlockState state, BlockGetter level, BlockPos pos) {
    if (state.getValue(UP)) {
      state = state.setValue(UP, isAcceptableNeighbour(level, pos.above(), Direction.UP));
    }
    for (Direction direction : Direction.Plane.HORIZONTAL) {
      BooleanProperty prop = getPropertyForFace(direction);
      if (state.getValue(prop)) {
        state = state.setValue(prop, hasAttachment(level, pos, direction));
      }
    }
    return state;
  }

  /** Checks if the vine side can stay: a solid face, slime leaves above, or a supporting vine above */
  private boolean hasAttachment(BlockGetter level, BlockPos pos, Direction side) {
    if (side == Direction.DOWN) {
      return false;
    }
    if (isAcceptableNeighbour(level, pos.relative(side), side)) {
      return true;
    }
    BlockState upState = level.getBlockState(pos.above());
    if (upState.is(TinkerTags.Blocks.SLIMY_LEAVES)) {
      return true;
    }
    // otherwise, if not up try a supporting vine (must not be end to support)
    return side != Direction.UP && (upState.is(this) && upState.getValue(PROPERTY_BY_DIRECTION.get(side)) && upState.getValue(STAGE) != VineStage.END);
  }

  /** Stages of the vine, cycles through them as it grows */
  public enum VineStage implements StringRepresentable {
    START,
    MIDDLE,
    END;

    @Override
    public String getSerializedName() {
      return this.toString().toLowerCase(Locale.US);
    }
  }
}
