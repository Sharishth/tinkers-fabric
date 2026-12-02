package slimeknights.mantle.block;

import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.ApiStatus.Internal;
import org.jspecify.annotations.Nullable;

/**
 * Block that decides how a piston drags it and its neighbours, like slime and honey blocks.
 * WHY: replaces Forge's isStickyBlock and canStickTo; vanilla 26.3 pistons only know slime and honey, so Mantle's
 * piston mixin asks this interface whenever one of the two blocks implements it.
 */
public interface IStickyBlock {
  /**
   * Checks if pistons pull blocks attached to this one.
   * @param state  State of this block
   * @return  True if sticky
   */
  boolean isStickyBlock(BlockState state);

  /**
   * Checks if this block sticks to a neighbour; both blocks must agree for them to move together.
   * @param state  State of this block
   * @param other  State of the neighbour
   * @return  True if this block may stick to the neighbour
   */
  default boolean canStickTo(BlockState state, BlockState other) {
    return true;
  }

  /* Piston rules, used by Mantle's piston mixin */

  /**
   * Decides if a block is sticky, or leaves it to vanilla.
   * @param state  Block state the piston checks
   * @return  The answer for a sticky block, null to keep vanilla's slime and honey check
   */
  @Internal
  static @Nullable Boolean isSticky(BlockState state) {
    return state.getBlock() instanceof IStickyBlock sticky ? sticky.isStickyBlock(state) : null;
  }

  /**
   * Decides if two neighbours move together, or leaves it to vanilla.
   * Both must agree to stick (vanilla blocks keep their rule that slime and honey never stick to each other),
   * and at least one must be sticky.
   * @param first   One block
   * @param second  Its neighbour
   * @return  The answer when either block is a sticky block, null to keep vanilla's rule
   */
  @Internal
  static @Nullable Boolean canStickToEachOther(BlockState first, BlockState second) {
    if (!(first.getBlock() instanceof IStickyBlock) && !(second.getBlock() instanceof IStickyBlock)) {
      return null;
    }
    if (!allowsStick(first, second) || !allowsStick(second, first)) {
      return false;
    }
    return isStickyState(first) || isStickyState(second);
  }

  /** Checks if the block allows sticking to its neighbour, using vanilla's slime and honey rule for vanilla blocks */
  private static boolean allowsStick(BlockState state, BlockState other) {
    if (state.getBlock() instanceof IStickyBlock sticky) {
      return sticky.canStickTo(state, other);
    }
    boolean slimeOnHoney = state.is(Blocks.SLIME_BLOCK) && other.is(Blocks.HONEY_BLOCK);
    boolean honeyOnSlime = state.is(Blocks.HONEY_BLOCK) && other.is(Blocks.SLIME_BLOCK);
    return !slimeOnHoney && !honeyOnSlime;
  }

  /** Checks stickiness for any block: sticky blocks answer themselves, vanilla only counts slime and honey */
  private static boolean isStickyState(BlockState state) {
    Boolean sticky = isSticky(state);
    return sticky != null ? sticky : state.is(Blocks.SLIME_BLOCK) || state.is(Blocks.HONEY_BLOCK);
  }
}
